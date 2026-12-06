package com.suha.muzik;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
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
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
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
        grid = findViewById(R.id.grid);
        tabScroll = findViewById(R.id.tabScroll);
        tabBar = findViewById(R.id.tabBar);
        searchBox = findViewById(R.id.searchBox);
        drillBar = findViewById(R.id.drillBar);
        empty = findViewById(R.id.empty);
        bar = findViewById(R.id.bar);
        barCover = findViewById(R.id.barCover);
        barTitle = findViewById(R.id.barTitle);
        barPlay = findViewById(R.id.barPlay);

        barPlay.setOnClickListener(v -> { if (bound) svc.togglePlay(); });
        findViewById(R.id.barNext).setOnClickListener(v -> { if (bound) svc.next(); });
        findViewById(R.id.barEq).setOnClickListener(v -> startActivity(new Intent(this, EqActivity.class)));
        bar.setOnClickListener(v -> { if (bound && svc.current() != null) acNowPlaying(); });

        drillBar.setOnClickListener(v -> { drilled = false; drillPlaylist = null; render(); });

        list.setOnItemClickListener((p, v, pos, id) -> onItem(pos));
        list.setOnItemLongClickListener((p, v, pos, id) -> { onUzunBas(pos); return true; });
        grid.setOnItemClickListener((p, v, pos, id) -> onGridItem(pos));

        kurTablar();
        kurArama();
        izinVeYukle();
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
            tabViews[i].setTextColor(getResources().getColor(akt ? R.color.wk_accent : R.color.wk_text2));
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
            drillPlaylist = (tab == TAB_LISTE && !arama) ? g.ad : null;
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

    private List<Grup> gruplarListe() {
        List<Grup> r = new ArrayList<>();
        for (String ad : Playlists.adlar(this)) {
            List<Song> ss = listeSarkilari(ad);
            Grup g = new Grup(ad, ss.size() + " şarkı", ss.isEmpty() ? -1 : ss.get(0).albumId);
            g.sarkilar.addAll(ss);
            r.add(g);
        }
        return r;
    }

    private List<Song> listeSarkilari(String ad) {
        List<Song> r = new ArrayList<>();
        for (Long id : Playlists.ids(this, ad)) { Song s = byId.get(id); if (s != null) r.add(s); }
        return r;
    }

    /* ── uzun basma menüleri ── */
    private void onUzunBas(int pos) {
        Adapter ad = list.getAdapter();
        if (ad instanceof GroupAdapter) {
            if (tab == TAB_LISTE && !arama && !drilled) {
                Grup g = ((GroupAdapter) ad).getItem(pos);
                if (g != null) listeMenu(g.ad);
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

    /* ── alt çubuk ── */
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

    private void acNowPlaying() { startActivity(new Intent(this, NowPlayingActivity.class)); }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
