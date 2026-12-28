# LocalBeat

100% offline Android music player (`minSdk 26`, `targetSdk 36`) with an on-device **Auto Movie-Categorization Engine**, pure-black AMOLED Batman theme, Media3 playback, 5-band Equalizer, synced `.lrc` lyrics, and **zero `INTERNET` permission**.

---

## Build the `.apk` Without Android Studio (Free Cloud Build)

Because you don't have Android Studio installed and are on a lightweight PC, this project includes a ready-to-run **GitHub Actions** workflow (`.github/workflows/build-apk.yml`) that compiles the app on GitHub's cloud servers for free.

### Steps (takes ~2 minutes of setup):

1. Create a free repository on [github.com](https://github.com/new) named `LocalBeat`.
2. In this folder, open a terminal and push the code:
   ```powershell
   git init
   git add .
   git commit -m "Initial LocalBeat Android app"
   git branch -M main
   git remote add origin https://github.com/<YOUR_USERNAME>/LocalBeat.git
   git push -u origin main
   ```
3. Open your GitHub repository → click the **Actions** tab → wait for **Build LocalBeat APK** to finish (~5–7 min on first run).
   - It automatically runs all unit tests, builds `app-debug.apk`, and verifies with `aapt2` that `android.permission.INTERNET` is **NOT** present.
4. Click the finished run → scroll to **Artifacts** → download **`LocalBeat-debug-apk`**.
5. Unzip it, transfer `app-debug.apk` to your Android phone, and install it!

---

## What's Implemented

- **Zero-network privacy**: `android.permission.INTERNET` omitted from `AndroidManifest.xml`, `allowBackup="false"`, canonical path traversal guard (`SafePathValidator`), and hardened `MetadataGuard`.
- **Auto Movie-Categorization Engine**: Priority pipeline (ID3/MP4/FLAC tags → non-generic parent folder → cleaned filename stripping site watermarks like `MassTamilan`, `SongsPK`, `PagalWorld`, bitrates, years, and track numbers) with `is_user_locked` persistence across re-scans.
- **Restrained Batman AMOLED Theme**: Pure `#000000` background, `#121212` cards, `#FFFFFF` accents, WCAG-AA `#B3B3B3` secondary text, Android 12+ splash screen.
- **No Bottom Nav Bar**: Persistent `64dp` Mini Player + `56dp` Floating Bat Button expanding to `Home`, `Search`, `Library`, and `Playlists` with a 75% alpha black dim scrim covering the Mini Player too.
- **Media3 Playback Engine**: `MediaSessionService` with lock-screen controls, headphone unplug pause, audio focus, shuffle, repeat (`OFF`/`ALL`/`ONE`), speed (`0.5x–2.0x`), crossfade (`0–12s`), sleep timer, queue reorder/clear, and synced `.lrc` lyrics.
- **Equalizer & Audio FX**: 5-band EQ (`Normal` strictly flat at `0,0,0,0,0`), `Rock`, `Pop`, `Classical`, `Custom`, Bass Boost, Virtualizer, and Loudness Enhancer with safe hardware fallback.
- **Room Database + FTS4**: Sub-50ms offline search across Songs, Movies, Artists, and Playlists, plus accurate `StatFs` storage stats and offline listening recap.
