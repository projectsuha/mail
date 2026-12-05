package com.suha.muzik;

import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Color;
import android.os.Bundle;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/** Stüdyo: cihazın donanım efektlerini (Effects) kaydırıcılarla sürer. */
public class EqActivity extends AppCompatActivity {

    private PlaybackService svc;
    private boolean bound = false;
    private LinearLayout root;

    private interface Ayar { void uygula(int deger); }

    private final ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName n, IBinder b) {
            svc = ((PlaybackService.LocalBinder) b).get();
            bound = true;
            kur();
        }
        @Override public void onServiceDisconnected(ComponentName n) { bound = false; }
    };

    @Override protected void onCreate(Bundle s) {
        super.onCreate(s);
        setContentView(R.layout.activity_eq);
        root = findViewById(R.id.eqRoot);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(R.string.studyo);
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
    }

    @Override protected void onStart() {
        super.onStart();
        bindService(new Intent(this, PlaybackService.class), conn, BIND_AUTO_CREATE);
    }

    @Override protected void onStop() {
        super.onStop();
        if (bound) { unbindService(conn); bound = false; }
    }

    @Override public boolean onSupportNavigateUp() { finish(); return true; }

    private void kur() {
        root.removeAllViews();
        Effects fx = bound ? svc.getEffects() : null;
        if (fx == null || fx.eq == null) {
            metin(getString(R.string.once_cal));
            return;
        }

        /* ── Ekolayzır ── */
        baslik("Ekolayzır");
        final short[] rng = fx.range();
        final short min = rng[0], max = rng[1];
        short n = fx.bands();
        for (short i = 0; i < n; i++) {
            final short band = i;
            int hz = fx.centerFreq(i) / 1000;
            metin(hz + " Hz");
            kaydirici(max - min, fx.getBand(i) - min, p -> fx.setBand(band, (short) (min + p)));
        }

        /* ── BassBoost ── */
        baslik("Dinamik bas");
        if (fx.bassVar()) kaydirici(1000, 0, fx::setBass);
        else metin("Bu cihaz BassBoost desteklemiyor.");

        /* ── Virtualizer (sanal surround) ── */
        baslik("Sanal surround");
        if (fx.virtVar()) kaydirici(1000, 0, fx::setVirtualizer);
        else metin("Bu cihaz Virtualizer desteklemiyor.");

        /* ── LoudnessEnhancer ── */
        baslik("Ses yükseltici");
        kaydirici(2000, 0, fx::setLoudness); // 0..2000 mB

        /* ── PresetReverb (yankı) ── */
        baslik("Yankı");
        Spinner sp = new Spinner(this);
        String[] presetler = {"Kapalı", "Küçük oda", "Orta oda", "Büyük oda", "Orta salon", "Büyük salon", "Plaka"};
        sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, presetler));
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> a, View v, int pos, long id) { fx.setReverb((short) pos); }
            @Override public void onNothingSelected(AdapterView<?> a) { }
        });
        root.addView(sp);

        metin("");
        TextView not = metin("Not: Efektler cihazın donanım ses motorunu (android.media.audiofx) kullanır; başka uygulamalardaki \"ses geliştirici\" ile çakışabilir.");
        not.setTextColor(Color.GRAY);
    }

    /* ── küçük yardımcılar ── */
    private void baslik(String t) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setTextSize(15);
        tv.setTypeface(tv.getTypeface(), android.graphics.Typeface.BOLD);
        tv.setAllCaps(true);
        tv.setTextColor(getResources().getColor(R.color.wk_accent));
        tv.setPadding(0, dp(20), 0, dp(4));
        root.addView(tv);
    }

    private TextView metin(String t) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setPadding(0, dp(6), 0, 0);
        root.addView(tv);
        return tv;
    }

    private void kaydirici(int max, int deger, final Ayar a) {
        SeekBar sb = new SeekBar(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER_VERTICAL;
        sb.setLayoutParams(lp);
        sb.setMax(Math.max(1, max));
        sb.setProgress(Math.max(0, Math.min(max, deger)));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean user) { if (user) a.uygula(p); }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        });
        root.addView(sb);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
