package com.neuroface.app;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.util.Size;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cameraExecutor = Executors.newSingleThreadExecutor();
        networkExecutor = Executors.newSingleThreadExecutor();
        buildUi();
        if (hasCameraPermission()) initializeLandmarker();
        else ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(18, 18, 18, 18);
        root.setBackgroundColor(Color.rgb(12, 16, 27));

        TextView title = new TextView(this);
        title.setText("NEUROFACE");
        title.setTextColor(Color.WHITE);
        title.setTextSize(27);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 8, 0, 12);
        root.addView(title, new LinearLayout.LayoutParams(-1, -2));

        previewView = new PreviewView(this);
        previewView.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        root.addView(previewView, new LinearLayout.LayoutParams(-1, 0, 1));

        ipInput = new EditText(this);
        ipInput.setSingleLine(true);
        ipInput.setText("192.168.0.36");
        ipInput.setHint("IP компьютера");
        ipInput.setTextColor(Color.WHITE);
        ipInput.setHintTextColor(Color.LTGRAY);
        ipInput.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.CYAN));
        root.addView(ipInput, new LinearLayout.LayoutParams(-1, -2));

        portInput = new EditText(this);
        portInput.setSingleLine(true);
        portInput.setInputType(2);
        portInput.setText("11111");
        portInput.setHint("UDP-порт");
        portInput.setTextColor(Color.WHITE);
        portInput.setHintTextColor(Color.LTGRAY);
        portInput.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.CYAN));
        root.addView(portInput, new LinearLayout.LayoutParams(-1, -2));

        startButton = new Button(this);
        startButton.setText("НАЧАТЬ ОТСЛЕЖИВАНИЕ");
        startButton.setOnClickListener(v -> toggleStreaming());
        root.addView(startButton, new LinearLayout.LayoutParams(-1, -2));

        status = new TextView(this);
        status.setText("Инициализация камеры…");
        status.setTextColor(Color.CYAN);
        status.setTextSize(14);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, 10, 0, 4);
        root.addView(status, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);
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
            status.setText("Нужен доступ к фронтальной камере");
        }
    }

    private void initializeLandmarker() {
        cameraExecutor.execute(() -> {
            try {
                BaseOptions baseOptions = BaseOptions.builder().setModelAssetPath(MODEL).build();
                FaceLandmarker.FaceLandmarkerOptions options = FaceLandmarker.FaceLandmarkerOptions.builder()
                        .setBaseOptions(baseOptions)
                        .setRunningMode(RunningMode.LIVE_STREAM)
                        .setNumFaces(1)
                        .setOutputFaceBlendshapes(true)
                        .setOutputFacialTransformationMatrixes(true)
                        .setResultListener(this::onFaceResult)
                        .setErrorListener(error -> runOnUiThread(() -> status.setText("Ошибка модели: " + error.getMessage())))
                        .build();
                landmarker = FaceLandmarker.createFromOptions(this, options);
                runOnUiThread(() -> {
                    status.setText("Камера готова. Укажи IP компьютера.");
                    bindCamera();
                });
            } catch (Exception e) {
                runOnUiThread(() -> status.setText("Ошибка запуска: " + e.getMessage()));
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

                ImageAnalysis analysis = new ImageAnalysis.Builder()
                        .setTargetResolution(new Size(640, 480))
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .build();
                analysis.setAnalyzer(cameraExecutor, this::analyzeFrame);

                provider.unbindAll();
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis);
            } catch (Exception e) {
                status.setText("Ошибка камеры: " + e.getMessage());
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void analyzeFrame(ImageProxy image) {
        try {
            if (landmarker == null) return;
            long timestamp = System.currentTimeMillis();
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
            runOnUiThread(() -> status.setText("Ошибка кадра: " + e.getMessage()));
        } finally {
            image.close();
        }
    }

    private void onFaceResult(FaceLandmarkerResult result, MPImage input) {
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
                status.setText("Введи IP компьютера");
                return;
            }
            try {
                int parsedPort = Integer.parseInt(port);
                if (parsedPort < 1 || parsedPort > 65535) throw new NumberFormatException();
                targetPort = parsedPort;
            } catch (Exception e) {
                status.setText("Неверный UDP-порт");
                return;
            }
            targetIp = ip;
            streaming = true;
            startButton.setText("ОСТАНОВИТЬ");
            status.setText("Отправка данных на " + targetIp + ":" + targetPort);
        } else {
            streaming = false;
            startButton.setText("НАЧАТЬ ОТСЛЕЖИВАНИЕ");
            status.setText("Отслеживание остановлено");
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
                runOnUiThread(() -> status.setText("Сеть: " + e.getMessage()));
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