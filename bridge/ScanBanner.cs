using System;
using System.Windows;
using System.Windows.Interop;
using System.Windows.Controls;
using System.Windows.Media;
using System.Runtime.InteropServices;
using Forms=System.Windows.Forms;
namespace Studio;
internal sealed class ScanBanner:Window {
    [DllImport("user32.dll")] static extern int GetWindowLong(IntPtr h,int index);
    [DllImport("user32.dll")] static extern int SetWindowLong(IntPtr h,int index,int value);
    [DllImport("user32.dll")] static extern bool SetWindowPos(IntPtr h,IntPtr after,int x,int y,int w,int height,uint flags);
    readonly TextBlock message=new(){Foreground=Brushes.White,FontSize=15,FontWeight=FontWeights.SemiBold,TextWrapping=TextWrapping.Wrap};
    internal ScanBanner(){
        Width=500;SizeToContent=SizeToContent.Height;ShowActivated=false;Focusable=false;
        WindowStyle=WindowStyle.None;ResizeMode=ResizeMode.NoResize;AllowsTransparency=true;
        Topmost=true;ShowInTaskbar=false;Background=Brushes.Transparent;IsHitTestVisible=false;
        Content=new Border{Child=message,Padding=new Thickness(16,10,16,10),Background=new SolidColorBrush(Color.FromArgb(242,42,30,74)),CornerRadius=new CornerRadius(14)};
        SourceInitialized+=(_,_)=>{
            IntPtr h=new WindowInteropHelper(this).Handle;
            SetWindowLong(h,-20,GetWindowLong(h,-20)|0x20|0x08000000|0x80);
        };
    }
    internal void Update(string text){
        message.Text=text;
        if(!IsVisible)Show();
        var area=Forms.Screen.FromPoint(Forms.Cursor.Position).Bounds;
        var dpi=VisualTreeHelper.GetDpi(this);
        SetWindowPos(new WindowInteropHelper(this).Handle,new IntPtr(-1),area.Left+(area.Width-(int)(Width*dpi.DpiScaleX))/2,area.Top+8,0,0,0x11);
    }
}
