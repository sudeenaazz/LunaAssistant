package com.luna.assistant;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.widget.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;

public class ModelManagerActivity extends Activity {
    // AI initialization is handled automatically by MainActivity on launch.

    private static final String MODEL_NAME = "Qwen3-1.7B-Q3_K_M.gguf";
    private static final String MODEL_URL =
        "https://huggingface.co/ggml-org/Qwen3-1.7B-GGUF/resolve/main/Qwen3-1.7B-Q3_K_M.gguf";

    private TextView status;
    private ProgressBar progress;
    private Button downloadButton;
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
        description.setText("Daha güçlü Qwen 3.1 1.7B modeli yaklaşık 1,1 GB yer kaplar. İndirme sırasında Wi-Fi kullanmanı ve telefonda en az 1,4 GB boş alan bulunmasını öneririm.\n\nKurulduktan sonra model cihazında kalır; normal sohbet için internet gerekmez.");
        description.setTextSize(15);
        description.setTextColor(darkText);
        root.addView(description);

        status = new TextView(this);
        status.setTextSize(14);
        status.setTextColor(pink);
        status.setPadding(0, 25, 0, 15);
        root.addView(status);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        root.addView(progress, new LinearLayout.LayoutParams(-1, 18));

        downloadButton = makeButton("Modeli indir");
        downloadButton.setOnClickListener(v -> downloadModel());
        root.addView(downloadButton);

        deleteButton = makeButton("İndirilen modeli sil");
        deleteButton.setOnClickListener(v -> deleteModel());
        root.addView(deleteButton);
        setContentView(root);
    }

    private Button makeButton(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(Color.WHITE);
        button.setBackgroundColor(pink);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, 12, 0, 5);
        button.setLayoutParams(params);
        return button;
    }

    private boolean hasValidModel() {
        return modelFile.exists()
            && modelFile.length() >= 950L * 1024L * 1024L
            && modelFile.length() <= 1200L * 1024L * 1024L;
    }

    private void updateStatus() {
        if (hasValidModel()) {
            status.setText("Model hazır. Luna uygulama açıldığında otomatik başlar.");
            progress.setProgress(100);
            downloadButton.setEnabled(false);
            deleteButton.setEnabled(true);
        } else {
            status.setText("Model henüz indirilmedi.");
            progress.setProgress(0);
            downloadButton.setEnabled(true);
            deleteButton.setEnabled(modelFile.exists());
        }
    }

    private void downloadModel() {
        if (getFilesDir().getUsableSpace() < 1400L * 1024L * 1024L) {
            status.setText("İndirme için en az 1,4 GB boş alan gerekiyor.");
            return;
        }

        downloadButton.setEnabled(false);
        status.setText("Model indiriliyor...");

        new Thread(() -> {
            File temporaryFile = new File(getFilesDir(), MODEL_NAME + ".part");
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(MODEL_URL).openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(30000);
                connection.setReadTimeout(90000);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty("Accept-Encoding", "identity");

                int responseCode = connection.getResponseCode();
                if (responseCode != 200) throw new IOException("Sunucu hatası: " + responseCode);

                long totalSize = connection.getContentLengthLong();
                long downloaded = 0;

                try (InputStream input = new BufferedInputStream(connection.getInputStream());
                     FileOutputStream output = new FileOutputStream(temporaryFile)) {
                    byte[] buffer = new byte[65536];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        output.write(buffer, 0, count);
                        downloaded += count;
                        final long current = downloaded;
                        final long total = totalSize;
                        runOnUiThread(() -> {
                            if (total > 0) {
                                int percentage = (int) (current * 100 / total);
                                progress.setProgress(Math.min(percentage, 100));
                                status.setText("İndiriliyor: " + percentage + "%");
                            } else {
                                status.setText("İndirilen: " + (current / (1024 * 1024)) + " MB");
                            }
                        });
                    }
                    output.flush();
                }

                long finalSize = temporaryFile.length();
                if (finalSize < 950L * 1024L * 1024L || finalSize > 1200L * 1024L * 1024L) {
                    throw new IOException("İndirilen dosyanın boyutu beklenen aralıkta değil.");
                }

                if (modelFile.exists()) modelFile.delete();
                if (!temporaryFile.renameTo(modelFile)) {
                    throw new IOException("Model dosyası kaydedilemedi.");
                }

                new File(getFilesDir(), "Qwen3-0.6B-Q4_0.gguf").delete();
                runOnUiThread(() -> {
                    status.setText("Daha güçlü model başarıyla indirildi! Luna’yı yeniden aç. 🌸");
                    updateStatus();
                });
            } catch (Exception e) {
                temporaryFile.delete();
                runOnUiThread(() -> {
                    status.setText("İndirme başarısız: " + e.getMessage());
                    downloadButton.setEnabled(true);
                });
            } finally {
                if (connection != null) connection.disconnect();
            }
        }).start();
    }

    private void deleteModel() {
        LocalAiEngine.close();
        new Thread(() -> {
            try { Thread.sleep(700); } catch (InterruptedException ignored) {}
            boolean deleted = !modelFile.exists() || modelFile.delete();
            boolean oldDeleted = new File(getFilesDir(), "Qwen3-0.6B-Q4_0.gguf").delete();
            runOnUiThread(() -> {
                status.setText(deleted ? "Model silindi." : "Model silinemedi.");
                updateStatus();
            });
        }).start();
    }
}
