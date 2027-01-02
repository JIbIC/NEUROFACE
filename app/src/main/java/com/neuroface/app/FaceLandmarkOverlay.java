package com.neuroface.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import java.util.List;

/** A single immutable snapshot is drawn in one pass: an upright image and its own landmarks. */
public class FaceLandmarkOverlay extends View {
    private static final int[] DISPLAY_POINTS={
        10,338,297,332,284,251,389,356,454,323,361,288,397,379,365,136,172,58,132,93,234,127,162,21,54,103,67,109,152,377,148,
        70,63,105,66,107,336,296,334,293,300,
        33,160,158,133,153,144,362,385,387,263,373,380,
        168,6,197,195,5,4,1,2,98,327,48,278,
        61,40,37,0,267,270,291,321,314,17,84,91,13,14,
        50,101,205,187,123,117,118,280,330,425,411,352,346,347,151,9
    };
    private static final class Frame {
        final Bitmap image; final float[] points; final boolean mirror;
        Frame(Bitmap image,float[] points,boolean mirror){this.image=image;this.points=points;this.mirror=mirror;}
    }
    private final Paint imagePaint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint pointPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private volatile Frame frame;
    private int generation;
    public FaceLandmarkOverlay(Context c){super(c);setWillNotDraw(false);}
    public synchronized void reset(int nextGeneration){generation=nextGeneration;frame=null;postInvalidate();}
    public synchronized void clearIfCurrent(int g){if(g==generation){frame=null;postInvalidate();}}
    public synchronized void publish(int forGeneration,Bitmap image,List<NormalizedLandmark> landmarks,boolean show,boolean mirror){
        if(forGeneration!=generation)return;
        float[] points=new float[show&&landmarks!=null?DISPLAY_POINTS.length*2:0];
        int i=0;
        if(points.length>0)for(int index:DISPLAY_POINTS){
            if(index>=landmarks.size()){points[i++]=Float.NaN;points[i++]=Float.NaN;continue;}
            NormalizedLandmark p=landmarks.get(index);points[i++]=p.x();points[i++]=p.y();
        }
        frame=new Frame(image,points,mirror);postInvalidateOnAnimation();
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);Frame f=frame;if(f==null)return;
        PreviewGeometry g=new PreviewGeometry(f.image.getWidth(),f.image.getHeight(),getWidth(),getHeight(),f.mirror);
        c.save();if(f.mirror)c.scale(-1,1,getWidth()/2f,getHeight()/2f);
        c.drawBitmap(f.image,null,new RectF(g.left,g.top,g.left+g.width,g.top+g.height),imagePaint);c.restore();
        float density=getResources().getDisplayMetrics().density;
        for(int i=0;i<f.points.length;i+=2){
            float x=g.x(f.points[i]),y=g.y(f.points[i+1]);
            if(!Float.isFinite(x)||!Float.isFinite(y))continue;
            pointPaint.setColor(0x555da8ff);c.drawCircle(x,y,3.2f*density,pointPaint);
            pointPaint.setColor(0x99a3caff);c.drawCircle(x,y,2.0f*density,pointPaint);
            pointPaint.setColor(0xfff2f6ff);c.drawCircle(x,y,1.15f*density,pointPaint);
        }
    }
}
