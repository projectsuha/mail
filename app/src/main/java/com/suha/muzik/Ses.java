package com.suha.muzik;

import android.content.Context;
import android.content.SharedPreferences;

/** Ses ayarlarını (Stüdyo) saklar ve bir Effects örneğine uygular. Şarkı/uygulama değişse de korunur. */
public class Ses {
    private static final String PREF = "suha_ses";

    private static SharedPreferences p(Context c) { return c.getSharedPreferences(PREF, Context.MODE_PRIVATE); }

    public static int bass(Context c)   { return p(c).getInt("bass", 0); }       // 0..1000
    public static int virt(Context c)   { return p(c).getInt("virt", 0); }       // 0..1000
    public static int loud(Context c)   { return p(c).getInt("loud", 0); }       // 0..2000 mB
    public static int reverb(Context c) { return p(c).getInt("reverb", 0); }     // 0..6
    public static int eqPreset(Context c){ return p(c).getInt("eqPreset", -1); } // -1 = özel
    public static boolean clear(Context c){ return p(c).getBoolean("clear", false); }
    public static int clearTon(Context c){ return p(c).getInt("clearTon", 0); } // 0 Dengeli,1 Canlı,2 Yumuşak,3 Vokal
    public static String bands(Context c){ return p(c).getString("bands", ""); } // "mB,mB,..."

    public static void setBass(Context c, int v)   { p(c).edit().putInt("bass", v).apply(); }
    public static void setVirt(Context c, int v)   { p(c).edit().putInt("virt", v).apply(); }
    public static void setLoud(Context c, int v)   { p(c).edit().putInt("loud", v).apply(); }
    public static void setReverb(Context c, int v) { p(c).edit().putInt("reverb", v).apply(); }
    public static void setEqPreset(Context c, int v){ p(c).edit().putInt("eqPreset", v).apply(); }
    public static void setClear(Context c, boolean v){ p(c).edit().putBoolean("clear", v).apply(); }
    public static void setClearTon(Context c, int v){ p(c).edit().putInt("clearTon", v).apply(); }
    public static void setBands(Context c, String v){ p(c).edit().putString("bands", v).apply(); }

    /** Saklı EQ bandlarını mB dizisi olarak döndürür (yoksa boş). */
    public static int[] bandDizi(Context c) {
        String s = bands(c);
        if (s == null || s.isEmpty()) return new int[0];
        String[] p = s.split(",");
        int[] r = new int[p.length];
        for (int i = 0; i < p.length; i++) { try { r[i] = Integer.parseInt(p[i].trim()); } catch (Throwable t) { r[i] = 0; } }
        return r;
    }

    public static void bandDiziYaz(Context c, short[] mB) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < mB.length; i++) { if (i > 0) sb.append(','); sb.append(mB[i]); }
        setBands(c, sb.toString());
    }

    /** Saklı tüm ayarları verilen efektlere uygular. */
    public static void uygula(Context c, Effects fx) {
        if (fx == null) return;
        int pre = eqPreset(c);
        if (pre >= 0) {
            fx.usePreset((short) pre);
        } else {
            int[] b = bandDizi(c);
            short n = fx.bands();
            for (short i = 0; i < n && i < b.length; i++) fx.setBand(i, (short) b[i]);
        }
        fx.setBass(bass(c));
        fx.setVirtualizer(virt(c));
        fx.setLoudness(loud(c));
        fx.setReverb((short) reverb(c));
    }
}
