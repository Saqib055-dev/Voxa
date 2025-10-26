package com.example.voxa;

import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Bundle;
import android.view.MotionEvent;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private ImageButton micButton;
    private TextView statusText;
    private AudioLoopbackManager audioLoopbackManager;
    private AudioManager audioManager;
    private boolean isRecording = false;

    private ActivityResultLauncher<String[]> permissionLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // UI setup
        micButton = findViewById(R.id.micButton);
        statusText = findViewById(R.id.statusText);
        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        audioLoopbackManager = new AudioLoopbackManager(this);

        // Permission launcher for multiple permissions
        permissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> {
                    boolean granted = PermissionHelper.allRequiredPermissionsGranted(MainActivity.this);
                    if (!granted) {
                        Toast.makeText(MainActivity.this, "Permissions are required for audio & Bluetooth", Toast.LENGTH_LONG).show();
                    }
                });

        // Request permissions up-front
        permissionLauncher.launch(PermissionHelper.getRequiredPermissions());

        // Press & hold behavior for mic button
        micButton.setOnTouchListener((v, event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    onMicPressed();
                    v.setPressed(true);
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    onMicReleased();
                    v.setPressed(false);
                    return true;
            }
            return false;
        });

        // About button
        findViewById(R.id.aboutButton).setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, AboutActivity.class)));
    }

    private void onMicPressed() {
        if (!PermissionHelper.allRequiredPermissionsGranted(this)) {
            permissionLauncher.launch(PermissionHelper.getRequiredPermissions());
            Toast.makeText(this, "Please grant required permissions", Toast.LENGTH_SHORT).show();
            return;
        }

        // ✅ Proper routing for Bluetooth speaker (A2DP)
        audioManager.setMode(AudioManager.MODE_NORMAL);
        audioManager.stopBluetoothSco();         // Stop SCO (call audio)
        audioManager.setBluetoothScoOn(false);
        audioManager.setSpeakerphoneOn(false);   // Avoid phone speaker
        audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);

        if (audioManager.isBluetoothA2dpOn()) {
            Toast.makeText(this, "Bluetooth speaker connected", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Bluetooth speaker not detected", Toast.LENGTH_SHORT).show();
        }

        // Start loopback
        boolean started = audioLoopbackManager.startLoopback();
        if (started) {
            isRecording = true;
            statusText.setText("🎙 Listening via Bluetooth...");
        } else {
            statusText.setText("❌ Failed to start audio. Check Bluetooth.");
            Toast.makeText(this, "Could not start audio loopback", Toast.LENGTH_SHORT).show();
        }
    }

    private void onMicReleased() {
        if (isRecording) {
            audioLoopbackManager.stopLoopback();
            isRecording = false;
            statusText.setText("Stopped listening");

            audioManager.abandonAudioFocus(null);
            audioManager.setMode(AudioManager.MODE_NORMAL);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        audioLoopbackManager.release();
    }
}
