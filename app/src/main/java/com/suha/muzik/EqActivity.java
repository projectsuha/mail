package com.suha.muzik;

import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import java.util.ArrayList;
import java.util.List;

/**
 * Walkman ses merkezi: cihazın donanım efektlerini (Effects / android.media.audiofx) sürer,
 * ayarları Ses ile kalıcı saklar. ClearAudio+ tek-dokunuş geliştirme, EQ ön ayarları, VPT surround.
 */
public class EqActivity extends AppCompatActivity {

    private PlaybackService svc;
    private boolean bound = false;
    private boolean kuruluyor = false;
    private LinearLayout root;
    private SeekBar[] bandSb;
    private Spinner eqSpin;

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
        kuruluyor = true;
        root.removeAllViews();
        final Effects fx = bound ? svc.getEffects() : null;
        if (fx == null || fx.eq == null) {
            metin(getString(R.string.once_cal));
            kuruluyor = false;
            return;
        }

        /* ── ClearAudio+ ── */
        SwitchCompat sw = new SwitchCompat(this);
        sw.setText("  ClearAudio+  (önerilen ayar)");
        sw.setTextColor(getResources().getColor(R.color.wk_text));
        sw.setTextSize(16);
        sw.setChecked(Ses.clear(this));
        sw.setPadding(0, dp(6), 0, dp(6));
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton b, boolean on) {
                if (kuruluyor) return;
                Ses.setClear(EqActivity.this, on);
                if (on) clearAudioUygula(fx, Ses.clearTon(EqActivity.this)); else duzle(fx);
                kur();
            }
        });
        root.addView(sw);

        /* ── ClearAudio+ tonu (yalnızca açıkken) ── */
        if (Ses.clear(this)) {
            TextView ipu = metin("Ton:");
            ipu.setTextColor(getResources().getColor(R.color.wk_text2));
            final String[] tonlar = {"Dengeli", "Canlı", "Yumuşak", "Vokal"};
            Spinner tonSp = new Spinner(this);
            tonSp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, tonlar));
            tonSp.setSelection(Math.max(0, Math.min(tonlar.length - 1, Ses.clearTon(this))));
            tonSp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> a, View v, int pos, long id) {
                    if (kuruluyor) return;
                    Ses.setClearTon(EqActivity.this, pos);
                    clearAudioUygula(fx, pos);
                    kur(); // kaydırıcıları yeni tona göre tazele
                }
                @Override public void onNothingSelected(AdapterView<?> a) { }
            });
            root.addView(tonSp);
        }

        /* ── Ekolayzır ── */
        baslik("Ekolayzır");
        eqSpin = new Spinner(this);
        final List<String> presetAd = new ArrayList<>();
        presetAd.add("Özel");
        short pc = fx.presetCount();
        for (short i = 0; i < pc; i++) presetAd.add(fx.presetName(i));
        eqSpin.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, presetAd));
        int eqp = Ses.eqPreset(this);
        eqSpin.setSelection(eqp >= 0 && eqp + 1 < presetAd.size() ? eqp + 1 : 0);
        eqSpin.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> a, View v, int pos, long id) {
                if (kuruluyor) return;
                if (pos == 0) { Ses.setEqPreset(EqActivity.this, -1); return; }
                fx.usePreset((short) (pos - 1));
                Ses.setEqPreset(EqActivity.this, pos - 1);
                bandlariKaydet(fx);
                bandlariYansit(fx); // kaydırıcıları ön ayara göre güncelle
            }
            @Override public void onNothingSelected(AdapterView<?> a) { }
        });
        root.addView(eqSpin);

        final short[] rng = fx.range();
        final short min = rng[0], max = rng[1];
        short n = fx.bands();
        bandSb = new SeekBar[n];
        for (short i = 0; i < n; i++) {
            final short band = i;
            int hz = fx.centerFreq(i) / 1000;
            metin(hz + " Hz");
            SeekBar sb = kaydirici(max - min, fx.getBand(i) - min, new Ayar() {
                @Override public void uygula(int p) {
                    fx.setBand(band, (short) (min + p));
                    Ses.setEqPreset(EqActivity.this, -1);
                    bandlariKaydet(fx);
                    if (!kuruluyor) eqSpin.setSelection(0);
                }
            });
            bandSb[i] = sb;
        }

        /* ── Clear Bass ── */
        baslik("Clear Bass");
        if (fx.bassVar()) kaydirici(1000, Ses.bass(this), new Ayar() {
            @Override public void uygula(int p) { fx.setBass(p); Ses.setBass(EqActivity.this, p); }
        });
        else metin("Bu cihaz Clear Bass (BassBoost) desteklemiyor.");

        /* ── VPT (sanal surround) ── */
        baslik("VPT (sanal surround)");
        if (fx.virtVar()) {
            final int[] guc = {0, 250, 500, 750, 1000};
            final String[] mod = {"Kapalı", "Stüdyo", "Kulüp", "Salon", "Arena"};
            Spinner vp = new Spinner(this);
            vp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, mod));
            vp.setSelection(enYakin(guc, Ses.virt(this)));
            vp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(AdapterView<?> a, View v, int pos, long id) {
                    if (kuruluyor) return;
                    fx.setVirtualizer(guc[pos]);
                    Ses.setVirt(EqActivity.this, guc[pos]);
                }
                @Override public void onNothingSelected(AdapterView<?> a) { }
            });
            root.addView(vp);
        } else metin("Bu cihaz VPT (Virtualizer) desteklemiyor.");

        /* ── Dinamik normalizer ── */
        baslik("Dinamik normalizer");
        kaydirici(2000, Ses.loud(this), new Ayar() {
            @Override public void uygula(int p) { fx.setLoudness(p); Ses.setLoud(EqActivity.this, p); }
        });

        /* ── Yankı ── */
        baslik("Yankı");
        Spinner sp = new Spinner(this);
        String[] presetler = {"Kapalı", "Küçük oda", "Orta oda", "Büyük oda", "Orta salon", "Büyük salon", "Plaka"};
        sp.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, presetler));
        sp.setSelection(Math.max(0, Math.min(presetler.length - 1, Ses.reverb(this))));
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> a, View v, int pos, long id) {
                if (kuruluyor) return;
                fx.setReverb((short) pos);
                Ses.setReverb(EqActivity.this, pos);
            }
            @Override public void onNothingSelected(AdapterView<?> a) { }
        });
        root.addView(sp);

        metin("");
        TextView not = metin("Not: Efektler cihazın donanım ses motorunu (android.media.audiofx) kullanır; başka uygulamalardaki \"ses geliştirici\" ile çakışabilir. DSEE HX / Clear Phase gibi Sony'ye özel işlemler donanım API'siyle birebir sağlanamaz; buradaki Clear Bass, VPT ve ClearAudio+ en yakın karşılıklardır.");
        not.setTextColor(Color.GRAY);

        kuruluyor = false;
    }

    /* ── ClearAudio+ / düzleştir ──
       Güçlendirilmiş: ton başına belirgin EQ eğrisi + Clear Bass + VPT + normalizer. */
    private void clearAudioUygula(Effects fx, int ton) {
        short[] rng = fx.range();
        final short min = rng[0], max = rng[1];
        short n = fx.bands();
        for (short i = 0; i < n; i++) {
            float pos = n <= 1 ? 0.5f : (i / (float) (n - 1)); // 0=bas ... 1=tiz
            float low  = Math.max(0f, 1f - pos / 0.35f);        // bas uç ağırlığı
            float high = Math.max(0f, (pos - 0.65f) / 0.35f);   // tiz uç ağırlığı
            float mid  = Math.max(0f, 1f - Math.abs(pos - 0.5f) / 0.30f); // orta ağırlık
            float g;                                             // -1..+1 (max oranı)
            switch (ton) {
                case 1: g =  0.95f * low + 1.00f * high - 0.05f * mid; break; // Canlı: parlak
                case 2: g =  0.95f * low - 0.35f * high;                break; // Yumuşak: sıcak
                case 3: g =  0.85f * mid - 0.25f * low - 0.15f * high;  break; // Vokal: orta öne
                default: g = 0.85f * low + 0.85f * high - 0.12f * mid;  break; // Dengeli
            }
            int mB = Math.round(g * max);
            if (mB > max) mB = max;
            if (mB < min) mB = min;
            fx.setBand(i, (short) mB);
        }
        bandlariKaydet(fx);
        Ses.setEqPreset(this, -1);

        int bass, virt, loud;
        switch (ton) {
            case 1: bass = 900; virt = 700; loud = 600; break; // Canlı
            case 2: bass = 850; virt = 400; loud = 300; break; // Yumuşak
            case 3: bass = 350; virt = 250; loud = 400; break; // Vokal
            default: bass = 800; virt = 550; loud = 450; break; // Dengeli
        }
        fx.setBass(bass);       Ses.setBass(this, bass);
        fx.setVirtualizer(virt); Ses.setVirt(this, virt);
        fx.setLoudness(loud);    Ses.setLoud(this, loud);
    }

    private void duzle(Effects fx) {
        short n = fx.bands();
        for (short i = 0; i < n; i++) fx.setBand(i, (short) 0);
        bandlariKaydet(fx);
        Ses.setEqPreset(this, -1);
        fx.setBass(0); Ses.setBass(this, 0);
        fx.setVirtualizer(0); Ses.setVirt(this, 0);
        fx.setLoudness(0); Ses.setLoud(this, 0);
    }

    private void bandlariKaydet(Effects fx) {
        short n = fx.bands();
        short[] v = new short[n];
        for (short i = 0; i < n; i++) v[i] = fx.getBand(i);
        Ses.bandDiziYaz(this, v);
    }

    private void bandlariYansit(Effects fx) {
        if (bandSb == null) return;
        short[] rng = fx.range();
        short min = rng[0];
        boolean onceki = kuruluyor;
        kuruluyor = true;
        for (int i = 0; i < bandSb.length; i++) {
            if (bandSb[i] != null) bandSb[i].setProgress(fx.getBand((short) i) - min);
        }
        kuruluyor = onceki;
    }

    private int enYakin(int[] dizi, int deger) {
        int en = 0, fark = Integer.MAX_VALUE;
        for (int i = 0; i < dizi.length; i++) {
            int d = Math.abs(dizi[i] - deger);
            if (d < fark) { fark = d; en = i; }
        }
        return en;
    }

    /* ── küçük yardımcılar ── */
    private void baslik(String t) {
        TextView tv = new TextView(this);
        tv.setText(t);
        tv.setTextSize(15);
        tv.setTypeface(tv.getTypeface(), Typeface.BOLD);
        tv.setAllCaps(true);
        tv.setTextColor(Tema.accent(this));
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

    private SeekBar kaydirici(int max, int deger, final Ayar a) {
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
        return sb;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
