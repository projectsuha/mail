package com.suha.muzik;

import android.content.ContentUris;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.util.LruCache;

import java.io.FileDescriptor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Albüm kapaklarını MediaStore'dan okur (content://media/external/audio/albumart/<albumId>).
 * Arka planda yükler, bellek önbelleğinde tutar; kapağı yoksa Walkman tarzı yer tutucu üretir.
 */
public class AlbumArt {

    public interface Cb { void geldi(Bitmap b); }

    private static final Uri BASE = Uri.parse("content://media/external/audio/albumart");
    private static final ExecutorService EXEC = Executors.newFixedThreadPool(2);
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final LruCache<Long, Bitmap> CACHE = new LruCache<>(120);
    private static final Bitmap YOK = Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8); // "kapak yok" işareti
    private static Bitmap PH; // tek yer tutucu

    /** Önbellekteki kapak (gerçek bitmap) ya da null (yok / henüz yüklenmedi). */
    public static Bitmap bellek(long albumId) {
        Bitmap b = CACHE.get(albumId);
        return (b == null || b == YOK) ? null : b;
    }

    public static void yukle(final Context c, final long albumId, final int px, final Cb cb) {
        Bitmap b = CACHE.get(albumId);
        if (b != null) { cb.geldi(b == YOK ? null : b); return; }
        EXEC.execute(new Runnable() {
            @Override public void run() {
                final Bitmap bmp = decode(c, albumId, px);
                CACHE.put(albumId, bmp != null ? bmp : YOK);
                UI.post(new Runnable() { @Override public void run() { cb.geldi(bmp); } });
            }
        });
    }

    /** Kapağı olmayanlar için koyu zemin + turuncu nota. */
    public static synchronized Bitmap placeholder(Context c) {
        if (PH != null) return PH;
        int px = Math.round(56 * c.getResources().getDisplayMetrics().density);
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.RGB_565);
        Canvas cv = new Canvas(b);
        cv.drawColor(Color.parseColor("#242424"));
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setColor(Color.parseColor("#FF6A00"));
        t.setTextSize(px * 0.5f);
        t.setTextAlign(Paint.Align.CENTER);
        Paint.FontMetrics fm = t.getFontMetrics();
        float y = px / 2f - (fm.ascent + fm.descent) / 2f;
        cv.drawText("♪", px / 2f, y, t);
        PH = b;
        return b;
    }

    private static Bitmap decode(Context c, long albumId, int px) {
        Uri u = ContentUris.withAppendedId(BASE, albumId);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        if (!decodeDescriptor(c, u, o) || o.outWidth <= 0) return null;
        o.inSampleSize = sample(o.outWidth, o.outHeight, px);
        o.inJustDecodeBounds = false;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        return decodeBitmap(c, u, o);
    }

    private static boolean decodeDescriptor(Context c, Uri u, BitmapFactory.Options o) {
        ParcelFileDescriptor pfd = null;
        try {
            pfd = c.getContentResolver().openFileDescriptor(u, "r");
            if (pfd == null) return false;
            FileDescriptor fd = pfd.getFileDescriptor();
            BitmapFactory.decodeFileDescriptor(fd, null, o);
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            if (pfd != null) try { pfd.close(); } catch (Exception ignored) {}
        }
    }

    private static Bitmap decodeBitmap(Context c, Uri u, BitmapFactory.Options o) {
        ParcelFileDescriptor pfd = null;
        try {
            pfd = c.getContentResolver().openFileDescriptor(u, "r");
            if (pfd == null) return null;
            return BitmapFactory.decodeFileDescriptor(pfd.getFileDescriptor(), null, o);
        } catch (Throwable t) {
            return null;
        } finally {
            if (pfd != null) try { pfd.close(); } catch (Exception ignored) {}
        }
    }

    private static int sample(int w, int h, int hedef) {
        int s = 1;
        while (w / (s * 2) >= hedef && h / (s * 2) >= hedef) s *= 2;
        return s;
    }
}
