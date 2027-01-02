package com.neuroface.app;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.util.Size;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.exifinterface.media.ExifInterface;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FaceStudioActivity extends AppCompatActivity {
    private static final int CAMERA_PERMISSION = 511;
    private static final int GALLERY_REQUEST = 512;
    private static final int MAX_PHOTOS = 6;
    private PreviewView previewView;
    private TextView status;
    private Button bridgeButton;
    private TextView guide;
    private String photoGuide;
    private boolean transferring, sent, failedTransfer;
    private String computer(){return getSharedPreferences("bridge",MODE_PRIVATE).getString("pc",null);}
    private void refreshBridge(){
        boolean paired=computer()!=null, ready=bridgeValues!=null;
        bridgeButton.setEnabled(!transferring&&!analyzing);
        bridgeButton.setText(transferring?(ready&&paired?label("Отправка…","Sending…"):label("Подключение…","Pairing…")):
            !paired?label("Подключить ПК через Bridge","Pair PC via Bridge"):
            !ready?label("Bridge  ·  ПК привязан","Bridge  ·  PC paired"):
            sent?label("Отправить ещё раз","Send again"):label("Отправить на ПК","Send to PC"));
        guide.setText(failedTransfer?label("Проверь Bridge и общую сеть. Для смены ПК нажми Bridge вверху.","Check Bridge and your local network. Tap Bridge above to change PC."):
            sent?label("Профиль сохранён. На ПК открой «Профили лица» → «Посмотреть отчёт».","Saved. In Windows Bridge, open the latest report."):
            ready?label("Bridge передаст 40 измерений и отчёт. Фотографии останутся на телефоне.","Bridge sends 40 measurements and a report. Photos stay on your phone."):photoGuide);
    }
    private void primaryBridge(){
        if(transferring||analyzing)return;
        String code=computer();
        if(code==null)scanBridge();
        else if(bridgeValues==null)bridgeMenu();
        else if(!sent)transfer(code,bridgeValues);
        else new androidx.appcompat.app.AlertDialog.Builder(this)
            .setMessage(label("Сохранить ещё одну копию на ПК?","Save another copy on the PC?"))
            .setPositiveButton(label("Отправить","Send"),(d,i)->transfer(code,bridgeValues))
            .setNegativeButton(android.R.string.cancel,null).show();
    }
    private double[] bridgeValues;
    private int bridgeCount;
    private final androidx.activity.result.ActivityResultLauncher<Intent> scanner=
        registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),r->{
            if(r.getResultCode()!=RESULT_OK||r.getData()==null)return;
            String value=r.getData().getStringExtra("bridgeQr");
            if(value!=null)transfer(value,null);
        });
    private String label(String ru,String en){return "ru".equals(I18n.language(this))?ru:en;}
    private void scanBridge(){
        scanner.launch(new Intent(this,BridgeScanActivity.class));
    }
    private void bridgeMenu(){
        if(transferring||analyzing)return;
        var prefs=getSharedPreferences("bridge",MODE_PRIVATE);
        String code=prefs.getString("pc",null);
        if(code==null){scanBridge();return;}
        var dialog=new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Face Studio Bridge")
            .setMessage(bridgeValues==null?label("ПК привязан. Сначала выполни анализ фото.","PC paired. Analyze your photos first."):
              label("На ПК будут отправлены 40 измерений и отчёт без фотографий.","Send 40 measurements and a report without photos."))
            .setNegativeButton(label("Отмена","Cancel"),null)
            .setNeutralButton(label("Забыть ПК","Forget PC"),(d,i)->{prefs.edit().clear().apply();sent=false;failedTransfer=false;refreshBridge();});
        if(bridgeValues!=null)dialog.setPositiveButton(label("Отправить на ПК","Send to PC"),(d,i)->primaryBridge());
        dialog.show();
    }
    private void transfer(String code,double[] values){
        String message=report.getText().toString();
        transferring=true;failedTransfer=false;refreshBridge();
        new Thread(()->{
            boolean ok=false;
            try{
                String saved=BridgeClient.transfer(code,values,message);
                ok=getSharedPreferences("bridge",MODE_PRIVATE).edit().putString("pc",saved).commit();
            }catch(Exception ignored){}
            boolean success=ok;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                transferring=false;
                if(values==bridgeValues||values==null){
                    failedTransfer=!success;
                    sent=success&&values!=null;
                }
                refreshBridge();
                String result=success?(values==null?label("ПК привязан","PC paired"):label("Профиль сохранён на ПК","Profile saved on PC")):
                   label("Проверь QR-код, общую сеть и доступ Bridge через брандмауэр Windows.","Check the QR code, local network and Windows firewall.");
                android.widget.Toast.makeText(this,result,android.widget.Toast.LENGTH_LONG).show();

            });
        }).start();
    }
    private TextView report;
    private Button captureButton;
    private Button analyzeButton;
    private Button galleryButton;
    private ImageCapture imageCapture;
    private ExecutorService cameraExecutor;
    private final ArrayList<File> capturedPhotos = new ArrayList<>();
    private volatile boolean analyzing = false;

    private static final String[] GROUPS = {
        "ОБЩАЯ ФОРМА И ПРОПОРЦИИ",
        "ЛОБ И БРОВИ",
        "ГЛАЗА И ВЗГЛЯД",
        "НОС",
        "СКУЛЫ И ЩЁКИ",
        "РОТ И ГУБЫ",
        "ЧЕЛЮСТЬ И ПОДБОРОДОК",
        "ГЛУБИНА И ПРОФИЛЬ"
    };

    private static final String[] NAMES = {
        "Ширина лица / высота лица",
        "Ширина верхней части / ширина лица",
        "Ширина нижней части / ширина лица",
        "Высота средней зоны / высота лица",
        "Высота лба / высота лица",
        "Расстояние между бровями / ширина лица",
        "Длина левой брови / ширина лица",
        "Длина правой брови / ширина лица",
        "Ширина левого глаза / ширина лица",
        "Ширина правого глаза / ширина лица",
        "Высота левого глаза / ширина лица",
        "Высота правого глаза / ширина лица",
        "Межглазное расстояние / ширина лица",
        "Размер левого зрачка / ширина лица",
        "Размер правого зрачка / ширина лица",
        "Ширина переносицы / ширина лица",
        "Ширина носа / ширина лица",
        "Длина носа / высота лица",
        "Выступ кончика носа (Z)",
        "Ширина левой скулы / ширина лица",
        "Ширина правой скулы / ширина лица",
        "Высота левой щеки / высота лица",
        "Высота правой щеки / высота лица",
        "Ширина рта / ширина лица",
        "Высота ротовой щели / ширина лица",
        "Ширина верхней губы / ширина лица",
        "Ширина нижней губы / ширина лица",
        "Ширина челюсти / ширина лица",
        "Ширина подбородка / ширина лица",
        "Высота подбородка / высота лица",
        "Выступ подбородка (Z)",
        "Асимметрия глаз",
        "Асимметрия бровей",
        "Асимметрия скул",
        "Наклон линии глаз",
        "Наклон линии рта",
        "Наклон контура челюсти",
        "Глубина носа относительно лица",
        "Глубина средней зоны лица",
        "Относительная глубина подбородка"
    };

    private static final int[][] GROUP_RANGES = {
        {0,4},{4,8},{8,15},{15,19},{19,23},{23,27},{27,37},{37,40}
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cameraExecutor = Executors.newSingleThreadExecutor();
        buildUi();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION);
        }
    }

    private int dp(float v) {
        return (int)(v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void buildUi() {
        LinearLayout outer=new LinearLayout(this);outer.setOrientation(LinearLayout.VERTICAL);outer.setBackgroundColor(StudioUi.BG);
        LinearLayout root = new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16),dp(10),dp(16),dp(9));
        outer.addView(root,new LinearLayout.LayoutParams(-1,0,1));

        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=StudioUi.text(this,I18n.t(this,"Создание своего ZOI"),20,StudioUi.WHITE,true);
        header.addView(title,new LinearLayout.LayoutParams(0,dp(46),1));
        title.setAutoSizeTextTypeUniformWithConfiguration(12,20,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        title.setMaxLines(2);
        TextView manageBridge=StudioUi.text(this,"Bridge",14,StudioUi.WHITE,true);
        manageBridge.setGravity(Gravity.CENTER);
        manageBridge.setBackground(StudioUi.clickable(this,StudioUi.CARD,18));
        manageBridge.setOnClickListener(v->bridgeMenu());
        LinearLayout.LayoutParams bridgeLp=new LinearLayout.LayoutParams(dp(74),dp(42));
        bridgeLp.setMarginEnd(dp(6));header.addView(manageBridge,bridgeLp);
        android.widget.FrameLayout gear=new android.widget.FrameLayout(this);
        gear.setBackground(StudioUi.clickable(this,StudioUi.CARD,20));
        gear.addView(new StudioUi.Icon(this,"gear",StudioUi.PURPLE),new android.widget.FrameLayout.LayoutParams(dp(25),dp(25),Gravity.CENTER));
        gear.setContentDescription(I18n.t(this,"Настройки"));gear.setOnClickListener(v->startActivity(new Intent(this,SettingsActivity.class)));
        header.addView(gear,new LinearLayout.LayoutParams(dp(42),dp(42)));root.addView(header);
        guide=StudioUi.text(this,I18n.t(this,"Сделай 3–6 фото: анфас, поворот влево и вправо, оба профиля и ещё один удобный ракурс. Нейтральное выражение, ровный свет, без фильтров. Не меняй расстояние до камеры слишком сильно."),12,StudioUi.MUTED,false);
        photoGuide=guide.getText().toString();
        guide.setPadding(dp(12),dp(9),dp(12),dp(9));guide.setBackground(StudioUi.round(StudioUi.CARD,13,this));root.addView(guide);

        android.widget.FrameLayout cameraCard=new android.widget.FrameLayout(this);
        cameraCard.setBackground(StudioUi.round(StudioUi.CARD,14,this));cameraCard.setClipToOutline(true);
        previewView = new PreviewView(this);
        previewView.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        previewView.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        cameraCard.addView(previewView,new android.widget.FrameLayout.LayoutParams(-1,-1));
        LinearLayout.LayoutParams camLp=new LinearLayout.LayoutParams(-1,0,1.05f);camLp.topMargin=dp(8);root.addView(cameraCard,camLp);

        captureButton=StudioUi.button(this,I18n.t(this,"СДЕЛАТЬ ФОТО"),true);
        captureButton.setOnClickListener(v->capturePhoto());
        LinearLayout.LayoutParams captureParams=new LinearLayout.LayoutParams(-1,dp(48));captureParams.topMargin=dp(8);root.addView(captureButton,captureParams);
        galleryButton=StudioUi.button(this,I18n.t(this,"ДОБАВИТЬ ФОТО ИЗ ГАЛЕРЕИ"),false);
        galleryButton.setOnClickListener(v->openGallery());
        LinearLayout.LayoutParams galleryParams=new LinearLayout.LayoutParams(-1,dp(44));galleryParams.topMargin=dp(6);root.addView(galleryButton,galleryParams);

        status=StudioUi.text(this,I18n.t(this,"Камера запускается…"),12,StudioUi.PURPLE,false);
        status.setGravity(Gravity.CENTER);status.setPadding(0,dp(5),0,dp(5));root.addView(status);
        analyzeButton=StudioUi.button(this,I18n.t(this,"ПОСТРОИТЬ МОЙ ПРОФИЛЬ ЛИЦА"),true);
        analyzeButton.setEnabled(false);analyzeButton.setOnClickListener(v->analyzePhotos());
        root.addView(analyzeButton,new LinearLayout.LayoutParams(-1,dp(48)));

        report=StudioUi.text(this,I18n.t(this,"Добавь от 3 до 6 фотографий, чтобы построить профиль."),13,StudioUi.WHITE,false);
        report.setPadding(dp(12),dp(10),dp(12),dp(10));report.setGravity(Gravity.TOP);
        ScrollView scroll=new ScrollView(this);scroll.setBackground(StudioUi.round(StudioUi.CARD,14,this));scroll.addView(report);
        LinearLayout.LayoutParams reportLp=new LinearLayout.LayoutParams(-1,0,.8f);reportLp.topMargin=dp(8);root.addView(scroll,reportLp);
        bridgeButton=StudioUi.button(this,"Bridge",true);
        bridgeButton.setOnClickListener(v->primaryBridge());
        LinearLayout.LayoutParams sendLp=new LinearLayout.LayoutParams(-1,dp(48));
        sendLp.topMargin=dp(8);root.addView(bridgeButton,sendLp);
        refreshBridge();
        outer.addView(StudioUi.navigation(this,false,this::finish,null),new LinearLayout.LayoutParams(-1,dp(74)));
        setContentView(outer);StudioUi.insets(this,outer,0,0,0);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if (requestCode == CAMERA_PERMISSION && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) bindCamera();
        else status.setText(I18n.t(this, "Для Face Studio нужен доступ к камере"));
    }

    private int cameraSession;
    private ProcessCameraProvider provider;
    private Preview preview;
    private void releaseCamera(){
        if(provider!=null&&preview!=null)provider.unbind(preview);
        if(provider!=null&&imageCapture!=null)provider.unbind(imageCapture);
        preview=null;imageCapture=null;
    }
    @Override protected void onResume(){
        super.onResume();
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)bindCamera();
    }
    @Override protected void onPause(){
        cameraSession++;releaseCamera();super.onPause();
    }
    private void bindCamera() {
        int id=++cameraSession;
        releaseCamera();
        ListenableFuture<ProcessCameraProvider> future=ProcessCameraProvider.getInstance(this);
        future.addListener(()->{
            if(id!=cameraSession||isDestroyed())return;
            try{
                provider=future.get();
                CameraSettings config=new CameraSettings(this);
                try{startCamera(id,config,false);}
                catch(IllegalArgumentException unsupported){releaseCamera();startCamera(id,config,true);}
                if(!analyzing)updatePhotoStatus(I18n.t(this,"Камера готова"));
            }catch(Exception e){
                releaseCamera();status.setText(I18n.t(this,"Ошибка камеры: ")+e.getMessage());
            }
        },ContextCompat.getMainExecutor(this));
    }
    private void startCamera(int id,CameraSettings config,boolean fallback){
        int rotation=getWindowManager().getDefaultDisplay().getRotation();
        long until=android.os.SystemClock.elapsedRealtime()+5000;
        preview=config.preview(rotation,fps->{
            if(android.os.SystemClock.elapsedRealtime()>until)return;
            runOnUiThread(()->{
                if(id==cameraSession&&preview!=null&&!analyzing&&capturedPhotos.isEmpty())
                    updatePhotoStatus(CameraSettings.stats(preview,fps));
            });
        },fallback);
        preview.setSurfaceProvider(previewView.getSurfaceProvider());
        imageCapture=new ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setTargetRotation(rotation).setTargetResolution(config.size).setJpegQuality(config.jpeg).build();
        provider.bindToLifecycle(this,config.selector(),preview,imageCapture);
    }

    private void updatePhotoStatus(String prefix) {
        if(bridgeCount!=capturedPhotos.size()||analyzing){
            if(bridgeValues!=null)report.setText(label("Построй профиль заново для выбранных фотографий.","Build a new profile for these photos."));
            bridgeValues=null;sent=false;failedTransfer=false;
        }
        refreshBridge();
        status.setText(prefix + " · " + I18n.t(this, "фото: ") + capturedPhotos.size() + "/6");
        analyzeButton.setEnabled(capturedPhotos.size() >= 3 && capturedPhotos.size() <= MAX_PHOTOS && !analyzing);
        captureButton.setEnabled(capturedPhotos.size() < MAX_PHOTOS && !analyzing);
        galleryButton.setEnabled(capturedPhotos.size() < MAX_PHOTOS && !analyzing);
    }

    private void openGallery() {
        if (capturedPhotos.size() >= MAX_PHOTOS) return;
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(intent, "Выбери до " + (MAX_PHOTOS-capturedPhotos.size()) + " фотографий"), GALLERY_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != GALLERY_REQUEST || resultCode != RESULT_OK || data == null) return;
        ArrayList<Uri> selected = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) selected.add(data.getClipData().getItemAt(i).getUri());
        } else if (data.getData() != null) selected.add(data.getData());
        int added = 0;
        for (Uri uri : selected) {
            if (capturedPhotos.size() >= MAX_PHOTOS) break;
            try {
                File imported = new File(getCacheDir(), "gallery_face_" + System.currentTimeMillis() + "_" + added + ".jpg");
                try (InputStream input = getContentResolver().openInputStream(uri);
                     FileOutputStream output = new FileOutputStream(imported)) {
                    if (input == null) continue;
                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                }
                if (imported.length() > 0) {
                    capturedPhotos.add(imported);
                    added++;
                } else imported.delete();
            } catch (Exception e) {
                android.util.Log.e("NEUROFACE", "Gallery import failed", e);
            }
        }
        updatePhotoStatus("Добавлено из галереи: " + added);
    }

    private void capturePhoto() {
        if (imageCapture == null || analyzing || capturedPhotos.size() >= MAX_PHOTOS) return;
        File directory = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (directory == null) {
            status.setText(I18n.t(this, "Не удалось открыть хранилище фотографий"));
            return;
        }
        if (!directory.exists()) directory.mkdirs();
        File file = new File(directory,"face_" + System.currentTimeMillis() + ".jpg");
        ImageCapture.OutputFileOptions options = new ImageCapture.OutputFileOptions.Builder(file).build();
        captureButton.setEnabled(false);
        imageCapture.takePicture(options,cameraExecutor,new ImageCapture.OnImageSavedCallback() {
            @Override
            public void onImageSaved(@NonNull ImageCapture.OutputFileResults result) {
                capturedPhotos.add(file);
                runOnUiThread(() -> updatePhotoStatus("Фото сохранено"));
            }
            @Override
            public void onError(@NonNull ImageCaptureException exception) {
                runOnUiThread(() -> {
                    status.setText(I18n.t(FaceStudioActivity.this, "Ошибка фото: ") + exception.getMessage());
                    captureButton.setEnabled(true);
                });
            }
        });
    }

    private void analyzePhotos() {
        if (analyzing || capturedPhotos.size() < 3 || capturedPhotos.size() > MAX_PHOTOS) return;
        analyzing = true;
        updatePhotoStatus("Анализирую");
        status.setText(I18n.t(this, "Анализирую геометрию лица…"));
        cameraExecutor.execute(() -> {
            ArrayList<double[]> measurements = new ArrayList<>();
            int failed = 0;
            FaceLandmarker landmarker = null;
            try {
                BaseOptions base = BaseOptions.builder().setModelAssetPath("face_landmarker.task").build();
                FaceLandmarker.FaceLandmarkerOptions options = FaceLandmarker.FaceLandmarkerOptions.builder()
                        .setBaseOptions(base).setRunningMode(RunningMode.IMAGE).setNumFaces(1)
                        .setOutputFaceBlendshapes(true).setOutputFacialTransformationMatrixes(true).build();
                landmarker = FaceLandmarker.createFromOptions(this,options);
                for (File file : new ArrayList<>(capturedPhotos)) {
                    Bitmap bitmap = null;
                    try {
                        bitmap = decodeOriented(file);
                        if (bitmap == null) { failed++; continue; }
                        MPImage image = new BitmapImageBuilder(bitmap).build();
                        FaceLandmarkerResult result = landmarker.detect(image);
                        if (result.faceLandmarks().isEmpty()) { failed++; continue; }
                        List<NormalizedLandmark> p = result.faceLandmarks().get(0);
                        if (p.size() < 468) { failed++; continue; }
                        double fw = dist(p,234,454);
                        double fh = dist(p,10,152);
                        if (fw <= 0.0001 || fh <= 0.0001) { failed++; continue; }
                        measurements.add(measure(p,fw,fh));
                    } catch (Exception ex) { failed++; }
                    finally { if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle(); }
                }
            } catch (Exception ex) {
                final String message = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                if (landmarker != null) landmarker.close();
                runOnUiThread(() -> {
                    status.setText(I18n.t(this, "Ошибка анализа"));
                    report.setText(message);
                    analyzing = false;
                    updatePhotoStatus("Готово");
                });
                return;
            }
            if (landmarker != null) landmarker.close();
            if (measurements.isEmpty()) {
                runOnUiThread(() -> {
                    status.setText(I18n.t(this, "Лицо не распознано"));
                    report.setText(I18n.t(this, "Не удалось распознать лицо. Попробуй кадры анфас и в три четверти при хорошем освещении. Не используй групповые фотографии."));
                    analyzing = false;
                    updatePhotoStatus("Попробуй ещё раз");
                });
                return;
            }
            double[] avg = new double[NAMES.length];
            double[] variance = new double[NAMES.length];
            for (double[] m : measurements) for (int i=0;i<avg.length;i++) avg[i] += m[i];
            for (int i=0;i<avg.length;i++) avg[i] /= measurements.size();
            for (double[] m : measurements) for (int i=0;i<variance.length;i++) variance[i] += (m[i]-avg[i])*(m[i]-avg[i]);
            for (int i=0;i<variance.length;i++) variance[i] = Math.sqrt(variance[i]/measurements.size());
            String output = buildReport(avg,variance,measurements.size(),capturedPhotos.size(),failed);
            runOnUiThread(() -> {
                status.setText(I18n.t(this, "Профиль построен") + " · " + I18n.t(this, "Успешно распознано: ") + measurements.size() + "/" + capturedPhotos.size());
                report.setText(output);
                bridgeValues=avg;bridgeCount=capturedPhotos.size();
                analyzing = false;
                updatePhotoStatus("Анализ завершён");
            });
        });
    }

    private double[] measure(List<NormalizedLandmark> p,double fw,double fh) {
        double[] v = new double[NAMES.length];
        v[0] = fw/fh;
        v[1] = dist(p,127,356)/fw;
        v[2] = dist(p,172,397)/fw;
        v[3] = dist(p,168,2)/fh;
        v[4] = Math.abs(p.get(10).y()-((p.get(105).y()+p.get(334).y())/2.0))/fh;
        v[5] = dist(p,107,336)/fw;
        v[6] = dist(p,70,105)/fw;
        v[7] = dist(p,300,334)/fw;
        v[8] = dist(p,33,133)/fw;
        v[9] = dist(p,362,263)/fw;
        v[10] = verticalSpan(p,159,145)/fw;
        v[11] = verticalSpan(p,386,374)/fw;
        v[12] = dist(p,133,362)/fw;
        v[13] = p.size()> irisIndexLeft() ? dist(p,468,469)/fw : 0;
        v[14] = p.size()> irisIndexRight() ? dist(p,473,474)/fw : 0;
        v[15] = dist(p,168,6)/fw;
        v[16] = dist(p,98,327)/fw;
        v[17] = dist(p,6,2)/fh;
        v[18] = (p.get(1).z()-p.get(6).z())/fw;
        v[19] = dist(p,50,123)/fw;
        v[20] = dist(p,280,352)/fw;
        v[21] = Math.abs(p.get(50).y()-p.get(152).y())/fh;
        v[22] = Math.abs(p.get(280).y()-p.get(152).y())/fh;
        v[23] = dist(p,61,291)/fw;
        v[24] = verticalSpan(p,13,14)/fw;
        v[25] = dist(p,82,312)/fw;
        v[26] = dist(p,87,317)/fw;
        v[27] = dist(p,172,397)/fw;
        v[28] = dist(p, chinLeft(), chinRight())/fw;
        v[29] = Math.abs(p.get(152).y()-p.get(17).y())/fh;
        v[30] = (p.get(152).z()-p.get(1).z())/fw;
        v[31] = Math.abs(v[8]-v[9]);
        v[32] = Math.abs(v[6]-v[7]);
        v[33] = Math.abs(v[19]-v[20]);
        v[34] = (p.get(263).y()-p.get(33).y())/fw;
        v[35] = (p.get(291).y()-p.get(61).y())/fw;
        v[36] = (p.get(397).y()-p.get(172).y())/fw;
        v[37] = (p.get(1).z()-p.get(168).z())/fw;
        v[38] = (p.get(9).z()-p.get(168).z())/fw;
        v[39] = (p.get(152).z()-p.get(168).z())/fw;
        return v;
    }

    private int irisIndexLeft() { return 469; }
    private int irisIndexRight() { return 474; }
    private int chinLeft() { return 150; }
    private int chinRight() { return 379; }

    private String buildReport(double[] avg,double[] sd,int accepted,int total,int failed) {
        StringBuilder sb = new StringBuilder();
        sb.append(I18n.t(this, "ПОЛНЫЙ ГЕОМЕТРИЧЕСКИЙ ПРОФИЛЬ ЛИЦА")).append("\n");
        sb.append(I18n.t(this, "Успешно распознано: ")).append(accepted).append(I18n.t(this, " из ")).append(total).append(" ").append(I18n.t(this, "кадров")).append("\n");
        sb.append(I18n.t(this, "Измерено характеристик: ")).append(NAMES.length).append("\n\n");
        for (int g=0;g<GROUPS.length;g++) {
            sb.append("◆ ").append(I18n.t(this, GROUPS[g])).append("\n");
            for (int i=GROUP_RANGES[g][0];i<GROUP_RANGES[g][1];i++) {
                sb.append("• ").append(I18n.t(this, NAMES[i])).append(": ")
                  .append(String.format(Locale.US,"%.4f",avg[i]));
                if (sd[i] > 0.025) sb.append("  (").append(I18n.t(this, "разброс ракурсов: ")).append(String.format(Locale.US,"%.3f",sd[i])).append(")");
                sb.append("\n");
            }
            sb.append("\n");
        }
        sb.append(I18n.t(this, "КАК ИСПОЛЬЗОВАТЬ В inZOI")).append("\n");
        sb.append(I18n.t(this, "1. Начни с формы головы и общей ширины/высоты.")).append("\n");
        sb.append(I18n.t(this, "2. Перейди к лбу, бровям и глазам.")).append("\n");
        sb.append(I18n.t(this, "3. Настрой нос, скулы, щёки и рот.")).append("\n");
        sb.append(I18n.t(this, "4. Заверши челюстью, подбородком и деталями.")).append("\n\n");
        sb.append(I18n.t(this, "ТОЧНОСТЬ И ОГРАНИЧЕНИЯ")).append("\n");
        sb.append(I18n.t(this, "Это геометрические отношения по 3D-ориентирам MediaPipe, а не значения игровых ползунков. Нельзя напрямую подставлять эти числа в inZOI: для этого требуется отдельная калибровка каждого ползунка на игровом персонаже. Профиль помогает воспроизводить пропорции, но не гарантирует точное совпадение.")).append("\n");
        sb.append(I18n.t(this, "Фотографии с разных ракурсов дают разный масштаб и перспективу. Если разброс велик, пересними кадры при одинаковом расстоянии и мягком освещении.")).append("\n");
        if (failed > 0) sb.append("\n").append(I18n.t(this, "Не обработано кадров: ")).append(failed);
        return sb.toString();
    }

    private double verticalSpan(List<NormalizedLandmark> p,int a,int b) {
        return Math.abs(p.get(a).y()-p.get(b).y());
    }

    private Bitmap decodeOriented(File file) throws IOException {
        Bitmap bitmap = BitmapFactory.decodeFile(file.getAbsolutePath());
        if (bitmap == null) return null;
        ExifInterface exif = new ExifInterface(file.getAbsolutePath());
        int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL);
        int degrees = 0;
        if (orientation == ExifInterface.ORIENTATION_ROTATE_90) degrees = 90;
        else if (orientation == ExifInterface.ORIENTATION_ROTATE_180) degrees = 180;
        else if (orientation == ExifInterface.ORIENTATION_ROTATE_270) degrees = 270;
        if (degrees == 0) return bitmap;
        Matrix matrix = new Matrix();
        matrix.postRotate(degrees);
        Bitmap rotated = Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),matrix,true);
        bitmap.recycle();
        return rotated;
    }

    private static double dist(List<NormalizedLandmark> p,int a,int b) {
        double dx = p.get(a).x()-p.get(b).x();
        double dy = p.get(a).y()-p.get(b).y();
        return Math.sqrt(dx*dx+dy*dy);
    }

    @Override
    protected void onDestroy() {
        if (cameraExecutor != null) cameraExecutor.shutdown();
        super.onDestroy();
    }
}