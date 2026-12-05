# Suha Müzik — yerel Android oynatıcı (KitKat 4.4.4+)

Android 4.4.4 (API 19) ve üzeri için **yerel** müzik oynatıcı. Cihazdaki müzik
dosyalarını tarar, çalar; donanım ses efektlerini (ekolayzır, bas, sanal surround,
ses yükseltici, yankı) kullanır. Ağ gerektirmez.

## Özellikler (bu sürüm)
- MediaStore ile şarkı tarama, listeden dokunup çalma
- Arka planda çalma: MediaSession (kilit ekranı), kulaklık düğmesi, bildirim kontrolü
- Ses odağı + kablo çekilince otomatik duraklatma
- **Stüdyo** ekranı: Equalizer (cihaz bantları) · BassBoost · Virtualizer · LoudnessEnhancer · PresetReverb

## Derleme

### Yol 1 — GitHub Actions (önerilen, bilgisayarsız)
`muzik-native` dalına itince Actions debug APK üretir ve `muzik-native-son`
Release'ine koyar. Telefondan o APK'yi indirip kur ("Bilinmeyen kaynaklar" açık olmalı).

### Yol 2 — Android Studio
Projeyi aç (Gradle wrapper'ı Studio otomatik üretir) → `Run` ya da
`Build > Build APK(s)`. Gereken: JDK 17, Android SDK (compileSdk 34).

### Yol 3 — komut satırı
```
gradle wrapper --gradle-version 8.9   # ilk sefer, wrapper yoksa
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/
```

## Yol haritası
Visualizer (dalga formu), çalma listeleri, kapak resmi, şarkı sözü — sıradaki adımlar.
Ayrıntılı özellik dökümü: `player-spec.md`.
