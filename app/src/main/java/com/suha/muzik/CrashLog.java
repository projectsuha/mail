package com.suha.muzik;

import android.content.Context;
import android.os.Build;

import java.io.File;

/** Yakalanmamış hataları dosyaya yazar; bir sonraki açılışta ekranda gösterilebilsin diye. */
public class CrashLog implements Thread.UncaughtExceptionHandler {

    private static final String DOSYA = "son_cokme.txt";
    private final Context app;
    private final Thread.UncaughtExceptionHandler onceki;

    private CrashLog(Context c, Thread.UncaughtExceptionHandler o) {
        app = c.getApplicationContext();
        onceki = o;
    }

    /** Uygulama açılışında bir kez kurulur. */
    public static void kur(Context c) {
        Thread.UncaughtExceptionHandler o = Thread.getDefaultUncaughtExceptionHandler();
        if (o instanceof CrashLog) return;
        Thread.setDefaultUncaughtExceptionHandler(new CrashLog(c, o));
    }

    @Override public void uncaughtException(Thread t, Throwable e) {
        try {
            StringBuilder sb = new StringBuilder();
            sb.append("Suha Müzik çökme kaydı\n");
            sb.append("Zaman: ").append(new java.util.Date().toString()).append("\n");
            sb.append("Cihaz: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL)
              .append("  (Android ").append(Build.VERSION.RELEASE)
              .append(", API ").append(Build.VERSION.SDK_INT).append(")\n");
            sb.append("Sürüm: ").append(surum()).append("\n");
            sb.append("Konu: ").append(t == null ? "?" : t.getName()).append("\n\n");
            java.io.StringWriter sw = new java.io.StringWriter();
            e.printStackTrace(new java.io.PrintWriter(sw));
            sb.append(sw.toString());

            java.io.FileOutputStream os = app.openFileOutput(DOSYA, Context.MODE_PRIVATE);
            os.write(sb.toString().getBytes("UTF-8"));
            os.close();
        } catch (Throwable ignored) {}

        if (onceki != null) onceki.uncaughtException(t, e); // sistem çökme diyaloğu yine çıksın
    }

    private String surum() {
        try {
            return app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionName;
        } catch (Throwable t) { return "?"; }
    }

    /** Kayıt varsa metnini döndürür; yoksa null. */
    public static String oku(Context c) {
        try {
            File f = new File(c.getFilesDir(), DOSYA);
            if (!f.exists() || f.length() == 0) return null;
            java.io.FileInputStream is = c.openFileInput(DOSYA);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Throwable t) { return null; }
    }

    public static void temizle(Context c) {
        try { c.deleteFile(DOSYA); } catch (Throwable ignored) {}
    }
}
