package com.suha.muzik;

import android.content.Context;
import android.content.SharedPreferences;

/** Vurgu rengi seçimi — klasik Walkman renkleri. SharedPreferences'ta saklanır. */
public class Tema {
    private static final String PREF = "suha_tema";
    private static final String KEY = "accent";

    /** Klasik Walkman vurgu renkleri. 0 = varsayılan turuncu. */
    public static final String[] ADLAR = {
            "Turuncu", "Mavi", "Yeşil", "Pembe", "Mor", "Altın", "Kırmızı", "Turkuaz"
    };
    public static final int[] RENKLER = {
            0xFFFF6A00, // turuncu (varsayılan)
            0xFF2D9CFF, // mavi
            0xFF35C759, // yeşil
            0xFFFF2D73, // pembe
            0xFFAF6BFF, // mor
            0xFFE8B23A, // altın
            0xFFFF3B30, // kırmızı
            0xFF17C0C0  // turkuaz
    };

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** Seçili vurgu rengi (ARGB int). */
    public static int accent(Context c) {
        return p(c).getInt(KEY, RENKLER[0]);
    }

    /** Seçili rengin ADLAR/RENKLER içindeki sırası; yoksa 0. */
    public static int secili(Context c) {
        int r = accent(c);
        for (int i = 0; i < RENKLER.length; i++) if (RENKLER[i] == r) return i;
        return 0;
    }

    public static void set(Context c, int index) {
        if (index < 0 || index >= RENKLER.length) index = 0;
        p(c).edit().putInt(KEY, RENKLER[index]).apply();
    }
}
