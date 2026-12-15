
package com.luna.assistant;

import android.content.Context;
import android.media.MediaRecorder;

import java.io.File;
import java.io.IOException;

public class VoiceSampleRecorder {

    private final Context context;
    private MediaRecorder recorder;
    private File profileFolder;
    private int currentSample = 0;

    public VoiceSampleRecorder(Context context) {
        this.context = context.getApplicationContext();

        profileFolder = new File(
            context.getFilesDir(),
            "luna_voice_profile"
        );

        if (!profileFolder.exists()) {
            profileFolder.mkdirs();
        }
    }

    public boolean startRecording() {

        if (recorder != null) return false;

        currentSample++;

        File output = new File(
            profileFolder,
            "sample_" + currentSample + ".m4a"
        );

        try {
            recorder = new MediaRecorder();

            recorder.setAudioSource(
                MediaRecorder.AudioSource.MIC
            );

            recorder.setOutputFormat(
                MediaRecorder.OutputFormat.MPEG_4
            );

            recorder.setAudioEncoder(
                MediaRecorder.AudioEncoder.AAC
            );

            recorder.setAudioSamplingRate(16000);
            recorder.setAudioEncodingBitRate(64000);
            recorder.setOutputFile(output.getAbsolutePath());

            recorder.prepare();
            recorder.start();

            return true;

        } catch (Exception e) {

            releaseRecorder();
            output.delete();
            return false;
        }
    }

    public boolean stopRecording() {

        if (recorder == null) return false;

        try {
            recorder.stop();
            recorder.reset();
            recorder.release();
            recorder = null;

            return true;

        } catch (RuntimeException e) {

            releaseRecorder();
            return false;
        }
    }

    public int getSampleCount() {
        File[] files = profileFolder.listFiles();

        return files == null ? 0 : files.length;
    }

    public void deleteProfile() {

        stopIfRecording();

        File[] files = profileFolder.listFiles();

        if (files != null) {
            for (File file : files) {
                file.delete();
            }
        }

        currentSample = 0;
    }

    private void stopIfRecording() {
        if (recorder != null) {
            try {
                recorder.stop();
            } catch (Exception ignored) {}

            releaseRecorder();
        }
    }

    private void releaseRecorder() {
        if (recorder != null) {
            try {
                recorder.reset();
                recorder.release();
            } catch (Exception ignored) {}

            recorder = null;
        }
    }
}
