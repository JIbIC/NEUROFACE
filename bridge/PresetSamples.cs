using System;
using System.IO;
using System.Linq;
using System.IO.Compression;
using System.Collections.Generic;

namespace Studio;
internal static class PresetSamples {
    internal record Sample(string Name,DateTime Changed,FileInfo[] Files);
    internal static string? Locate(string documents)=>new[]{"Creations","Gallery"}
        .Select(d=>Path.Combine(documents,"inZOI",d,"MyAppearances"))
        .Where(Directory.Exists).OrderByDescending(d=>Directory.GetLastWriteTimeUtc(d)).FirstOrDefault();

    internal static Sample[] Recent(string path){
        if(!Path.GetFileName(Path.TrimEndingDirectorySeparator(path)).Equals("MyAppearances",StringComparison.OrdinalIgnoreCase))
            throw new InvalidDataException("Выберите папку MyAppearances.");
        var options=new EnumerationOptions{AttributesToSkip=FileAttributes.ReparsePoint|FileAttributes.Hidden|FileAttributes.System,IgnoreInaccessible=false};
        var dirs=new DirectoryInfo(path).EnumerateDirectories("*",options).ToArray();
        options.RecurseSubdirectories=true;
        var samples=new List<Sample>();
        foreach(var dir in dirs){
            var files=dir.EnumerateFiles("*",options).Take(129).ToArray();
            if(files.Length>0)samples.Add(new Sample(dir.Name,files.Max(f=>f.LastWriteTimeUtc),files));
        }
        var pair=samples.OrderByDescending(s=>s.Changed).Take(2).Reverse().ToArray();
        if(pair.Length!=2)throw new InvalidDataException("Нужны два отдельных пресета. Сохраните исходное лицо, затем измените только ширину носа и сохраните как новый пресет.");
        if(pair.Any(s=>s.Files.Length>128)||pair.SelectMany(s=>s.Files).Sum(f=>f.Length)>64*1024*1024)
            throw new InvalidDataException("Слишком много данных. Проверьте выбранные папки.");
        return pair;
    }
    internal static void Save(string root,Sample[] pair,string target){
        string temp=target+"."+Guid.NewGuid().ToString("N")+".tmp";
        try{
            using(var zip=ZipFile.Open(temp,ZipArchiveMode.Create)){
                for(int i=0;i<2;i++)foreach(var file in pair[i].Files){
                    var relative=Path.GetRelativePath(root,file.FullName).Replace('\\','/');
                    var entry=zip.CreateEntry((i==0?"A/":"B/")+relative);
                    using var input=File.OpenRead(file.FullName);
                    if(input.Length!=file.Length||File.GetLastWriteTimeUtc(file.FullName)!=file.LastWriteTimeUtc)
                        throw new IOException("Пресеты изменились. Повторите сбор.");
                    using var output=entry.Open();
                    input.CopyTo(output);
                }
            }
            File.Move(temp,target,false);
        }finally{if(File.Exists(temp))File.Delete(temp);}
    }
}
