# Sonara (`v1.0.1`) — Personal Hybrid Android Music Player

> **Dokumen ini sekaligus berfungsi sebagai README & Handover Context** agar pengembangan bisa langsung dilanjutkan di Android Studio / sesi coding lokal tanpa kehilangan konteks arsitektur, keputusan desain, maupun *lessons learned* dari bugfix v1.0.0 → v1.0.1.

---

## 1. Visi & Ringkasan Proyek

**Sonara** (`com.sonara.music`) adalah aplikasi pemutar musik **Android pribadi (API 28 / Android 9+)** yang dibangun **dari nol** dengan **Kotlin + Jetpack Compose + Media3 (ExoPlayer)**.

Aplikasi ini menggabungkan pemutaran **file lokal (MP3/FLAC/WAV/OPUS/M4A)** dan **streaming multi-sumber (YouTube, SoundCloud, Bandcamp)** dalam satu perpustakaan terpadu (*Unified Library*) tanpa akun wajib, tanpa iklan, dan dirancang **modular** di balik kontrak `MusicProvider` agar sumber lain (seperti *InnerTube langsung*, *Navidrome*, atau *Jellyfin*) bisa ditambahkan di v2 tanpa membongkar UI maupun audio player.

### Keputusan Produk Terkunci (v1)
- **Platform:** Android-only, `minSdk = 28`, `compileSdk = 35`, `targetSdk = 35`.
- **Sumber Musik Hybrid:**
  - **Lokal:** Auto-scan `MediaStore.Audio.Media`, filter durasi minimum (default `≥ 30 detik`), filter folder *Blacklist/Whitelist* (default melewati WhatsApp Voice Notes, Recordings, Notifications, Alarms, Ringtones), deteksi codec/bitrate (FLAC/WAV/OPUS/M4A/MP3).
  - **Streaming:** `NewPipeExtractor v0.27.1` untuk **YouTube / YT Music**, **SoundCloud**, dan **Bandcamp**.
- **Offline, Cache & Export:**
  - `SimpleCache` Media3 (LRU auto-cache, batas bisa diatur `512 MB`–`5 GB`).
  - Unduhan permanen privat (`filesDir/downloads/<hash>/`: file audio + `cover.jpg` + snapshot lirik di Room DB).
  - Tombol **Export ke `Music/Sonara/`** memakai Android Scoped Storage (`MediaStore.Audio.Media`), tanpa perlu izin *All Files Access*.
- **Lirik, Romanisasi & Terjemahan Offline:**
  - Prioritas: Cache Room DB → sidecar `.lrc` lokal → **LRCLIB API** (`/api/get` → fallback `/api/search`).
  - Mendukung plain, synced `[mm:ss.xx]`, dan enhanced word-by-word `<mm:ss.xx>`.
  - **Romanisasi 100% offline** (dekomposisi Hangul Korea + tabel Hepburn Hiragana/Katakana Jepang).
  - **Terjemahan 100% offline** via **Google ML Kit Translation** (unduh model ~30 MB sekali, hasil di-cache di Room DB).
- **Audio Engine & 10-Band DSP:**
  - Media3 ExoPlayer (`Progressive`, `HLS`, `DASH`), gapless playback, crossfade (`0–12 dtk`), speed & pitch (`0.5x–2.0x`), Sleep Timer (`15/30/60 mnt` & *Akhir Lagu Ini*).
  - 10-Band EQ via `DynamicsProcessing` (API 28+), preset bawaan & custom, Bass Boost, Pre-amp, Loudness Normalization, serta **auto-switch preset per perangkat output** (`AudioDeviceCallback`: Speaker / Wired / USB-C DAC / Bluetooth).
