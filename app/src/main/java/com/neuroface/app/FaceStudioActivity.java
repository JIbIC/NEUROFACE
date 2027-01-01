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
    private PreviewView previewView;
    private TextView status;
    private TextView report;
    private Button captureButton;
    private Button analyzeButton;
    private ImageCapture imageCapture;
    private ExecutorService cameraExecutor;
    private final ArrayList<File> capturedPhotos = new ArrayList<>();
    private volatile boolean analyzing = false;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), true);
        getWindow().setStatusBarColor(android.graphics.Color.rgb(12,16,27));
        getWindow().setNavigationBarColor(android.graphics.Color.rgb(12,16,27));
        cameraExecutor = Executors.newSingleThreadExecutor();
        buildUi();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            bindCamera();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION);
        }
    }

    private int dp(float v) {
        return (int)(v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(16),dp(16),dp(16),dp(12));
        root.setBackgroundColor(android.graphics.Color.rgb(12,16,27));

        TextView title = new TextView(this);
        title.setText("СОЗДАТЬ СВОЕГО ZOI");
        title.setTextColor(android.graphics.Color.WHITE);
        title.setTextSize(24);
        title.setTypeface(null,android.graphics.Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("АНАЛИЗ ФОТО ДЛЯ НАСТРОЙКИ ПЕРСОНАЖА В inZOI");
        subtitle.setTextColor(android.graphics.Color.rgb(130,155,180));
        subtitle.setTextSize(10);
        subtitle.setPadding(0,dp(3),0,dp(8));
        root.addView(subtitle);

        TextView guide = new TextView(this);
        guide.setText("Сделай 3–6 кадров анфас. Держи голову прямо, смотри в объектив, используй ровное освещение. Без очков, фильтров и сильных теней.");
        guide.setTextColor(android.graphics.Color.rgb(170,190,210));
        guide.setTextSize(12);
        guide.setPadding(0,dp(3),0,dp(7));
        root.addView(guide);

        previewView = new PreviewView(this);
        previewView.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        previewView.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        root.addView(previewView,new LinearLayout.LayoutParams(-1,0,1.15f));

        captureButton = new Button(this);
        captureButton.setText("СДЕЛАТЬ ФОТО");
        captureButton.setAllCaps(false);
        captureButton.setOnClickListener(v -> capturePhoto());
        LinearLayout.LayoutParams captureParams = new LinearLayout.LayoutParams(-1,dp(48));
        captureParams.topMargin = dp(6);
        root.addView(captureButton,captureParams);

        Button galleryButton = new Button(this);
        galleryButton.setText("ЗАГРУЗИТЬ ИЗ ГАЛЕРЕИ");
        galleryButton.setAllCaps(false);
        galleryButton.setOnClickListener(v -> openGallery());
        LinearLayout.LayoutParams galleryParams = new LinearLayout.LayoutParams(-1,dp(46));
        galleryParams.topMargin = dp(4);
        root.addView(galleryButton,galleryParams);

        status = new TextView(this);
        status.setText("Камера запускается…");
        status.setTextColor(android.graphics.Color.CYAN);
        status.setTextSize(12);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0,dp(5),0,dp(5));
        root.addView(status);

        analyzeButton = new Button(this);
        analyzeButton.setText("АНАЛИЗИРОВАТЬ МОИ ФОТО");
        analyzeButton.setAllCaps(false);
        analyzeButton.setEnabled(false);
        analyzeButton.setOnClickListener(v -> analyzePhotos());
        root.addView(analyzeButton,new LinearLayout.LayoutParams(-1,dp(48)));

        report = new TextView(this);
        report.setText("Сначала сделай несколько фотографий.");
        report.setTextColor(android.graphics.Color.WHITE);
        report.setTextSize(13);
        report.setPadding(0,dp(8),0,dp(8));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(report);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,0.8f));
        setContentView(root);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if (requestCode == CAMERA_PERMISSION && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) bindCamera();
        else status.setText("Для Face Studio нужен доступ к камере");
    }

    private void bindCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ProcessCameraProvider provider = future.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());
                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setTargetResolution(new Size(1280,720))
                        .build();
                if (previewView.getDisplay() != null) imageCapture.setTargetRotation(previewView.getDisplay().getRotation());
                provider.unbindAll();
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, preview, imageCapture);
                status.setText("Готово · фотографий: 0");
            } catch (Exception e) {
                status.setText("Ошибка камеры: " + e.getMessage());
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(Intent.createChooser(intent, "Выбери фотографии лица"), GALLERY_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != GALLERY_REQUEST || resultCode != RESULT_OK || data == null) return;
        ArrayList<Uri> selected = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) selected.add(data.getClipData().getItemAt(i).getUri());
        } else if (data.getData() != null) {
            selected.add(data.getData());
        }
        int added = 0;
        for (Uri uri : selected) {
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
                android.util.Log.e("NEUROFACE", "Не удалось импортировать фото: " + uri, e);
            }
        }
        status.setText("Добавлено из галереи: " + added + " · всего фото: " + capturedPhotos.size());
        analyzeButton.setEnabled(capturedPhotos.size() >= 2);
    }

    private void capturePhoto() {
        if (imageCapture == null || analyzing) return;
        File directory = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (directory == null) {
            status.setText("Не удалось открыть хранилище фотографий");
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
                runOnUiThread(() -> {
                    status.setText("Сохранено фото: " + capturedPhotos.size() + " · сделай ещё несколько");
                    analyzeButton.setEnabled(capturedPhotos.size() >= 2);
                    captureButton.setEnabled(true);
                });
            }
            @Override
            public void onError(@NonNull ImageCaptureException exception) {
                runOnUiThread(() -> {
                    status.setText("Ошибка фото: " + exception.getMessage());
                    captureButton.setEnabled(true);
                });
            }
        });
    }

    private void analyzePhotos() {
        if (analyzing || capturedPhotos.size() < 2) return;
        analyzing = true;
        captureButton.setEnabled(false);
        analyzeButton.setEnabled(false);
        status.setText("Анализирую " + capturedPhotos.size() + " фотографий…");
        cameraExecutor.execute(() -> {
            ArrayList<double[]> measurements = new ArrayList<>();
            int failed = 0;
            FaceLandmarker landmarker = null;
            try {
                BaseOptions base = BaseOptions.builder().setModelAssetPath("face_landmarker.task").build();
                FaceLandmarker.FaceLandmarkerOptions options = FaceLandmarker.FaceLandmarkerOptions.builder()
                        .setBaseOptions(base).setRunningMode(RunningMode.IMAGE).setNumFaces(1).build();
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
                        double faceWidth = dist(p,234,454);
                        double faceHeight = dist(p,10,152);
                        if (faceWidth <= 0 || faceHeight <= 0) { failed++; continue; }
                        double leftEye = dist(p,33,133);
                        double rightEye = dist(p,362,263);
                        measurements.add(new double[] {
                            faceWidth/faceHeight,
                            dist(p,172,397)/faceWidth,
                            (leftEye+rightEye)/(2.0*faceWidth),
                            dist(p,133,362)/faceWidth,
                            dist(p,98,327)/faceWidth,
                            dist(p,6,1)/faceHeight,
                            dist(p,61,291)/faceWidth,
                            Math.abs(p.get(152).y()-p.get(14).y())/faceHeight
                        });
                    } catch (Exception ex) { failed++; }
                    finally { if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle(); }
                }
            } catch (Exception ex) {
                final String message = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                if (landmarker != null) landmarker.close();
                runOnUiThread(() -> {
                    status.setText("Ошибка анализа");
                    report.setText(message);
                    captureButton.setEnabled(true);
                    analyzeButton.setEnabled(!capturedPhotos.isEmpty());
                    analyzing = false;
                });
                return;
            }
            if (landmarker != null) landmarker.close();
            if (measurements.isEmpty()) {
                runOnUiThread(() -> {
                    status.setText("Лицо не распознано");
                    report.setText("Не удалось распознать лицо. Попробуй сделать кадры анфас при хорошем освещении, чтобы лицо целиком помещалось в рамку.");
                    captureButton.setEnabled(true);
                    analyzeButton.setEnabled(capturedPhotos.size() >= 2);
                    analyzing = false;
                });
                return;
            }
            double[] avg = new double[8];
            for (double[] m : measurements) for (int i=0;i<avg.length;i++) avg[i] += m[i];
            for (int i=0;i<avg.length;i++) avg[i] /= measurements.size();
            StringBuilder sb = new StringBuilder();
            sb.append("ТВОЙ ПРОФИЛЬ ЛИЦА\n");
            sb.append("Распознано кадров: ").append(measurements.size()).append(" из ").append(capturedPhotos.size()).append("\n\n");
            sb.append("ЦЕЛЕВЫЕ ПРОПОРЦИИ\n");
            sb.append(String.format(Locale.US,"Ширина лица / высота: %.3f\n",avg[0]));
            sb.append(String.format(Locale.US,"Ширина челюсти / ширина лица: %.3f\n",avg[1]));
            sb.append(String.format(Locale.US,"Ширина глаза / ширина лица: %.3f\n",avg[2]));
            sb.append(String.format(Locale.US,"Расстояние между глазами / ширина лица: %.3f\n",avg[3]));
            sb.append(String.format(Locale.US,"Ширина носа / ширина лица: %.3f\n",avg[4]));
            sb.append(String.format(Locale.US,"Длина носа / высота лица: %.3f\n",avg[5]));
            sb.append(String.format(Locale.US,"Ширина рта / ширина лица: %.3f\n",avg[6]));
            sb.append(String.format(Locale.US,"Высота подбородка / высота лица: %.3f\n",avg[7]));
            sb.append("\nКАК ПЕРЕНЕСТИ В inZOI\n");
            sb.append("• Выбери пресет с наиболее похожей общей формой лица.\n");
            sb.append("• В Face → Basic Edit настрой общие контуры и расположение черт.\n");
            sb.append("• В Detailed Edit уточни глаза, нос, губы, челюсть и подбородок.\n");
            sb.append("• Сверяй пропорции своего лица с Zoi при одинаковом ракурсе.\n");
            sb.append("\nВАЖНО: эти числа описывают пропорции твоих фотографий, а не значения игровых ползунков. Для точных игровых значений нужна отдельная калибровка каждого узла редактора inZOI.\n");
            if (failed > 0) sb.append("\nНе удалось обработать кадров: ").append(failed);
            final String output = sb.toString();
            runOnUiThread(() -> {
                status.setText("Анализ готов · обработано " + measurements.size() + " фото");
                report.setText(output);
                captureButton.setEnabled(true);
                analyzeButton.setEnabled(true);
                analyzing = false;
            });
        });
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
