package com.suha.muzik;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Adapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends AppCompatActivity implements PlaybackService.Listener {

    private static final int IZIN = 7;
    private static final int REQ_YEDEK = 11, REQ_GERI = 12;

    private PlaybackService svc;
    private boolean bound = false;

    private final List<Song> allSongs = new ArrayList<>();
    private final Map<Long, Song> byId = new java.util.HashMap<>();
    private List<Song> gosterilen = null;      // ekranda şarkı listesi varsa bu dolu (grup modunda null)
    private List<Song> drillSongs = null;      // bir gruba inildiğinde o grubun şarkıları
    private String drillPlaylist = null;       // inilen grup bir çalma listesiyse adı

    private int tab = 0;
    private boolean drilled = false;
    private boolean arama = false;
    private int sira = 0;          // 0 ad, 1 sanatçı, 2 tarih
    private boolean artan = true;  // sıralama yönü

    private static final int TAB_LISTE = 4, TAB_FAVORI = 5;
    private final String[] TABLAR = {
            "Şarkılar", "Albümler", "Sanatçılar", "Klasörler", "Listelerim", "Favoriler"
    };
    private final TextView[] tabViews = new TextView[6];

    private ListView list;
    private GridView grid;
    private HorizontalScrollView tabScroll;
    private LinearLayout tabBar;
    private EditText searchBox;
    private TextView drillBar, empty;
    private View bar;
    private ImageView barCover;
    private TextView barTitle, barArtist;
    private ImageButton barPlay, barNext, barEq;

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
        grid = findViewById(R.id.grid);
        tabScroll = findViewById(R.id.tabScroll);
        tabBar = findViewById(R.id.tabBar);
        searchBox = findViewById(R.id.searchBox);
        drillBar = findViewById(R.id.drillBar);
        empty = findViewById(R.id.empty);
        bar = findViewById(R.id.bar);
        barCover = findViewById(R.id.barCover);
        barTitle = findViewById(R.id.barTitle);
        barArtist = findViewById(R.id.barArtist);
        barPlay = findViewById(R.id.barPlay);
        barNext = findViewById(R.id.barNext);
        barEq = findViewById(R.id.barEq);

        // Vurgu + ikon renkleri (XML'deki statik turuncunun yerine seçili renk)
        int ac = Tema.accent(this);
        int beyaz = getResources().getColor(R.color.wk_text);
        drillBar.setTextColor(ac);
        barPlay.setColorFilter(beyaz);
        barNext.setColorFilter(beyaz);
        barEq.setColorFilter(ac);

        barPlay.setOnClickListener(v -> { if (bound) svc.togglePlay(); });
        barNext.setOnClickListener(v -> { if (bound) svc.next(); });
        barEq.setOnClickListener(v -> startActivity(new Intent(this, EqActivity.class)));
        bar.setOnClickListener(v -> { if (bound && svc.current() != null) acNowPlaying(); });

        drillBar.setOnClickListener(v -> { drilled = false; drillPlaylist = null; render(); });

        list.setOnItemClickListener((p, v, pos, id) -> onItem(pos));
        list.setOnItemLongClickListener((p, v, pos, id) -> { onUzunBas(pos); return true; });
        grid.setOnItemClickListener((p, v, pos, id) -> onGridItem(pos));

        kurTablar();
        kurArama();
        izinVeYukle();
        cokmeKaydiGoster();
    }

    /** Önceki açılışta çökme olduysa hata metnini göster + kopyalama imkânı sun. */
    private void cokmeKaydiGoster() {
        final String log = CrashLog.oku(this);
        if (log == null) return;
        final TextView tv = new TextView(this);
        tv.setText(log);
        tv.setTextSize(11);
        tv.setTextColor(getResources().getColor(R.color.wk_text2));
        tv.setTypeface(Typeface.MONOSPACE);
        int pad = dp(14);
        tv.setPadding(pad, pad, pad, pad);
        tv.setTextIsSelectable(true);
        android.widget.ScrollView sv = new android.widget.ScrollView(this);
        sv.addView(tv);
        new AlertDialog.Builder(this)
                .setTitle(R.string.cokme_baslik)
                .setView(sv)
                .setPositiveButton(R.string.cokme_kopyala, (d, w) -> {
                    try {
                        android.content.ClipboardManager cm =
                                (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                        if (cm != null) cm.setPrimaryClip(android.content.ClipData.newPlainText("cokme", log));
                        Toast.makeText(this, R.string.cokme_kopyalandi, Toast.LENGTH_SHORT).show();
                    } catch (Throwable ignored) {}
                })
                .setNegativeButton(R.string.cokme_temizle, (d, w) -> CrashLog.temizle(this))
                .show();
    }

    @Override protected void onStart() {
        super.onStart();
        Intent i = new Intent(this, PlaybackService.class);
        startService(i);
        bindService(i, conn, BIND_AUTO_CREATE);
        if (!allSongs.isEmpty()) render(); // favoriler sekmesi güncel kalsın
    }

    @Override protected void onStop() {
        super.onStop();
        if (bound) { svc.clearListener(this); unbindService(conn); bound = false; }
    }

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_search) { aramaAcKapa(); return true; }
        if (id == R.id.action_sort) { siralaMenu(); return true; }
        if (id == R.id.action_new_playlist) { yeniListeDialog(null); return true; }
        if (id == R.id.action_shuffle_all) { karisikTumu(); return true; }
        if (id == R.id.action_theme) { temaMenu(); return true; }
        if (id == R.id.action_backup) { yedekle(); return true; }
        if (id == R.id.action_restore) { geriYukle(); return true; }
        return super.onOptionsItemSelected(item);
    }

    @Override public void onBackPressed() {
        if (arama) { aramaKapat(); return; }
        if (drilled) { drilled = false; drillPlaylist = null; render(); return; }
        super.onBackPressed();
    }

    /* ── izin / yükleme ── */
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
        allSongs.clear();
        allSongs.addAll(SongStore.tara(this));
        byId.clear();
        for (Song s : allSongs) byId.put(s.id, s);
        siralaDizi();
        if (allSongs.isEmpty()) Toast.makeText(this, R.string.muzik_yok, Toast.LENGTH_LONG).show();
        render();
    }

    /* ── sekmeler ── */
    private void kurTablar() {
        for (int i = 0; i < TABLAR.length; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(TABLAR[i]);
            tv.setTextSize(15);
            tv.setPadding(dp(16), dp(14), dp(16), dp(14));
            tv.setOnClickListener(v -> secTab(idx));
            tabViews[i] = tv;
            tabBar.addView(tv);
        }
        stilTablar();
    }

    private void secTab(int i) {
        if (arama) aramaKapat();
        tab = i;
        drilled = false;
        drillPlaylist = null;
        stilTablar();
        render();
    }

    private void stilTablar() {
        for (int i = 0; i < tabViews.length; i++) {
            boolean akt = (i == tab) && !arama;
            tabViews[i].setTextColor(akt ? Tema.accent(this) : getResources().getColor(R.color.wk_text2));
            tabViews[i].setTypeface(null, akt ? Typeface.BOLD : Typeface.NORMAL);
        }
    }

    /* ── arama ── */
    private void kurArama() {
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { if (arama) render(); }
            @Override public void afterTextChanged(Editable s) { }
        });
    }

    private void aramaAcKapa() { if (arama) aramaKapat(); else aramaAc(); }

    private void aramaAc() {
        arama = true;
        drilled = false;
        searchBox.setVisibility(View.VISIBLE);
        tabScroll.setVisibility(View.GONE);
        searchBox.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(searchBox, InputMethodManager.SHOW_IMPLICIT);
        stilTablar();
        render();
    }

    private void aramaKapat() {
        arama = false;
        searchBox.setText("");
        searchBox.setVisibility(View.GONE);
        tabScroll.setVisibility(View.VISIBLE);
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
        stilTablar();
        render();
    }

    private void karisikTumu() {
        if (!bound || allSongs.isEmpty()) return;
        svc.setKarisik(true);
        svc.setQueue(allSongs, new java.util.Random().nextInt(allSongs.size()));
        acNowPlaying();
    }

    /* ── içerik oluşturma ── */
    private void render() {
        if (arama) {
            String q = searchBox.getText().toString().trim().toLowerCase(Locale.getDefault());
            drillBar.setVisibility(View.GONE);
            if (q.isEmpty()) { setSongs(allSongs, null); return; }
            setSongs(suz(q), getString(R.string.bos_sonuc));
            return;
        }
        if (drilled && drillSongs != null) {
            drillBar.setVisibility(View.VISIBLE);
            setSongs(drillSongs, null);
            return;
        }
        drillBar.setVisibility(View.GONE);
        switch (tab) {
            case 1: setGrid(gruplarAlbum()); break;
            case 2: setGroups(gruplarSanatci(), getString(R.string.muzik_yok)); break;
            case 3: setGroups(gruplarKlasor(), getString(R.string.muzik_yok)); break;
            case TAB_LISTE: setGroups(gruplarListe(), getString(R.string.bos_liste)); break;
            case TAB_FAVORI: setSongs(favoriler(), getString(R.string.bos_favori)); break;
            default: setSongs(allSongs, null); break;
        }
    }

    private void gorunum(boolean gridMi) {
        grid.setVisibility(gridMi ? View.VISIBLE : View.GONE);
        list.setVisibility(gridMi ? View.GONE : View.VISIBLE);
    }

    private void setSongs(List<Song> s, String bosMetin) {
        gosterilen = s;
        gorunum(false);
        list.setFastScrollEnabled(s.size() > 20);
        list.setAdapter(new SongAdapter(this, s));
        bosDurum(s.isEmpty(), bosMetin);
    }

    private void setGroups(List<Grup> g, String bosMetin) {
        gosterilen = null;
        gorunum(false);
        list.setFastScrollEnabled(false);
        list.setAdapter(new GroupAdapter(this, g));
        bosDurum(g.isEmpty(), bosMetin);
    }

    private void setGrid(List<Grup> g) {
        gosterilen = null;
        gorunum(true);
        grid.setAdapter(new GridAdapter(this, g));
        bosDurum(g.isEmpty(), getString(R.string.muzik_yok));
    }

    private void onGridItem(int pos) {
        GridAdapter ad = (GridAdapter) grid.getAdapter();
        if (ad == null) return;
        Grup g = ad.getItem(pos);
        if (g == null) return;
        drilled = true;
        drillSongs = g.sarkilar;
        drillPlaylist = null;
        drillBar.setText("‹   " + g.ad);
        render();
    }

    private void bosDurum(boolean bos, String metin) {
        if (bos && metin != null) {
            empty.setText(metin);
            empty.setVisibility(View.VISIBLE);
        } else {
            empty.setVisibility(View.GONE);
        }
    }

    private void onItem(int pos) {
        Adapter ad = list.getAdapter();
        if (ad instanceof GroupAdapter) {
            Grup g = ((GroupAdapter) ad).getItem(pos);
            if (g == null) return;
            drilled = true;
            drillSongs = g.sarkilar;
            drillPlaylist = (tab == TAB_LISTE && !arama && Playlists.varMi(this, g.ad)) ? g.ad : null;
            drillBar.setText("‹   " + g.ad);
            render();
        } else {
            if (bound && gosterilen != null && pos >= 0 && pos < gosterilen.size()) {
                svc.setQueue(gosterilen, pos);
                acNowPlaying();
            }
        }
    }

    /* ── gruplar ── */
    private List<Song> suz(String q) {
        List<Song> r = new ArrayList<>();
        for (Song s : allSongs) {
            if (ic(s.title, q) || ic(s.artist, q) || ic(s.album, q)) r.add(s);
        }
        return r;
    }

    private boolean ic(String v, String q) {
        return v != null && v.toLowerCase(Locale.getDefault()).contains(q);
    }

    private List<Grup> gruplarAlbum() {
        Map<Long, Grup> m = new LinkedHashMap<>();
        for (Song s : allSongs) {
            Grup g = m.get(s.albumId);
            if (g == null) {
                g = new Grup(ad(s.album, "Bilinmeyen albüm"), ad(s.artist, "Bilinmeyen sanatçı"), s.albumId);
                m.put(s.albumId, g);
            }
            g.sarkilar.add(s);
        }
        return sayili(new ArrayList<>(m.values()));
    }

    private List<Grup> gruplarSanatci() {
        Map<String, Grup> m = new LinkedHashMap<>();
        for (Song s : allSongs) {
            String key = ad(s.artist, "Bilinmeyen sanatçı");
            Grup g = m.get(key);
            if (g == null) { g = new Grup(key, "", s.albumId); m.put(key, g); }
            g.sarkilar.add(s);
        }
        return sayili(new ArrayList<>(m.values()));
    }

    private List<Grup> gruplarKlasor() {
        Map<String, Grup> m = new LinkedHashMap<>();
        for (Song s : allSongs) {
            String path = s.data != null ? s.data : "";
            int sl = path.lastIndexOf('/');
            String dir = sl > 0 ? path.substring(0, sl) : "/";
            String ad = sl > 0 ? dir.substring(dir.lastIndexOf('/') + 1) : dir;
            Grup g = m.get(dir);
            if (g == null) { g = new Grup(ad.isEmpty() ? dir : ad, "", s.albumId); m.put(dir, g); }
            g.sarkilar.add(s);
        }
        return sayili(new ArrayList<>(m.values()));
    }

    /** Alt satırı boş olan gruplara "N şarkı" yazar; ada göre sıralar. */
    private List<Grup> sayili(List<Grup> g) {
        for (Grup x : g) {
            if (x.alt == null || x.alt.isEmpty()) x.alt = x.sarkilar.size() + " şarkı";
        }
        java.util.Collections.sort(g, (a, b) -> a.ad.compareToIgnoreCase(b.ad));
        return g;
    }

    private List<Song> favoriler() {
        Set<String> ids = Fav.ids(this);
        List<Song> r = new ArrayList<>();
        for (Song s : allSongs) if (ids.contains(String.valueOf(s.id))) r.add(s);
        return r;
    }

    private static final String AKILLI_COK = "⭐  En çok çalınanlar";
    private static final String AKILLI_SON = "🕒  Son çalınanlar";

    private List<Grup> gruplarListe() {
        List<Grup> r = new ArrayList<>();
        // Akıllı listeler (otomatik) — en üstte
        List<Song> cok = idlerdenSarki(Stats.enCok(this, 100));
        if (!cok.isEmpty()) {
            Grup g = new Grup(AKILLI_COK, cok.size() + " şarkı", cok.get(0).albumId);
            g.sarkilar.addAll(cok);
            r.add(g);
        }
        List<Song> son = idlerdenSarki(Stats.sonCalinan(this, 100));
        if (!son.isEmpty()) {
            Grup g = new Grup(AKILLI_SON, son.size() + " şarkı", son.get(0).albumId);
            g.sarkilar.addAll(son);
            r.add(g);
        }
        for (String ad : Playlists.adlar(this)) {
            List<Song> ss = listeSarkilari(ad);
            Grup g = new Grup(ad, ss.size() + " şarkı", ss.isEmpty() ? -1 : ss.get(0).albumId);
            g.sarkilar.addAll(ss);
            r.add(g);
        }
        return r;
    }

    private List<Song> listeSarkilari(String ad) {
        return idlerdenSarki(Playlists.ids(this, ad));
    }

    private List<Song> idlerdenSarki(List<Long> ids) {
        List<Song> r = new ArrayList<>();
        for (Long id : ids) { Song s = byId.get(id); if (s != null) r.add(s); }
        return r;
    }

    /* ── uzun basma menüleri ── */
    private void onUzunBas(int pos) {
        Adapter ad = list.getAdapter();
        if (ad instanceof GroupAdapter) {
            if (tab == TAB_LISTE && !arama && !drilled) {
                Grup g = ((GroupAdapter) ad).getItem(pos);
                if (g != null && Playlists.varMi(this, g.ad)) listeMenu(g.ad);
            }
            return;
        }
        if (gosterilen == null || pos < 0 || pos >= gosterilen.size()) return;
        sarkiMenu(gosterilen.get(pos), pos);
    }

    private void sarkiMenu(final Song s, final int pos) {
        boolean fav = Fav.has(this, s.id);
        final List<String> met = new ArrayList<>();
        final List<Integer> kod = new ArrayList<>();
        met.add("Çal"); kod.add(0);
        met.add("Sıraya ekle"); kod.add(1);
        met.add(fav ? getString(R.string.fav_cikar2) : getString(R.string.fav_ekle2)); kod.add(2);
        met.add(getString(R.string.listeye_ekle)); kod.add(3);
        met.add(getString(R.string.albume_git)); kod.add(5);
        met.add(getString(R.string.sanatciya_git)); kod.add(6);
        if (drillPlaylist != null) { met.add(getString(R.string.listeden_cikar)); kod.add(4); }
        new AlertDialog.Builder(this)
                .setTitle(s.title)
                .setItems(met.toArray(new String[0]), (d, w) -> {
                    switch (kod.get(w)) {
                        case 0: if (bound) { svc.setQueue(gosterilen, pos); acNowPlaying(); } break;
                        case 1: if (bound) { svc.kuyrugaEkle(s); Toast.makeText(this, R.string.siraya_eklendi, Toast.LENGTH_SHORT).show(); } break;
                        case 2:
                            Fav.toggle(this, s.id);
                            if (tab == TAB_FAVORI && !drilled) render();
                            break;
                        case 3: listeyeEkleDialog(s); break;
                        case 5: albumeGit(s); break;
                        case 6: sanatciyaGit(s); break;
                        case 4:
                            if (drillPlaylist != null) {
                                Playlists.cikar(this, drillPlaylist, s.id);
                                drillSongs = listeSarkilari(drillPlaylist);
                                Toast.makeText(this, R.string.listeden_cikti, Toast.LENGTH_SHORT).show();
                                render();
                            }
                            break;
                    }
                })
                .show();
    }

    private void listeMenu(final String ad) {
        new AlertDialog.Builder(this)
                .setTitle(ad)
                .setItems(new String[]{getString(R.string.liste_sil)}, (d, w) -> {
                    Playlists.sil(this, ad);
                    Toast.makeText(this, R.string.liste_silindi, Toast.LENGTH_SHORT).show();
                    render();
                })
                .show();
    }

    private void listeyeEkleDialog(final Song s) {
        final List<String> adlar = Playlists.adlar(this);
        final String[] items = new String[adlar.size() + 1];
        items[0] = getString(R.string.yeni_liste);
        for (int i = 0; i < adlar.size(); i++) items[i + 1] = adlar.get(i);
        new AlertDialog.Builder(this)
                .setTitle(R.string.listeye_ekle)
                .setItems(items, (d, w) -> {
                    if (w == 0) yeniListeDialog(s);
                    else {
                        Playlists.ekle(this, adlar.get(w - 1), s.id);
                        Toast.makeText(this, R.string.liste_eklendi, Toast.LENGTH_SHORT).show();
                        if (tab == TAB_LISTE) render();
                    }
                })
                .show();
    }

    private void yeniListeDialog(final Song s) {
        final EditText e = new EditText(this);
        e.setHint(R.string.liste_adi);
        e.setSingleLine(true);
        e.setTextColor(getResources().getColor(R.color.wk_text));
        int pad = dp(16);
        e.setPadding(pad, dp(8), pad, dp(8));
        new AlertDialog.Builder(this)
                .setTitle(R.string.yeni_liste)
                .setView(e)
                .setPositiveButton(R.string.olustur, (d, w) -> {
                    String ad = e.getText().toString().trim();
                    if (ad.isEmpty()) return;
                    Playlists.olustur(this, ad);
                    if (s != null) {
                        Playlists.ekle(this, ad, s.id);
                        Toast.makeText(this, R.string.liste_eklendi, Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, R.string.liste_olustu, Toast.LENGTH_SHORT).show();
                    }
                    if (tab == TAB_LISTE) render();
                })
                .setNegativeButton(R.string.vazgec, null)
                .show();
    }

    private String ad(String v, String bos) {
        return (v == null || v.isEmpty() || "<unknown>".equals(v)) ? bos : v;
    }

    /* ── sıralama ── */
    private void siralaDizi() {
        java.util.Comparator<Song> c;
        if (sira == 1) {
            c = new java.util.Comparator<Song>() {
                @Override public int compare(Song a, Song b) {
                    int x = ad(a.artist, "").compareToIgnoreCase(ad(b.artist, ""));
                    return x != 0 ? x : a.title.compareToIgnoreCase(b.title);
                }
            };
        } else if (sira == 2) {
            c = new java.util.Comparator<Song>() {
                @Override public int compare(Song a, Song b) { return Long.compare(a.added, b.added); }
            };
        } else {
            c = new java.util.Comparator<Song>() {
                @Override public int compare(Song a, Song b) { return a.title.compareToIgnoreCase(b.title); }
            };
        }
        java.util.Collections.sort(allSongs, c);
        if (!artan) java.util.Collections.reverse(allSongs);
    }

    private void siralaMenu() {
        String[] items = {"Ad (A-Z)", "Sanatçı", "En yeni eklenen", "En eski eklenen"};
        new AlertDialog.Builder(this)
                .setTitle(R.string.sirala)
                .setItems(items, (d, w) -> {
                    switch (w) {
                        case 1: sira = 1; artan = true; break;
                        case 2: sira = 2; artan = false; break;
                        case 3: sira = 2; artan = true; break;
                        default: sira = 0; artan = true; break;
                    }
                    siralaDizi();
                    drilled = false; drillPlaylist = null;
                    render();
                })
                .show();
    }

    /* ── albüme / sanatçıya git ── */
    private void albumeGit(Song s) {
        if (arama) aramaKapat();
        tab = 1; stilTablar();
        for (Grup g : gruplarAlbum()) {
            if (g.albumId == s.albumId) {
                drilled = true; drillPlaylist = null; drillSongs = g.sarkilar;
                drillBar.setText("‹   " + g.ad); render(); return;
            }
        }
        drilled = false; render();
    }

    private void sanatciyaGit(Song s) {
        if (arama) aramaKapat();
        tab = 2; stilTablar();
        String key = ad(s.artist, "Bilinmeyen sanatçı");
        for (Grup g : gruplarSanatci()) {
            if (g.ad.equals(key)) {
                drilled = true; drillPlaylist = null; drillSongs = g.sarkilar;
                drillBar.setText("‹   " + g.ad); render(); return;
            }
        }
        drilled = false; render();
    }

    /* ── tema (vurgu rengi) ── */
    private void temaMenu() {
        int sec = Tema.secili(this);
        String[] items = new String[Tema.ADLAR.length];
        for (int i = 0; i < items.length; i++) items[i] = (i == sec ? "●  " : "○  ") + Tema.ADLAR[i];
        new AlertDialog.Builder(this)
                .setTitle(R.string.tema_rengi)
                .setItems(items, (d, w) -> {
                    Tema.set(this, w);
                    recreate(); // yeni vurgu rengini uygula
                })
                .show();
    }

    /* ── yedekleme / geri yükleme (JSON, SAF) ── */
    private void yedekle() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "suha_muzik_yedek.json");
        try { startActivityForResult(i, REQ_YEDEK); }
        catch (Throwable t) { Toast.makeText(this, R.string.yedek_hata, Toast.LENGTH_LONG).show(); }
    }

    private void geriYukle() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try { startActivityForResult(i, REQ_GERI); }
        catch (Throwable t) { Toast.makeText(this, R.string.yedek_hata, Toast.LENGTH_LONG).show(); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (req == REQ_YEDEK) yedekYaz(uri);
        else if (req == REQ_GERI) yedekOku(uri);
    }

    private void yedekYaz(Uri uri) {
        try {
            org.json.JSONObject kok = new org.json.JSONObject();
            kok.put("surum", 1);
            org.json.JSONArray fav = new org.json.JSONArray();
            for (String id : Fav.ids(this)) fav.put(id);
            kok.put("favoriler", fav);
            kok.put("listeler", Playlists.disaAktar(this));
            java.io.OutputStream os = getContentResolver().openOutputStream(uri, "w");
            if (os == null) throw new java.io.IOException();
            os.write(kok.toString(2).getBytes("UTF-8"));
            os.close();
            Toast.makeText(this, R.string.yedek_alindi, Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            Toast.makeText(this, R.string.yedek_hata, Toast.LENGTH_LONG).show();
        }
    }

    private void yedekOku(Uri uri) {
        try {
            java.io.InputStream is = getContentResolver().openInputStream(uri);
            if (is == null) throw new java.io.IOException();
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            org.json.JSONObject kok = new org.json.JSONObject(new String(bos.toByteArray(), "UTF-8"));
            java.util.Set<String> fav = new java.util.HashSet<>();
            org.json.JSONArray fa = kok.optJSONArray("favoriler");
            if (fa != null) for (int i = 0; i < fa.length(); i++) fav.add(fa.optString(i));
            Fav.yaz(this, fav);
            Playlists.iceAktar(this, kok.optJSONObject("listeler"));
            Toast.makeText(this, R.string.yedek_yuklendi, Toast.LENGTH_SHORT).show();
            render();
        } catch (Throwable t) {
            Toast.makeText(this, R.string.yedek_gecersiz, Toast.LENGTH_LONG).show();
        }
    }

    /* ── alt çubuk ── */
    @Override public void onDegisti() {
        runOnUiThread(() -> {
            final Song cur = bound ? svc.current() : null;
            if (cur == null) { bar.setVisibility(View.GONE); return; }
            bar.setVisibility(View.VISIBLE);
            barTitle.setText(cur.title);
            barArtist.setText(ad(cur.artist, "Bilinmeyen sanatçı"));
            barPlay.setImageResource(svc.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
            barPlay.setColorFilter(getResources().getColor(R.color.wk_text));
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

    private void acNowPlaying() { startActivity(new Intent(this, NowPlayingActivity.class)); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
