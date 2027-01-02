package com.neuroface.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import java.util.ArrayList;
import java.util.List;

public class FaceLandmarkOverlay extends View {
    private final Paint paint=new Paint(3);
    private volatile List<float[]> points=new ArrayList<>();
    private volatile boolean enabled=true;
    public FaceLandmarkOverlay(Context c){super(c);paint.setColor(0xFFB88CFF);paint.setStyle(Paint.Style.FILL);paint.setStrokeWidth(3f);setWillNotDraw(false);}
    public void setLandmarks(List<NormalizedLandmark> landmarks,boolean show){
        enabled=show;List<float[]> next=new ArrayList<>();
        if(show&&landmarks!=null)for(NormalizedLandmark p:landmarks)next.add(new float[]{p.x(),p.y()});
        points=next;postInvalidate();
    }
    public void clear(){points=new ArrayList<>();postInvalidate();}
    @Override protected void onDraw(Canvas c){super.onDraw(c);if(!enabled)return;float w=getWidth(),h=getHeight();for(float[] p:points){c.drawCircle(p[0]*w,p[1]*h,2.1f,paint);}}
}