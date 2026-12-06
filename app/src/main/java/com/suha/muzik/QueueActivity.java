package com.suha.muzik;

import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;

/** Çalma sırası: mevcut sırayı gösterir, dokununca atlar, uzun basınca kaldırır. */
public class QueueActivity extends AppCompatActivity implements PlaybackService.Listener {

    private PlaybackService svc;
    private boolean bound = false;
    private ListView qList;
    private TextView qEmpty;
    private SongAdapter adapter;

    private final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            svc = ((PlaybackService.LocalBinder) b).get();
            bound = true;
            svc.setListener(QueueActivity.this);
            yenile();
        }
        @Override public void onServiceDisconnected(ComponentName n) { bound = false; }
    };

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        setContentView(R.layout.activity_queue);
        qList = findViewById(R.id.qList);
        qEmpty = findViewById(R.id.qEmpty);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.calma_sirasi);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        qList.setOnItemClickListener((p, v, pos, id) -> { if (bound) svc.playIndex(pos); });
        qList.setOnItemLongClickListener((p, v, pos, id) -> { kaldirSor(pos); return true; });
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

    @Override public boolean onSupportNavigateUp() { finish(); return true; }

    @Override public void onDegisti() { runOnUiThread(this::yenile); }

    private void yenile() {
        if (!bound) return;
        ArrayList<Song> q = new ArrayList<>(svc.getQueue());
        adapter = new SongAdapter(this, q);
        Song cur = svc.current();
        if (cur != null) adapter.setCalan(cur.id);
        qList.setAdapter(adapter);
        qEmpty.setVisibility(q.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void kaldirSor(final int pos) {
        if (!bound || pos < 0 || pos >= svc.getQueue().size()) return;
        final String ad = svc.getQueue().get(pos).title;
        new AlertDialog.Builder(this)
                .setTitle(ad)
                .setItems(new String[]{getString(R.string.siradan_cikar)}, (d, w) -> {
                    svc.kuyruktanCikar(pos);
                    yenile();
                })
                .show();
    }
}
