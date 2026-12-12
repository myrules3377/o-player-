# O Player

Offline-first Android video and audio player built with Kotlin, Jetpack Compose, Material 3 and Media3.

## Phase 1 foundation

- AMOLED VIP design tokens and reusable glass components
- Animated splash and three-step onboarding
- Android media permission education and request flow
- DataStore onboarding completion state
- Room, Media3, BiometricPrompt and Compose dependencies
- GitHub Actions debug APK build

## Build

The GitHub Actions workflow builds the debug APK on pushes to `main` or when manually started from the Actions tab.

The app's core playback and library features are designed to work offline. Optional online integrations, if added in later phases, must never be required to launch the app.

## Phase 6 — VIP Subtitles Studio & Pro Video Controls

- Load external SRT, WebVTT, SSA and ASS subtitle files through Android's document picker.
- Toggle subtitles, adjust subtitle size, color and on-screen vertical position.
- Select available embedded audio and subtitle tracks when provided by the media file.
- Change playback speed from 0.5x to 2x.
- Keep playback and subtitle controls local and offline-first.

The Phase 6 debug APK is published by the Android Debug Build workflow as `o-player-phase-6-debug`.

## Phase 7 — VIP Audio & Music Player

- Offline audio library powered by Android MediaStore and Media3 ExoPlayer.
- Track list with title, artist, album and duration metadata.
- Playback controls: play/pause, previous/next, seek, shuffle and repeat.
- Animated VIP audio visualizer (decorative animation; it does not record microphone audio).
- Load timestamped `.lrc` lyrics and highlight the current line during playback.
- Local playback and library scanning; no internet connection is required.

The Phase 7 debug APK is published by the Android Debug Build workflow as `o-player-phase-7-debug`.

## Phase 8 — VIP Audio Studio

- Device audio-session Equalizer with available presets and per-band controls (hardware/device support may vary).
- MediaStore track details editor for title, artist and album; Android write permission flow is used where supported. This edits Android library metadata, not embedded ID3 tags inside the file.
- Audio ringtone cutter with start/end selection and AAC-in-M4A export to `Music/O Player` on Android 10+. This initial cutter supports AAC (`audio/mp4a-latm`) sources only and leaves the original file unchanged.
- Studio tools are available from the Music tab. The Android debug workflow publishes `o-player-phase-8-debug`.
