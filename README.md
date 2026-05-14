# YouTube TV Pro — Smart TV WebView App
## Ad-free YouTube TV interface for Android TV / Fire TV / Smart TV

---

## Features
- Loads YouTube's native TV interface (youtube.com/tv)
- Built-in ad blocker (network-level domain blocking + JS injection)
- Auto-skips any ads that slip through
- D-pad / remote navigation support
- Full-screen immersive mode
- Fullscreen video playback
- Media key support (play/pause/next/prev)
- Works on Android TV, Fire TV Stick, Nvidia Shield, generic Android TV boxes

---

## Build Instructions (Android Studio)

### Requirements
- Android Studio Hedgehog (2023.1.1) or newer
- JDK 17
- Android SDK with API 34

### Steps
1. Open Android Studio → **File → Open** → select this folder
2. Wait for Gradle sync to complete
3. Connect your TV via ADB or use an emulator:
   - `adb connect <TV_IP_ADDRESS>:5555`
4. Click **Run ▶** or build APK via:
   - **Build → Build Bundle(s) / APK(s) → Build APK(s)**
5. APK will be at: `app/build/outputs/apk/debug/app-debug.apk`

### Install via ADB
```bash
adb connect <TV_IP>:5555
adb install app/build/outputs/apk/release/app-release.apk
```

---

## Ad Blocking — What's Included

| Method | What it blocks |
|--------|---------------|
| Network interception | Blocks requests to 22+ known ad domains at network level |
| URL pattern blocking | Blocks `/pagead/`, `/ads/`, `log_event`, etc. |
| CSS injection | Hides all YouTube ad overlay elements |
| JS fetch/XHR hook | Intercepts and cancels ad API calls |
| Auto-skip | Clicks skip button + fast-forwards video ads every 300ms |
| MutationObserver | Catches dynamically injected ad elements |

---

## Supported Devices
- Android TV (any manufacturer)
- Google TV (Chromecast with Google TV, etc.)
- Amazon Fire TV Stick (sideload)
- Nvidia Shield TV
- Any Android box running Android 5.0+ (API 21+)

---

## Package Info
- Package: `com.smarttv.youtubetvpro`
- Min SDK: 21 (Android 5.0)
- Target SDK: 34 (Android 14)
