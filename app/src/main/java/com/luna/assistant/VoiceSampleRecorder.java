
package com.luna.assistant;

import android.content.Context;
import android.media.MediaRecorder;

import java.io.File;

public class VoiceSampleRecorder {

    private MediaRecorder recorder;
    private final File profileFolder;
    private File currentFile;

    public VoiceSampleRecorder(Context context) {

        profileFolder = new File(
            context.getFilesDir(),
            "luna_voice_profile"
        );

        if (!profileFolder.exists()) {
            profileFolder.mkdirs();
        }
    }

    public boolean startRecording() {

        if (recorder != null) {
            return false;
        }

        int sampleNumber = getSampleCount() + 1;

        currentFile = new File(
            profileFolder,
            "sample_" + sampleNumber + ".m4a"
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

            recorder.setOutputFile(
                currentFile.getAbsolutePath()
            );

            recorder.prepare();
            recorder.start();

            return true;

        } catch (Exception e) {

            releaseRecorder();

            if (currentFile != null) {
                currentFile.delete();
            }

            return false;
        }
    }

    public boolean stopRecording() {

        if (recorder == null) {
            return false;
        }

        boolean success = false;

        try {
            recorder.stop();
            success = true;

        } catch (RuntimeException e) {
            success = false;

        } finally {
            releaseRecorder();
        }

        if (!success && currentFile != null) {
            currentFile.delete();
        }

        return success;
    }

    public int getSampleCount() {

        File[] files = profileFolder.listFiles();

        if (files == null) {
            return 0;
        }

        int count = 0;

        for (File file : files) {
            if (file.isFile() &&
                file.getName().endsWith(".m4a")) {
                count++;
            }
        }

        return count;
    }

    public void deleteProfile() {

        if (recorder != null) {
            stopRecording();
        }

        File[] files = profileFolder.listFiles();

        if (files != null) {
            for (File file : files) {
                if (file.isFile()) {
                    file.delete();
                }
            }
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
