using System;
using System.IO;
using System.Linq;
using System.Text;
using System.Text.Json;
using System.Net;
using System.Net.Sockets;
using System.Net.Security;
using System.Net.NetworkInformation;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Threading;
using System.Threading.Tasks;

namespace Studio;
internal sealed class Receiver : IDisposable {
    internal const int Port=38471;
    internal static readonly string Root=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"inZOI Face Studio");
    internal readonly string Profiles;
    readonly string folder;
    readonly X509Certificate2 certificate;
    internal readonly string Fingerprint;
    readonly TcpListener listener=new(IPAddress.Any,Port);
    readonly CancellationTokenSource stop=new();
    readonly SemaphoreSlim slots=new(4);
    UdpClient? udp;
    readonly object gate=new();
    string token;
    internal bool Paired {get; private set;}
    internal event Action<string>? Received;
    static byte[] Protect(byte[] bytes)=>ProtectedData.Protect(bytes,null,DataProtectionScope.CurrentUser);
    static byte[] Read(string path)=>ProtectedData.Unprotect(File.ReadAllBytes(path),null,DataProtectionScope.CurrentUser);
    internal Receiver(string path){
        folder=path;Profiles=Path.Combine(path,"Profiles");Directory.CreateDirectory(Profiles);
        string file=Path.Combine(path,"identity.bin");
        if(!File.Exists(file)){
            using RSA rsa=RSA.Create(2048);
            var req=new CertificateRequest("CN=FaceStudioBridge",rsa,HashAlgorithmName.SHA256,RSASignaturePadding.Pkcs1);
            using var cert=req.CreateSelfSigned(DateTimeOffset.UtcNow.AddDays(-1),DateTimeOffset.UtcNow.AddYears(10));
            File.WriteAllBytes(file,Protect(cert.Export(X509ContentType.Pfx)));
        }
        certificate=X509CertificateLoader.LoadPkcs12(Read(file),null,X509KeyStorageFlags.UserKeySet);
        Fingerprint=certificate.GetCertHashString(HashAlgorithmName.SHA256);
        string paired=Path.Combine(path,"phone.bin");
        Paired=File.Exists(paired);
        token=Paired?Convert.ToHexString(Read(paired)):NewToken();
    }
    static string NewToken()=>Convert.ToHexString(RandomNumberGenerator.GetBytes(32));
    internal void Forget(){
        lock(gate){File.Delete(Path.Combine(folder,"phone.bin"));token=NewToken();Paired=false;}
    }
    internal static bool Local(IPAddress ip){
        if(ip.AddressFamily!=AddressFamily.InterNetwork)return false;
        var a=ip.GetAddressBytes();
        return a[0]==10||(a[0]==192&&a[1]==168)||(a[0]==172&&a[1]>=16&&a[1]<=31);
    }
    internal static string[] Addresses()=>NetworkInterface.GetAllNetworkInterfaces()
        .Where(x=>x.OperationalStatus==OperationalStatus.Up && (x.NetworkInterfaceType==NetworkInterfaceType.Ethernet||x.NetworkInterfaceType==NetworkInterfaceType.Wireless80211))
        .OrderByDescending(x=>x.GetIPProperties().GatewayAddresses.Any(g=>Local(g.Address)))
        .ThenBy(x=>x.Description.Contains("Virtual",StringComparison.OrdinalIgnoreCase))
        .SelectMany(x=>x.GetIPProperties().UnicastAddresses).Select(x=>x.Address)
        .Where(Local).Select(a=>a.ToString()).Distinct().ToArray();
    internal string Code(string? address=null)=>string.Join("|","ZOI2",address??Addresses().FirstOrDefault()??"0.0.0.0",Fingerprint,token);
    internal event Action<string>? Diagnostic;
    internal void Start(){
        listener.Start(8);
        _=Accept();
        try{udp=new UdpClient(Port);_=Discover(udp);}catch(SocketException){ /* QR address remains usable */ }
    }
    async Task Discover(UdpClient socket){
        var query=Encoding.ASCII.GetBytes("ZOI2?"+Fingerprint);
        var answer=Encoding.ASCII.GetBytes("ZOI2!"+Fingerprint);
        while(!stop.IsCancellationRequested){
            try{
                var packet=await socket.ReceiveAsync(stop.Token);
                if(packet.Buffer.SequenceEqual(query))await socket.SendAsync(answer,answer.Length,packet.RemoteEndPoint);
            }catch(Exception) when(stop.IsCancellationRequested){return;}
            catch(SocketException){await Task.Delay(250);}
        }
    }
    async Task Accept(){
        while(!stop.IsCancellationRequested){
            try{
                var client=await listener.AcceptTcpClientAsync(stop.Token);
                if(!slots.Wait(0)){client.Dispose();continue;}
                _=Task.Run(async()=>{try{await Handle(client);}
                    catch(System.Security.Authentication.AuthenticationException){Diagnostic?.Invoke("Ошибка TLS. Сверьте дату и время и отсканируйте новый QR.");}
                    catch(IOException){Diagnostic?.Invoke("Соединение прервано. Проверьте сеть и доступ к папке Bridge.");}
                    catch(Exception){}finally{client.Dispose();slots.Release();}});
            }catch(Exception) when(stop.IsCancellationRequested){return;}
            catch(SocketException){await Task.Delay(500);}
        }
    }
    async Task Handle(TcpClient client){
        using var limit=CancellationTokenSource.CreateLinkedTokenSource(stop.Token);
        limit.CancelAfter(TimeSpan.FromSeconds(10));
        using var tls=new SslStream(client.GetStream(),false);
        await tls.AuthenticateAsServerAsync(new SslServerAuthenticationOptions{ServerCertificate=certificate},limit.Token);
        byte[] header=new byte[4];await tls.ReadExactlyAsync(header,limit.Token);
        int n=System.Buffers.Binary.BinaryPrimitives.ReadInt32BigEndian(header);
        if(n<2||n>65536)return;
        byte[] bytes=new byte[n];await tls.ReadExactlyAsync(bytes,limit.Token);
        using var doc=JsonDocument.Parse(bytes,new JsonDocumentOptions{MaxDepth=5});
        var obj=doc.RootElement;
        string? key=obj.GetProperty("token").GetString();
        string? op=obj.GetProperty("op").GetString();
        string result="";
        lock(gate){
            if(key==null||!CryptographicOperations.FixedTimeEquals(Encoding.ASCII.GetBytes(token),Encoding.ASCII.GetBytes(key))){
                Diagnostic?.Invoke("Код устарел. Отсканируйте текущий QR на экране ПК.");
                tls.WriteByte(2);return;
            }
            if(op=="pair"){
                File.WriteAllBytes(Path.Combine(folder,"phone.bin"),Protect(Convert.FromHexString(token)));
                Paired=true;
            }else if(op=="profile"&&Paired){
                var values=obj.GetProperty("values").EnumerateArray().Select(x=>x.GetDouble()).ToArray();
                string report=obj.GetProperty("report").GetString()??"";
                if(values.Length!=40||values.Any(x=>!double.IsFinite(x))||report.Length is <1 or >24000)return;
                double[]? frontXY=null;
                if(obj.TryGetProperty("frontXY",out var points)){
                    if(points.GetArrayLength()!=936)return;
                    frontXY=points.EnumerateArray().Select(p=>p.GetDouble()).ToArray();
                    if(frontXY.Any(v=>!double.IsFinite(v)||Math.Abs(v)>100000))return;
                }
                var now=DateTime.UtcNow;
                string id=now.ToString("yyyyMMdd-HHmmss-fff")+"-"+Guid.NewGuid().ToString("N")[..8];
                string file=Path.Combine(Profiles,id+".json");
                File.WriteAllText(file+".tmp",JsonSerializer.Serialize(new{schema=frontXY==null?"studio.profile.v1":"studio.profile.v2",now,values,report,frontXY},new JsonSerializerOptions{WriteIndented=true,Encoder=System.Text.Encodings.Web.JavaScriptEncoder.UnsafeRelaxedJsonEscaping}));
                File.Move(file+".tmp",file);
                result=file;
            }else return;
        }
        Received?.Invoke(result);
        await tls.WriteAsync(new byte[]{1},limit.Token);
    }
    public void Dispose(){stop.Cancel();listener.Stop();udp?.Dispose();certificate.Dispose();}
}
