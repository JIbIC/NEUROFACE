using System;
using System.IO;
using System.IO.Compression;
using System.Text;
using System.Text.Json;
using System.Text.Json.Nodes;
using System.Linq;
using System.Globalization;
using System.Collections.Generic;
using System.Security.Cryptography;

namespace Studio;
internal sealed class CalibrationData {
    internal record Run(int Code,string Head,string Root,string Fingerprint,int[] Indices,Dictionary<string,string> Folders);
    internal static readonly string Home=Path.Combine(Receiver.Root,"Calibration");
    internal static string FileFor(Run run)=>Path.Combine(Home,run.Fingerprint,"map.json");
    static readonly Encoding Utf=new UnicodeEncoding(false,false,true);
    internal static string Decode(byte[] file){
        if(file.Length<10||BitConverter.ToInt32(file,4)!=file.Length-8)throw new InvalidDataException("Неверный размер DAT.");
        int n=BitConverter.ToInt32(file);
        if(n<23||n>4_000_000)throw new InvalidDataException();
        using var zip=new ZLibStream(new MemoryStream(file,8,file.Length-8),CompressionMode.Decompress);
        var b=new byte[n];zip.ReadExactly(b);
        if(zip.ReadByte()!=-1||BitConverter.ToInt32(b)!=11||b[4]!=2||BitConverter.ToInt64(b,5)!=n||
            BitConverter.ToInt32(b,13)!=n-17||BitConverter.ToInt32(b,17)*-2!=n-21||b[^1]!=0||b[^2]!=0)
            throw new InvalidDataException("Версия appearance.dat не поддерживается.");
        return Utf.GetString(b,21,n-23);
    }
    internal static byte[] Encode(string text){
        using var output=new MemoryStream();
        int n=23+2*text.Length;
        using var w=new BinaryWriter(output,Encoding.UTF8,true);
        w.Write(n);w.Write(0);
        using(var z=new ZLibStream(output,CompressionLevel.Optimal,true))
        using(var raw=new BinaryWriter(z)){
            raw.Write(11);raw.Write((byte)2);raw.Write((long)n);raw.Write(n-17);raw.Write(-1-text.Length);
            raw.Write(Utf.GetBytes(text));raw.Write((short)0);
        }
        output.Position=4;w.Write((int)output.Length-8);return output.ToArray();
    }
    internal static string Change(string original,int id,string name){
        var root=JsonNode.Parse(original)!;
        var list=root["appearanceSetting"]!["head"]!["faceShapeParameters"]!.AsArray();
        if(id<0||id>=490||list.Count!=245)throw new InvalidDataException();
        list[id/2]=id%2==0?-.8:.8;
        root["personalityData"]!["firstName"]=name;
        return root.ToJsonString(new JsonSerializerOptions{Encoder=System.Text.Encodings.Web.JavaScriptEncoder.UnsafeRelaxedJsonEscaping});
    }
    internal static void Write(string file,object data){
        Directory.CreateDirectory(Path.GetDirectoryName(file)!);
        string tmp=file+"."+Guid.NewGuid().ToString("N")+".tmp";
        File.WriteAllText(tmp,JsonSerializer.Serialize(data,new JsonSerializerOptions{WriteIndented=true,Encoder=System.Text.Encodings.Web.JavaScriptEncoder.UnsafeRelaxedJsonEscaping}));
        File.Move(tmp,file,true);
    }
    internal static string Hash(string dir){
        using var digest=IncrementalHash.CreateHash(HashAlgorithmName.SHA256);
        if((File.GetAttributes(dir)&FileAttributes.ReparsePoint)!=0||Directory.GetDirectories(dir).Length!=0)return "";
        foreach(string file in Directory.GetFiles(dir).OrderBy(f=>f,StringComparer.Ordinal)){
            if((File.GetAttributes(file)&FileAttributes.ReparsePoint)!=0||new FileInfo(file).Length>4_000_000)return "";
            digest.AppendData(Encoding.UTF8.GetBytes(Path.GetFileName(file)));
            digest.AppendData(File.ReadAllBytes(file));
        }
        return Convert.ToHexString(digest.GetHashAndReset());
    }
    internal static Run Prepare(string source,string destination,bool full,string manifest){
        if(File.Exists(manifest))throw new IOException("Сначала уберите предыдущую серию.");
        if(!Path.GetFileName(source).Equals("appearance.dat",StringComparison.OrdinalIgnoreCase)||new FileInfo(source).Length>4000000
            ||!Path.GetFileName(destination).Equals("MyAppearances",StringComparison.OrdinalIgnoreCase))throw new InvalidDataException();
        var input=File.ReadAllBytes(source);
        var original=Decode(input);
        string head=JsonNode.Parse(original)!["appearanceSetting"]!["head"]!["baseHeadId"]!.GetValue<string>();
        var meta=JsonNode.Parse(File.ReadAllText(Path.Combine(Path.GetDirectoryName(source)!,"meta.json")))!.AsObject();
        var thumbnails=meta["ThumbnailFiles"]!.AsArray();
        if(thumbnails.Count!=5||!thumbnails.Select(t=>t!["filename"]!.GetValue<string>()).Order().SequenceEqual(Enumerable.Range(1,5).Select(i=>$"thumbnail{i}.jpg")))
            throw new InvalidDataException("Ожидался полный пресет ZOI с пятью миниатюрами.");
        if(meta["FirstName"]!.GetValue<string>().StartsWith("FSCal"))throw new InvalidDataException("Выберите исходный пресет.");
        var indices=full?Enumerable.Range(0,245).ToArray():new[]{0,53,170};
        var run=new Run(RandomNumberGenerator.GetInt32(1,1024),head,destination,Convert.ToHexString(SHA256.HashData(input)),indices,new());
        long now=DateTimeOffset.UtcNow.ToUnixTimeSeconds();
        var stage=Directory.CreateTempSubdirectory("ZoiCalibration-");
        try{
            int number=0;
            foreach(var index in indices)for(int side=0;side<2;side++){
                int id=2*index+side;
                string name=$"FSCal{index:D3}"+(side==0?"A":"B");
                string key=Guid.NewGuid().ToString("N").ToUpperInvariant();
                string path=Directory.CreateDirectory(Path.Combine(stage.FullName,key)).FullName;
                var encoded=Encode(Change(original,id,name));
                _=Decode(encoded);
                File.WriteAllBytes(Path.Combine(path,"appearance.dat"),encoded);
                var jpg=Marker.Make(run.Code,id);
                foreach(var thumb in thumbnails){
                    thumb!["filesize"]=jpg.Length;
                    File.WriteAllBytes(Path.Combine(path,thumb["filename"]!.GetValue<string>()),jpg);
                }
                meta["FirstName"]=name;meta["CreateTime"]=now-number++;
                Write(Path.Combine(path,"meta.json"),meta);
                run.Folders.Add(key,Hash(path));
            }
            Write(manifest,run);
            foreach(string key in run.Folders.Keys){
                string target=Path.Combine(destination,key);
                if(Directory.Exists(target))throw new IOException("Конфликт имён.");
                Directory.CreateDirectory(target);
                foreach(string file in Directory.GetFiles(Path.Combine(stage.FullName,key)))
                    File.Copy(file,Path.Combine(target,Path.GetFileName(file)),false);
            }
            return run;
        }finally{stage.Delete(true);}
    }
    internal static int Retire(Run run,string manifest){
        int skipped=0;
        foreach(var item in run.Folders){
            if(!Guid.TryParseExact(item.Key,"N",out _))throw new InvalidDataException();
            string src=Path.Combine(run.Root,item.Key);
            if(!Directory.Exists(src))continue;
            if(item.Value.Length!=64||Hash(src)!=item.Value){skipped++;continue;}
            string dest=Directory.CreateDirectory(Path.Combine(Path.GetDirectoryName(run.Root)!,"FaceStudio-Archive")).FullName;
            Directory.Move(src,Path.Combine(dest,item.Key));
        }
        File.Move(manifest,manifest+"."+Guid.NewGuid().ToString("N")+".bak");
        return skipped;
    }
}
