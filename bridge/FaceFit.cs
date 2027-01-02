using System;
using System.IO;
using System.Linq;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;
using System.Collections.Generic;
using System.Security.Cryptography;
using Run=Studio.CalibrationData.Run;

namespace Studio;
internal static class FaceFit {
    // Corresponding MediaPipe features, in the same order on Android and Windows.
    static readonly int[] Points={10,338,297,332,284,251,389,356,454,361,397,365,379,400,377,152,148,176,150,136,172,132,234,127,162,21,54,103,67,109,
        70,63,105,66,107,336,296,334,293,300,33,133,159,145,263,362,386,374,168,6,1,2,98,327,49,279,61,291,0,17,37,267,84,314,50,280,123,352,9,199};
    internal static double[] Normalize(double[] xy){
        if(xy.Length!=936||xy.Any(x=>!double.IsFinite(x)))throw new InvalidDataException("Нет полного набора точек лица.");
        double X(int i)=>xy[2*i];double Y(int i)=>xy[2*i+1];
        double dx=X(263)-X(33),dy=Y(263)-Y(33);
        double width=Math.Sqrt(dx*dx+dy*dy);
        double cx=(X(263)+X(33))/2,cy=(Y(263)+Y(33))/2;
        if(width<1e-5||dx<.80*width||Math.Abs((X(1)-cx)*dx+(Y(1)-cy)*dy)>.22*width*width)
            throw new InvalidDataException("Нужно лицо анфас, без сильного поворота.");
        var f=new double[Points.Length*2];
        for(int j=0;j<Points.Length;j++){
            double x=X(Points[j])-cx,y=Y(Points[j])-cy;
            f[2*j]=(dx*x+dy*y)/(width*width);
            f[2*j+1]=(dx*y-dy*x)/(width*width);
        }
        if(f.Any(v=>!double.IsFinite(v)||Math.Abs(v)>3))throw new InvalidDataException("Не удалось нормализовать лицо.");
        return f;
    }
    internal record Pair(int Index,double[] Low,double[] High);
    internal static string DirectoryFor(Run run)=>Path.Combine(Path.GetDirectoryName(CalibrationData.FileFor(run))!,"pairs-v1");
    internal static string PathFor(Run run,int index)=>Path.Combine(DirectoryFor(run),index.ToString("D3")+".json");
    internal static double[] Fit(double[] source,double[] target,IEnumerable<Pair> measurements){
        int n=target.Length;
        var pairs=measurements.Where(p=>p.Index>=0&&p.Index<source.Length&&p.Low.Length==n&&p.High.Length==n
            &&p.Low.All(double.IsFinite)&&p.High.All(double.IsFinite)).OrderBy(p=>p.Index).ToArray();
        if(pairs.Length==0)throw new IOException("Нет пар с измеренными точками. Сначала пройдите калибровку в новой версии.");
        var columns=pairs.Select(p=>p.High.Zip(p.Low,(b,a)=>(b-a)/1.6).ToArray()).ToArray();
        // Reconstruct the unmodified head for each pair, then take the median across pairs.
        var residual=new double[n];
        for(int j=0;j<n;j++){
            var baseValues=pairs.Select((p,k)=>p.Low[j]+(.8+source[p.Index])*columns[k][j]).Order().ToArray();
            residual[j]=Math.Clamp(target[j]-baseValues[pairs.Length/2],-.16,.16);
        }
        double[] x=source.ToArray();
        // Bounded ridge regression, regularized towards the selected preset.
        for(int pass=0;pass<36;pass++)for(int k=0;k<pairs.Length;k++){
            var col=columns[k];int i=pairs[k].Index;
            double dot=0,power=0;
            for(int j=0;j<n;j++){dot+=col[j]*residual[j];power+=col[j]*col[j];}
            if(power<.00008||power>.35)continue;
            const double lambda=.004;
            double next=Math.Clamp(x[i]+(dot-lambda*(x[i]-source[i]))/(power+lambda),Math.Min(source[i],-.8),Math.Max(source[i],.8));
            for(int j=0;j<n;j++)residual[j]-=col[j]*(next-x[i]);
            x[i]=next;
        }
        for(int i=0;i<x.Length;i++)if(Math.Abs(x[i]-source[i])<.005)x[i]=source[i];
        return x;
    }
    internal static (string Path,int Changed) Export(Run run,string profile,Pair[]? testPairs=null){
        using var report=JsonDocument.Parse(File.ReadAllText(profile));
        if(!report.RootElement.TryGetProperty("frontXY",out var xy)||xy.ValueKind!=JsonValueKind.Array)
            throw new IOException("Нужен новый профиль из Android 2.2.0. Повторите анализ со снимком анфас и отправьте его на ПК.");
        var target=Normalize(xy.Deserialize<double[]>()!);
        var original=Directory.GetDirectories(run.Root).FirstOrDefault(d=>{
            string path=Path.Combine(d,"appearance.dat");
            if(!File.Exists(path)||new FileInfo(path).Length>4000000)return false;
            return Convert.ToHexString(SHA256.HashData(File.ReadAllBytes(path)))==run.Fingerprint;
        })??throw new IOException("Исходный пресет не найден. Верните его в MyAppearances.");
        var node=JsonNode.Parse(CalibrationData.Decode(File.ReadAllBytes(Path.Combine(original,"appearance.dat"))))!;
        var list=node["appearanceSetting"]!["head"]!["faceShapeParameters"]!.AsArray();
        var source=list.Select(v=>v!.GetValue<double>()).ToArray();
        var pairs=testPairs??Enumerable.Range(0,245).Where(i=>File.Exists(PathFor(run,i))).Select(i=>
            JsonSerializer.Deserialize<Pair>(File.ReadAllText(PathFor(run,i)))!).ToArray();
        var fitted=Fit(source,target,pairs);
        int count=0;
        for(int i=0;i<source.Length;i++){
            if(fitted[i]==source[i])continue;
            list[i]=fitted[i];count++;
        }
        if(count==0)throw new IOException("Надёжных изменений нет. Нужны дополнительные калибровочные пары.");
        string id=Guid.NewGuid().ToString("N").ToUpperInvariant();
        string name="ZOI"+id[..5];
        node["personalityData"]!["firstName"]=name;
        var meta=JsonNode.Parse(File.ReadAllText(Path.Combine(original,"meta.json")))!;
        meta["FirstName"]=name;meta["CreateTime"]=DateTimeOffset.UtcNow.ToUnixTimeSeconds();
        string dest=Path.Combine(run.Root,id);
        string temp=Directory.CreateDirectory(Path.Combine(Path.GetDirectoryName(run.Root)!,"FaceStudio-"+id)).FullName;
        try{
            var data=CalibrationData.Encode(node.ToJsonString(new JsonSerializerOptions{Encoder=System.Text.Encodings.Web.JavaScriptEncoder.UnsafeRelaxedJsonEscaping}));
            var reread=JsonNode.Parse(CalibrationData.Decode(data))!;
            if(!JsonNode.DeepEquals(node,reread))throw new InvalidDataException("Ошибка проверки пресета.");
            File.WriteAllBytes(Path.Combine(temp,"appearance.dat"),data);
            CalibrationData.Write(Path.Combine(temp,"meta.json"),meta);
            for(int i=1;i<=5;i++){
                string file=$"thumbnail{i}.jpg";
                File.Copy(Path.Combine(original,file),Path.Combine(temp,file));
            }
            Directory.Move(temp,dest);
        }finally{if(Directory.Exists(temp))Directory.Delete(temp,true);}
        return (dest,count);
    }
}
