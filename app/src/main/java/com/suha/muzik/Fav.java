package com.suha.muzik;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

/** Sık kullanılanlar (favori şarkı kimlikleri) — SharedPreferences'ta saklanır. */
public class Fav {
    private static final String PREF = "suha_fav";
    private static final String KEY = "ids";

    public static Set<String> ids(Context c) {
        // StringSet geri döndürülen küme değiştirilmemeli → kopyala.
        return new HashSet<>(c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
                .getStringSet(KEY, new HashSet<String>()));
    }

    public static boolean has(Context c, long id) {
        return ids(c).contains(String.valueOf(id));
    }

    /** Yedekten geri yükleme: tüm favori kümesini değiştirir. */
    public static void yaz(Context c, Set<String> ids) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
                .putStringSet(KEY, new HashSet<>(ids)).apply();
    }

    /** Favoriyi aç/kapat; yeni durumu döndürür (true = artık favori). */
    public static boolean toggle(Context c, long id) {
        Set<String> s = ids(c);
        String k = String.valueOf(id);
        boolean now;
        if (s.contains(k)) { s.remove(k); now = false; } else { s.add(k); now = true; }
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putStringSet(KEY, s).apply();
        return now;
    }
}
