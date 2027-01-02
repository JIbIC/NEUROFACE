package com.neuroface.app;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import java.util.List;

/** Only draw recent landmarks over the independent camera surface. */
public class FaceLandmarkOverlay extends View {
    private static final int[] DISPLAY_POINTS={
        10,338,297,332,284,251,389,356,454,323,361,288,397,379,365,136,172,58,132,93,234,127,162,21,54,103,67,109,152,377,148,
        70,63,105,66,107,336,296,334,293,300,
        33,160,158,133,153,144,362,385,387,263,373,380,
        168,6,197,195,5,4,1,2,98,327,48,278,
        61,40,37,0,267,270,291,321,314,17,84,91,13,14,
        50,101,205,187,123,117,118,280,330,425,411,352,346,347,151,9
    };
    private final Paint pointPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float[] points;
    private final Runnable expire=()->{points=null;invalidate();};
    private int generation;
    public FaceLandmarkOverlay(Context c){super(c);}
    void reset(int next){generation=next;removeCallbacks(expire);expire.run();}
    void publish(int g,int w,int h,Rect crop,List<NormalizedLandmark> landmarks,boolean mirror,long started){
        if(g!=generation)return;
        removeCallbacks(expire);
        long age=android.os.SystemClock.elapsedRealtime()-started;
        if(landmarks==null||age>=160||crop.isEmpty()||getWidth()==0){expire.run();return;}
        PreviewGeometry geometry=new PreviewGeometry(w,h,crop.left,crop.top,crop.width(),crop.height(),getWidth(),getHeight(),mirror);
        points=new float[DISPLAY_POINTS.length*2];
        int i=0;
        for(int index:DISPLAY_POINTS){
            if(index>=landmarks.size()){points[i++]=Float.NaN;points[i++]=Float.NaN;continue;}
            NormalizedLandmark p=landmarks.get(index);
            points[i++]=geometry.x(p.x());points[i++]=geometry.y(p.y());
        }
        postInvalidateOnAnimation();postDelayed(expire,160-age);
    }
    @Override protected void onDraw(Canvas c){
        if(points==null)return;
        float density=getResources().getDisplayMetrics().density;
        for(int i=0;i<points.length;i+=2){
            float x=points[i],y=points[i+1];
            if(!Float.isFinite(x)||!Float.isFinite(y))continue;
            pointPaint.setColor(0x555da8ff);c.drawCircle(x,y,3.2f*density,pointPaint);
            pointPaint.setColor(0x99a3caff);c.drawCircle(x,y,2.0f*density,pointPaint);
            pointPaint.setColor(0xfff2f6ff);c.drawCircle(x,y,1.15f*density,pointPaint);
        }
    }
}
