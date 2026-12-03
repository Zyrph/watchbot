# Spotify 24/7 Watchdog (Android)

A lightweight Android watchdog app that keeps Spotify playing 24/7 on a chosen genre playlist or radio link.

## How It Works
1. **Paste a Spotify link** (e.g., `https://open.spotify.com/playlist/...` or `spotify:playlist:...`) and tap **Save Link**.
2. **Grant Notification Access** so the app can read Spotify's `MediaSession` state (playing vs. paused) and send play commands.
3. **Allow Unrestricted Background** (battery optimization exemption) for both **Spotify Watchdog** and **Spotify**.
4. Tap **Start 24/7 Watchdog**.
   - Every `N` seconds (default 20s), the foreground service checks if Spotify is playing.
   - If Spotify pauses, it first attempts to resume playback silently via `MediaController.TransportControls.play()`.
   - If Spotify has no active session or remains paused, it relaunches your saved genre playlist URI in Spotify and dispatches `KEYCODE_MEDIA_PLAY`.

## Building the APK

### Option 1: Android Studio (Local)
1. Open this folder (`spotify-watchdog`) in **Android Studio**.
2. Wait for Gradle sync to finish.
3. Click **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
4. Install `app/build/outputs/apk/debug/app-debug.apk` on your phone.

### Option 2: GitHub Actions (No Local Android SDK Needed)
1. Push this folder to a GitHub repository.
2. Go to the **Actions** tab and run **Build Debug APK** (or it runs automatically on push to `main`).
3. Download the `spotify-watchdog-debug-apk` artifact and install it on your phone.
