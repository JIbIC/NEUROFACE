using System;
using System.IO;
using System.Linq;
using System.Drawing;
using System.Text.Json;
namespace Studio;
internal static class CalibrationTests {
    internal static void Test(string folder){
        string root=Directory.CreateDirectory(Path.Combine(folder,"Data","MyAppearances")).FullName;
        string original=Directory.CreateDirectory(Path.Combine(root,"Source")).FullName;
        var source=JsonSerializer.Serialize(new{appearanceSetting=new{head=new{baseHeadId="M_Head08",faceShapeParameters=new double[245]}},personalityData=new{firstName="Тест"}});
        var file=Path.Combine(original,"appearance.dat");
        File.WriteAllBytes(file,CalibrationData.Encode(source));
        CalibrationData.Write(Path.Combine(original,"meta.json"),new{FirstName="Тест",ThumbnailFiles=Enumerable.Range(1,5).Select(i=>new{filename=$"thumbnail{i}.jpg",filesize=0})});
        var manifest=Path.Combine(folder,"test.json");
        var run=CalibrationData.Prepare(file,root,true,manifest);
        if(run.Folders.Count!=490)throw new Exception("Card count");
        var seen=new bool[490];
        foreach(var key in run.Folders.Keys){
            var dir=Path.Combine(root,key);
            using var card=new Bitmap(Path.Combine(dir,"thumbnail1.jpg"));
            using var small=new Bitmap(card,100,100);
            int id=Marker.Find(small,run.Code).Single().Key;
            if(seen[id]||Marker.Find(small,run.Code+1).Count!=0)throw new Exception("Wrong marker");
            seen[id]=true;
            using var doc=JsonDocument.Parse(CalibrationData.Decode(File.ReadAllBytes(Path.Combine(dir,"appearance.dat"))));
            var v=doc.RootElement.GetProperty("appearanceSetting").GetProperty("head").GetProperty("faceShapeParameters").EnumerateArray().Select(e=>e.GetDouble()).ToArray();
            if(v.Count(a=>a!=0)!=1||v[id/2]!=(id%2==0?-.8:.8))throw new Exception("Changed unrelated parameters");
        }
        File.WriteAllText(Path.Combine(root,run.Folders.Keys.First(),"other.txt"),"edited");
        if(CalibrationData.Retire(run,manifest)!=1||Directory.GetDirectories(root).Length!=2||
           CalibrationData.Decode(File.ReadAllBytes(file))!=source)throw new Exception("Retire");
        byte[] a=new byte[32000],b=new byte[32000];
        for(int y=105;y<118;y++)for(int x=80;x<99;x++)b[y*160+x]=140;
        if(FaceMap.Compare(0,new(a,0),new(b,0)).Zone!="нос"||FaceMap.Compare(0,new(a,0),new(a,0)).Status=="оценка")
            throw new Exception("Difference map");
    }
}
