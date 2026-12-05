# Suha Müzik — yerel (native) oynatıcı özellik listesi

Hedef cihaz: **Android 4.4.4 KitKat (API 19)**, E4g donanımı.
Bu cihazda TWA/PWA çalışmaz (TWA Android 5+ ister). O yüzden müzik oynatıcı
**yerel Android (Java)** olarak, KitKat'ta gerçekten çalışan kütüphanelerle yazılır.

## ✅ Eklenecekler (API 19'da hazır)

### Ses efektleri — `android.media.audiofx.*`
`audioSessionId`'ye bağlanır (`mediaPlayer.getAudioSessionId()`):
- **Equalizer** — cihaz bant sayısını verir (`getNumberOfBands()`), bantlar `getBandLevelRange()` aralığında
- **BassBoost** — 0..1000 güç (Sony "Clear Bass" karşılığı)
- **Virtualizer** — sanal surround (Dolby/Sony VPT'nin meşru, standart karşılığı), 0..1000
- **LoudnessEnhancer** — API 19'da geldi; ses yükseltici (mB cinsinden hedef kazanç)
- **PresetReverb** — yankı ortamları (oda/salon/plaka), opsiyonel
- **Visualizer** — dalga formu/görsel (lüks, en son)

### Oynatıcı çekirdeği
- **MediaPlayer** (AAC/.m4a native) + **MediaStore.Audio** (SD/dahili tarama)
- **MediaSessionCompat** — kilit ekranı + kulaklık/bluetooth düğmesi
- **ACTION_AUDIO_BECOMING_NOISY** — kablo çekilince otomatik duraklat
- **AudioFocus** + **MediaStyle bildirim**

## ❌ Boşa kürek (eklenmez)
- **DSEE, VPT, DTS** → cihazda böyle bir kütüphane yok, çağrılamaz
- **DynamicsProcessing** → API 28, KitKat'ta yok
- **Sony ClearPhase / xLoud** → özel (private) API, yalnız Walkman firmware erişir
  → yerine **Virtualizer + LoudnessEnhancer**

## Öncelik
1. Ses çıksın — MediaPlayer + MediaStore
2. Kontrol — MediaSession + kulaklık
3. Efekt — Equalizer + BassBoost + Virtualizer
4. Ekstra — LoudnessEnhancer + PresetReverb
5. Görsel — Visualizer

## Yapı (bu dal)
- `app/` tek modül, `minSdk 19`, `targetSdk 28`, AndroidX (`appcompat` + `media`)
- `SongStore` → MediaStore tarama · `PlaybackService` → MediaPlayer+MediaSession+odak+bildirim
- `Effects` → audiofx sarmalayıcı · `EqActivity` → Stüdyo ekranı (kaydırıcılar)
- `.github/workflows/android.yml` → her itişte debug APK + Release

> İlk 4 adım bu iskelette var. Visualizer (adım 5) sonra eklenir.
