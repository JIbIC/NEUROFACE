using System;
using System.IO;
using System.Drawing;
using System.Drawing.Imaging;
using System.Text.Json;
using System.Threading;
using System.Threading.Tasks;
using System.Windows.Interop;
using System.Windows.Threading;
using Microsoft.Web.WebView2.Core;

namespace Studio;
internal sealed class Vision : IDisposable {
    readonly Dispatcher dispatcher=Dispatcher.CurrentDispatcher;
    CoreWebView2Controller? controller;
    TaskCompletionSource<double[]>? pending;
    const string Origin="https://face-studio.invalid";
    TaskCompletionSource<double[]> Next()=>pending=new(TaskCreationOptions.RunContinuationsAsynchronously);
    internal async Task Open(System.Windows.Window parent,CancellationToken cancel){
        string path=Path.Combine(AppContext.BaseDirectory,"vision");
        if(!File.Exists(Path.Combine(path,"face_landmarker.task")))throw new IOException("Нет модели лица. Переустановите Bridge.");
        var environment=await CoreWebView2Environment.CreateAsync(null,Path.Combine(Receiver.Root,"VisionRuntime"));
        controller=await environment.CreateCoreWebView2ControllerAsync(new WindowInteropHelper(parent).Handle);
        controller.Bounds=new Rectangle(0,0,1,1);
        controller.IsVisible=true;
        var web=controller.CoreWebView2;
        web.Settings.AreDevToolsEnabled=false;
        web.Settings.AreDefaultContextMenusEnabled=false;
        web.SetVirtualHostNameToFolderMapping("face-studio.invalid",path,CoreWebView2HostResourceAccessKind.DenyCors);
        web.NavigationStarting+=(_,args)=>args.Cancel=args.Uri!=Origin+"/index.html";
        web.WebMessageReceived+=(sender,args)=>{
            if(args.Source!=Origin+"/index.html"||pending==null)return;
            try{
                using var doc=JsonDocument.Parse(args.WebMessageAsJson);
                var msg=doc.RootElement;
                if(msg.TryGetProperty("error",out var error))throw new IOException("Модель лица: "+error.GetString());
                pending.TrySetResult(msg.TryGetProperty("ready",out var readyFlag)?Array.Empty<double>():msg.GetProperty("xy").Deserialize<double[]>()!);
            }catch(Exception e){pending.TrySetException(e);}
        };
        var ready=Next();
        web.Navigate(Origin+"/index.html");
        await ready.Task.WaitAsync(TimeSpan.FromSeconds(45),cancel);
    }
    internal double[] Detect(Bitmap frame,CancellationToken cancel){
        double scale=Math.Min(1,768.0/Math.Max(frame.Width,frame.Height));
        using var small=new Bitmap(frame,(int)(frame.Width*scale),(int)(frame.Height*scale));
        var pixels=Marker.Pixels(small);
        for(int i=0;i<pixels.Length;i+=4){
            (pixels[i],pixels[i+2])=(pixels[i+2],pixels[i]);
            pixels[i+3]=255;
        }
        var call="window.measureFrame("+small.Width+","+small.Height+",'"+Convert.ToBase64String(pixels)+"')";
        var task=dispatcher.Invoke(()=>controller!.CoreWebView2.ExecuteScriptAsync(call));
        var response=task.WaitAsync(TimeSpan.FromSeconds(25),cancel).GetAwaiter().GetResult();
        using var doc=JsonDocument.Parse(response);
        var obj=doc.RootElement;
        if(obj.ValueKind!=JsonValueKind.Object)throw new IOException("Модель лица не вернула результат.");
        if(obj.TryGetProperty("error",out var error))throw new IOException("Измерение: "+error.GetString());
        var coords=obj.GetProperty("xy").Deserialize<double[]>()!;
        for(int i=0;i<coords.Length;i++)coords[i]/=scale;
        return coords;
    }
    internal static int CheckRuntime(){
        var app=new System.Windows.Application();
        var window=new System.Windows.Window{Width=80,Height=80,ShowInTaskbar=false};
        window.Loaded+=async (_,_)=>{
            try{
                using var vision=new Vision();
                await vision.Open(window,CancellationToken.None);
                using var blank=new Bitmap(200,200);
                var result=await Task.Run(()=>vision.Detect(blank,CancellationToken.None));
                if(result.Length!=0)throw new Exception("Unexpected face on a blank frame");
                app.Shutdown(0);
            }catch(Exception e){File.WriteAllText("smoke-error.txt",e.ToString());app.Shutdown(1);}
        };
        return app.Run(window);
    }
    public void Dispose(){controller?.Close();controller=null;}
}