- **Impor Playlist + Review Manual:**
  - Link publik **Spotify** (via embed `__NEXT_DATA__`, tanpa API key), **YouTube/YT Music**, **SoundCloud**, serta file **M3U/M3U8 & CSV** (termasuk format Exportify).
  - *Smart Auto-Matcher* mencocokkan ke koleksi lokal dulu baru fallback ke YouTube, lalu menampilkan **layar review manual** untuk ganti kandidat sebelum disimpan.
- **UI/UX — Apple Music × Dynamic Mesh:**
  - **3 Tab (`Home`, `Search`, `Library`) + Floating Mini-Player**.
  - Tema **AMOLED Black** (default), Soft Dark, Material You (Android 12+), dan Light Clean + pilihan font (Sans / Serif / Mono).
  - Layar *Now Playing* dengan *Animated Mesh Gradient* dari palet cover album (`Palette API`) dan *Kinetic Synced Lyrics* (ketuk baris untuk *seek*).
- **Playback Intelligence & Backup:**
  - **Smart Autoplay / Radio** otomatis saat antrean habis.
  - **Statistik Dengar 100% Lokal** (total durasi, jumlah putar, rasio Lokal vs Stream, Top Lagu, Top Artis).
  - **Backup & Restore 1 file `.zip`** via SAF file picker (`manifest.json`, `library.json`, `history.json`, `eq_profiles.json`, `preferences.json`) + tombol *Unduh ulang lagu offline* setelah restore.

### Fitur yang Sengaja Ditunda untuk v2+
- *Listen Together* (real-time synced room via Supabase/Firebase/WebSocket).
- *Phone ↔ PC Handoff* & companion desktop/web.
- Provider tambahan di balik `MusicProvider`: *Navidrome/Subsonic*, *Jellyfin*, dan *InnerTube* langsung.
- Tag / ID3 metadata editor bawaan untuk file lokal.

---

## 2. Tech Stack & Dependensi Penting

Didefinisikan di `gradle/libs.versions.toml` dan `app/build.gradle.kts`:

| Komponen | Teknologi / Versi | Catatan |
|---|---|---|
| Build Toolchain | Gradle `8.11.1`, AGP `8.7.3`, Kotlin `2.0.21`, KSP `2.0.21-1.0.28`, JDK 17/21 | Wajib `isCoreLibraryDesugaringEnabled = true` + `desugar_jdk_libs_nio:2.1.5` untuk `NewPipeExtractor` di `minSdk < 33` |
| UI | Jetpack Compose BOM `2025.01.00`, Material 3, Coil `2.7.0`, Palette `1.0.0` | Dynamic Mesh di `MeshAndArtwork.kt` |
| Audio & Streaming | Media3 `1.5.1` (`exoplayer`, `exoplayer-hls`, `exoplayer-dash`, `session`, `datasource-okhttp`, `database`) | HLS wajib untuk SoundCloud & fallback YouTube |
| Extractor | `com.github.teamnewpipe:NewPipeExtractor:v0.27.1` (via JitPack) | Memerlukan OkHttp `Downloader` di `NewPipeBootstrap.kt` |
| Database & Prefs | Room `2.6.1` (schema exported ke `app/schemas/`), DataStore Preferences `1.1.1` | ID track deterministik: `"{sourceType}:{externalId}"` |
| DI & Async | Hilt `2.52` (KSP), Coroutines `1.9.0` (`android`, `guava`, `play-services`), Kotlinx Serialization `1.7.3` | — |
| Offline Translate | `com.google.mlkit:translate:17.0.3` | Model ~30 MB diunduh on-demand |

---

## 3. Arsitektur & Peta File Proyek

