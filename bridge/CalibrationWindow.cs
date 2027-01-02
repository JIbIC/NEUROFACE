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
    readonly Button scan=new(){Content="2  ·  Подготовить запуск по F8"};
    readonly Button retire=new(){Content="4  ·  Убрать тестовые карточки в архив"};
    readonly Button export=new(){Content="3  ·  Создать ZOI по профилю телефона"};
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
        Note("Курсор ждёт F8. Наведите на центр цветной карточки и нажмите F8. Для ручной рамки сначала F6 и F7 по углам лица. Остановка — Esc или смена окна.");
        Add(scan,StartScan);Add(stop,()=>cancel?.Cancel());
        root.Children.Add(status);
        Add(map,ShowMap);
        Note("Закройте игру. Создание копии использует последний профиль Android 2.2 и только измеренные параметры. Пробная серия меняет не более трёх параметров.");
        Add(export,Export);
        Note("После завершения закройте игру. В архив перемещаются только неизменённые карточки серии. Для продолжения полного теста выбирайте тот же исходный DAT.");
        Add(retire,Retire);
        Closing+=(_,e)=>{if(working){cancel?.Cancel();e.Cancel=true;}};
        Sync();
        status.Text=run==null?"Серия не создана.":run.Head+" · пар в серии: "+run.Indices.Length;
    }
    void Sync(){
        pilot.IsEnabled=full.IsEnabled=!working&&run==null;
        retire.IsEnabled=scan.IsEnabled=!working&&run!=null;
        stop.IsEnabled=cancel!=null;export.IsEnabled=!working;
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
        var banner=new ScanBanner();
        void ShowStep(string s){status.Text=s;banner.Update(s);}
        try{
            ShowStep("Запуск модели лица… Дождитесь подсказки F8.");
            using var vision=new Vision();
            await vision.Open(this,cancel.Token);
            var job=new GameScan(run!,s=>Dispatcher.Invoke(()=>ShowStep(s)),cancel.Token,vision);
            await Task.Run(job.Execute);
        }catch(OperationCanceledException){ShowStep("Остановлено. Прогресс сохранён.");}
        catch(Exception ex){ShowStep("Остановка · "+ex.Message);}
        finally{
            await Task.Delay(3500);
            banner.Close();
            Activate();
        }
    });
    void Export()=>Work(async()=>{
        if(GameScan.Running())throw new IOException("Закройте игру перед созданием пресета.");
        var selected=run;
        if(selected==null){
            string? path=Directory.GetFiles(CalibrationData.Home,"session.json.*.bak").OrderByDescending(File.GetLastWriteTimeUtc).FirstOrDefault();
            if(path!=null)selected=JsonSerializer.Deserialize<CalibrationData.Run>(File.ReadAllText(path));
        }
        if(selected==null)throw new IOException("Сначала создайте тестовую серию.");
        var files=new DirectoryInfo(Path.Combine(Receiver.Root,"Profiles")).GetFiles("*.json").OrderByDescending(f=>f.LastWriteTimeUtc);
        var profile=files.FirstOrDefault()??throw new IOException("Сначала отправьте профиль из Android 2.2.");
        int n=Enumerable.Range(0,245).Count(i=>File.Exists(FaceFit.PathFor(selected,i)));
        if(n==0)throw new IOException("Нет измеренных пар. Запустите калибровку по F8 в новой версии.");
        if(MessageBox.Show(this,$"Профиль от {profile.LastWriteTime:dd.MM HH:mm:ss}. Модель {selected.Head}. Измерено {n} из 245 параметров. Создать новый пресет в {selected.Root}? Миниатюра останется исходной.","Создать ZOI",MessageBoxButton.YesNo)!=MessageBoxResult.Yes)return;
        var result=await Task.Run(()=>FaceFit.Export(selected,profile.FullName));
        status.Text=$"Создан ZOI{Path.GetFileName(result.Path)[..5]}. Изменено параметров: {result.Changed}. Выберите новый пресет в игре.";
        MessageBox.Show(this,status.Text,"MyAppearances");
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
