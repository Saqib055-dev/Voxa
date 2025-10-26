package com.example.voxa;

import android.os.Bundle;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

public class AboutActivity extends AppCompatActivity {
    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_about);

        TextView desc = findViewById(R.id.aboutText);
        desc.setText("Voxa is a minimal live voice loopback app. \nPress and hold the mic to speak and hear your voice through a connected Bluetooth speaker or headset.\n\nDeveloper: Najam Ul Saqib\nVersion: 1.0");
    }
}
