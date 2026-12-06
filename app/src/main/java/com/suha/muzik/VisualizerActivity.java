package com.suha.muzik;

import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/** Tam ekran görselleştirici — çalan sesin dalga formunu çizer. */
public class VisualizerActivity extends AppCompatActivity implements PlaybackService.Listener {

    private PlaybackService svc;
    private boolean bound = false;
    private VisualizerView view;
    private TextView info;
    private ImageButton back;

    private final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            svc = ((PlaybackService.LocalBinder) b).get();
            bound = true;
            svc.setListener(VisualizerActivity.this);
            view.basla(svc.getAudioSessionId());
            guncelle();
        }
        @Override public void onServiceDisconnected(ComponentName n) { bound = false; }
    };

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        setContentView(R.layout.activity_visualizer);
        view = findViewById(R.id.vzView);
        info = findViewById(R.id.vzInfo);
        back = findViewById(R.id.vzBack);
        back.setColorFilter(getResources().getColor(R.color.wk_text));
        back.setOnClickListener(v -> finish());
    }

    @Override protected void onStart() {
        super.onStart();
        Intent i = new Intent(this, PlaybackService.class);
        startService(i);
        bindService(i, conn, BIND_AUTO_CREATE);
    }

    @Override protected void onStop() {
        super.onStop();
        view.durdur();
        if (bound) { svc.clearListener(this); unbindService(conn); bound = false; }
    }

    @Override public void onDegisti() { runOnUiThread(this::guncelle); }

    private void guncelle() {
        if (!bound) return;
        Song cur = svc.current();
        if (cur == null) { info.setText(""); return; }
        info.setText(cur.toString());
        if (!view.destekli()) info.setText(getString(R.string.viz_yok));
    }
}
