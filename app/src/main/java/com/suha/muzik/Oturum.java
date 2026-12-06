package com.suha.muzik;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/** Son oturum durumu: çalma sırası, konum, karışık/tekrar — açılışta geri yüklenir. */
public class Oturum {
    private static final String PREF = "suha_oturum";

    private static SharedPreferences p(Context c) { return c.getSharedPreferences(PREF, Context.MODE_PRIVATE); }

    public static void kuyrukKaydet(Context c, List<Song> kuyruk, int index, boolean karisik, int tekrar) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < kuyruk.size(); i++) { if (i > 0) sb.append(','); sb.append(kuyruk.get(i).id); }
        p(c).edit()
                .putString("kuyruk", sb.toString())
                .putInt("index", index)
                .putBoolean("karisik", karisik)
                .putInt("tekrar", tekrar)
                .apply();
    }

    public static void konumKaydet(Context c, int ms) { p(c).edit().putInt("konum", ms).apply(); }

    public static List<Long> kuyruk(Context c) {
        List<Long> r = new ArrayList<>();
        String s = p(c).getString("kuyruk", "");
        if (s == null || s.isEmpty()) return r;
        for (String x : s.split(",")) { try { r.add(Long.parseLong(x.trim())); } catch (Throwable ignored) {} }
        return r;
    }

    public static int index(Context c)   { return p(c).getInt("index", 0); }
    public static int konum(Context c)   { return p(c).getInt("konum", 0); }
    public static boolean karisik(Context c) { return p(c).getBoolean("karisik", false); }
    public static int tekrar(Context c)  { return p(c).getInt("tekrar", 0); }
}