```text
sonara/
├── build.gradle.kts, settings.gradle.kts, gradle/libs.versions.toml
├── keystore.properties               # (gitignored) konfigurasi signing rilis lokal
├── keystore/sonara-release.jks       # (gitignored) keystore rilis pribadi
└── app/
    ├── build.gradle.kts              # ABI splits (arm64-v8a, armeabi-v7a, universal), R8 minify/shrink
    ├── proguard-rules.pro            # Keep rules NewPipe, Rhino, Protobuf, Media3 HLS/DASH, Serialization
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml   # SonaraPlaybackService (mediaPlayback) & scoped audio permissions
        │   └── java/com/sonara/music/
        │       ├── SonaraApplication.kt             # @HiltAndroidApp + NewPipeBootstrap.init()
        │       ├── MainActivity.kt                  # Edge-to-edge host Compose
        │       ├── di/AppModule.kt                  # OkHttp, RoomDatabase, DAOs
        │       ├── domain/model/Track.kt            # Track, Playlist, ResolvedStream, StreamDelivery, Stats
        │       ├── data/
        │       │   ├── provider/
        │       │   │   ├── MusicProvider.kt         # Kontrak modular MusicProvider + ProviderRegistry
        │       │   │   ├── LocalMusicProvider.kt    # Implementasi provider untuk file lokal
        │       │   │   ├── NewPipeBootstrap.kt      # OkHttp Downloader untuk NewPipeExtractor
        │       │   │   └── NewPipeProviders.kt      # YouTube, SoundCloud, Bandcamp providers
        │       │   ├── local/
        │       │   │   ├── LocalMediaStoreScanner.kt # Scan MediaStore + filter folder/durasi + deteksi FLAC/WAV
        │       │   │   ├── OfflineDownloadManager.kt # Unduh privat + Export ke Music/Sonara/
        │       │   │   ├── SettingsRepository.kt     # Preferences DataStore
        │       │   │   ├── backup/BackupZipManager.kt# Export/Restore 1 file .zip via SAF
        │       │   │   └── db/{Entities,Daos,SonaraDatabase}.kt
        │       │   ├── lyrics/
        │       │   │   ├── LrcParser.kt             # Parser Plain / LRC / Enhanced word-by-word
        │       │   │   ├── ScriptRomanizer.kt       # Offline Hangul & Kana romanizer + deteksi aksara
        │       │   │   ├── LrcLibClient.kt          # Klien API lrclib.net
        │       │   │   ├── MlKitLyricsTranslator.kt # Wrapper ML Kit offline translation
        │       │   │   └── LyricsRepository.kt      # Orchestrator cache + local .lrc + LRCLIB + ML Kit
        │       │   ├── importer/
        │       │   │   ├── M3uCsvParser.kt          # Parser M3U/M3U8 & CSV
        │       │   │   ├── SpotifyPublicParser.kt   # Parser embed __NEXT_DATA__ Spotify publik
        │       │   │   ├── TrackMatcher.kt          # Scoring kecocokan judul/artis/durasi (0–100)
        │       │   │   └── PlaylistImportEngine.kt  # Impor URL/file + match lokal-dulu lalu streaming
        │       │   └── repository/LibraryRepository.kt
        │       ├── playback/
        │       │   ├── AudioCacheManager.kt         # Media3 SimpleCache LRU
        │       │   ├── StreamHeaderRegistry.kt      # Header UA/Origin/Referer dinamis per stream URL
        │       │   ├── DspController.kt             # 10-Band DynamicsProcessing + AudioDeviceCallback
        │       │   ├── SonaraPlaybackService.kt     # MediaSessionService + SmartRoutingDataSource
        │       │   └── PlaybackController.kt        # MediaController, queue, HLS/403 retry, crossfade, radio
        │       └── ui/
        │           ├── SonaraViewModel.kt           # State management utama (HiltViewModel)
        │           ├── SonaraApp.kt                 # 3-Tab shell, FloatingMiniPlayer, permission & overlays
        │           ├── theme/SonaraTheme.kt         # AMOLED / Soft Dark / Material You / Light + Font switcher
        │           ├── components/MeshAndArtwork.kt # DynamicMeshBackground, Palette, TrackRow, MiniPlayer
        │           ├── home/HomeScreen.kt
        │           ├── search/SearchScreen.kt
        │           ├── library/LibraryScreen.kt     # Library + PlaylistDetailScreen
        │           ├── player/NowPlayingSheet.kt    # Mesh Now Playing, Kinetic Lyrics, Queue, Sleep, Speed
        │           ├── equalizer/EqualizerScreen.kt
        │           ├── importer/ImporterScreen.kt
        │           └── settings/SettingsAndStatsScreens.kt
        └── test/java/com/sonara/music/
            ├── LrcParserAndRomanizerTest.kt
            ├── ImporterAndMatcherTest.kt
            └── LocalScannerFilterTest.kt
```

