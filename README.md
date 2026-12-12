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
