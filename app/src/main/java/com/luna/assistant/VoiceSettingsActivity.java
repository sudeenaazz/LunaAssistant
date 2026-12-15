
package com.luna.assistant;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.*;

public class VoiceSettingsActivity extends Activity {

    private VoiceSampleRecorder recorder;
    private TextView status;
    private Button recordButton;
    private boolean recording = false;

    private final int PINK = Color.rgb(199, 109, 149);
    private final int DARK = Color.rgb(81, 55, 70);
    private final int BG = Color.rgb(255, 247, 250);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        recorder = new VoiceSampleRecorder(this);

        createScreen();
        updateStatus();
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(28);
        return shape;
    }

    private void createScreen() {

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(25, 35, 25, 25);
        root.setBackgroundColor(BG);

        TextView title = new TextView(this);
        title.setText("🌸 Ses Profilim");
        title.setTextSize(27);
        title.setTextColor(DARK);
        title.setTypeface(null, Typeface.BOLD);

        root.addView(title);

        TextView description = new TextView(this);
        description.setText(
            "Luna'nın kişisel ses profilini buradan yönetebilirsin."
        );
        description.setTextSize(15);
        description.setTextColor(DARK);
        description.setPadding(0, 15, 0, 25);

        root.addView(description);

        status = new TextView(this);
        status.setTextSize(16);
        status.setTextColor(DARK);
        status.setPadding(15, 20, 15, 20);
        status.setBackground(rounded(Color.WHITE));

        root.addView(status);

        recordButton = new Button(this);
        recordButton.setText("🎙 Ses Kaydını Başlat");
        recordButton.setTextColor(Color.WHITE);
        recordButton.setBackground(rounded(PINK));

        LinearLayout.LayoutParams buttonParams =
            new LinearLayout.LayoutParams(
                -1, -2
            );

        buttonParams.setMargins(0, 25, 0, 12);

        root.addView(recordButton, buttonParams);

        recordButton.setOnClickListener(v -> toggleRecording());

        Button deleteButton = new Button(this);
        deleteButton.setText("Profili Sil");
        deleteButton.setTextColor(PINK);
        deleteButton.setBackground(rounded(Color.WHITE));

        root.addView(deleteButton);

        deleteButton.setOnClickListener(v -> {

            new android.app.AlertDialog.Builder(this)
                .setTitle("Ses profilini sil?")
                .setMessage("Kaydedilen ses örnekleri silinecek.")
                .setNegativeButton("Vazgeç", null)
                .setPositiveButton("Sil", (dialog, which) -> {
                    recorder.deleteProfile();
                    updateStatus();
                })
                .show();
        });

        setContentView(root);
    }

    private void toggleRecording() {

        if (!recording) {

            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {

                requestPermissions(
                    new String[]{
                        Manifest.permission.RECORD_AUDIO
                    },
                    100
                );

                return;
            }

            if (recorder.startRecording()) {
                recording = true;
                recordButton.setText("⏹ Kaydı Durdur");
                updateStatus();
            } else {
                showMessage("Kayıt başlatılamadı.");
            }

        } else {

            if (recorder.stopRecording()) {
                showMessage("Ses örneği kaydedildi.");
            } else {
                showMessage("Kayıt tamamlanamadı.");
            }

            recording = false;
            recordButton.setText("🎙 Ses Kaydını Başlat");
            updateStatus();
        }
    }

    private void updateStatus() {

        status.setText(
            "Kaydedilmiş ses örneği: " +
            recorder.getSampleCount() +
            "\n\nBu kayıtlar henüz ses kimliği doğrulaması yapmıyor."
        );
    }

    private void showMessage(String message) {
        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    protected void onDestroy() {
        if (recording) {
            recorder.stopRecording();
        }
        super.onDestroy();
    }
}
