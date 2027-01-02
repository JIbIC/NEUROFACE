package com.neuroface.app;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.*;
import androidx.camera.view.PreviewView;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult;
import org.json.JSONArray;
import org.json.JSONObject;
import java.net.*;
import java.util.concurrent.*;

public class MainActivity extends AppCompatActivity {
    private final GithubUpdates updates=new GithubUpdates(this);
    private boolean checked;
    @Override protected void onPostResume(){
        super.onPostResume();
        updates.resume();
        if(!checked&&hasCameraPermission()){
            checked=true;
            getWindow().getDecorView().post(()->{if(active&&!streaming)updates.automatic();});
        }
    }
    private static final int CAMERA_PERMISSION=41;
    private static final String MODEL="face_landmarker.task";
    private FaceLandmarkOverlay surface;
    private TextView status,scanTitle;
    private View scanButton;
    private FaceLandmarker landmarker; // All model operations run on the camera executor.
    private ProcessCameraProvider provider;
    private ImageAnalysis analysis;
    private Preview preview;
    private PreviewView viewfinder;
    private TextView metrics;
    private void unbind(){
        if(analysis!=null)analysis.clearAnalyzer();
        if(provider!=null&&analysis!=null)provider.unbind(analysis);
        if(provider!=null&&preview!=null)provider.unbind(preview);
        analysis=null;preview=null;
    }
    private ExecutorService cameraExecutor,networkExecutor;
    private volatile boolean streaming,active,destroyed;
    private volatile int generation;
    private volatile String targetIp="192.168.0.36";
    private volatile int targetPort=11111;
    private volatile int streamGeneration;
    private volatile FaceSender sender;
    private boolean live;
    private String deviceId;
    private long clockOrigin;
    private int countedSession=-1, sent;
    private long nextUpdate;
    private void stopStream(){
        streaming=false;streamGeneration++;
        FaceSender prior=sender;sender=null;
        if(prior!=null)prior.close();
    }
    private long lastTimestamp;
    private boolean ready;
    private String uiLanguage;

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        cameraExecutor=Executors.newSingleThreadExecutor();
        networkExecutor=new ThreadPoolExecutor(1,1,0,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(1),new ThreadPoolExecutor.DiscardOldestPolicy());
        buildUi();
        if(!hasCameraPermission())ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.CAMERA},CAMERA_PERMISSION);
    }

    private int dp(float v){return StudioUi.dp(this,v);}
    private String t(String s){return I18n.t(this,s);}

    private void buildUi(){
        uiLanguage=I18n.language(this);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(StudioUi.NAV);
        FrameLayout scene=new FrameLayout(this);
        scene.setBackground(StudioUi.gradient(this,0xff101127,0xff9670f0,0));
        viewfinder=new PreviewView(this);
        viewfinder.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        viewfinder.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        scene.addView(viewfinder,new FrameLayout.LayoutParams(-1,-1));
        surface=new FaceLandmarkOverlay(this);
        scene.addView(surface,new FrameLayout.LayoutParams(-1,-1));

        View topScrim=new View(this);
        topScrim.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xff101021,0xe6101021,0x96181739,0x00181739}));
        scene.addView(topScrim,new FrameLayout.LayoutParams(-1,dp(190),Gravity.TOP));

        View guide=new View(this){
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c){
                float l=getWidth()*.075f,r=getWidth()*.925f,t=getHeight()*.25f,b=getHeight()*.76f;
                float arm=Math.min(dp(42),getWidth()*.12f),rad=dp(8);
                paint.setColor(0xaad7caff);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(4));paint.setStrokeCap(Paint.Cap.ROUND);
                for(int x=0;x<2;x++)for(int y=0;y<2;y++){
                    float cx=x==0?l:r,cy=y==0?t:b,sx=x==0?1:-1,sy=y==0?1:-1;
                    Path path=new Path();path.moveTo(cx+sx*arm,cy);path.lineTo(cx+sx*rad,cy);
                    path.quadTo(cx,cy,cx,cy+sy*rad);path.lineTo(cx,cy+sy*arm);c.drawPath(path,paint);
                }
            }
        };
        scene.addView(guide,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.TOP|Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20),dp(13),dp(18),0);
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.studio_logo);
        logo.setScaleType(ImageView.ScaleType.FIT_START);logo.setContentDescription("inZOI Face Studio");
        header.addView(logo,new LinearLayout.LayoutParams(0,dp(99),1));
        FrameLayout gear=new FrameLayout(this);gear.setBackground(StudioUi.clickable(this,0xcb26214c,28));
        StudioUi.Icon gearIcon=new StudioUi.Icon(this,"gear",0xffe6d9ff);
        gear.addView(gearIcon,new FrameLayout.LayoutParams(dp(31),dp(31),Gravity.CENTER));
        gear.setContentDescription(t("Настройки"));gear.setOnClickListener(v->startActivity(new Intent(this,SettingsActivity.class)));
        LinearLayout.LayoutParams gp=new LinearLayout.LayoutParams(dp(52),dp(52));gp.leftMargin=dp(8);header.addView(gear,gp);
        scene.addView(header,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP));

        metrics=StudioUi.text(this,"",12,StudioUi.WHITE,false);
        metrics.setPadding(dp(9),dp(4),dp(9),dp(4));
        metrics.setBackground(StudioUi.round(0xb01b172e,12,this));metrics.setVisibility(View.GONE);
        FrameLayout.LayoutParams mp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        mp.topMargin=dp(114);scene.addView(metrics,mp);
        LinearLayout bottom=new LinearLayout(this);bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setGravity(Gravity.CENTER_HORIZONTAL);bottom.setPadding(dp(30),0,dp(30),dp(22));
        status=StudioUi.text(this,t("Инициализация камеры…"),12,StudioUi.WHITE,false);
        status.setGravity(Gravity.CENTER);status.setPadding(dp(11),dp(5),dp(11),dp(5));status.setBackground(StudioUi.round(0xd91b172e,12,this));
        LinearLayout.LayoutParams statusLp=new LinearLayout.LayoutParams(-2,-2);statusLp.bottomMargin=dp(9);bottom.addView(status,statusLp);

        LinearLayout scan=new LinearLayout(this);scan.setGravity(Gravity.CENTER);scan.setPadding(dp(14),0,dp(14),0);
        scan.setBackground(StudioUi.actionBackground(this));scan.setElevation(dp(4));
        StudioUi.Icon cameraIcon=new StudioUi.Icon(this,"camera",StudioUi.WHITE);
        scan.addView(cameraIcon,new LinearLayout.LayoutParams(dp(31),dp(31)));
        scanTitle=StudioUi.text(this,t("Начать сканирование"),16,StudioUi.WHITE,true);scanTitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams titleLp=new LinearLayout.LayoutParams(0,-2,1);titleLp.leftMargin=dp(12);scan.addView(scanTitle,titleLp);
        scanButton=scan;scan.setContentDescription(scanTitle.getText());scan.setOnClickListener(v->toggleStreaming());
        bottom.addView(scan,new LinearLayout.LayoutParams(-1,dp(62)));
        scene.addView(bottom,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        root.addView(scene,new LinearLayout.LayoutParams(-1,0,1));
        root.addView(StudioUi.navigation(this,true,null,()->startActivity(new Intent(this,FaceStudioActivity.class))),new LinearLayout.LayoutParams(-1,dp(74)));
        setContentView(root);StudioUi.insets(this,root,0,0,0);
        // Keep the system status bar as dark as the top of the original concept.
        android.graphics.drawable.GradientDrawable chrome=new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff101021,StudioUi.NAV});
        root.setBackground(chrome);
        updateScan();
    }

    @Override protected void onResume(){
        super.onResume();active=true;
        if(!I18n.language(this).equals(uiLanguage))buildUi();
        if(hasCameraPermission())configureCamera();
    }
    @Override protected void onPause(){
        active=false;stopStream();ready=false;generation++;
        surface.reset(generation);updateScan();
        unbind();
        super.onPause();
    }
    private boolean hasCameraPermission(){return ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED;}
    @Override public void onRequestPermissionsResult(int code,@NonNull String[] permissions,@NonNull int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==CAMERA_PERMISSION){
            if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED){if(active)configureCamera();}
            else showStatus(t("Нужен доступ к фронтальной камере"));
        }
    }

    private boolean current(int g){return active&&!destroyed&&generation==g;}
    private void configureCamera(){
        final int g=++generation;surface.reset(g);ready=false;stopStream();updateScan();
        showStatus(t("Инициализация камеры…"));
        unbind();
        CameraSettings config=new CameraSettings(this);
        metrics.setVisibility(View.GONE);
        viewfinder.post(()->{if(current(g))bindCamera(g,config);});
        cameraExecutor.execute(()->{
            if(!current(g))return;
            try{
                if(landmarker!=null){landmarker.close();landmarker=null;}
                float confidence=.55f;
                landmarker=FaceLandmarker.createFromOptions(this,FaceLandmarker.FaceLandmarkerOptions.builder()
                    .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL).build())
                    .setMinFaceDetectionConfidence(confidence).setMinFacePresenceConfidence(confidence).setMinTrackingConfidence(confidence)
                    .setRunningMode(RunningMode.VIDEO).setNumFaces(1).setOutputFaceBlendshapes(true).setOutputFacialTransformationMatrixes(true)
                    .build());
                lastTimestamp=0;frameReady=false;
                runOnUiThread(()->{if(current(g)&&analysis!=null)enableTracking();});
            }catch(Exception e){runOnUiThread(()->{if(current(g))showStatus(t("Ошибка запуска: ")+e.getMessage());});}
        });
    }
    private void enableTracking(){
        ready=true;updateScan();if(!streaming)status.setVisibility(View.GONE);
    }
    private void bindCamera(int g,CameraSettings config){
        ListenableFuture<ProcessCameraProvider> future=ProcessCameraProvider.getInstance(this);
        future.addListener(()->{
            if(!current(g))return;
            if(viewfinder.getViewPort()==null){viewfinder.postDelayed(()->{if(current(g))bindCamera(g,config);},50);return;}
            try{
                provider=future.get();
                try{startPreview(g,config,false);}
                catch(IllegalArgumentException unsupported){unbind();startPreview(g,config,true);}
                cameraExecutor.execute(()->{if(current(g)&&landmarker!=null)runOnUiThread(()->{if(current(g))enableTracking();});});
            }catch(Exception e){unbind();showStatus(t("Ошибка камеры: ")+e.getMessage());}
        },ContextCompat.getMainExecutor(this));
    }
    private void startPreview(int g,CameraSettings config,boolean fallback){
        int rotation=viewfinder.getDisplay().getRotation();
        long until=SystemClock.elapsedRealtime()+5500;
        preview=config.preview(rotation,fps->{
            if(!current(g)||SystemClock.elapsedRealtime()>until)return;
            runOnUiThread(()->{if(current(g)&&preview!=null){
                metrics.setText(CameraSettings.stats(preview,fps));metrics.setVisibility(View.VISIBLE);
            }});
        },fallback);
        metrics.postDelayed(()->{if(current(g))metrics.setVisibility(View.GONE);},5600);
        preview.setSurfaceProvider(viewfinder.getSurfaceProvider());
        analysis=new ImageAnalysis.Builder().setTargetRotation(rotation)
            .setTargetResolution(config.analysisSize).setOutputImageRotationEnabled(true)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888).build();
        analysis.setAnalyzer(cameraExecutor,image->analyzeFrame(image,g,config));
        UseCaseGroup group=new UseCaseGroup.Builder().setViewPort(viewfinder.getViewPort())
            .addUseCase(preview).addUseCase(analysis).build();
        provider.bindToLifecycle(this,config.selector(),group);
    }
    private boolean frameReady;
    private void analyzeFrame(ImageProxy image,int g,CameraSettings config){
        try{
            if(!current(g)||landmarker==null||(!config.points&&!streaming))return;
            long time=SystemClock.elapsedRealtime();
            long timestamp=Math.max(time,lastTimestamp+1);lastTimestamp=timestamp;
            int w=image.getWidth(),h=image.getHeight();
            Rect crop=new Rect(image.getCropRect());
            MPImage input=new BitmapImageBuilder(image.toBitmap()).build();
            FaceLandmarkerResult result;
            try{result=landmarker.detectForVideo(input,timestamp);}finally{input.close();}
            if(!current(g))return;
            if(config.points)runOnUiThread(()->{
                if(current(g))surface.publish(g,w,h,crop,result.faceLandmarks().isEmpty()?null:result.faceLandmarks().get(0),config.front,time);
            });
            if(!frameReady){frameReady=true;runOnUiThread(()->{if(current(g))enableTracking();});}
            if(streaming){
                int session=streamGeneration;
                FaceSender output=sender;
                if(output!=null)networkExecutor.execute(()->sendFrame(result,time,session,output));
            }
        }catch(Exception e){
            frameReady=false;
            runOnUiThread(()->{if(current(g)){surface.reset(g);stopStream();updateScan();showStatus(t("Ошибка кадра: ")+e.getMessage());}});
        }finally{image.close();}
    }
    private void sendFrame(FaceLandmarkerResult result,long time,int session,FaceSender output){
        if(!streaming||session!=streamGeneration||output!=sender)return;
        try{
            boolean found=!result.faceLandmarks().isEmpty();
            byte[] data;
            if(live){
                LiveFace frame=new LiveFace();
                if(found){
                    result.faceBlendshapes().ifPresent(faces->{
                        if(!faces.isEmpty())faces.get(0).forEach(c->frame.set(c.categoryName(),c.score()));
                    });
                    result.facialTransformationMatrixes().ifPresent(m->{if(!m.isEmpty())frame.pose(m.get(0));});
                }
                data=frame.encode(deviceId,clockOrigin+time);
            }else data=legacy(result,clockOrigin+time);
            if(!streaming||session!=streamGeneration)return;
            output.send(data);
            if(countedSession!=session){countedSession=session;sent=0;nextUpdate=0;}
            int count=++sent;
            if(time>=nextUpdate){
                nextUpdate=time+500;
                runOnUiThread(()->{
                    if(streaming&&session==streamGeneration)
                        showStatus((live?"Live Link v6":"JSON")+" · "+targetIp+":"+targetPort+
                            " · UDP ↑ "+count+(found?"":"\n"+t("Лицо не распознано")));
                });
            }
        }catch(Exception e){
            runOnUiThread(()->{
                if(streaming&&session==streamGeneration){stopStream();updateScan();showStatus(t("Сеть: ")+e.getMessage());}
            });
        }
    }
    private byte[] legacy(FaceLandmarkerResult result,long timestamp)throws Exception {
            JSONObject packet = new JSONObject();
            packet.put("type", "NEUROFACE");
            packet.put("timestamp", timestamp);

            JSONArray faces = new JSONArray();
            for (int faceIndex = 0; faceIndex < result.faceLandmarks().size(); faceIndex++) {
                JSONArray points = new JSONArray();
                result.faceLandmarks().get(faceIndex).forEach(point -> {
                    JSONObject p = new JSONObject();
                    try {
                        p.put("x", point.x());
                        p.put("y", point.y());
                        p.put("z", point.z());
                        points.put(p);
                    } catch (Exception ignored) {}
                });
                faces.put(points);
            }
            packet.put("landmarks", faces);

            JSONArray blendshapes = new JSONArray();
            if (result.faceBlendshapes().isPresent() && !result.faceBlendshapes().get().isEmpty()) {
                result.faceBlendshapes().get().get(0).forEach(category -> {
                    JSONObject item = new JSONObject();
                    try {
                        item.put("name", category.categoryName());
                        item.put("score", category.score());
                        blendshapes.put(item);
                    } catch (Exception ignored) {}
                });
            }
            packet.put("blendshapes", blendshapes);

            return packet.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private void showStatus(String s){status.setText(s);status.setVisibility(View.VISIBLE);}
    private void updateScan(){
        scanTitle.setText(t(streaming?"Остановить сканирование":"Начать сканирование"));
        scanButton.setContentDescription(scanTitle.getText());scanButton.setEnabled(ready);scanButton.setAlpha(ready?1f:.68f);
    }
    private void toggleStreaming(){
        if(!ready)return;
        if(streaming){stopStream();status.setVisibility(View.GONE);}
        else{
            SharedPreferences p=getSharedPreferences("settings",MODE_PRIVATE);
            targetIp=p.getString("ip","192.168.0.36").trim();targetPort=p.getInt("port",11111);
            if(targetIp.isEmpty()||targetPort<1||targetPort>65535){showStatus(t("Введи IP компьютера"));startActivity(new Intent(this,SettingsActivity.class));return;}
            live=!"json".equals(p.getString("protocol","live"));
            deviceId=p.getString("live_device",null);
            if(deviceId==null){
                deviceId="$"+java.util.UUID.randomUUID().toString();
                p.edit().putString("live_device",deviceId).apply();
            }
            clockOrigin=System.currentTimeMillis()-SystemClock.elapsedRealtime();
            streamGeneration++;
            sender=new FaceSender(targetIp,targetPort);
            streaming=true;showStatus(t("Отправка данных на ")+targetIp+":"+targetPort);
        }updateScan();
    }
    @Override protected void onDestroy(){
        updates.close();destroyed=true;active=false;stopStream();generation++;surface.reset(generation);
        unbind();
        cameraExecutor.execute(()->{if(landmarker!=null){landmarker.close();landmarker=null;}});
        cameraExecutor.shutdown();networkExecutor.shutdownNow();super.onDestroy();
    }
}
