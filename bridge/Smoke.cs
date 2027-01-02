using System;
using System.IO;
using System.Net.Sockets;
using System.Net.Security;
using System.Text.Json;
using System.Security.Cryptography;
using System.Threading.Tasks;
namespace Studio;
internal static class Smoke {
    internal static async Task Run(){
        string folder=Directory.CreateTempSubdirectory().FullName;
        try{
            CalibrationTests.Test(folder);
            string root=Path.Combine(folder,"inZOI","Creations","MyAppearances");
            for(int i=0;i<3;i++){
                string dir=Directory.CreateDirectory(Path.Combine(root,"Test"+i)).FullName;
                string path=Path.Combine(dir,"sample.dat");
                File.WriteAllText(path,i.ToString());
                File.SetLastWriteTimeUtc(path,DateTime.UtcNow.AddMinutes(i-5));
            }
            if(PresetSamples.Locate(folder)!=root)throw new Exception("Preset directory");
            string zip=Path.Combine(folder,"test.zip");
            PresetSamples.Save(root,PresetSamples.Recent(root),zip);
            using(var archive=System.IO.Compression.ZipFile.OpenRead(zip)){
                if(archive.Entries.Count!=2||archive.GetEntry("A/Test1/sample.dat")==null||archive.GetEntry("B/Test2/sample.dat")==null)
                    throw new Exception("Incorrect sample archive");
            }
            using var server=new Receiver(folder);
            if(!Receiver.Local(System.Net.IPAddress.Parse("192.168.0.36"))||Receiver.Local(System.Net.IPAddress.Parse("169.254.1.1"))
                ||Receiver.Local(System.Net.IPAddress.Parse("172.32.0.1"))||Receiver.Local(System.Net.IPAddress.Any))throw new Exception("Address selection");
            server.Start();
            string token=server.Code("192.168.0.36").Split('|')[3];
            async Task<bool> Send(string key,string op,int count=40){
                using var c=new TcpClient("127.0.0.1",Receiver.Port);
                using var tls=new SslStream(c.GetStream(),false,(_,cert,_,_)=>cert?.GetCertHashString(HashAlgorithmName.SHA256)==server.Fingerprint);
                await tls.AuthenticateAsClientAsync("localhost");
                var b=JsonSerializer.SerializeToUtf8Bytes(new{token=key,op,values=new double[count],report="Тест"});
                byte[] h=new byte[4];System.Buffers.Binary.BinaryPrimitives.WriteInt32BigEndian(h,b.Length);
                await tls.WriteAsync(h);await tls.WriteAsync(b);
                var ack=new byte[1];
                try{
                    int n=await tls.ReadAsync(ack);
                    if(key=="bad"&&(n!=1||ack[0]!=2))throw new Exception("Missing expired QR status");
                    return n==1&&ack[0]==1;
                }catch(IOException) when(key!="bad"){return false;}
            }
            if(await Send("bad","pair")||!await Send(token,"pair")||await Send(token,"profile",39)||!await Send(token,"profile"))throw new Exception("Protocol");
            var files=Directory.GetFiles(server.Profiles);
            if(files.Length!=1||File.ReadAllText(files[0]).Contains(token))throw new Exception("Storage");
            server.Forget();
            if(await Send(token,"pair"))throw new Exception("Revocation");
        }finally{Directory.Delete(folder,true);}
    }
}
