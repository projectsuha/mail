package com.suha.muzik;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Çalma sayısı ve son çalma zamanı — "En çok çalınanlar" ve "Son çalınanlar" akıllı listeleri için. */
public class Stats {
    private static final String PREF = "suha_stats";
    private static final String SAYI = "sayi";   // {id: adet}
    private static final String SON = "son";     // {id: zamanDamgasi}

    private static SharedPreferences p(Context c) { return c.getSharedPreferences(PREF, Context.MODE_PRIVATE); }

    private static JSONObject oku(Context c, String k) {
        try { return new JSONObject(p(c).getString(k, "{}")); } catch (Throwable t) { return new JSONObject(); }
    }

    /** Bir şarkı çalınca çağrılır: sayacı artırır, son çalma zamanını günceller. */
    public static void cal(Context c, long id) {
        try {
            JSONObject s = oku(c, SAYI), l = oku(c, SON);
            String k = String.valueOf(id);
            s.put(k, s.optInt(k, 0) + 1);
            l.put(k, System.currentTimeMillis());
            p(c).edit().putString(SAYI, s.toString()).putString(SON, l.toString()).apply();
        } catch (Throwable ignored) {}
    }

    public static int sayi(Context c, long id) { return oku(c, SAYI).optInt(String.valueOf(id), 0); }

    /** En çok çalınan şarkı kimlikleri (çoktan aza), en fazla n tane. */
    public static List<Long> enCok(Context c, int n) { return sirala(oku(c, SAYI), n); }

    /** Son çalınan şarkı kimlikleri (yeniden eskiye), en fazla n tane. */
    public static List<Long> sonCalinan(Context c, int n) { return sirala(oku(c, SON), n); }

    private static List<Long> sirala(final JSONObject o, int n) {
        List<String> anahtar = new ArrayList<>();
        java.util.Iterator<String> it = o.keys();
        while (it.hasNext()) anahtar.add(it.next());
        Collections.sort(anahtar, new Comparator<String>() {
            @Override public int compare(String a, String b) {
                long va = o.optLong(a, 0), vb = o.optLong(b, 0);
                return Long.compare(vb, va); // azalan
            }
        });
        List<Long> r = new ArrayList<>();
        for (int i = 0; i < anahtar.size() && i < n; i++) {
            try { r.add(Long.parseLong(anahtar.get(i))); } catch (Throwable ignored) {}
        }
        return r;
    }
}
