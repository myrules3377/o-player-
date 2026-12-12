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
