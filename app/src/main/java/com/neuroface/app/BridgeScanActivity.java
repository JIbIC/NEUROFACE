package com.neuroface.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Size;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.*;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class BridgeScanActivity extends AppCompatActivity {
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final BridgeQr decoder=new BridgeQr();
    private final AtomicBoolean done=new AtomicBoolean();
    private PreviewView view;
    private Camera camera;
    private TextView hint;
    private View ring;
    private boolean ru;
    private int dp(int n){return StudioUi.dp(this,n);}
    private String text(String a,String b){return ru?a:b;}

    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        ru="ru".equals(I18n.language(this));
        var root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(StudioUi.BG);
        setContentView(root);
        StudioUi.insets(this,root,16,12,16);
        var title=StudioUi.text(this,text("Подключение к Bridge","Connect to Bridge"),21,StudioUi.WHITE,true);
        root.addView(title,-1,dp(54));
        var frame=new FrameLayout(this);
        root.addView(frame,new LinearLayout.LayoutParams(-1,0,1));
        view=new PreviewView(this);
        view.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        view.setScaleType(PreviewView.ScaleType.FIT_CENTER);
        frame.addView(view,-1,-1);
        ring=new View(this);
        var border=StudioUi.round(0x00000000,14,this);
        border.setStroke(dp(2),StudioUi.PURPLE);
        ring.setBackground(border);
        ring.setVisibility(View.INVISIBLE);
        frame.addView(ring,dp(68),dp(68));
        hint=StudioUi.text(this,text("Наведи камеру на QR-код с ПК. Коснись кода на экране, чтобы навести резкость.",
            "Point at the QR code on your PC. Tap the code on screen to focus."),15,StudioUi.WHITE,false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0,dp(14),0,dp(14));
        root.addView(hint,-1,-2);
        var cancel=StudioUi.button(this,text("Отмена","Cancel"),false);
        cancel.setOnClickListener(v->finish());
        root.addView(cancel,-1,dp(50));
        view.setOnTouchListener((v,e)->{
            if(e.getActionMasked()==MotionEvent.ACTION_UP){
                v.performClick();
                focus(e.getX(),e.getY(),true);
            }
            return true;
        });
        view.getPreviewStreamState().observe(this,state->{
            if(state==PreviewView.StreamState.STREAMING)focus(view.getWidth()/2f,view.getHeight()/2f,false);
        });
        if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)start();
        else requestPermissions(new String[]{Manifest.permission.CAMERA},29);
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] grants){
        super.onRequestPermissionsResult(code,names,grants);
        if(code==29&&grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED)start();
        else finish();
    }
    private final Runnable hide=()->ring.setVisibility(View.INVISIBLE);
    private void focus(float x,float y,boolean tap){
        if(camera==null)return;
        var point=view.getMeteringPointFactory().createPoint(x,y,0.18f);
        var action=new FocusMeteringAction.Builder(point,FocusMeteringAction.FLAG_AF|FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(2,TimeUnit.SECONDS).build();
        if(!camera.getCameraInfo().isFocusMeteringSupported(action))return;
        camera.getCameraControl().startFocusAndMetering(action);
        if(tap){
            ring.setX(x-dp(34));ring.setY(y-dp(34));ring.setVisibility(View.VISIBLE);
            ring.removeCallbacks(hide);ring.postDelayed(hide,850);
        }
    }
    private void start(){
        var future=ProcessCameraProvider.getInstance(this);
        future.addListener(()->{
            if(isDestroyed()||isFinishing())return;
            try{
                var provider=future.get();
                int rotation=getWindowManager().getDefaultDisplay().getRotation();
                var preview=new Preview.Builder().setTargetRotation(rotation).build();
                preview.setSurfaceProvider(view.getSurfaceProvider());
                var frames=new ImageAnalysis.Builder().setTargetRotation(rotation)
                    .setTargetResolution(new Size(720,1280))
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build();
                frames.setAnalyzer(worker,this::analyze);
                camera=provider.bindToLifecycle(this,CameraSelector.DEFAULT_BACK_CAMERA,preview,frames);
            }catch(Exception e){hint.setText(text("Не удалось открыть заднюю камеру.","Cannot open rear camera."));}
        },ContextCompat.getMainExecutor(this));
    }
    private void analyze(ImageProxy image){
        try{
            if(done.get())return;
            var plane=image.getPlanes()[0];
            String code=decoder.read(plane.getBuffer(),image.getWidth(),image.getHeight(),plane.getRowStride());
            if(code!=null&&done.compareAndSet(false,true))runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                setResult(RESULT_OK,new Intent().putExtra("bridgeQr",code));
                finish();
            });
        }finally{image.close();}
    }
    @Override protected void onDestroy(){
        done.set(true);
        ring.removeCallbacks(hide);
        super.onDestroy();
        worker.shutdown();
    }
}
