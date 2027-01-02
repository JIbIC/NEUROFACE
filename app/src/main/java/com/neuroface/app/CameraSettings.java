package com.neuroface.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.camera2.*;
import android.util.Range;
import android.util.Size;
import androidx.camera.camera2.interop.Camera2Interop;
import androidx.camera.core.*;
import java.util.function.IntConsumer;

final class CameraSettings {
    final Size size, analysisSize;
    final int fps, jpeg;
    final boolean front, points;
    CameraSettings(Context context) {
        SharedPreferences p=context.getSharedPreferences("settings",Context.MODE_PRIVATE);
        String quality=p.getString("quality","high");
        String[] parts=p.getString("resolution","1280x720").split("x");
        int w=Integer.parseInt(parts[0]), h=Integer.parseInt(parts[1]);
        // CameraX target resolutions are expressed in the rotated display orientation.
        size=new Size(h,w);
        int limit="low".equals(quality)?480:"balanced".equals(quality)?640:960;
        int longSide=Math.min(w,limit);
        analysisSize=new Size(Math.round((float)h*longSide/w),longSide);
        jpeg="low".equals(quality)?80:"balanced".equals(quality)?90:97;
        fps=p.getInt("fps",30);
        front=!"back".equals(p.getString("camera","front"));
        points=p.getBoolean("show_points",true);
    }
    CameraSelector selector(){return front?CameraSelector.DEFAULT_FRONT_CAMERA:CameraSelector.DEFAULT_BACK_CAMERA;}
    @androidx.camera.camera2.interop.ExperimentalCamera2Interop
    Preview preview(int rotation,IntConsumer measured,boolean fallback) {
        Preview.Builder b=new Preview.Builder().setTargetRotation(rotation).setTargetResolution(size);
        if(!fallback)b.setTargetFrameRate(new Range<>(fps,fps));
        new Camera2Interop.Extender<>(b).setSessionCaptureCallback(new CameraCaptureSession.CaptureCallback(){
            long first; int count;
            @Override public void onCaptureCompleted(CameraCaptureSession session,CaptureRequest request,TotalCaptureResult result){
                Long t=result.get(CaptureResult.SENSOR_TIMESTAMP);
                if(t==null)return;
                if(first==0){first=t;return;}
                count++;
                if(t-first>=1000000000L){
                    measured.accept(Math.round(count*1_000_000_000f/(t-first)));
                    first=t;count=0;
                }
            }
        });
        return b.build();
    }
    static String stats(Preview preview,int fps){
        ResolutionInfo info=preview.getResolutionInfo();
        if(info==null)return "";
        Size s=info.getResolution();
        return Math.max(s.getWidth(),s.getHeight())+" × "+Math.min(s.getWidth(),s.getHeight())+"  ·  "+fps+" FPS";
    }
}
