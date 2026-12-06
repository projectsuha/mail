package com.suha.muzik;

import android.Manifest;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity implements PlaybackService.Listener {

    private static final int IZIN = 7;

    private PlaybackService svc;
    private boolean bound = false;
    private List<Song> songs = new ArrayList<>();
    private ListView list;
    private View bar;
    private ImageView barCover;
    private TextView barTitle;
    private Button barPlay;

    private final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            svc = ((PlaybackService.LocalBinder) b).get();
            bound = true;
            svc.setListener(MainActivity.this);
            onDegisti();
        }
        @Override public void onServiceDisconnected(ComponentName n) { bound = false; }
    };

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        setContentView(R.layout.activity_main);
        list = findViewById(R.id.list);
        bar = findViewById(R.id.bar);
        barCover = findViewById(R.id.barCover);
        barTitle = findViewById(R.id.barTitle);
        barPlay = findViewById(R.id.barPlay);

        barPlay.setOnClickListener(v -> { if (bound) svc.togglePlay(); });
        findViewById(R.id.barNext).setOnClickListener(v -> { if (bound) svc.next(); });
        findViewById(R.id.barEq).setOnClickListener(v -> startActivity(new Intent(this, EqActivity.class)));
        bar.setOnClickListener(v -> { if (bound && svc.current() != null) acNowPlaying(); });

        list.setOnItemClickListener((p, v, pos, id) -> {
            if (bound) { svc.setQueue(songs, pos); acNowPlaying(); }
        });

        izinVeYukle();
    }

    @Override protected void onStart() {
        super.onStart();
        Intent i = new Intent(this, PlaybackService.class);
        startService(i);
        bindService(i, conn, BIND_AUTO_CREATE);
    }

    @Override protected void onStop() {
        super.onStop();
        if (bound) { svc.clearListener(this); unbindService(conn); bound = false; }
    }

    private void acNowPlaying() {
        startActivity(new Intent(this, NowPlayingActivity.class));
    }

    private void izinVeYukle() {
        if (Build.VERSION.SDK_INT >= 23 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                        != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, IZIN);
        } else {
            yukle();
        }
    }

    @Override public void onRequestPermissionsResult(int req, @NonNull String[] p, @NonNull int[] r) {
        super.onRequestPermissionsResult(req, p, r);
        if (req == IZIN && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) yukle();
        else Toast.makeText(this, R.string.izin_gerek, Toast.LENGTH_LONG).show();
    }

    private void yukle() {
        songs = SongStore.tara(this);
        list.setAdapter(new SongAdapter(this, songs));
        if (songs.isEmpty()) Toast.makeText(this, R.string.muzik_yok, Toast.LENGTH_LONG).show();
    }

    @Override public void onDegisti() {
        runOnUiThread(() -> {
            final Song cur = bound ? svc.current() : null;
            if (cur == null) { bar.setVisibility(View.GONE); return; }
            bar.setVisibility(View.VISIBLE);
            barTitle.setText(cur.toString());
            barPlay.setText(svc.isPlaying() ? "⏸" : "▶");
            int px = Math.round(44 * getResources().getDisplayMetrics().density);
            barCover.setTag(cur.albumId);
            Bitmap mem = AlbumArt.bellek(cur.albumId);
            if (mem != null) barCover.setImageBitmap(mem);
            else {
                barCover.setImageBitmap(AlbumArt.placeholder(this));
                AlbumArt.yukle(this, cur.albumId, px, b -> {
                    Object tag = barCover.getTag();
                    if (b != null && tag != null && (Long) tag == cur.albumId) barCover.setImageBitmap(b);
                });
            }
        });
    }
}
