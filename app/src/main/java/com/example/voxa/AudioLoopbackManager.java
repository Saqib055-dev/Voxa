package com.example.voxa;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.AutomaticGainControl;
import android.media.audiofx.NoiseSuppressor;
import android.os.Build;

import androidx.core.content.ContextCompat;

import java.util.concurrent.atomic.AtomicBoolean;

public class AudioLoopbackManager {

    private final Context context;
    private final AudioManager audioManager;

    private AudioRecord recorder;
    private AudioTrack player;
    private Thread ioThread;
    private final AtomicBoolean running = new AtomicBoolean(false);

    private static final int SAMPLE_RATE = 16000;

    // Audio effects
    private NoiseSuppressor noiseSuppressor;
    private AcousticEchoCanceler echoCanceler;
    private AutomaticGainControl gainControl;

    public AudioLoopbackManager(Context ctx) {
        this.context = ctx.getApplicationContext();
        this.audioManager = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
    }

    public boolean startLoopback() {
        if (running.get()) return false;

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }

        int minRecBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT);

        int minPlayBuf = AudioTrack.getMinBufferSize(SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT);

        int bufferSize = Math.max(minRecBuf, minPlayBuf) * 2;
        if (bufferSize <= 0) bufferSize = 4096;

        try {
            recorder = new AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION, // ✅ Better source for voice, built-in AEC & NS
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize);

            // ✅ Enable built-in noise suppression, echo cancellation, and gain control
            int sessionId = recorder.getAudioSessionId();

            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(sessionId);
            }
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(sessionId);
            }
            if (AutomaticGainControl.isAvailable()) {
                gainControl = AutomaticGainControl.create(sessionId);
            }

        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }

        // ✅ Always stream to Bluetooth (A2DP)
        player = new AudioTrack(
                AudioManager.STREAM_MUSIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize,
                AudioTrack.MODE_STREAM);

        // Force playback to Bluetooth speaker
        audioManager.setMode(AudioManager.MODE_NORMAL);
        audioManager.stopBluetoothSco();
        audioManager.setBluetoothScoOn(false);
        audioManager.setSpeakerphoneOn(false);

        try {
            recorder.startRecording();
            player.play();
        } catch (SecurityException e) {
            e.printStackTrace();
            return false;
        }

        running.set(true);

        final AudioRecord finalRecorder = recorder;
        final AudioTrack finalPlayer = player;
        final int finalBufferSize = bufferSize;

        ioThread = new Thread(() -> {
            short[] buffer = new short[finalBufferSize / 2];
            while (running.get() && finalRecorder != null) {
                int read = finalRecorder.read(buffer, 0, buffer.length);
                if (read > 0) {
                    finalPlayer.write(buffer, 0, read);
                }
            }
        });
        ioThread.start();

        return true;
    }

    public void stopLoopback() {
        running.set(false);

        try {
            if (ioThread != null) {
                ioThread.join(200);
                ioThread = null;
            }
        } catch (InterruptedException ignored) {}

        try {
            if (recorder != null) {
                recorder.stop();
                recorder.release();
                recorder = null;
            }
        } catch (Exception ignored) {}

        try {
            if (player != null) {
                player.stop();
                player.release();
                player = null;
            }
        } catch (Exception ignored) {}

        // Release audio effects
        if (noiseSuppressor != null) noiseSuppressor.release();
        if (echoCanceler != null) echoCanceler.release();
        if (gainControl != null) gainControl.release();
    }

    public void release() {
        stopLoopback();
    }
}
