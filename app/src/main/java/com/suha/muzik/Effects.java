package com.suha.muzik;

import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.media.audiofx.PresetReverb;
import android.media.audiofx.Virtualizer;
import android.util.Log;

/**
 * Cihazın donanım ses efektlerini (android.media.audiofx) bir audioSessionId'ye bağlar.
 * KitKat (API 19) hepsini destekler. Bu, Sony/Dolby'nin de dayandığı AudioEffect çerçevesidir.
 */
public class Effects {
    private static final String TAG = "Effects";

    public Equalizer eq;
    public BassBoost bass;
    public Virtualizer virt;
    public LoudnessEnhancer loud;
    public PresetReverb reverb;

    public Effects(int audioSessionId) {
        try { eq = new Equalizer(0, audioSessionId); eq.setEnabled(true); } catch (Throwable t) { Log.w(TAG, "eq", t); }
        try { bass = new BassBoost(0, audioSessionId); bass.setEnabled(true); } catch (Throwable t) { Log.w(TAG, "bass", t); }
        try { virt = new Virtualizer(0, audioSessionId); virt.setEnabled(true); } catch (Throwable t) { Log.w(TAG, "virt", t); }
        try { loud = new LoudnessEnhancer(audioSessionId); } catch (Throwable t) { Log.w(TAG, "loud", t); }
        try { reverb = new PresetReverb(0, audioSessionId); } catch (Throwable t) { Log.w(TAG, "reverb", t); }
    }

    /* ── Ekolayzır ── */
    public short bands() { return eq != null ? eq.getNumberOfBands() : 0; }
    public short[] range() { return eq != null ? eq.getBandLevelRange() : new short[]{-1500, 1500}; }
    public int centerFreq(short band) { return eq != null ? eq.getCenterFreq(band) : 0; }
    public short getBand(short band) { try { return eq != null ? eq.getBandLevel(band) : 0; } catch (Throwable t) { return 0; } }
    public void setBand(short band, short level) { if (eq != null) try { eq.setBandLevel(band, level); } catch (Throwable ignored) {} }
    public short presetCount() { try { return eq != null ? eq.getNumberOfPresets() : 0; } catch (Throwable t) { return 0; } }
    public String presetName(short i) { try { return eq != null ? eq.getPresetName(i) : ""; } catch (Throwable t) { return ""; } }
    public void usePreset(short i) { if (eq != null) try { eq.usePreset(i); } catch (Throwable ignored) {} }

    /* ── BassBoost (0..1000) ── */
    public boolean bassVar() { try { return bass != null && bass.getStrengthSupported(); } catch (Throwable t) { return false; } }
    public void setBass(int strength) { if (bassVar()) try { bass.setStrength((short) Math.max(0, Math.min(1000, strength))); } catch (Throwable ignored) {} }

    /* ── Virtualizer / sanal surround (0..1000) ── */
    public boolean virtVar() { try { return virt != null && virt.getStrengthSupported(); } catch (Throwable t) { return false; } }
    public void setVirtualizer(int strength) { if (virtVar()) try { virt.setStrength((short) Math.max(0, Math.min(1000, strength))); } catch (Throwable ignored) {} }

    /* ── LoudnessEnhancer / ses yükseltici (mB, 0..2000) ── */
    public void setLoudness(int gainmB) {
        if (loud != null) try { loud.setTargetGain(Math.max(0, gainmB)); loud.setEnabled(gainmB > 0); } catch (Throwable ignored) {}
    }

    /* ── PresetReverb / yankı (0..6) ── */
    public void setReverb(short preset) {
        if (reverb != null) try { reverb.setPreset(preset); reverb.setEnabled(preset != PresetReverb.PRESET_NONE); } catch (Throwable ignored) {}
    }

    public void release() {
        safe(eq); safe(bass); safe(virt); safe(loud); safe(reverb);
        eq = null; bass = null; virt = null; loud = null; reverb = null;
    }

    private void safe(android.media.audiofx.AudioEffect e) { if (e != null) try { e.release(); } catch (Throwable ignored) {} }
}
