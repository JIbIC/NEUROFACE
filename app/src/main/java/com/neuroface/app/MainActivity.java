package com.neuroface.app;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.ImageProcessingOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private static final int CAMERA_PERMISSION = 41;
    private static final String MODEL = "face_landmarker.task";

    private PreviewView previewView;
    private FaceLandmarkOverlay landmarkOverlay;
    private EditText ipInput, portInput;
    private TextView status;
    private Button startButton;
    private FaceLandmarker landmarker;
    private ExecutorService cameraExecutor;
    private ExecutorService networkExecutor;
    private volatile boolean streaming = false;
    private volatile String targetIp = "192.168.0.36";
    private volatile int targetPort = 11111;
    private long lastTimestamp = 0;
    private String activeQuality = "high";
    private volatile int desiredFps = 30;
    private long lastProcessedFrameTime = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(getWindow(), true);
        getWindow().setStatusBarColor(Color.rgb(12, 16, 27));
        getWindow().setNavigationBarColor(Color.rgb(12, 16, 27));
        if (android.os.Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(false);
        cameraExecutor = Executors.newSingleThreadExecutor();
        networkExecutor = Executors.newSingleThreadExecutor();
        android.content.SharedPreferences prefs = getSharedPreferences("settings", MODE_PRIVATE);
        targetIp = prefs.getString("ip", "192.168.0.36");
        targetPort = prefs.getInt("port", 11111);
        buildUi();
        if (hasCameraPermission()) initializeLandmarker();
        else ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION);
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setPadding(dp(18), dp(14), dp(18), dp(20));
        root.setBackgroundColor(Color.rgb(12, 16, 27));

        TextView title = new TextView(this);
        title.setText(I18n.t(this, "inZOI FACE STUDIO"));
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(2), 0, dp(12));
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        TextView subtitle = new TextView(this);
        subtitle.setText(I18n.t(this, "НЕОФИЦИАЛЬНЫЙ ИНСТРУМЕНТ ДЛЯ ТВОЕГО ZOI"));
        subtitle.setTextColor(Color.rgb(130, 155, 180));
        subtitle.setTextSize(10);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, 0, 0, dp(12));
        root.addView(subtitle, new LinearLayout.LayoutParams(-1, -2));

        Button languageButton = new Button(this);
        languageButton.setText(I18n.t(this, "НАСТРОЙКИ"));
        languageButton.setAllCaps(false);
        languageButton.setTextSize(11);
        languageButton.setOnClickListener(v -> startActivity(new android.content.Intent(this, SettingsActivity.class)));
        LinearLayout.LayoutParams languageParams = new LinearLayout.LayoutParams(-1, dp(40));
        languageParams.bottomMargin = dp(8);
        root.addView(languageButton, languageParams);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tabsParams = new LinearLayout.LayoutParams(-1, dp(48));
        tabsParams.bottomMargin = dp(14);
        Button trackingTab = new Button(this);
        trackingTab.setText(I18n.t(this, "ОТСЛЕЖИВАНИЕ ЛИЦА"));
        trackingTab.setAllCaps(false);
        trackingTab.setTextSize(11);
        trackingTab.setTextColor(Color.WHITE);
        trackingTab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(139, 76, 255)));
        tabs.addView(trackingTab, new LinearLayout.LayoutParams(0, -1, 1f));
        Button zoiTab = new Button(this);
        zoiTab.setText(I18n.t(this, "СОЗДАТЬ СВОЙ ZOI"));
        zoiTab.setAllCaps(false);
        zoiTab.setTextSize(11);
        zoiTab.setTextColor(Color.WHITE);
        zoiTab.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(39, 49, 67)));
        LinearLayout.LayoutParams zoiTabParams = new LinearLayout.LayoutParams(0, -1, 1f);
        zoiTabParams.leftMargin = dp(8);
        tabs.addView(zoiTab, zoiTabParams);
        zoiTab.setOnClickListener(v -> startActivity(new android.content.Intent(this, FaceStudioActivity.class)));
        root.addView(tabs, tabsParams);

        TextView connectionLabel = new TextView(this);
        connectionLabel.setText(I18n.t(this, "ПОДКЛЮЧЕНИЕ К ПК"));
        connectionLabel.setTextColor(Color.rgb(130, 155, 180));
        connectionLabel.setTextSize(11);
        connectionLabel.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(-1, -2);
        labelParams.bottomMargin = dp(4);
        connectionLabel.setVisibility(View.GONE);
        root.addView(connectionLabel, labelParams);

        LinearLayout connectionRow = new LinearLayout(this);
        connectionRow.setOrientation(LinearLayout.HORIZONTAL);
        connectionRow.setGravity(Gravity.CENTER_VERTICAL);

        ipInput = new EditText(this);
        ipInput.setSingleLine(true);
        ipInput.setText(getSharedPreferences("settings", MODE_PRIVATE).getString("ip", "192.168.0.36"));
        ipInput.setHint(I18n.t(this, "IP компьютера"));
        ipInput.setTextColor(Color.WHITE);
        ipInput.setHintTextColor(Color.LTGRAY);
        ipInput.setTextSize(14);
        ipInput.setPadding(dp(12), 0, dp(8), 0);
        ipInput.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(190, 135, 255)));
        LinearLayout.LayoutParams ipParams = new LinearLayout.LayoutParams(0, dp(52), 1f);
        ipParams.rightMargin = dp(10);
        connectionRow.addView(ipInput, ipParams);

        portInput = new EditText(this);
        portInput.setSingleLine(true);
        portInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        portInput.setText(String.valueOf(getSharedPreferences("settings", MODE_PRIVATE).getInt("port", 11111)));
        portInput.setHint(I18n.t(this, "Порт"));
        portInput.setTextColor(Color.WHITE);
        portInput.setHintTextColor(Color.LTGRAY);
        portInput.setTextSize(14);
        portInput.setPadding(dp(12), 0, dp(8), 0);
        portInput.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.CYAN));
        connectionRow.addView(portInput, new LinearLayout.LayoutParams(dp(104), dp(52)));
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.bottomMargin = dp(10);
        connectionRow.setVisibility(View.GONE);
        root.addView(connectionRow, rowParams);

        FrameLayout cameraFrame = new FrameLayout(this);
        previewView = new PreviewView(this);
        previewView.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        previewView.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        cameraFrame.addView(previewView, new FrameLayout.LayoutParams(-1, -1));
        landmarkOverlay = new FaceLandmarkOverlay(this);
        cameraFrame.addView(landmarkOverlay, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(-1, 0, 1f);
        previewParams.bottomMargin = dp(10);
        root.addView(cameraFrame, previewParams);

        startButton = new Button(this);
        startButton.setText(I18n.t(this, "НАЧАТЬ ОТСЛЕЖИВАНИЕ"));
        startButton.setAllCaps(false);
        startButton.setTextSize(15);
        startButton.setOnClickListener(v -> toggleStreaming());
        root.addView(startButton, new LinearLayout.LayoutParams(-1, dp(52)));

        status = new TextView(this);
        status.setText(I18n.t(this, "Инициализация камеры…"));
        status.setTextColor(Color.CYAN);
        status.setTextSize(12);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, dp(7), 0, 0);
        root.addView(status, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);
    }
    @Override
    protected void onResume() {
        super.onResume();
        if (ipInput != null) {
            android.content.SharedPreferences prefs = getSharedPreferences("settings", MODE_PRIVATE);
            ipInput.setText(prefs.getString("ip", "192.168.0.36"));
            portInput.setText(String.valueOf(prefs.getInt("port", 11111)));
            if (landmarker != null && previewView != null) {
                String requestedQuality = prefs.getString("quality", "high");
                if (!requestedQuality.equals(activeQuality)) {
                    landmarker.close();
                    landmarker = null;
                    initializeLandmarker();
                } else {
                    bindCamera();
                }
            }
        }
    }

    private boolean hasCameraPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            initializeLandmarker();
        } else {
            status.setText(I18n.t(this, "Нужен доступ к фронтальной камере"));
        }
    }

    private void initializeLandmarker() {
        cameraExecutor.execute(() -> {
            try {
                BaseOptions baseOptions = BaseOptions.builder().setModelAssetPath(MODEL).build();
                String quality = getSharedPreferences("settings", MODE_PRIVATE).getString("quality", "high");
                activeQuality = quality;
                float confidence = "low".equals(quality) ? 0.45f : ("balanced".equals(quality) ? 0.60f : 0.75f);
                FaceLandmarker.FaceLandmarkerOptions options = FaceLandmarker.FaceLandmarkerOptions.builder()
                        .setBaseOptions(baseOptions)
                        .setMinFaceDetectionConfidence(confidence)
                        .setMinFacePresenceConfidence(confidence)
                        .setMinTrackingConfidence(confidence)
                        .setRunningMode(RunningMode.LIVE_STREAM)
                        .setNumFaces(1)
                        .setOutputFaceBlendshapes(true)
                        .setOutputFacialTransformationMatrixes(true)
                        .setResultListener(this::onFaceResult)
                        .setErrorListener(error -> runOnUiThread(() -> status.setText(I18n.t(this, "Ошибка модели: ") + error.getMessage())))
                        .build();
                landmarker = FaceLandmarker.createFromOptions(this, options);
                runOnUiThread(() -> {
                    status.setText(I18n.t(this, "Камера готова. Укажи IP компьютера."));
                    bindCamera();
                });
            } catch (Exception e) {
                runOnUiThread(() -> status.setText(I18n.t(this, "Ошибка запуска: ") + e.getMessage()));
            }
        });
    }

    private void bindCamera() {
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(this);
        future.addListener(() -> {
            try {
                ProcessCameraProvider provider = future.get();
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(previewView.getSurfaceProvider());

                android.content.SharedPreferences prefs = getSharedPreferences("settings", MODE_PRIVATE);
                desiredFps = prefs.getInt("fps", 30);
                String[] dims = prefs.getString("resolution", "640x480").split("x");
                int width = 640, height = 480;
                try { width = Integer.parseInt(dims[0]); height = Integer.parseInt(dims[1]); } catch (Exception ignored) {}
                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setTargetResolution(new Size(width, height))
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .build();
                analysis.setAnalyzer(cameraExecutor, this::analyzeFrame);

                provider.unbindAll();
                String camera = prefs.getString("camera", "front");
                CameraSelector selector = "back".equals(camera) ? CameraSelector.DEFAULT_BACK_CAMERA : CameraSelector.DEFAULT_FRONT_CAMERA;
                provider.bindToLifecycle(this, selector, preview, analysis);
            } catch (Exception e) {
                status.setText(I18n.t(this, "Ошибка камеры: ") + e.getMessage());
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void analyzeFrame(ImageProxy image) {
        try {
            if (landmarker == null) return;
            long now = System.currentTimeMillis();
            long frameInterval = 1000L / Math.max(1, desiredFps);
            if (now - lastProcessedFrameTime < frameInterval) return;
            lastProcessedFrameTime = now;
            long timestamp = now;
            if (timestamp <= lastTimestamp) timestamp = lastTimestamp + 1;
            lastTimestamp = timestamp;

            // CameraX delivers a single RGBA_8888 plane. MediaPipe FaceLandmarker
            // accepts ARGB_8888 bitmaps, so copy the frame into a Bitmap first.
            Bitmap bitmap = Bitmap.createBitmap(image.getWidth(), image.getHeight(), Bitmap.Config.ARGB_8888);
            bitmap.copyPixelsFromBuffer(image.getPlanes()[0].getBuffer());
            MPImage mpImage = new BitmapImageBuilder(bitmap).build();
            ImageProcessingOptions processingOptions = ImageProcessingOptions.builder()
                    .setRotationDegrees(image.getImageInfo().getRotationDegrees())
                    .build();
            landmarker.detectAsync(mpImage, processingOptions, timestamp);
        } catch (Exception e) {
            runOnUiThread(() -> status.setText(I18n.t(this, "Ошибка кадра: ") + e.getMessage()));
        } finally {
            image.close();
        }
    }

    private void onFaceResult(FaceLandmarkerResult result, MPImage input) {
        boolean show = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("show_points", true);
        if (result.faceLandmarks() != null && !result.faceLandmarks().isEmpty()) landmarkOverlay.setLandmarks(result.faceLandmarks().get(0), show);
        else landmarkOverlay.clear();
        if (!streaming) return;
        try {
            JSONObject packet = new JSONObject();
            packet.put("type", "NEUROFACE");
            packet.put("timestamp", result.timestampMs());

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

            sendUdp(packet.toString());
        } catch (Exception ignored) {}
    }

    private void toggleStreaming() {
        if (!streaming) {
            String ip = ipInput.getText().toString().trim();
            String port = portInput.getText().toString().trim();
            if (ip.isEmpty()) {
                status.setText(I18n.t(this, "Введи IP компьютера"));
                return;
            }
            try {
                int parsedPort = Integer.parseInt(port);
                if (parsedPort < 1 || parsedPort > 65535) throw new NumberFormatException();
                targetPort = parsedPort;
            } catch (Exception e) {
                status.setText(I18n.t(this, "Неверный UDP-порт"));
                return;
            }
            targetIp = ip;
            getSharedPreferences("settings", MODE_PRIVATE).edit().putString("ip", ip).putInt("port", targetPort).apply();
            streaming = true;
            startButton.setText(I18n.t(this, "ОСТАНОВИТЬ"));
            status.setText(I18n.t(this, "Отправка данных на ") + targetIp + ":" + targetPort);
        } else {
            streaming = false;
            startButton.setText(I18n.t(this, "НАЧАТЬ ОТСЛЕЖИВАНИЕ"));
            status.setText(I18n.t(this, "Отслеживание остановлено"));
        }
    }

    private void sendUdp(String data) {
        networkExecutor.execute(() -> {
            try (DatagramSocket socket = new DatagramSocket()) {
                byte[] bytes = data.getBytes(java.nio.charset.StandardCharsets.UTF_8);
                InetAddress address = InetAddress.getByName(targetIp);
                DatagramPacket packet = new DatagramPacket(bytes, bytes.length, address, targetPort);
                socket.send(packet);
            } catch (Exception e) {
                runOnUiThread(() -> status.setText(I18n.t(this, "Сеть: ") + e.getMessage()));
            }
        });
    }

    @Override
    protected void onDestroy() {
        streaming = false;
        if (landmarker != null) landmarker.close();
        if (cameraExecutor != null) cameraExecutor.shutdown();
        if (networkExecutor != null) networkExecutor.shutdown();
        super.onDestroy();
    }
}