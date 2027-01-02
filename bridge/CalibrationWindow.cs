using System;
using System.IO;
using System.Linq;
using System.Windows;
using System.Windows.Controls;
using System.Threading;
using System.Threading.Tasks;
using System.Text.Json;
using System.Diagnostics;
using Microsoft.Win32;

namespace Studio;
internal sealed class CalibrationWindow:Window {
    readonly string manifest=Path.Combine(CalibrationData.Home,"session.json");
    readonly StackPanel root=new(){Margin=new Thickness(24)};
    readonly TextBlock status=new(){TextWrapping=TextWrapping.Wrap,Margin=new Thickness(0,12,0,10)};
    readonly Button pilot=new(){Content="1  ·  Пробная серия — 6 карточек"};
    readonly Button full=new(){Content="Все 245 параметров — 490 карточек"};
    readonly Button scan=new(){Content="2  ·  Запустить или продолжить"};
    readonly Button retire=new(){Content="3  ·  Убрать тестовые карточки в архив"};
    readonly Button map=new(){Content="Посмотреть карту"};
    readonly Button stop=new(){Content="Остановить"};
    CalibrationData.Run? run;
    CancellationTokenSource? cancel;
    bool working;
    void Note(string text,int size=14){
        root.Children.Add(new TextBlock{Text=text,FontSize=size,TextWrapping=TextWrapping.Wrap,Margin=new Thickness(0,4,0,10)});
    }
    void Add(Button button,Action click){
        button.Margin=new Thickness(0,3,0,3);
        button.Click+=(_,_)=>click();
        root.Children.Add(button);
    }
    internal CalibrationWindow(Window owner){
        Owner=owner;Title="Калибровка • Face Studio";Background=owner.Background;Foreground=owner.Foreground;
        Width=630;Height=740;WindowStartupLocation=WindowStartupLocation.CenterOwner;
        Content=new ScrollViewer{Content=root,VerticalScrollBarVisibility=ScrollBarVisibility.Auto};
        Directory.CreateDirectory(CalibrationData.Home);
        if(File.Exists(manifest))run=JsonSerializer.Deserialize<CalibrationData.Run>(File.ReadAllText(manifest));
        Note("Карта лица  ·  эксперимент",23);
        Note("Закройте игру. Выберите appearance.dat исходного ZOI в MyAppearances. Сначала проверьте пробную серию. Полная серия добавит 490 временных пресетов. Сделайте резервную копию.");
        Add(pilot,()=>Prepare(false));Add(full,()=>Prepare(true));
        Note("Откройте редактор в окне без рамки, покажите лицо анфас и начало списка своих пресетов. Проверьте, что один клик применяет персонажа. Не меняйте масштаб. После запуска вернитесь в игру.");
        Note("F6 — курсор у левого верхнего угла лица (от линии волос). F7 — справа внизу у подбородка. F8 — в центре первой цветной карточки. Не двигайте мышь. Esc или смена окна остановит управление.");
        Add(scan,StartScan);Add(stop,()=>cancel?.Cancel());
        root.Children.Add(status);
        Add(map,ShowMap);
        Note("После завершения закройте игру. В архив перемещаются только неизменённые карточки серии. Для продолжения полного теста выбирайте тот же исходный DAT.");
        Add(retire,Retire);
        Closing+=(_,e)=>{if(working){cancel?.Cancel();e.Cancel=true;}};
        Sync();
        status.Text=run==null?"Серия не создана.":run.Head+" · пар в серии: "+run.Indices.Length;
    }
    void Sync(){
        pilot.IsEnabled=full.IsEnabled=!working&&run==null;
        retire.IsEnabled=scan.IsEnabled=!working&&run!=null;
        stop.IsEnabled=cancel!=null;
        map.IsEnabled=!working;
    }
    async void Work(Func<Task> action){
        if(working)return;
        working=true;Sync();
        try{await action();}
        catch(OperationCanceledException){status.Text="Остановлено. Завершённые пары сохранены.";}
        catch(Exception e){status.Text=e.Message;}
        finally{working=false;cancel?.Dispose();cancel=null;Sync();}
    }
    void Prepare(bool all)=>Work(async()=>{
        if(GameScan.Running())throw new IOException("Сначала закройте игру.");
        var doc=Environment.GetFolderPath(Environment.SpecialFolder.MyDocuments);
        var pick=new OpenFileDialog{Title="Исходный ZOI",Filter="Данные внешности|appearance.dat",InitialDirectory=PresetSamples.Locate(doc)??doc};
        if(pick.ShowDialog(this)!=true)return;
        var path=pick.FileName;
        var dest=Directory.GetParent(Path.GetDirectoryName(path)!)!.FullName;
        if(!Path.GetFileName(dest).Equals("MyAppearances",StringComparison.OrdinalIgnoreCase))throw new IOException("Выберите DAT из подпапки MyAppearances.");
        if(MessageBox.Show(this,$"Добавить {(all?490:6)} новых папок в {dest}? Исходный пресет не изменится.","Тестовые пресеты",MessageBoxButton.YesNo,MessageBoxImage.Question,MessageBoxResult.No)!=MessageBoxResult.Yes)return;
        status.Text="Создаются тестовые карточки…";
        try{run=await Task.Run(()=>CalibrationData.Prepare(path,dest,all,manifest));}
        finally{if(run==null&&File.Exists(manifest))run=JsonSerializer.Deserialize<CalibrationData.Run>(File.ReadAllText(manifest));}
        status.Text=run.Head+" · готово. Откройте игру и список пресетов.";
    });
    void Retire()=>Work(async()=>{
        if(GameScan.Running())throw new IOException("Закройте игру перед архивированием.");
        if(MessageBox.Show(this,"Переместить неизменённые тесты в соседнюю папку FaceStudio-Archive?","Архив",MessageBoxButton.YesNo)!=MessageBoxResult.Yes)return;
        int n=await Task.Run(()=>CalibrationData.Retire(run!,manifest));run=null;
        status.Text="Серия убрана. Пропущено изменённых папок: "+n;
    });
    void StartScan()=>Work(async()=>{
        cancel=new();Sync();
        var job=new GameScan(run!,s=>Dispatcher.InvokeAsync(()=>status.Text=s),cancel.Token);
        await Task.Run(job.Execute);
    });
    void ShowMap(){
        try{
            if(run==null||!File.Exists(CalibrationData.FileFor(run))){
                Process.Start(new ProcessStartInfo(CalibrationData.Home){UseShellExecute=true});return;
            }
            var results=GameScan.Load(run);
            var view=new TextBox{IsReadOnly=true,VerticalScrollBarVisibility=ScrollBarVisibility.Auto,Background=Background,Foreground=Foreground,Padding=new Thickness(18),FontSize=15,
                Text="Предварительная оценка по разнице кадров\n"+CalibrationData.FileFor(run)+"\n\n"+string.Join("\n",results.Values.OrderBy(r=>r.Index).Select(r=>$"№{r.Index:D3}    {r.Zone}    ·    {r.Status}"))};
            new Window{Owner=this,Width=650,Height=500,Title="Карта "+run.Head,Content=view,WindowStartupLocation=WindowStartupLocation.CenterOwner}.ShowDialog();
        }catch(Exception e){status.Text=e.Message;}
    }
}
