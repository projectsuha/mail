package com.suha.muzik;

import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

/** Walkman tarzı tam ekran "Şimdi Çalıyor": büyük kapak, ilerleme çubuğu, karışık/tekrar, favori, uyku. */
public class NowPlayingActivity extends AppCompatActivity implements PlaybackService.Listener {

    private PlaybackService svc;
    private boolean bound = false;

    private ImageView cover;
    private TextView title, artist, cur, dur;
    private SeekBar seek;
    private ImageButton bPlay, bPrev, bNext, bShuffle, bRepeat, bFav, bSleep, bBack, bQueue, bViz;
    private Button bStudyo;

    private boolean kullaniciSuruyor = false;
    private int kapakPx;
    private final Handler tik = new Handler(Looper.getMainLooper());

    private int renkAkt, renkPas, renkBeyaz;

    private final Runnable tikR = new Runnable() {
        @Override public void run() {
            if (bound && svc.isPlaying() && !kullaniciSuruyor) {
                int p = svc.position();
                seek.setProgress(p);
                cur.setText(fmt(p));
            }
            tik.postDelayed(this, 500);
        }
    };

    private final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            svc = ((PlaybackService.LocalBinder) b).get();
            bound = true;
            svc.setListener(NowPlayingActivity.this);
            guncelle();
        }
        @Override public void onServiceDisconnected(ComponentName n) { bound = false; }
    };

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        setContentView(R.layout.activity_now);

        renkAkt = getResources().getColor(R.color.wk_accent);
        renkPas = getResources().getColor(R.color.wk_text2);
        renkBeyaz = getResources().getColor(R.color.wk_text);
        kapakPx = getResources().getDisplayMetrics().widthPixels;

        cover = findViewById(R.id.npCover);
        title = findViewById(R.id.npTitle);
        artist = findViewById(R.id.npArtist);
        cur = findViewById(R.id.npCur);
        dur = findViewById(R.id.npDur);
        seek = findViewById(R.id.npSeek);
        bPlay = findViewById(R.id.npPlay);
        bPrev = findViewById(R.id.npPrev);
        bNext = findViewById(R.id.npNext);
        bShuffle = findViewById(R.id.npShuffle);
        bRepeat = findViewById(R.id.npRepeat);
        bFav = findViewById(R.id.npFav);
        bSleep = findViewById(R.id.npSleep);
        bBack = findViewById(R.id.npBack);
        bQueue = findViewById(R.id.npQueue);
        bViz = findViewById(R.id.npViz);
        bStudyo = findViewById(R.id.npStudyo);

        bBack.setColorFilter(renkBeyaz);
        bPrev.setColorFilter(renkBeyaz);
        bNext.setColorFilter(renkBeyaz);
        bPlay.setColorFilter(renkBeyaz);
        bQueue.setColorFilter(renkBeyaz);
        bViz.setColorFilter(renkBeyaz);

        bBack.setOnClickListener(v -> finish());
        bPlay.setOnClickListener(v -> { if (bound) svc.togglePlay(); });
        bPrev.setOnClickListener(v -> { if (bound) svc.prev(); });
        bNext.setOnClickListener(v -> { if (bound) svc.next(); });
        bShuffle.setOnClickListener(v -> { if (bound) svc.dongKarisik(); });
        bRepeat.setOnClickListener(v -> { if (bound) svc.dongTekrar(); });
        bFav.setOnClickListener(v -> favori());
        bSleep.setOnClickListener(v -> uykuMenu());
        bQueue.setOnClickListener(v -> startActivity(new Intent(this, QueueActivity.class)));
        bViz.setOnClickListener(v -> startActivity(new Intent(this, VisualizerActivity.class)));
        bStudyo.setOnClickListener(v -> startActivity(new Intent(this, EqActivity.class)));

        // Kapakta sağa/sola kaydırma → önceki/sonraki
        final GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                if (e1 == null || e2 == null || !bound) return false;
                float dx = e2.getX() - e1.getX(), dy = e2.getY() - e1.getY();
                if (Math.abs(dx) > 120 && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                    if (dx < 0) svc.next(); else svc.prev();
                    return true;
                }
                return false;
            }
        });
        cover.setOnTouchListener((v, ev) -> gd.onTouchEvent(ev));

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean user) {
                if (user) cur.setText(fmt(p));
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { kullaniciSuruyor = true; }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                if (bound) svc.seekTo(sb.getProgress());
                kullaniciSuruyor = false;
            }
        });
    }

    @Override protected void onStart() {
        super.onStart();
        Intent i = new Intent(this, PlaybackService.class);
        startService(i);
        bindService(i, conn, BIND_AUTO_CREATE);
        tik.postDelayed(tikR, 500);
    }

    @Override protected void onStop() {
        super.onStop();
        tik.removeCallbacks(tikR);
        if (bound) { svc.clearListener(this); unbindService(conn); bound = false; }
    }

    @Override public void onDegisti() { runOnUiThread(this::guncelle); }

    private void guncelle() {
        if (!bound) return;
        final Song s = svc.current();
        if (s == null) { finish(); return; }

        title.setText(s.title);
        artist.setText(sanatciAlbum(s));

        final long alb = s.albumId;
        Bitmap mem = AlbumArt.bellek(alb);
        if (mem != null) cover.setImageBitmap(mem);
        else {
            cover.setImageBitmap(AlbumArt.placeholder(this));
            AlbumArt.yukle(this, alb, kapakPx, new AlbumArt.Cb() {
                @Override public void geldi(Bitmap b) {
                    Song now = bound ? svc.current() : null;
                    if (b != null && now != null && now.albumId == alb) cover.setImageBitmap(b);
                }
            });
        }

        bPlay.setImageResource(svc.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        bPlay.setColorFilter(renkBeyaz);

        bShuffle.setColorFilter(svc.isKarisik() ? renkAkt : renkPas);

        int t = svc.getTekrar();
        bRepeat.setImageResource(t == PlaybackService.TEKRAR_BIR ? R.drawable.ic_repeat_one : R.drawable.ic_repeat);
        bRepeat.setColorFilter(t == PlaybackService.TEKRAR_YOK ? renkPas : renkAkt);

        boolean fav = Fav.has(this, s.id);
        bFav.setImageResource(fav ? R.drawable.ic_heart_filled : R.drawable.ic_heart);
        bFav.setColorFilter(fav ? renkAkt : renkPas);

        bSleep.setColorFilter(svc.uykuKalan() > 0 ? renkAkt : renkPas);

        int d = svc.duration();
        seek.setMax(d > 0 ? d : 0);
        dur.setText(fmt(d));
        if (!kullaniciSuruyor) {
            int p = svc.position();
            seek.setProgress(p);
            cur.setText(fmt(p));
        }
    }

    private void favori() {
        if (!bound) return;
        Song s = svc.current();
        if (s == null) return;
        boolean now = Fav.toggle(this, s.id);
        Toast.makeText(this, now ? R.string.fav_eklendi : R.string.fav_cikarildi, Toast.LENGTH_SHORT).show();
        guncelle();
    }

    private void uykuMenu() {
        if (!bound) return;
        final int[] dk = {0, 15, 30, 60};
        String[] secenekler = {
                getString(R.string.uyku_kapat), getString(R.string.uyku_15),
                getString(R.string.uyku_30), getString(R.string.uyku_60)
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.uyku_zamanlayici)
                .setItems(secenekler, (d, which) -> {
                    svc.setUyku(dk[which]);
                    Toast.makeText(this, which == 0 ? R.string.uyku_iptal : R.string.uyku_kuruldu, Toast.LENGTH_SHORT).show();
                    guncelle();
                })
                .show();
    }

    private String sanatciAlbum(Song s) {
        String ar = (s.artist == null || s.artist.isEmpty() || "<unknown>".equals(s.artist)) ? "Bilinmeyen sanatçı" : s.artist;
        if (s.album != null && !s.album.isEmpty() && !"<unknown>".equals(s.album)) return ar + "  ·  " + s.album;
        return ar;
    }

    private String fmt(int ms) {
        if (ms < 0) ms = 0;
        int t = ms / 1000;
        int m = t / 60, sn = t % 60;
        return m + ":" + (sn < 10 ? "0" + sn : String.valueOf(sn));
    }
}
