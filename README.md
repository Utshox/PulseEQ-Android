# PulseEQ — Android Music Player, Global Discover & Studio Equalizer

A native **Kotlin + Jetpack Compose (Material 3)** Android music player with a real-time hardware AudioFX equalizer, multi-source global search, and universal embedded media playback.

## Key Features

### Studio Equalizer & DSP Engine
- **Hardware Multi-Band Equalizer (`android.media.audiofx.Equalizer`)** with live Bezier frequency response curve and custom vertical band sliders.
- **Bass Boost**, **3D Virtualizer**, and **Loudness Preamp Gain (`LoudnessEnhancer`, 0 to +12 dB)**.
- **8 Built-In Presets** (*Flat, Bass Boost, Club Sub, Vocal, Rock, Electronic, Classical, Late Night*) + **Custom User Preset Saving & Deletion** (persisted via `SharedPreferences`).
- **Global Output Mix Mode (Beta):** Optionally attaches hardware DSP to system audio session `0` so embedded WebView streams (SoundCloud, Mixcloud, YouTube, Spotify) can also be equalized on compatible Android devices.

### Global Discover & Multi-Source Streaming
- **Audius** — Full-length direct MP3 streaming + trending feed routed through **Media3 ExoPlayer** with full hardware EQ.
- **SoundCloud** — Official SoundCloud oEmbed metadata resolution + official **SoundCloud Widget Embed Player**, featured tracks, and an in-app **SoundCloud Web Browser** with 1-tap *Load in Player*.
- **Mixcloud** — Global DJ set/mix search with official Mixcloud embedded player.
- **Live Global Radio** — Live MP3/AAC/HLS internet radio stations via Radio Browser routed through ExoPlayer with full hardware EQ.
- **Mainstream Catalog** — Instant global song search with 600×600 artwork and AAC preview streams through ExoPlayer + hardware EQ.
- **Universal URL / Embed Player** — Paste any SoundCloud, YouTube, Spotify, Mixcloud, Bandcamp URL, raw `<iframe>` embed snippet, or direct `.mp3` / `.m4a` / `.flac` / `.m3u8` HLS stream URL directly into Global Search or Library.

### Local Library & Demo Tracks
- 3 built-in synthesized full-spectrum demo tracks in `app/src/main/res/raw/` for immediate out-of-the-box EQ testing.
- **Import Audio** (Storage Access Framework) + **Scan Device** (`MediaStore`) + persistent **Saved Streams & Embeds** bookmarks.

## Tech Stack
- **Language & UI:** Kotlin 2.0, Jetpack Compose (Material 3 Dark Studio Theme), Coil 2.7
- **Audio:** AndroidX Media3 ExoPlayer + Media3 HLS (`1.4.1`), Android AudioFX (`Equalizer`, `BassBoost`, `Virtualizer`, `LoudnessEnhancer`)
- **Min / Target SDK:** Android 8.0 (API 26) — Android 15 (API 35)

## Build & Test
```bash
gradle testDebugUnitTest assembleDebug
```
The compiled debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
