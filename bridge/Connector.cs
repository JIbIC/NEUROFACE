using System;
using System.IO;
using System.Linq;
using System.Text.Json;

namespace Studio;
internal sealed class Connector {
    const string Id="FaceStudioConnector";
    readonly string root;
    internal Connector(string documents){
        if(string.IsNullOrWhiteSpace(documents))throw new IOException("Не найдена папка документов Windows");
        root=Path.Combine(documents,"inZOI","Mods","InGame",Id);
    }
    internal string Profile=>Path.Combine(root,"ui","FaceStudio","profile.js");
    static void Write(string path,string content){
        Directory.CreateDirectory(Path.GetDirectoryName(path)!);
        string temp=path+"."+Guid.NewGuid().ToString("N")+".tmp";
        try{File.WriteAllText(temp,content);File.Move(temp,path,true);}
        finally{File.Delete(temp);}
    }
    internal void Install(){
        var source=Path.Combine(AppContext.BaseDirectory,"Connector");
        var marker=Path.Combine(root,".face-studio");
        if(Directory.Exists(root)&&!File.Exists(marker)&&Directory.EnumerateFileSystemEntries(root).Any())
            throw new IOException("Папка FaceStudioConnector занята другим модом.");
        Write(marker,Updater.Version);
        foreach(var file in Directory.GetFiles(source,"*",SearchOption.AllDirectories)){
            var output=Path.Combine(root,Path.GetRelativePath(source,file));
            if(output==Profile&&File.Exists(output))continue;
            Write(output,File.ReadAllText(file));
        }
        if(!File.Exists(Profile))throw new IOException("Не найдены файлы Connector.");
    }
    internal void Publish(string? file){
        if(file==null){Write(Profile,"window.studioProfile=null;");return;}
        using var doc=JsonDocument.Parse(File.ReadAllText(file));
        var values=doc.RootElement.GetProperty("values").EnumerateArray().Select(v=>v.GetDouble()).ToArray();
        if(values.Length!=40||values.Any(x=>!double.IsFinite(x)))throw new IOException("Повтори анализ на телефоне.");
        // Only numeric proportions enter the game. Never copy a report, photo, token or executable input.
        var payload=new{time=File.GetLastWriteTime(file).ToString("dd.MM.yyyy HH:mm:ss"),values};
        Write(Profile,"window.studioProfile="+JsonSerializer.Serialize(payload)+";");
    }
}
