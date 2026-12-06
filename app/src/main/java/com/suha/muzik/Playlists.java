package com.suha.muzik;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Çalma listeleri — ad → sıralı şarkı kimlikleri. SharedPreferences'ta JSON olarak saklanır. */
public class Playlists {
    private static final String PREF = "suha_listeler";
    private static final String KEY = "data";

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private static JSONObject oku(Context c) {
        try { return new JSONObject(p(c).getString(KEY, "{}")); }
        catch (Throwable t) { return new JSONObject(); }
    }

    private static void yaz(Context c, JSONObject o) {
        p(c).edit().putString(KEY, o.toString()).apply();
    }

    /** Liste adları (alfabetik). */
    public static List<String> adlar(Context c) {
        JSONObject o = oku(c);
        List<String> r = new ArrayList<>();
        java.util.Iterator<String> it = o.keys();
        while (it.hasNext()) r.add(it.next());
        Collections.sort(r, String.CASE_INSENSITIVE_ORDER);
        return r;
    }

    public static boolean varMi(Context c, String ad) { return oku(c).has(ad); }

    /** Listedeki şarkı kimlikleri (sıralı). */
    public static List<Long> ids(Context c, String ad) {
        List<Long> r = new ArrayList<>();
        JSONArray a = oku(c).optJSONArray(ad);
        if (a != null) for (int i = 0; i < a.length(); i++) r.add(a.optLong(i));
        return r;
    }

    /** Boş liste oluşturur (varsa dokunmaz). false = aynı adda liste zaten var. */
    public static boolean olustur(Context c, String ad) {
        ad = ad == null ? "" : ad.trim();
        if (ad.isEmpty()) return false;
        JSONObject o = oku(c);
        if (o.has(ad)) return false;
        try { o.put(ad, new JSONArray()); yaz(c, o); return true; } catch (Throwable t) { return false; }
    }

    /** Şarkıyı listeye ekler (zaten varsa tekrar eklemez). */
    public static void ekle(Context c, String ad, long id) {
        JSONObject o = oku(c);
        JSONArray a = o.optJSONArray(ad);
        try {
            if (a == null) a = new JSONArray();
            for (int i = 0; i < a.length(); i++) if (a.optLong(i) == id) return;
            a.put(id);
            o.put(ad, a);
            yaz(c, o);
        } catch (Throwable ignored) {}
    }

    /** Şarkıyı listeden çıkarır. */
    public static void cikar(Context c, String ad, long id) {
        JSONObject o = oku(c);
        JSONArray a = o.optJSONArray(ad);
        if (a == null) return;
        JSONArray yeni = new JSONArray();
        for (int i = 0; i < a.length(); i++) if (a.optLong(i) != id) yeni.put(a.optLong(i));
        try { o.put(ad, yeni); yaz(c, o); } catch (Throwable ignored) {}
    }

    public static void sil(Context c, String ad) {
        JSONObject o = oku(c);
        o.remove(ad);
        yaz(c, o);
    }

    /** Dışa aktarma için tüm listeleri döndürür (ad → kimlik dizisi). */
    public static JSONObject disaAktar(Context c) { return oku(c); }

    /** Geri yükleme: tüm listeleri verilen JSON ile değiştirir. */
    public static void iceAktar(Context c, JSONObject o) { if (o != null) yaz(c, o); }
}
