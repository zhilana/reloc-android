<div align="center">

<br/>

<img src="Logo.png" alt="Reloc Android icon" width="128" />

# Reloc Android

### Darkroom monochrome YouTube Music client for Android

Android companion to [**Reloc CLI**](https://github.com/zhilana/reloc), forked from and powered by [**BitChord**](https://github.com/kushagrasinghx/BitChord) under **GPL-3.0**.

[![Build APK](https://github.com/zhilana/reloc-android/actions/workflows/android.yml/badge.svg)](https://github.com/zhilana/reloc-android/actions/workflows/android.yml)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-ffffff?style=flat&labelColor=060606)](LICENSE)

</div>

---

## What Reloc Changes

- **Pure Darkroom Monochrome UI** — Obsidian `#060606` void, `#0C0C0C` surface, `#141414` wells, `#242424` hairlines, pure `#FFFFFF` accents, and desaturated silver-gelatin player/album backdrops (`r == g == b` across every surface — zero blue/red/purple tint).
- **Monochrome Cover Art Toggle** — Silver-gelatin monochrome album, track, and artist artwork enabled by default, toggleable live back to full color in **Settings → Appearance → Monochrome cover art**.
- **Reloc `Coding` Lyrics Mode** — Tap **`Coding`** right inside the fullscreen lyrics header (or configure in Settings) and pick **`Rust`**, **`Python`**, or **`JS`**:
  - **Blank start & zero upcoming spoilers** (including when paused mid-line).
  - **Prettier / One Dark Pro syntax highlighting** (rainbow brackets, separated quotes & escapes) on **pure neutral black/charcoal backgrounds** (no blue tint).
  - **Line numbers** in the gutter with bold gold active line indicator.
  - **Live & end-of-song `OUTPUT` terminal drawer** (`● OUTPUT · stdout` while playing; auto-closed block + `● OUTPUT · 0 errors` + `exit code 0` summary when the final line finishes typing).
  - Honest `READONLY · plain · no timing` view for untimed lyrics.
- **Side-by-side installable** — Uses `com.reloc.music` (`com.dev.reloc.music` for dev) with a custom monochrome Reloc vinyl adaptive icon & notification silhouette.
- **All BitChord Playback Features Preserved** — YouTube Music & Google sign-in, InnerTubeX + NewPipeExtractor, 10 synced/word-level lyrics providers (LRCLIB, BetterLyrics, BiniLyrics, LyricsPlus, SimpMusic, KuGou, Genius, etc.), gapless crossfade, Automix, offline downloads, local music, USB bit-perfect DAC output, Last.fm/ListenBrainz scrobbling, Discord RPC, and Spotify playlist import.

## Download APK

1. Open the [**Actions → Reloc Android APK**](https://github.com/zhilana/reloc-android/actions/workflows/android.yml) tab (or [**Releases**](https://github.com/zhilana/reloc-android/releases) when tagged).
2. Download **`reloc-android-arm64`** (`Reloc-arm64-v8a.apk`, smallest & recommended for modern Android phones) or **`reloc-android-apks`** (`Reloc-universal.apk`).
3. Unzip and install on Android (*enable "Install unknown apps"* when prompted).

> **Tip for persistent upgrades:** Without repository secrets, CI signs the release APK with an ad-hoc PKCS12 keystore so it is immediately sideloadable (uninstalling before updating is needed when the key changes). To sign with your own consistent key, add `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` in GitHub repo Settings → Secrets → Actions.

## Upstream Credit & License

Reloc Android is a fork of [**kushagrasinghx/BitChord**](https://github.com/kushagrasinghx/BitChord) and is licensed under the **GNU General Public License v3.0** — see [LICENSE](LICENSE). All credit for the playback engine, Automix, multi-provider lyrics pipeline, and core Compose architecture belongs to the BitChord author and contributors.
