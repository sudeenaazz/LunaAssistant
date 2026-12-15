
package com.luna.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;

public class ModelManagerActivity extends Activity {

    private static final String MODEL_NAME =
            "Qwen3-0.6B.litertlm";

    private static final String MODEL_URL =
            "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm";

    private TextView status;
    private ProgressBar progress;
    private Button downloadButton;
    private Button startButton;
    private Button deleteButton;

    private File modelFile;

    private final int pink = Color.rgb(199, 109, 149);
    private final int background = Color.rgb(255, 247, 250);
    private final int darkText = Color.rgb(81, 55, 70);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        modelFile = new File(getFilesDir(), MODEL_NAME);

        createInterface();
        updateStatus();
    }

    private void createInterface() {

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 30, 24, 24);
        root.setBackgroundColor(background);

        TextView title = new TextView(this);
        title.setText("Luna Yapay Zekâ 🌸");
        title.setTextSize(25);
        title.setTextColor(darkText);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 10, 0, 25);

        root.addView(title);

        TextView description = new TextView(this);
        description.setText(
            "Çevrimdışı yapay zekâ modelini indirerek " +
            "Luna'yı internetsiz kullanabilirsin.\n\n" +
            "Model boyutu yaklaşık 586 MB."
        );
        description.setTextSize(15);
        description.setTextColor(darkText);

        root.addView(description);

        status = new TextView(this);
        status.setTextSize(14);
        status.setTextColor(pink);
        status.setPadding(0, 25, 0, 15);

        root.addView(status);

        progress = new ProgressBar(
            this,
            null,
            android.R.attr.progressBarStyleHorizontal
        );

        progress.setMax(100);
        progress.setProgress(0);

        root.addView(
            progress,
            new LinearLayout.LayoutParams(-1, 18)
        );

        downloadButton = makeButton(
            "Modeli indir"
        );

        downloadButton.setOnClickListener(
            v -> downloadModel()
        );

        root.addView(downloadButton);

        startButton = makeButton(
            "Yapay zekâyı başlat"
        );

        startButton.setOnClickListener(
            v -> startModel()
        );

        root.addView(startButton);

        deleteButton = makeButton(
            "İndirilen modeli sil"
        );

        deleteButton.setOnClickListener(
            v -> deleteModel()
        );

        root.addView(deleteButton);

        setContentView(root);
    }

    private Button makeButton(String label) {

        Button button = new Button(this);

        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setBackgroundColor(pink);

        LinearLayout.LayoutParams params =
            new LinearLayout.LayoutParams(
                -1,
                -2
            );

        params.setMargins(0, 12, 0, 5);

        button.setLayoutParams(params);

        return button;
    }

    private void updateStatus() {

        if (modelFile.exists() &&
            modelFile.length() > 500L * 1024L * 1024L) {

            status.setText(
                "Model indirildi. Yapay zekâyı başlatabilirsin."
            );

            progress.setProgress(100);

            downloadButton.setEnabled(false);
            startButton.setEnabled(true);
            deleteButton.setEnabled(true);

        } else {

            status.setText(
                "Model henüz indirilmedi."
            );

            progress.setProgress(0);

            downloadButton.setEnabled(true);
            startButton.setEnabled(false);
            deleteButton.setEnabled(false);
        }
    }

    private void downloadModel() {

        if (getFilesDir().getUsableSpace() <
            750L * 1024L * 1024L) {

            status.setText(
                "İndirme için yeterli boş alan bulunmuyor."
            );

            return;
        }

        downloadButton.setEnabled(false);
        startButton.setEnabled(false);

        status.setText("Model indiriliyor...");

        new Thread(() -> {

            File temporaryFile = new File(
                getFilesDir(),
                MODEL_NAME + ".part"
            );

            HttpURLConnection connection = null;

            try {

                URL url = new URL(MODEL_URL);

                connection =
                    (HttpURLConnection) url.openConnection();

                connection.setRequestMethod("GET");
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(60000);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty(
                    "Accept-Encoding",
                    "identity"
                );

                int responseCode =
                    connection.getResponseCode();

                if (responseCode != 200) {
                    throw new IOException(
                        "Sunucu hatası: " + responseCode
                    );
                }

                long totalSize =
                    connection.getContentLengthLong();

                long downloaded = 0;

                try (
                    InputStream input =
                        new BufferedInputStream(
                            connection.getInputStream()
                        );

                    FileOutputStream output =
                        new FileOutputStream(temporaryFile)
                ) {

                    byte[] buffer = new byte[65536];

                    int count;

                    while ((count = input.read(buffer)) != -1) {

                        output.write(buffer, 0, count);

                        downloaded += count;

                        final long current = downloaded;
                        final long total = totalSize;

                        runOnUiThread(() -> {

                            if (total > 0) {

                                int percentage = (int)
                                    (current * 100 / total);

                                progress.setProgress(
                                    Math.min(percentage, 100)
                                );

                                status.setText(
                                    "İndiriliyor: " +
                                    percentage + "%"
                                );

                            } else {

                                status.setText(
                                    "İndirilen: " +
                                    (current / (1024 * 1024)) +
                                    " MB"
                                );
                            }
                        });
                    }

                    output.flush();
                }

                long finalSize = temporaryFile.length();

                if (finalSize < 500L * 1024L * 1024L ||
                    finalSize > 700L * 1024L * 1024L) {

                    throw new IOException(
                        "Model dosyasının boyutu beklenen aralıkta değil."
                    );
                }

                if (modelFile.exists()) {
                    modelFile.delete();
                }

                if (!temporaryFile.renameTo(modelFile)) {
                    throw new IOException(
                        "Model dosyası kaydedilemedi."
                    );
                }

                runOnUiThread(() -> {

                    status.setText(
                        "Model başarıyla indirildi! 🌸"
                    );

                    updateStatus();
                });

            } catch (Exception e) {

                temporaryFile.delete();

                runOnUiThread(() -> {

                    status.setText(
                        "İndirme başarısız: " +
                        e.getMessage()
                    );

                    downloadButton.setEnabled(true);
                });

            } finally {

                if (connection != null) {
                    connection.disconnect();
                }
            }

        }).start();
    }

    private void startModel() {

        if (!modelFile.exists()) {
            status.setText("Önce modeli indirmelisin.");
            return;
        }

        startButton.setEnabled(false);
        status.setText("Yapay zekâ başlatılıyor...");

        LocalAiEngine.initialize(
            modelFile.getAbsolutePath(),
            getCacheDir().getAbsolutePath(),

            new LocalAiEngine.Callback() {

                @Override
                public void onSuccess(String result) {

                    runOnUiThread(() -> {

                        status.setText(result);
                        startButton.setEnabled(true);
                    });
                }

                @Override
                public void onError(String error) {

                    runOnUiThread(() -> {

                        status.setText(
                            "Başlatma hatası: " + error
                        );

                        startButton.setEnabled(true);
                    });
                }
            }
        );
    }

    private void deleteModel() {

        new Thread(() -> {

            LocalAiEngine.close();

            try {
                Thread.sleep(500);
            } catch (InterruptedException ignored) {
            }

            boolean deleted = !modelFile.exists()
                || modelFile.delete();

            runOnUiThread(() -> {

                if (deleted) {
                    status.setText("Model silindi.");
                } else {
                    status.setText("Model silinemedi.");
                }

                updateStatus();
            });

        }).start();
    }
}
