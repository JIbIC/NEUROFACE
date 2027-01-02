using System;
using System.IO;
using System.Linq;
using System.Text.Json;
using System.Windows;
using System.Windows.Media;
using System.Windows.Media.Imaging;
using System.Windows.Threading;
using System.Diagnostics;
using System.Threading;
using Microsoft.Win32;
using QRCoder;
using Forms=System.Windows.Forms;

namespace Studio;
public partial class MainWindow:Window {
    readonly Receiver server;
    readonly Forms.NotifyIcon tray=new();
    readonly DispatcherTimer timer=new(){Interval=TimeSpan.FromHours(6)};
    readonly string backups=Path.Combine(Receiver.Root,"Backups");
    readonly string manual=Path.Combine(Receiver.Root,"manual");
    const string RunKey=@"Software\Microsoft\Windows\CurrentVersion\Run";
    string? latest;
    bool quitting,busy;
    [STAThread] public static int Main(string[] args){
        try{
            if(args.Contains("--test")){Smoke.Run().GetAwaiter().GetResult();return 0;}
            using var mutex=new Mutex(true,@"Local\FaceStudioBridge",out var first);
            using var show=new EventWaitHandle(false,EventResetMode.AutoReset,@"Local\FaceStudioShow");
            if(!first){show.Set();return 0;}
            var app=new Application();
            var win=new MainWindow();
            var watch=ThreadPool.RegisterWaitForSingleObject(show,(_,_)=>win.Dispatcher.InvokeAsync(win.Reveal),null,-1,false);
            win.Show();
            if(args.Contains("--tray"))win.Hide();
            int exit=app.Run();watch.Unregister(null);return exit;
        }catch(Exception e){
            if(args.Contains("--test"))File.WriteAllText("smoke-error.txt",e.ToString());
            else MessageBox.Show(e.Message,"Face Studio Bridge");
            return 1;
        }
    }
    public MainWindow(){
        InitializeComponent();
        server=new Receiver(Receiver.Root);
        server.Received+=file=>Dispatcher.InvokeAsync(()=>{Refresh();if(file!="")tray.ShowBalloonTip(3000,"Face Studio","Профиль получен",Forms.ToolTipIcon.Info);});
        server.Start();
        tray.Icon=System.Drawing.Icon.ExtractAssociatedIcon(Environment.ProcessPath!);
        tray.Text="inZOI Face Studio Bridge";
        tray.ContextMenuStrip=new Forms.ContextMenuStrip();
        tray.ContextMenuStrip.Items.Add("Открыть",null,(_,_)=>Reveal());
        tray.ContextMenuStrip.Items.Add("Выход",null,(_,_)=>Quit());
        tray.DoubleClick+=(_,_)=>Reveal();tray.Visible=true;
        Closing+=(_,e)=>{if(!quitting){e.Cancel=true;Hide();}};
        Closed+=(_,_)=>{timer.Stop();tray.Dispose();server.Dispose();};
        Autostart.IsChecked=Registry.CurrentUser.OpenSubKey(RunKey)?.GetValue("FaceStudioBridge")!=null;
        AutoUpdate.IsChecked=!File.Exists(manual);
        UpdateStatus.Text="Bridge "+Updater.Version+"   ·   Закрытие окна сворачивает в трей";
        Refresh();
        Loaded+=(_,_)=>Check(true);
        timer.Tick+=(_,_)=>Check(true);timer.Start();
    }
    void Reveal(){Show();WindowState=WindowState.Normal;Activate();Refresh();}
    void Quit(){quitting=true;Close();}
    void Refresh(){
        bool linked=server.Paired;
        State.Text=linked?"●  Телефон привязан":"●  Ожидание телефона";
        State.Foreground=new SolidColorBrush(linked?Color.FromRgb(117,235,194):Color.FromRgb(221,199,255));
        Address.Text=Receiver.Address()+"  ·  "+Receiver.Port;
        Instructions.Text=linked?"После анализа нажмите «Отправить на ПК». Bridge сохранит отчёт и измерения в отдельный JSON.":"На телефоне откройте «Создание своего ZOI» → Bridge и отсканируйте код. Оба устройства должны быть в одной сети.";
        PairButton.Content=linked?"Отвязать телефон":"Обновить QR-код";
        Linked.Visibility=linked?Visibility.Visible:Visibility.Collapsed;
        Tile.Background=linked?(Brush)Resources["Accent"]:Brushes.White;
        Qr.Source=null;
        if(!linked){
            using var generator=new QRCodeGenerator();
            using var data=generator.CreateQrCode(server.Code(),QRCodeGenerator.ECCLevel.M);
            using var qr=new PngByteQRCode(data);
            using var bytes=new MemoryStream(qr.GetGraphic(6));
            var bitmap=new BitmapImage();bitmap.BeginInit();bitmap.CacheOption=BitmapCacheOption.OnLoad;
            bitmap.StreamSource=bytes;bitmap.EndInit();Qr.Source=bitmap;
        }
        var files=new DirectoryInfo(server.Profiles).GetFiles("*.json").OrderByDescending(x=>x.LastWriteTimeUtc).ToArray();
        Count.Text=files.Length.ToString();latest=files.FirstOrDefault()?.FullName;
        Last.Text=latest==null?"Здесь появятся измерения с телефона. Фотографии останутся на устройстве.":"Последний профиль  ·  "+files[0].LastWriteTime.ToString("dd.MM.yyyy   HH:mm")+"\n40 измерений и текст отчёта";
        ReportButton.IsEnabled=latest!=null;
    }
    void PairClick(object sender,RoutedEventArgs e){
        if(server.Paired&&MessageBox.Show("Отключить телефон? Сохранённые профили останутся.","Bridge",MessageBoxButton.YesNo)!=MessageBoxResult.Yes)return;
        server.Forget();Refresh();
    }
    void ProfilesClick(object sender,RoutedEventArgs e)=>Process.Start(new ProcessStartInfo(server.Profiles){UseShellExecute=true});
    void ReportClick(object sender,RoutedEventArgs e){
        try{
            using var doc=JsonDocument.Parse(File.ReadAllText(latest!));
            var text=new System.Windows.Controls.TextBox{Text=doc.RootElement.GetProperty("report").GetString(),IsReadOnly=true,TextWrapping=TextWrapping.Wrap,VerticalScrollBarVisibility=System.Windows.Controls.ScrollBarVisibility.Auto,Background=Background,Foreground=Foreground,FontSize=15,Padding=new Thickness(25),BorderThickness=new Thickness(0)};
            new Window{Owner=this,Title="Профиль лица",Width=640,Height=580,WindowStartupLocation=WindowStartupLocation.CenterOwner,Content=text}.ShowDialog();
        }catch(Exception ex){MessageBox.Show(ex.Message);}
    }
    void BackupClick(object sender,RoutedEventArgs e){
        try{
            var pick=new OpenFileDialog{Title="Выберите экспортированный файл пресета"};
            if(pick.ShowDialog()!=true)return;
            string dir=Path.Combine(backups,DateTime.Now.ToString("yyyyMMdd-HHmmss-fff"));
            Directory.CreateDirectory(dir);File.Copy(pick.FileName,Path.Combine(dir,Path.GetFileName(pick.FileName)));
            MessageBox.Show("Копия сохранена в "+dir,"Bridge");
        }catch(Exception ex){MessageBox.Show(ex.Message);}
    }
    void RestoreClick(object sender,RoutedEventArgs e){
        try{
            Directory.CreateDirectory(backups);
            var pick=new OpenFileDialog{InitialDirectory=backups,Title="Выберите резервную копию"};
            if(pick.ShowDialog()!=true)return;
            var target=new SaveFileDialog{FileName=Path.GetFileName(pick.FileName),Title="Сохранить восстановленную копию отдельно",OverwritePrompt=true};
            if(target.ShowDialog()==true)File.Copy(pick.FileName,target.FileName,false);
        }catch(Exception ex){MessageBox.Show(ex.Message);}
    }
    void StartupClick(object sender,RoutedEventArgs e){
        try{
            using var key=Registry.CurrentUser.CreateSubKey(RunKey);
            if(Autostart.IsChecked==true)key.SetValue("FaceStudioBridge","\""+Environment.ProcessPath+"\" --tray");
            else key.DeleteValue("FaceStudioBridge",false);
        }catch(Exception ex){Autostart.IsChecked=false;MessageBox.Show(ex.Message);}
    }
    void AutoClick(object sender,RoutedEventArgs e){
        if(AutoUpdate.IsChecked==true){File.Delete(manual);Check(true);}
        else File.WriteAllText(manual,"manual");
    }
    void UpdateClick(object sender,RoutedEventArgs e)=>Check(false);
    async void Check(bool automatic){
        if(busy||automatic&&AutoUpdate.IsChecked!=true)return;
        busy=true;UpdateButton.IsEnabled=false;
        try{
            UpdateStatus.Text="Bridge "+Updater.Version+"   ·   Проверяем GitHub…";
            var file=await Updater.Download(s=>UpdateStatus.Text=s,automatic);
            if(file==null){UpdateStatus.Text="Bridge "+Updater.Version+"   ·   Установлена последняя версия";return;}
            if(automatic&&AutoUpdate.IsChecked!=true)return;
            if(!automatic&&MessageBox.Show("Обновить Bridge и перезапустить?","Обновление",MessageBoxButton.YesNo)!=MessageBoxResult.Yes){UpdateStatus.Text="Обновление отложено";return;}
            Process.Start(new ProcessStartInfo(file,"/VERYSILENT /SUPPRESSMSGBOXES /NORESTART"){UseShellExecute=true});
            Quit();
        }catch(Exception ex){UpdateStatus.Text="Ошибка обновления · "+ex.Message;}
        finally{busy=false;UpdateButton.IsEnabled=true;}
    }
}
