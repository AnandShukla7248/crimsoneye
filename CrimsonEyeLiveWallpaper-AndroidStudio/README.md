# Crimson Eye — Native Android Interactive Live Wallpaper

A native Kotlin + OpenGL ES 3.0 (with automatic OpenGL ES 2.0 fallback) Android Live Wallpaper targeting Android 8.0+ (API 26–34).

## Implemented Features
- **True Android Live Wallpaper Service**: `CrimsonEyeWallpaperService` + `CrimsonEyeWallpaperEngine` with dedicated EGL14 render thread and live `onConfigurationChanged` system theme reactivity.
- **Phone Gyroscope Parallax & Proximity Sensor**:
  - **Gyroscope Tilt Parallax**: Uses `Sensor.TYPE_GAME_ROTATION_VECTOR` (with rotation vector / accelerometer fallback) strictly while the wallpaper is visible so tilting your phone shifts the 3D eyeball smoothly while yielding cleanly to active finger dragging.
  - **Proximity Wide-Eyed Reaction**: Uses the phone's hardware `Sensor.TYPE_PROXIMITY` sensor (zero runtime permissions required) to trigger a wide-eyed stare, pupil dilation, and subtle 1.18x forward zoom whenever an object approaches the screen.
- **Centered Middle-Upper Time & Date (Toggleable)**: Crisp live clock and date rendered directly via a cached OpenGL ES textured quad (`ClockOverlayRenderer`) in the centered middle-upper region, updating once per minute and adapting contrast cleanly to Dark and Light Mode.
- **Android System Theme Integration**: Automatically follows Android Dark Mode (obsidian void) and Light Mode (cool porcelain daylight) without restarting, or locks to Always Dark / Always Light in Settings.
- **Five Procedural Iris Colours & 10-Minute Auto Rotation**: Crimson Red, Icy Blue, Purple, Emerald Green, and Silver Grey—blended smoothly on the GPU over 2.5 seconds with lifecycle-safe wall-clock rotation and persistent index/timestamp.
- **Procedural 3D Eyeball & Anatomical Shaders**: Analytic ray-sphere 3D eyeball, transparent domed cornea with soft window reflections, off-white sclera with fine tapering capillaries, sculpted asymmetric eyelids with inner caruncle and wet meniscus, and chromatic digital glitch.
- **Real Touch Tracking (Zero Artificial Cursor & Zero Corner/Long-Press Overlays)**:
  - `ACTION_DOWN` / `ACTION_MOVE` / `ACTION_UP`: Spring-damped anatomical gaze tracking with isotropic coordinate conversion.
  - **Single Tap**: Immediate biological gaze snap toward tap point + autonomic pupil contraction-dilation pulse.
  - **Double Tap**: Signature arterial-red illumination flash + heightened pupil response.
  - **2-Second Long Press**: Clean, overlay-free escalating pupil dilation, glitch tearing, and jump-scare forward camera zoom.
  - **Continuous Swipe**: Smooth, non-blocking eye tracking across home screens.
- **Material 3 Dark Companion App**: Live preview, Set as Live Wallpaper shortcut, and Settings screen backed by `SharedPreferences` (Display System Theme, Middle-Upper Time & Date toggle, 5 Iris Colours with swatches, Phone Sensors Gyro & Proximity controls, 10-Minute Auto Iris Colour, Animation toggle, Touch Sensitivity, Animation Speed, Eye Glow, Glitch Intensity, Auto Blink, Idle Horror Cycle, Battery-Saving Mode, 30/60 FPS selector, and Reset).
- **Lifecycle & Performance**: Pauses GL rendering and unregisters all hardware sensors immediately when `onVisibilityChanged(false)` fires, zero per-frame heap allocations, aspect-ratio-safe framing on all portrait/landscape screens.

## Building & Installing the APK

### Option 1: Install Directly from GitHub (No Android Studio Required)
This repository includes a ready-to-run GitHub Actions workflow (`.github/workflows/android-build.yml`) that automatically compiles an installable Android APK on every push to `main` and publishes it to **GitHub Releases** with a unique release tag per build:

1. Extract `CrimsonEyeLiveWallpaper-AndroidStudio.zip` (all project files—`settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/`, and `.github/workflows/android-build.yml`—are already at the root).
2. Push the extracted files to your GitHub repository's `main` branch:
   ```bash
   git init
   git branch -M main
   git add .
   git commit -m "Crimson Eye Live Wallpaper Android project"
   git remote add origin https://github.com/<YOUR-USERNAME>/<YOUR-REPO>.git
   git push -u origin main
   ```
3. Open your repository's **Actions** tab on GitHub and wait ~2 minutes for **Android APK Build** to complete.
4. On your Android phone, open your GitHub repository → **Releases** → latest build release and tap **CrimsonEye-LiveWallpaper.apk** to download and install it directly.

### Option 2: Android Studio (Local Build)
1. Extract `CrimsonEyeLiveWallpaper-AndroidStudio.zip` into an empty folder.
2. Open Android Studio (Koala / Ladybug or newer) and choose **File → Open**, selecting that folder.
3. Wait for Gradle Sync to finish (requires JDK 17 and Android SDK 34).
4. To build a debug APK: **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
   - Output path: `app/build/outputs/apk/debug/app-debug.apk`.
5. To build a signed release APK: **Build → Generate Signed Bundle / APK → APK**, choose or create a keystore, and select the `release` build variant.

### Option 3: Command Line (Gradle)
```bash
gradle assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Setting Crimson Eye as Your Live Wallpaper
1. Launch the **Crimson Eye** app on your Android phone to interact with the real-time OpenGL ES preview.
2. Tap **Settings** (top right) to configure System Theme, Middle-Upper Time & Date, Iris Colour, Gyroscope & Proximity Sensors, Auto Iris Colour, glow, glitch, touch sensitivity, FPS, or battery-saving mode.
3. Tap **Set as Live Wallpaper** at the bottom of the screen to open the Android Live Wallpaper confirmation sheet.
4. Choose **Set wallpaper → Home screen** (or **Home screen and lock screen** on devices that support lock-screen live wallpapers).

## Device-Specific Notes & Known Limitations
- **OEM Touch Forwarding**: Some third-party Android launchers consume swipe/long-press gestures on home screen icons before forwarding `MotionEvent` to `WallpaperService.Engine.onTouchEvent`. Testing on empty home-screen space guarantees uninterrupted long-press and swipe tracking.
- **Hardware Sensor Availability**: Gyroscope and proximity `<uses-feature>` tags are marked `android:required="false"` so tablets or budget devices missing either sensor can still install and run Crimson Eye smoothly.
- **OpenGL ES 2.0 Fallback**: Devices without OpenGL ES 3.0 automatically load `eye_fragment_es2.glsl`, which supports all 5 iris colours, Dark/Light system themes, proximity wide-eyed reaction, and streamlined iris/glitch shading to maintain smooth 30–60 FPS performance.
- **Lock Screen Live Wallpapers**: Support for independent lock-screen live wallpapers depends on the device manufacturer's SystemUI implementation (Android 8.0+ standardizes home-screen support).
