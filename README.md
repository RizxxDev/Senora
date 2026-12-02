# Sonara (v1) — Hybrid Android Music Player

Aplikasi pemutar musik pribadi untuk **Android 9+ (API 28+)** yang dibangun dari nol dengan **Kotlin, Jetpack Compose (Material 3), Media3 (ExoPlayer), Room DB, Hilt, dan NewPipeExtractor**.

## Fitur Utama v1
- **Hybrid Modular (`MusicProvider`)**:
  - **Lokal (`MediaStore`)**: Scan otomatis MP3, FLAC, WAV, M4A, Opus, OGG dengan filter durasi minimum (default ≥ 30 dtk) & folder blacklist/whitelist (skip voice notes WhatsApp, rekaman, notifikasi).
  - **Streaming (`NewPipeExtractor`)**: Search & stream dari **YouTube / YT Music, SoundCloud, dan Bandcamp** di balik kontrak `MusicProvider` yang siap ditambah `Navidrome`, `Jellyfin`, atau `InnerTube` di v2.
- **Offline, Auto-Cache & Export**:
  - `SimpleCache` (Media3 LRU) dengan batas ukuran yang dapat diatur (`512 MB` – `5 GB`).
  - Unduhan permanen di penyimpanan privat aplikasi (audio + cover art + lirik) plus **Export ke `Music/Sonara/`** lewat Scoped Storage.
- **Lirik Sinkron, Romanisasi & Terjemahan Offline**:
  - Prioritas: file `.lrc` lokal → **LRCLIB API** → cache Room DB.
  - **Kinetic Synced Lyrics** (ketuk baris lirik untuk langsung *seek*).
  - **Romanisasi offline** untuk Hangul Korea & Kana Jepang + **Terjemahan offline Google ML Kit** (model ~30 MB, tersimpan di DB lokal).
- **10-Band DSP (`DynamicsProcessing` API 28+)**:
  - 10-band EQ (`31Hz`–`16kHz`), Bass Boost + anti-clip Limiter, Pre-amp, Loudness Normalization, Crossfade, Speed/Pitch, dan Sleep Timer.
  - **Auto-Switch Preset per Device** via `AudioDeviceCallback` (Speaker / Wired / USB-C DAC / Bluetooth TWS).
- **Impor Playlist + Review Manual**:
  - Mendukung link publik **Spotify, YouTube/YT Music, SoundCloud**, serta file **M3U/M3U8 & CSV**.
  - *Smart Auto-Matcher* mencocokkan ke perpustakaan lokal terlebih dahulu sebelum fallback ke streaming, lengkap dengan layar preview & koreksi manual.
- **Apple Music × Dynamic Mesh UI**:
  - Tema AMOLED Black (default), Soft Dark, Material You, dan Light Clean + pilihan font (Sans / Serif / Mono).
  - *Animated Mesh Gradient* real-time dari palet cover album (`Palette API`).
- **Smart Autoplay, Statistik Lokal & Backup `.zip`**:
  - Radio/Autoplay otomatis saat antrean habis, Statistik Dengar 100% lokal, serta Export/Import 1 file backup `.zip` lewat file picker HP.

## Cara Build
```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
Hasil APK debug tersedia di `app/build/outputs/apk/debug/app-debug.apk`.
