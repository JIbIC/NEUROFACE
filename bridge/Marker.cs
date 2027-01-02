using System;
using System.Drawing;
using System.Drawing.Imaging;
using System.IO;
using System.Collections.Generic;
using System.Runtime.InteropServices;
using System.Linq;

namespace Studio;
internal static class Marker {
    static int Bits(int code,int id){
        int n=(code<<9)|id;
        return n|(((n^(n>>5)^(n>>10)^(n>>15))&31)<<19);
    }
    internal static byte[] Make(int code,int id){
        using var img=new Bitmap(512,512);
        using var g=Graphics.FromImage(img);
        g.Clear(Color.FromArgb(30,22,58));
        g.FillRectangle(Brushes.Cyan,64,64,384,64);
        g.FillRectangle(Brushes.Magenta,64,384,384,64);
        int bits=Bits(code,id);
        for(int i=0;i<24;i++)g.FillRectangle((bits&(1<<i))==0?Brushes.Black:Brushes.White,64+64*(i%6),128+64*(i/6),64,64);
        using var font=new Font("Arial",25,FontStyle.Bold);
        g.DrawString($"FS  {id/2:D3}  {(id%2==0?"A":"B")}",font,Brushes.White,164,452);
        using var stream=new MemoryStream();img.Save(stream,ImageFormat.Jpeg);return stream.ToArray();
    }
    internal static byte[] Pixels(Bitmap img){
        var info=img.LockBits(new Rectangle(0,0,img.Width,img.Height),ImageLockMode.ReadOnly,PixelFormat.Format32bppArgb);
        try{
            byte[] data=new byte[img.Width*img.Height*4];
            for(int y=0;y<img.Height;y++)Marshal.Copy(info.Scan0+y*info.Stride,data,y*img.Width*4,img.Width*4);
            return data;
        }finally{img.UnlockBits(info);}
    }
    internal static Dictionary<int,Point> Find(Bitmap img,int code){
        var b=Pixels(img);int w=img.Width,h=img.Height;
        bool Cyan(int x,int y){int i=(y*w+x)*4;return b[i]>165&&b[i+1]>165&&b[i+2]<95;}
        var hits=new Dictionary<int,Point>();
        var duplicate=new HashSet<int>();
        for(int y=0;y<h;y+=2)for(int x=0;x<w;x++){
            if(!Cyan(x,y))continue;
            int left=x;
            while(x<w&&Cyan(x,y))x++;
            int size=x-left;
            if(size<36||size>720)continue;
            int mid=left+size/2,top=y;
            while(top>0&&Cyan(mid,top-1)&&y-top<size/4)top--;
            if(top+size>h||top<0)continue;
            int At(int col,int row)=>((top+(2*row+1)*size/12)*w+left+(2*col+1)*size/12)*4;
            int bits=0;bool valid=true;
            for(int j=0;j<6;j++){
                int k=At(j,5);
                if(b[k]<150||b[k+1]>110||b[k+2]<150){valid=false;break;}
            }
            if(!valid)continue;
            for(int j=0;j<24;j++){
                int k=At(j%6,j/6+1),v=(b[k]+b[k+1]+b[k+2])/3;
                if(v>160)bits|=1<<j;else if(v>95){valid=false;break;}
            }
            int id=bits&511;
            if(!valid||id>=490||bits!=Bits(code,id))continue;
            var center=new Point(mid,top+size/2);
            if(hits.TryGetValue(id,out var old)&&(Math.Abs(old.X-center.X)>5||Math.Abs(old.Y-center.Y)>5))duplicate.Add(id);
            hits[id]=center;
        }
        foreach(int id in duplicate)hits.Remove(id);
        return hits;
    }
}

internal static class FaceMap {
    internal record Result(int Index,string Zone,double Signal,double Noise,double X,double Y,double[] Cells,string Status);
    internal record Sample(byte[] Face,double Noise);
    internal static byte[] Gray(Bitmap bmp){
        using var small=new Bitmap(bmp,160,200);
        var b=Marker.Pixels(small);
        var pixels=new byte[32000];
        for(int i=0;i<pixels.Length;i++)pixels[i]=(byte)((b[4*i]+2*b[4*i+1]+b[4*i+2])/4);
        return pixels;
    }
    internal static double Delta(byte[] a,byte[] b){
        double sum=0;
        for(int i=0;i<a.Length;i++)sum+=Math.Abs(a[i]-b[i]);
        return sum/a.Length;
    }
    internal static Result Compare(int index,Sample a,Sample b){
        var cells=new double[80];
        double noise=Math.Max(a.Noise,b.Noise);
        for(int y=0;y<200;y++)for(int x=0;x<160;x++){
            int i=y*160+x;
            double change=Math.Abs(a.Face[i]-b.Face[i]);
            cells[y/20*8+x/20]+=Math.Max(0,change-3*noise-2)/400;
        }
        int peak=Array.IndexOf(cells,cells.Max());
        double cx=(peak%8+.5)/8,cy=(peak/8+.5)/10;
        double side=Math.Abs(cx-.5);
        string zone=cy<.2?"лоб":cy<.4?(side<.12?"переносица":"брови"):cy<.5?(side<.12?"переносица":"глаза"):
            cy<.7?(side<.19?"нос":"скулы и щёки"):cy<.85?(side<.26?"губы":"челюсть"):"подбородок и челюсть";
        string status=noise>3||cells.Count(v=>v>4)>45?"движение или смена ракурса":cells[peak]<1.4?"разница не подтверждена":"оценка";
        return new(index,status=="оценка"?zone:"—",cells[peak],noise,cx,cy,cells,status);
    }
}
