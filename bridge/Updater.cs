using System;
using System.IO;
using System.Linq;
using System.Text;
using System.Text.Json;
using System.Net.Http;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Threading.Tasks;
namespace Studio;
internal static class Updater {
    internal static readonly string Version=typeof(Updater).Assembly.GetName().Version!.ToString(3);
    const string Repo="JIbIC/inZOI-Face-Studio", Name="FaceStudioBridge-Setup-x64.exe";
    const string Pin="a455c2a9421a643b137974a3151e4be81f56d802df713f838b34bdefef5be28c";
    static readonly HttpClient http=new(){Timeout=TimeSpan.FromMinutes(5),MaxResponseContentBufferSize=200*1024*1024};
    static Updater(){http.DefaultRequestHeaders.UserAgent.ParseAdd("FaceStudioBridge/"+Version);}
    internal static async Task<string?> Download(Action<string> notify,bool automatic){
        using var doc=JsonDocument.Parse(await http.GetByteArrayAsync("https://api.github.com/repos/"+Repo+"/releases/latest"));
        var r=doc.RootElement;
        string tag=r.GetProperty("tag_name").GetString()!;
        if(r.GetProperty("draft").GetBoolean()||r.GetProperty("prerelease").GetBoolean()
            ||!System.Version.TryParse(tag.TrimStart('v'),out var next)||next<=new System.Version(Version))return null;
        if(tag!=next.ToString()&&tag!="v"+next)throw new InvalidDataException("Неверная версия");
        var assets=r.GetProperty("assets").EnumerateArray().ToArray();
        if(!assets.Any(a=>a.GetProperty("name").GetString()==Name))return null;
        string url="https://github.com/"+Repo+"/releases/download/"+tag+"/"+Name;
        notify("Загрузка Bridge "+next+"…");
        var lines=(await http.GetStringAsync(url+".sig")).Trim().Split('\n');
        using var cert=X509CertificateLoader.LoadCertificate(Convert.FromBase64String(lines[0]));
        if(!Pin.Equals(cert.GetCertHashString(HashAlgorithmName.SHA256),StringComparison.OrdinalIgnoreCase))throw new InvalidDataException("Неизвестный сертификат");
        using var rsa=cert.GetRSAPublicKey()!;
        var bytes=await http.GetByteArrayAsync(url);
        string digest=Convert.ToHexString(SHA256.HashData(bytes)).ToLowerInvariant();
        var message=Encoding.UTF8.GetBytes("FaceStudioBridge:"+tag+":"+digest);
        if(!rsa.VerifyData(message,Convert.FromBase64String(lines[1]),HashAlgorithmName.SHA256,RSASignaturePadding.Pkcs1))throw new InvalidDataException("Подпись не совпадает");
        string dir=Directory.CreateTempSubdirectory("FaceStudio-").FullName;
        string file=Path.Combine(dir,Name);
        await File.WriteAllBytesAsync(file,bytes);
        return file;
    }
}
