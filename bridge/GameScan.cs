using System;
using System.IO;
using System.Linq;
using System.Drawing;
using System.Diagnostics;
using System.Runtime.InteropServices;
using System.Text.Json;
using System.Threading;
using System.Threading.Tasks;
using System.Collections.Generic;
using Run=Studio.CalibrationData.Run;

namespace Studio;
internal sealed class GameScan(Run run,Action<string> progress,CancellationToken cancel) {
    [DllImport("user32.dll")] static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")] static extern uint GetWindowThreadProcessId(IntPtr h,out uint id);
    [DllImport("user32.dll")] static extern bool GetClientRect(IntPtr h,out Rectangle rect);
    [DllImport("user32.dll")] static extern bool ClientToScreen(IntPtr h,ref Point p);
    [DllImport("user32.dll")] static extern bool GetCursorPos(out Point p);
    [DllImport("user32.dll")] static extern bool SetCursorPos(int x,int y);
    [DllImport("user32.dll")] static extern short GetAsyncKeyState(int k);
    [DllImport("user32.dll")] static extern void mouse_event(uint flags,int x,int y,int data,UIntPtr extra);
    [DllImport("user32.dll")] static extern IntPtr WindowFromPoint(Point pt);
    [DllImport("user32.dll")] static extern IntPtr SetThreadDpiAwarenessContext(IntPtr context);
    internal static bool IsGame(string n)=>n.Equals("inZOI",StringComparison.OrdinalIgnoreCase)||n.Equals("inZOI-Win64-Shipping",StringComparison.OrdinalIgnoreCase);
    internal static bool Running()=>Process.GetProcesses().Any(p=>{try{return IsGame(p.ProcessName);}catch{return false;}finally{p.Dispose();}});
    static bool Down(int key)=>GetAsyncKeyState(key)<0;
    IntPtr game;
    Rectangle window,face;
    Rectangle Bounds(){
        Point p=default;
        if(!GetClientRect(game,out var area)||!ClientToScreen(game,ref p))throw new IOException("Окно игры недоступно.");
        return new Rectangle(p,area.Size);
    }
    void Check(){
        cancel.ThrowIfCancellationRequested();
        if(Down(27))throw new OperationCanceledException();
        if(game!=IntPtr.Zero&&(game!=GetForegroundWindow()||Bounds()!=window))throw new IOException("Окно игры изменилось или потеряло фокус.");
    }
    void Wait(int ms){for(int i=0;i<ms;i+=25){Check();Thread.Sleep(25);}Check();}
    Point Mark(int key){
        var timeout=Stopwatch.StartNew();
        while(!Down(key)){
            if(timeout.Elapsed.TotalMinutes>2)throw new IOException("Время ожидания истекло.");
            Wait(25);
        }
        if(game==IntPtr.Zero){
            game=GetForegroundWindow();GetWindowThreadProcessId(game,out var pid);
            using var p=Process.GetProcessById((int)pid);
            if(!IsGame(p.ProcessName))throw new IOException("Сначала переключитесь в inZOI.");
            window=Bounds();
        }
        if(!GetCursorPos(out var pos)||!window.Contains(pos)||WindowFromPoint(pos)!=game)throw new IOException("Укажите точку внутри игры.");
        while(Down(key))Wait(25);
        try{Console.Beep(780,80);}catch{}
        return pos;
    }
    Bitmap Grab(Rectangle r){
        Check();
        var img=new Bitmap(r.Width,r.Height);
        using var g=Graphics.FromImage(img);
        g.CopyFromScreen(r.Location,Point.Empty,r.Size);
        Check();return img;
    }
    Dictionary<int,Point> Cards(){
        using var image=Grab(window);
        return Marker.Find(image,run.Code).Where(kv=>run.Indices.Contains(kv.Key/2)).ToDictionary(kv=>kv.Key,kv=>new Point(window.X+kv.Value.X,window.Y+kv.Value.Y));
    }
    void Move(int id,Point target){
        Check();
        if(face.Contains(target)||WindowFromPoint(target)!=game||!SetCursorPos(target.X,target.Y))throw new IOException("Карточка перекрыта.");
        Wait(175);
        var visible=Cards();
        if(!visible.TryGetValue(id,out var center)||Math.Abs(center.X-target.X)>5||Math.Abs(center.Y-target.Y)>5||
           !GetCursorPos(out var actual)||actual!=target||WindowFromPoint(target)!=game||Down(1)||Down(2)||Down(16)||Down(17)||Down(18))
            throw new IOException("Карточка или курсор сместились. Прогресс сохранён.");
        Check();
    }
    FaceMap.Sample Read(int id,Point target){
        Move(id,target);
        mouse_event(2,0,0,0,0);
        try{Wait(75);}finally{mouse_event(4,0,0,0,0);}
        Wait(1100);
        if(!Cards().ContainsKey(id))throw new IOException("После выбора пропала метка. Проверьте окно редактора.");
        byte[] Frame(){using var image=Grab(face);return FaceMap.Gray(image);}
        var prior=Frame();
        if(prior.Max()-prior.Min()<24)throw new IOException("Не видно лица. Переключите игру в оконный режим без рамки.");
        for(int i=0;i<8;i++){
            Wait(180);
            var next=Frame();
            double noise=FaceMap.Delta(prior,next);
            if(noise<2.5)return new(next,noise);
            prior=next;
        }
        throw new IOException("Лицо движется. Остановите анимацию и повторите.");
    }
    internal static Dictionary<int,FaceMap.Result> Load(Run run){
        string path=CalibrationData.FileFor(run);
        if(!File.Exists(path))return new();
        using var doc=JsonDocument.Parse(File.ReadAllText(path));
        return doc.RootElement.GetProperty("Results").Deserialize<Dictionary<int,FaceMap.Result>>()!;
    }
    internal void Execute(){
        var old=SetThreadDpiAwarenessContext(new IntPtr(-4));
        try{Scan();}finally{if(old!=0)SetThreadDpiAwarenessContext(old);}
    }
    void Scan(){
        var results=Load(run);
        var pending=new Dictionary<int,FaceMap.Sample>();
        var needed=run.Indices.Where(i=>!results.ContainsKey(i)).ToHashSet();
        if(needed.Count==0){progress("Серия уже обработана.");return;}
        progress("В игре укажите верхний левый угол лица и нажмите F6.");
        var start=Mark(0x75);
        progress("Нижний правый угол лица — F7.");
        var end=Mark(0x76);
        face=Rectangle.FromLTRB(start.X,start.Y,end.X,end.Y);
        if(face.Width<100||face.Height<120||face.Width>face.Height*1.35||face.Width<face.Height*.45)
            throw new IOException("Слишком маленькая или неверная рамка лица.");
        progress("Наведите на первую цветную карточку и нажмите F8. Esc — стоп.");
        var first=Mark(0x77);
        var cards=Cards();
        if(!cards.Values.Any(p=>Math.Abs(p.X-first.X)<40&&Math.Abs(p.Y-first.Y)<40))
            throw new IOException("Не вижу цветную метку под курсором. Откройте список созданных пресетов.");
        int idle=0,steps=0,unchanged=0;
        while(needed.Count>0){
            Check();
            cards=Cards();
            if(cards.Count==0)throw new IOException("Нет меток серии. Прокрутите к тестовым карточкам и повторите.");
            var next=cards.Where(k=>needed.Contains(k.Key/2)&&!pending.ContainsKey(k.Key))
                .OrderByDescending(k=>pending.ContainsKey(k.Key^1)).ThenBy(k=>k.Key).ToArray();
            if(next.Length==0){
                if(++idle>8||++steps>650)throw new IOException("Нет новых карточек. Перейдите к следующей паре и продолжите.");
                var anchor=cards.OrderByDescending(c=>c.Value.Y).First();
                Move(anchor.Key,anchor.Value);mouse_event(0x800,0,0,-120,0);Wait(600);
                continue;
            }
            idle=0;
            var (id,point)=next[0];
            progress($"Тест {id/2:D3} {(id%2==0?"A":"B")} · осталось пар {needed.Count} · Esc — стоп");
            pending[id]=Read(id,point);
            int i=id/2;
            if(!pending.ContainsKey(id^1))continue;
            var result=FaceMap.Compare(i,pending[i*2],pending[i*2+1]);
            pending.Remove(i*2);pending.Remove(i*2+1);
            if(result.Status=="оценка")unchanged=0;
            else if(++unchanged>=3)throw new IOException("Три пары без надёжной разницы. Проверьте, что щелчок по карточке меняет лицо.");
            results[i]=result;needed.Remove(i);
            CalibrationData.Write(CalibrationData.FileFor(run),new{run.Head,run.Fingerprint,Low=-.8,High=.8,Grid="8x10",Results=results});
        }
        progress("Серия обработана. Оценок по всей карте: "+results.Values.Count(r=>r.Status=="оценка")+" из "+results.Count);
    }
}