---

## 4. Catatan Teknis Kritis (Pelajaran dari Fix `v1.0.0` → `v1.0.1`)

> **Penting untuk developer / AI agent di sesi lokal berikutnya — jangan sampai regresi di 5 hal ini:**

1. **DSP `DynamicsProcessing` HARUS `enabled = false` secara default (Passthrough Murni):**
   - Pada banyak Audio HAL OEM Android (Xiaomi/HyperOS, Samsung, Oppo/Realme, Vivo, MediaTek/Qualcomm), memasang `DynamicsProcessing` dengan `Limiter` secara otomatis saat playback dimulai dapat membungkam (*mute*) seluruh audio sesi ExoPlayer.
   - Di `DspController.kt`, efek hanya dibuat saat user menyalakan EQ (`enabled = true`), `limiterInUse = false` (headroom aman diatur lewat `preampDb`), top band cutoff = `20000f` Hz, dan ketika dimatikan efek langsung di-`release()` penuh.
2. **SoundCloud Menggunakan `DeliveryMethod.HLS` (`.m3u8`):**
   - `media3-exoplayer-hls` wajib terpasang, dan `HlsMediaSource$Factory` serta `DashMediaSource$Factory` wajib dipertahankan di `app/proguard-rules.pro` karena `DefaultMediaSourceFactory` memuatnya via refleksi `Class.forName(...)`.
   - `PlaybackController` me-resolve stream aktif *sebelum* masuk ke `ExoPlayer` agar `MediaItem` memiliki `MimeTypes.APPLICATION_M3U8` eksplisit (bukan URI `sonara://` yang selalu dianggap `ProgressiveMediaSource`).
3. **`SmartRoutingDataSource` di `SonaraPlaybackService.kt`:**
   - URI lokal (`content://`, `file://`) harus bypass `CacheDataSource` → langsung ke `DefaultDataSource`.
   - Stream HLS/DASH (`.m3u8`, `hls_playlist`, `hls_variant`, `.mpd`) harus bypass `CacheDataSource` → langsung ke `OkHttpDataSource`.
   - Hanya stream HTTP progresif yang melewati `CacheDataSource` (`SimpleCache`).
4. **Header Klien YouTube (`VISIONOS` / `WEB`) + Retry 403:**
   - `NewPipeExtractor v0.27.1` sering mengembalikan stream YouTube `c=VISIONOS`. `StreamHeaderRegistry` + OkHttp interceptor menyuntikkan `YoutubeParsingHelper.getVisionOsUserAgent(...)` saat `isVisionOsStreamingUrl(url)` bernilai true.
   - Jika playback stream terkena error (mis. HTTP 403), `PlaybackController.onPlayerError` otomatis membersihkan cache track tersebut dan mencoba ulang 1× dengan `preferHlsFallback = true`.
   - Di `proguard-rules.pro`, `-keep class com.google.protobuf.** { *; }` **wajib ada** karena `NewPipeExtractor v0.27.1` memakai protobuf di `YoutubeStreamLinkHandlerFactory`.
5. **Filter Pencarian NewPipe:**
   - Pencarian YouTube `music_songs` bisa mengembalikan 0 hasil di beberapa region/sesi, jadi `NewPipeYouTubeProvider` otomatis fallback ke filter `videos`.
   - `NewPipeBandcampProvider` wajib mengirim `emptyList()` karena `ServiceList.Bandcamp` tidak punya content filter.

