package com.neuroface.app;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarker;
import com.google.mediapipe.tasks.vision.facelandmarker.FaceLandmarkerResult;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class FaceStudioActivity extends AppCompatActivity {
    private static final int PICK_PHOTOS = 510;
    private TextView status;
    private TextView report;
    private Button analyzeButton;
    private final ArrayList<Uri> selectedPhotos = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(android.graphics.Color.rgb(12,16,27));
        getWindow().setNavigationBarColor(android.graphics.Color.rgb(12,16,27));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(12), dp(18), dp(18));
        root.setBackgroundColor(android.graphics.Color.rgb(12,16,27));

        TextView title = new TextView(this);
        title.setText("FACE STUDIO");
        title.setTextColor(android.graphics.Color.WHITE);
        title.setTextSize(25);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Профиль пропорций лица для редактора inZOI");
        subtitle.setTextColor(android.graphics.Color.rgb(145,165,190));
        subtitle.setTextSize(13);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(-1,-2);
        subParams.bottomMargin = dp(14);
        root.addView(subtitle, subParams);

        TextView guide = new TextView(this);
        guide.setText("Добавь 3–6 чётких фотографий анфас: без фильтров, очков и сильных теней. Смотри прямо в камеру, держи нейтральное выражение. Несколько кадров помогут усреднить измерения.");
        guide.setTextColor(android.graphics.Color.WHITE);
        guide.setTextSize(14);
        guide.setPadding(dp(12),dp(12),dp(12),dp(12));
        guide.setBackgroundColor(android.graphics.Color.rgb(24,34,51));
        LinearLayout.LayoutParams guideParams = new LinearLayout.LayoutParams(-1,-2);
        guideParams.bottomMargin = dp(12);
        root.addView(guide, guideParams);

        Button addButton = new Button(this);
        addButton.setText("ДОБАВИТЬ ФОТОГРАФИИ");
        addButton.setAllCaps(false);
        addButton.setOnClickListener(v -> pickPhotos());
        root.addView(addButton, new LinearLayout.LayoutParams(-1,dp(50)));

        status = new TextView(this);
        status.setText("Фотографии ещё не выбраны");
        status.setTextColor(android.graphics.Color.CYAN);
        status.setTextSize(13);
        status.setPadding(0,dp(10),0,dp(10));
        root.addView(status);

        analyzeButton = new Button(this);
        analyzeButton.setText("АНАЛИЗИРОВАТЬ ЛИЦО");
        analyzeButton.setAllCaps(false);
        analyzeButton.setEnabled(false);
        analyzeButton.setOnClickListener(v -> analyzePhotos());
        root.addView(analyzeButton, new LinearLayout.LayoutParams(-1,dp(50)));

        report = new TextView(this);
        report.setTextColor(android.graphics.Color.WHITE);
        report.setTextSize(14);
        report.setText("Здесь появится отчёт с измеренными пропорциями и подсказками для настройки Zoi.");
        report.setPadding(0,dp(14),0,dp(10));

        ScrollView scroll = new ScrollView(this);
        scroll.addView(report);
        root.addView(scroll, new LinearLayout.LayoutParams(-1,0,1f));
        setContentView(root);
    }

    private int dp(float v) {
        return (int)(v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void pickPhotos() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, PICK_PHOTOS);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if (requestCode != PICK_PHOTOS || resultCode != RESULT_OK || data == null) return;
        selectedPhotos.clear();
        if (data.getClipData() != null) {
            for (int i=0;i<data.getClipData().getItemCount();i++) {
                Uri uri = data.getClipData().getItemAt(i).getUri();
                if (uri != null) selectedPhotos.add(uri);
            }
        } else if (data.getData() != null) {
            selectedPhotos.add(data.getData());
        }
        status.setText("Выбрано фотографий: " + selectedPhotos.size());
        analyzeButton.setEnabled(!selectedPhotos.isEmpty());
    }

    private void analyzePhotos() {
        analyzeButton.setEnabled(false);
        status.setText("Анализирую фотографии…");
        new Thread(() -> {
            ArrayList<double[]> measurements = new ArrayList<>();
            int failed = 0;
            FaceLandmarker landmarker = null;
            try {
                BaseOptions base = BaseOptions.builder().setModelAssetPath("face_landmarker.task").build();
                FaceLandmarker.FaceLandmarkerOptions options = FaceLandmarker.FaceLandmarkerOptions.builder()
                        .setBaseOptions(base)
                        .setRunningMode(RunningMode.IMAGE)
                        .setNumFaces(1)
                        .build();
                landmarker = FaceLandmarker.createFromOptions(this, options);

                for (Uri uri : selectedPhotos) {
                    Bitmap bitmap = null;
                    try (InputStream stream = getContentResolver().openInputStream(uri)) {
                        if (stream == null) { failed++; continue; }
                        bitmap = BitmapFactory.decodeStream(stream);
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
                        double eyeGap = dist(p,133,362);
                        double noseWidth = dist(p,98,327);
                        double noseLength = dist(p,6,1);
                        double mouthWidth = dist(p,61,291);
                        double jawWidth = dist(p,172,397);
                        double chinLength = Math.abs(p.get(152).y() - p.get(14).y());
                        double cheekWidth = faceWidth;
                        measurements.add(new double[] {
                            cheekWidth/faceHeight,
                            jawWidth/faceWidth,
                            (leftEye+rightEye)/(2.0*faceWidth),
                            eyeGap/faceWidth,
                            noseWidth/faceWidth,
                            noseLength/faceHeight,
                            mouthWidth/faceWidth,
                            chinLength/faceHeight
                        });
                    } catch (Exception ex) {
                        failed++;
                    } finally {
                        if (bitmap != null && !bitmap.isRecycled()) bitmap.recycle();
                    }
                }
            } catch (Exception ex) {
                final String message = ex.getMessage() == null ? ex.toString() : ex.getMessage();
                runOnUiThread(() -> {
                    status.setText("Не удалось запустить анализ");
                    report.setText("Ошибка: " + message);
                    analyzeButton.setEnabled(true);
                });
                if (landmarker != null) landmarker.close();
                return;
            }
            if (landmarker != null) landmarker.close();
            if (measurements.isEmpty()) {
                runOnUiThread(() -> {
                    status.setText("Лицо не распознано");
                    report.setText("Не удалось распознать лицо ни на одной фотографии. Нужны чёткие кадры анфас, лицо целиком в кадре и хорошее освещение.");
                    analyzeButton.setEnabled(true);
                });
                return;
            }
            double[] avg = new double[8];
            for (double[] m : measurements) for (int i=0;i<avg.length;i++) avg[i] += m[i];
            for (int i=0;i<avg.length;i++) avg[i] /= measurements.size();

            StringBuilder sb = new StringBuilder();
            sb.append("ПРОФИЛЬ ЛИЦА\n");
            sb.append("Успешно обработано: ").append(measurements.size()).append(" из ").append(selectedPhotos.size()).append("\n\n");
            sb.append("ИЗМЕРЕННЫЕ ПРОПОРЦИИ\n");
            sb.append(String.format(Locale.US,"Ширина лица / высота: %.3f\n",avg[0]));
            sb.append(String.format(Locale.US,"Ширина челюсти / ширина лица: %.3f\n",avg[1]));
            sb.append(String.format(Locale.US,"Средняя ширина глаза / ширина лица: %.3f\n",avg[2]));
            sb.append(String.format(Locale.US,"Межглазное расстояние / ширина лица: %.3f\n",avg[3]));
            sb.append(String.format(Locale.US,"Ширина носа / ширина лица: %.3f\n",avg[4]));
            sb.append(String.format(Locale.US,"Длина носа / высота лица: %.3f\n",avg[5]));
            sb.append(String.format(Locale.US,"Ширина рта / ширина лица: %.3f\n",avg[6]));
            sb.append(String.format(Locale.US,"Высота подбородка / высота лица: %.3f\n",avg[7]));
            sb.append("\nКАК ПЕРЕНЕСТИ В inZOI\n");
            sb.append("1. Выбери исходный пресет с наиболее похожей общей формой лица.\n");
            sb.append("2. В Face → Basic Edit подгони общие контуры и положение глаз, носа и рта.\n");
            sb.append("3. В Detailed Edit уточни ширину челюсти, носа, губ и форму глаз.\n");
            sb.append("4. Сравнивай профильные отношения выше с лицом Zoi, а не только отдельные детали.\n");
            sb.append("\nВАЖНО: числа выше — реальные пропорции фотографии, а не значения игровых ползунков. inZOI использует перетаскиваемые точки редактирования, и прямое соответствие числам игры пока не откалибровано.\n");
            if (failed > 0) sb.append("\nПропущено фотографий: ").append(failed);
            final String output = sb.toString();
            runOnUiThread(() -> {
                status.setText("Готово: профиль рассчитан по " + measurements.size() + " фото");
                report.setText(output);
                analyzeButton.setEnabled(true);
            });
        }).start();
    }

    private static double dist(List<NormalizedLandmark> p, int a, int b) {
        double dx = p.get(a).x() - p.get(b).x();
        double dy = p.get(a).y() - p.get(b).y();
        return Math.sqrt(dx*dx + dy*dy);
    }
}
