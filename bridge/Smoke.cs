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
            using var server=new Receiver(folder);
            server.Start();
            string token=server.Code().Split('|')[3];
            async Task<bool> Send(string key,string op,int count=40){
                using var c=new TcpClient("127.0.0.1",Receiver.Port);
                using var tls=new SslStream(c.GetStream(),false,(_,cert,_,_)=>cert?.GetCertHashString(HashAlgorithmName.SHA256)==server.Fingerprint);
                await tls.AuthenticateAsClientAsync("localhost");
                var b=JsonSerializer.SerializeToUtf8Bytes(new{token=key,op,values=new double[count],report="Тест"});
                byte[] h=new byte[4];System.Buffers.Binary.BinaryPrimitives.WriteInt32BigEndian(h,b.Length);
                await tls.WriteAsync(h);await tls.WriteAsync(b);
                var ack=new byte[1];
                try{return await tls.ReadAsync(ack)==1&&ack[0]==1;}catch(IOException){return false;}
            }
            if(await Send("bad","pair")||!await Send(token,"pair")||await Send(token,"profile",39)||!await Send(token,"profile"))throw new Exception("Protocol");
            var files=Directory.GetFiles(server.Profiles);
            if(files.Length!=1||File.ReadAllText(files[0]).Contains(token))throw new Exception("Storage");
            server.Forget();
            if(await Send(token,"pair"))throw new Exception("Revocation");
        }finally{Directory.Delete(folder,true);}
    }
}
