package com.suha.muzik;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

/** Kısa açılış ekranı: logo + ad, sonra MainActivity'ye geçer. */
public class SplashActivity extends AppCompatActivity {

    private static final long SURE = 900; // ms
    private final Handler h = new Handler(Looper.getMainLooper());
    private boolean gecildi = false;

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        setContentView(R.layout.activity_splash);
        h.postDelayed(this::gec, SURE);
    }

    private void gec() {
        if (gecildi) return;
        gecildi = true;
        startActivity(new Intent(this, MainActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    // Dokununca beklemeden geç
    @Override public void onUserInteraction() {
        super.onUserInteraction();
        gec();
    }

    @Override protected void onDestroy() {
        h.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
