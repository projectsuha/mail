package com.suha.muzik;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;

import androidx.core.app.NotificationCompat;
import androidx.media.session.MediaButtonReceiver;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Oynatma çekirdeği: MediaPlayer + MediaSessionCompat (kilit ekranı, kulaklık düğmesi),
 * AudioFocus, ACTION_AUDIO_BECOMING_NOISY (kablo çekilince durdur), MediaStyle bildirim.
 * Efektler (Effects) ilk şarkı hazır olunca audioSessionId'ye bağlanır.
 */
public class PlaybackService extends Service
        implements MediaPlayer.OnPreparedListener, MediaPlayer.OnCompletionListener,
        MediaPlayer.OnErrorListener, AudioManager.OnAudioFocusChangeListener {

    public static final String CH = "oynatma";
    public static final int NID = 1;

    private final IBinder binder = new LocalBinder();
    private MediaPlayer mp;
    private MediaSessionCompat session;
    private AudioManager am;
    private Effects effects;
    private final List<Song> queue = new ArrayList<>();
    private int index = -1;
    private boolean noisyKayitli = false;
    private boolean hazir = false;
    private Listener listener;
    private Bitmap art;
    private long artAlbum = -1;

    // Walkman: karışık + tekrar + uyku zamanlayıcı
    public static final int TEKRAR_YOK = 0, TEKRAR_TUMU = 1, TEKRAR_BIR = 2;
    private int tekrar = TEKRAR_YOK;
    private boolean karisik = false;
    private final ArrayList<Integer> gecmis = new ArrayList<>(); // karışıkta "önceki" için
    private final Random rnd = new Random();
    private final Handler uiH = new Handler(Looper.getMainLooper());
    private Runnable uykuR;
    private long uykuAn = 0;
    private boolean geriYukluyor = false;
    private int geriKonum = 0;

    private final Runnable konumSaver = new Runnable() {
        @Override public void run() {
            if (mp != null && hazir && mp.isPlaying()) Oturum.konumKaydet(getApplicationContext(), position());
            uiH.postDelayed(this, 5000);
        }
    };

    public interface Listener { void onDegisti(); }

    public class LocalBinder extends Binder {
        PlaybackService get() { return PlaybackService.this; }
    }

    private final BroadcastReceiver noisy = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(i.getAction())) pause();
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        am = (AudioManager) getSystemService(AUDIO_SERVICE);
        kanalKur();
        session = new MediaSessionCompat(this, "SuhaMuzik");
        session.setFlags(MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS
                | MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSessionCompat.Callback() {
            @Override public void onPlay() { resume(); }
            @Override public void onPause() { pause(); }
            @Override public void onSkipToNext() { next(); }
            @Override public void onSkipToPrevious() { prev(); }
            @Override public void onSeekTo(long pos) { seekTo((int) pos); }
            @Override public void onStop() { stopSelf(); }
        });
        session.setActive(true);
        oturumGeriYukle();                       // son oturumu (duraklatılmış) geri yükle
        uiH.postDelayed(konumSaver, 5000);       // konumu düzenli kaydet
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        MediaButtonReceiver.handleIntent(session, intent);
        return START_NOT_STICKY;
    }

    /* ── dış arayüz ── */
    public void setListener(Listener l) { listener = l; }
    public void clearListener(Listener l) { if (listener == l) listener = null; }

    /* ── karışık / tekrar ── */
    public int getTekrar() { return tekrar; }
    public void setTekrar(int m) { tekrar = (m % 3 + 3) % 3; oturumKaydet(); notifyUi(); }
    public void dongTekrar() { setTekrar(tekrar + 1); }
    public boolean isKarisik() { return karisik; }
    public void setKarisik(boolean k) { karisik = k; gecmis.clear(); oturumKaydet(); notifyUi(); }
    public void dongKarisik() { setKarisik(!karisik); }

    /* ── uyku zamanlayıcı ── */
    public void setUyku(int dakika) {
        if (uykuR != null) { uiH.removeCallbacks(uykuR); uykuR = null; }
        if (dakika <= 0) { uykuAn = 0; notifyUi(); return; }
        final long ms = dakika * 60000L;
        uykuAn = System.currentTimeMillis() + ms;
        uykuR = new Runnable() { @Override public void run() { pause(); uykuR = null; uykuAn = 0; notifyUi(); } };
        uiH.postDelayed(uykuR, ms);
        notifyUi();
    }
    public long uykuKalan() { return uykuAn == 0 ? 0 : Math.max(0, uykuAn - System.currentTimeMillis()); }

    /* ── son oturum ── */
    private void oturumKaydet() { Oturum.kuyrukKaydet(getApplicationContext(), queue, index, karisik, tekrar); }

    private void oturumGeriYukle() {
        java.util.List<Long> ids = Oturum.kuyruk(getApplicationContext());
        if (ids.isEmpty()) return;
        List<Song> ss = SongStore.idIle(getApplicationContext(), ids);
        if (ss.isEmpty()) return;
        queue.clear(); queue.addAll(ss);
        karisik = Oturum.karisik(getApplicationContext());
        tekrar = Oturum.tekrar(getApplicationContext());
        int idx = Oturum.index(getApplicationContext());
        if (idx < 0 || idx >= queue.size()) idx = 0;
        playIndex(idx, false, Oturum.konum(getApplicationContext()));
    }
    public List<Song> getQueue() { return queue; }
    public int getIndex() { return index; }
    public Song current() { return (index >= 0 && index < queue.size()) ? queue.get(index) : null; }
    public boolean isPlaying() { return mp != null && hazir && mp.isPlaying(); }
    public int position() { try { return mp != null && hazir ? mp.getCurrentPosition() : 0; } catch (Throwable t) { return 0; } }
    public int duration() { try { return mp != null && hazir ? mp.getDuration() : 0; } catch (Throwable t) { return 0; } }
    public Effects getEffects() { return effects; }
    public int getAudioSessionId() { try { return mp != null ? mp.getAudioSessionId() : 0; } catch (Throwable t) { return 0; } }

    public void setQueue(List<Song> songs, int start) {
        queue.clear();
        queue.addAll(songs);
        gecmis.clear();
        playIndex(start);
    }

    /** Şarkıyı sıranın sonuna ekler; hiçbir şey çalmıyorsa onu çalar. */
    public void kuyrugaEkle(Song s) {
        queue.add(s);
        if (index < 0) playIndex(queue.size() - 1);
        else notifyUi();
    }

    /** Sıradaki bir şarkıyı kaldırır; çalan kaldırılırsa sonrakine geçer. */
    public void kuyruktanCikar(int i) {
        if (i < 0 || i >= queue.size()) return;
        boolean calan = (i == index);
        queue.remove(i);
        gecmis.clear();
        if (queue.isEmpty()) {
            index = -1; hazir = false;
            if (mp != null) try { mp.reset(); } catch (Throwable ignored) {}
            updateSession(); bildirim(); notifyUi();
            return;
        }
        if (calan) {
            playIndex(Math.min(i, queue.size() - 1));
        } else {
            if (i < index) index--;
            notifyUi();
        }
    }

    public void playIndex(int i) { playIndex(i, true, 0); }

    /** oynat=false ise hazırlar, basKonum'a sarar ve DURAKLATILMIŞ bekler (son oturumu geri yükleme). */
    private void playIndex(int i, boolean oynat, int basKonum) {
        if (i < 0 || i >= queue.size()) return;
        index = i;
        hazir = false;
        geriYukluyor = !oynat;
        geriKonum = basKonum;
        if (mp == null) {
            mp = new MediaPlayer();
            mp.setOnPreparedListener(this);
            mp.setOnCompletionListener(this);
            mp.setOnErrorListener(this);
        } else {
            mp.reset();
        }
        try {
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC);
            mp.setDataSource(getApplicationContext(), queue.get(i).uri());
            mp.prepareAsync();
        } catch (Exception e) {
            next();
        }
        if (oynat) oturumKaydet();
        notifyUi();
    }

    @Override public void onPrepared(MediaPlayer m) {
        hazir = true;
        if (effects == null) {
            try {
                effects = new Effects(mp.getAudioSessionId());
                Ses.uygula(getApplicationContext(), effects); // kayıtlı Stüdyo ayarlarını geri yükle
            } catch (Throwable ignored) {}
        }
        kapakYukle();
        if (geriYukluyor) {
            // Son oturum: sar ve duraklatılmış bekle, otomatik başlatma.
            if (geriKonum > 0) try { mp.seekTo(geriKonum); } catch (Throwable ignored) {}
            geriYukluyor = false; geriKonum = 0;
            updateSession(); bildirim(); notifyUi();
            return;
        }
        if (requestFocus()) { mp.start(); registerNoisy(); Stats.cal(getApplicationContext(), queue.get(index).id); }
        updateSession(); bildirim(); notifyUi();
    }

    /** Geçerli şarkının kapağını arka planda yükler; gelince kilit ekranı + bildirime işler. */
    private void kapakYukle() {
        final Song s = current();
        if (s == null) return;
        if (s.albumId == artAlbum) return; // zaten yüklü (null kapak da olsa tekrar deneme)
        int px = Math.round(320 * getResources().getDisplayMetrics().density);
        AlbumArt.yukle(getApplicationContext(), s.albumId, px, new AlbumArt.Cb() {
            @Override public void geldi(Bitmap b) {
                Song now = current();
                if (now != null && now.albumId == s.albumId) {
                    art = b; artAlbum = s.albumId;
                    updateSession(); bildirim();
                }
            }
        });
    }

    @Override public boolean onError(MediaPlayer m, int what, int extra) {
        hazir = false;
        return false; // onCompletion çağrılmaz; elle sonrakine geçelim
    }

    @Override public void onCompletion(MediaPlayer m) { otoIlerle(); }

    /** Şarkı bitince: tekrar-bir → aynısı, karışık → rastgele, yoksa sıradaki (tekrar-tümü → başa sar). */
    private void otoIlerle() {
        if (queue.isEmpty()) return;
        if (tekrar == TEKRAR_BIR) { playIndex(index); return; }
        if (karisik) { karisikSonraki(); return; }
        if (index + 1 < queue.size()) playIndex(index + 1);
        else if (tekrar == TEKRAR_TUMU) playIndex(0);
        else { if (mp != null && hazir) mp.pause(); updateSession(); bildirim(); notifyUi(); }
    }

    private void karisikSonraki() {
        if (queue.size() <= 1) { playIndex(index); return; }
        if (index >= 0) gecmis.add(index);
        int ni; do { ni = rnd.nextInt(queue.size()); } while (ni == index);
        playIndex(ni);
    }

    public void togglePlay() { if (isPlaying()) pause(); else resume(); }

    public void resume() {
        if (mp == null || !hazir) { if (index >= 0) playIndex(index); return; }
        if (requestFocus()) { mp.start(); registerNoisy(); updateSession(); bildirim(); notifyUi(); }
    }

    public void pause() {
        if (mp != null && hazir && mp.isPlaying()) {
            mp.pause();
            Oturum.konumKaydet(getApplicationContext(), position());
            updateSession(); bildirim(); notifyUi();
        }
    }

    public void next() {
        if (queue.isEmpty()) return;
        if (karisik) { karisikSonraki(); return; }
        if (index + 1 < queue.size()) playIndex(index + 1);
        else if (tekrar == TEKRAR_TUMU) playIndex(0);
        else { if (mp != null && hazir) mp.pause(); updateSession(); bildirim(); notifyUi(); }
    }

    public void prev() {
        if (mp == null) return;
        if (position() > 3000) { seekTo(0); return; }
        if (karisik) {
            if (!gecmis.isEmpty()) playIndex(gecmis.remove(gecmis.size() - 1));
            else seekTo(0);
            return;
        }
        if (index > 0) playIndex(index - 1);
        else if (tekrar == TEKRAR_TUMU) playIndex(queue.size() - 1);
        else seekTo(0);
    }

    public void seekTo(int ms) { if (mp != null && hazir) { try { mp.seekTo(ms); } catch (Throwable ignored) {} Oturum.konumKaydet(getApplicationContext(), ms); updateSession(); } }

    /* ── ses odağı ── */
    private boolean requestFocus() {
        int r = am.requestAudioFocus(this, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        return r == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }

    @Override public void onAudioFocusChange(int f) {
        switch (f) {
            case AudioManager.AUDIOFOCUS_LOSS:
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                pause();
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                if (mp != null && hazir) mp.setVolume(.3f, .3f);
                break;
            case AudioManager.AUDIOFOCUS_GAIN:
                if (mp != null && hazir) mp.setVolume(1f, 1f);
                break;
        }
    }

    private void registerNoisy() {
        if (!noisyKayitli) {
            registerReceiver(noisy, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
            noisyKayitli = true;
        }
    }

    private void unregisterNoisy() {
        if (noisyKayitli) { try { unregisterReceiver(noisy); } catch (Exception ignored) {} noisyKayitli = false; }
    }

    /* ── MediaSession durumu ── */
    private void updateSession() {
        Song s = current();
        if (s == null) return;
        MediaMetadataCompat.Builder mb = new MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, s.title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, s.artist)
                .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, s.album)
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, duration());
        if (art != null && s.albumId == artAlbum)
            mb.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, art);
        session.setMetadata(mb.build());
        int st = isPlaying() ? PlaybackStateCompat.STATE_PLAYING : PlaybackStateCompat.STATE_PAUSED;
        session.setPlaybackState(new PlaybackStateCompat.Builder()
                .setActions(PlaybackStateCompat.ACTION_PLAY | PlaybackStateCompat.ACTION_PAUSE
                        | PlaybackStateCompat.ACTION_PLAY_PAUSE
                        | PlaybackStateCompat.ACTION_SKIP_TO_NEXT
                        | PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
                        | PlaybackStateCompat.ACTION_SEEK_TO
                        | PlaybackStateCompat.ACTION_STOP)
                .setState(st, position(), 1f)
                .build());
    }

    /* ── bildirim ── */
    private void kanalKur() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CH, "Oynatma", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    private void bildirim() {
        Song s = current();
        if (s == null) return;
        boolean playing = isPlaying();
        PendingIntent content = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), pendingFlag());

        NotificationCompat.Builder b = new NotificationCompat.Builder(this, CH)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(s.title)
                .setContentText(s.artist)
                .setLargeIcon(art != null && s.albumId == artAlbum ? art : null)
                .setContentIntent(content)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOnlyAlertOnce(true)
                .addAction(android.R.drawable.ic_media_previous, "Önceki",
                        MediaButtonReceiver.buildMediaButtonPendingIntent(this, PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS))
                .addAction(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                        playing ? "Duraklat" : "Çal",
                        MediaButtonReceiver.buildMediaButtonPendingIntent(this, PlaybackStateCompat.ACTION_PLAY_PAUSE))
                .addAction(android.R.drawable.ic_media_next, "Sonraki",
                        MediaButtonReceiver.buildMediaButtonPendingIntent(this, PlaybackStateCompat.ACTION_SKIP_TO_NEXT))
                .setStyle(new androidx.media.app.NotificationCompat.MediaStyle()
                        .setMediaSession(session.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2));

        Notification n = b.build();
        if (playing) {
            startForeground(NID, n);
        } else {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NID, n);
            if (Build.VERSION.SDK_INT >= 24) stopForeground(Service.STOP_FOREGROUND_DETACH);
            else stopForeground(false);
        }
    }

    private int pendingFlag() {
        return Build.VERSION.SDK_INT >= 23
                ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
                : PendingIntent.FLAG_UPDATE_CURRENT;
    }

    private void notifyUi() { if (listener != null) listener.onDegisti(); }

    @Override public IBinder onBind(Intent intent) { return binder; }

    @Override public void onDestroy() {
        if (mp != null && hazir) Oturum.konumKaydet(getApplicationContext(), position());
        uiH.removeCallbacks(konumSaver);
        if (uykuR != null) { uiH.removeCallbacks(uykuR); uykuR = null; }
        unregisterNoisy();
        if (effects != null) effects.release();
        if (mp != null) { try { mp.release(); } catch (Throwable ignored) {} mp = null; }
        if (session != null) session.release();
        if (am != null) am.abandonAudioFocus(this);
        super.onDestroy();
    }
}
