package com.suha.muzik;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.media.audiofx.Visualizer;
import android.util.AttributeSet;
import android.view.View;

/** FFT tabanlı dalga formu çubukları — android.media.audiofx.Visualizer ile. */
public class VisualizerView extends View {

    private Visualizer viz;
    private byte[] fft;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int renk;
    private boolean destekli = true;

    public VisualizerView(Context c, AttributeSet a) {
        super(c, a);
        renk = getResources().getColor(R.color.wk_accent);
        paint.setColor(renk);
    }

    /** Verilen ses oturumuna bağlanır. */
    public void basla(int sessionId) {
        durdur();
        if (sessionId == 0) return;
        try {
            viz = new Visualizer(sessionId);
            viz.setCaptureSize(Visualizer.getCaptureSizeRange()[1]);
            viz.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override public void onWaveFormDataCapture(Visualizer v, byte[] w, int rate) { }
                @Override public void onFftDataCapture(Visualizer v, byte[] f, int rate) { fft = f; postInvalidate(); }
            }, Visualizer.getMaxCaptureRate() / 2, false, true);
            viz.setEnabled(true);
            destekli = true;
        } catch (Throwable t) {
            viz = null;
            destekli = false;
            postInvalidate();
        }
    }

    public void durdur() {
        if (viz != null) {
            try { viz.setEnabled(false); viz.release(); } catch (Throwable ignored) {}
            viz = null;
        }
    }

    public boolean destekli() { return destekli; }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        paint.setShader(new LinearGradient(0, h, 0, 0, Color.parseColor("#FF3D00"), renk, Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        byte[] f = fft;
        if (f == null || f.length < 4) return;
        final int bars = 56;
        float bw = w / (float) bars;
        int usable = f.length / 2;
        for (int i = 0; i < bars; i++) {
            int idx = 2 + (int) ((i / (float) bars) * (usable - 1)) * 2;
            if (idx + 1 >= f.length) break;
            float re = f[idx], im = f[idx + 1];
            float mag = (float) Math.hypot(re, im);
            float bh = Math.min(h, mag * (h / 110f));
            if (bh < 3) bh = 3;
            float x = i * bw;
            canvas.drawRect(x + 2, h - bh, x + bw - 2, h, paint);
        }
    }
}