---

## 5. Cara Menambah Sumber Musik Baru (`MusicProvider`)

Misalnya di v2 kamu ingin menambah **Navidrome / Jellyfin / InnerTube**:
1. Tambah enum baru di `SourceType` (`domain/model/Track.kt`), misal `NAVIDROME`.
2. Buat class baru di `data/provider/` yang mengimplementasikan interface `MusicProvider`.
3. Inject & daftarkan ke map `providers` di `ProviderRegistry` (`data/provider/MusicProvider.kt`).
4. Tambahkan badge warna di `SourceBadge` (`ui/components/MeshAndArtwork.kt`) dan tab filter di `SearchScreen.kt`.
Seluruh Playback, Queue, Playlist Campuran, Lirik, EQ, dan Statistik akan langsung mendukung sumber baru tersebut tanpa perubahan inti.

---

## 6. Panduan Setup & Build di Komputer Lokal

### Prasyarat
- **Android Studio** (Ladybug / Meerkat atau lebih baru) atau **JDK 17 / 21** + **Android SDK Platform 35** + **Build-Tools 35.0.0**.
- Buat file `local.properties` di root proyek:
  ```properties
  sdk.dir=/path/to/your/Android/Sdk
  ```

### Menjalankan Unit Test & Build Debug
```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

### Build APK Rilis (Minified + Signed)
1. Buat keystore (atau gunakan `keystore/sonara-release.jks` yang sudah ada agar bisa update menimpa instalasi sebelumnya):
   ```bash
   mkdir -p keystore
   keytool -genkeypair -v -keystore keystore/sonara-release.jks -alias sonara \
     -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Buat file `keystore.properties` di root proyek (jangan commit ke Git):
   ```properties
   storeFile=keystore/sonara-release.jks
   storePassword=PASSWORD_KAMU
   keyAlias=sonara
   keyPassword=PASSWORD_KAMU
   ```
3. Build rilis:
   ```bash
   ./gradlew :app:assembleRelease
   ```
   *(Jika lingkungan lokal mengalami rate-limit lint atau ingin build cepat, tambahkan `-x lintVitalRelease -x lintVitalAnalyzeRelease -x lintVitalReportRelease`.)*
   Output APK tersedia di `app/build/outputs/apk/release/`:
   - `app-arm64-v8a-release.apk` (~24 MB, rekomendasi utama)
   - `app-armeabi-v7a-release.apk` (~20 MB)
   - `app-universal-release.apk` (~68 MB)

---

## 7. Ide Pengembangan Lanjutan di Sesi Lokal

Berikut beberapa hal bagus yang bisa langsung kamu garap saat melanjutkan di lokal (terutama dengan akses langsung ke `adb logcat` dan HP Android fisik):
- **Verifikasi streaming langsung via `adb logcat`**: jika ada video YouTube tertentu masih kena 403/SABR di jaringan lokal, pertimbangkan menambah `PoTokenProvider` WebView (seperti di NewPipe `0.27.6+`) atau menambah `InnerTubeProvider` (`ANDROID_VR`/`IOS` client rotation) di balik `MusicProvider`.
- **Optimasi Crossfade Dual-Player**: saat ini crossfade menggunakan smooth volume ramp di single ExoPlayer; bisa di-upgrade menjadi *true overlapping crossfade* memakai dua instance ExoPlayer.
- **Lirik Enhanced Word-by-Word Karaoke Highlight**: `LrcParser` sudah mem-parsing `LyricLine.words: List<LyricWord>`, tinggal menambahkan animasi pewarnaan kata demi kata di `KineticLyricsPanel` (`NowPlayingSheet.kt`).
- **v2 Features**: *Listen Together* (Supabase Realtime / Cloudflare Workers WebSocket) & *Phone ↔ PC Handoff*.
