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

### Phase 8 runtime audit notes

- Equalizer, Bass Boost and Preset Reverb are created only for a valid non-zero Media3 audio session. Initialization, control updates and release operations are guarded; unavailable device effects remain disabled without interrupting playback.
- Existing audio title/artist/album edits use the Android 11+ `MediaStore.createWriteRequest()` consent flow through an Activity Result launcher before updating MediaStore fields. Embedded cover-art editing is not implemented in this phase.
- Exported ringtone clips are inserted and published through `MediaStore.Audio.Media` with `ContentValues` and the scoped-storage pending-file flow; failed exports are removed.
- Music progress polling now follows the screen lifecycle and pauses while the app is stopped, preventing a background polling coroutine from running indefinitely.
- A sleep timer and music crossfade feature are not implemented yet, so there are no such timers to leak. The `Crossfade` in the app shell is only a Compose screen-transition animation.

## Phase 9 — VIP Offline Utility Tools & Smart Storage

- On-device MediaStore scan for indexed audio and video files, including names, MIME types, sizes and durations.
- Storage overview with media totals and Android data-partition available/total capacity (these are separate measurements).
- Large-file-first listing and possible-duplicate candidates based on matching file size and duration; candidates are not claimed to be byte-identical.
- O Player cache-size reporting and clearing of O Player's own temporary cache only; personal media and other apps' data are not touched.
- Android 11+ media deletion uses `MediaStore.createDeleteRequest()` and the system approval dialog. Deletion is not offered by this screen on older Android versions.
- All scans and calculations run locally; no media is uploaded.

The Phase 9 debug APK is published as `o-player-phase-9-debug`.

\n## Phase 10 — VIP Theme Store, Rewarded Unlock & Play Store readiness\n\n- Added four selectable color palettes: Midnight Gold (free), Deep Ocean, Royal Emerald and Amber Sunset.\n- Selected theme and earned theme unlocks are saved locally with DataStore.\n- Premium theme unlock is granted only after Google's rewarded-ad reward callback. The rewarded ad loads only after an explicit user tap.\n- Development uses Google's official sample AdMob App ID and rewarded test ad unit. Test ads do not generate revenue; replace both IDs with publisher-owned IDs before production.\n- Ad requests use a G content rating ceiling and under-age-of-consent request flag. This is not a substitute for required UMP consent, privacy disclosures or Play policy review.\n- Added `PLAY_STORE_RELEASE_CHECKLIST.md` documenting outstanding release requirements.\n\n### Phase 10 limitations and release gates\n\n- Production AdMob account/IDs, UMP consent flow, public privacy policy, release signing and Play Console submission are not configured.\n- Current workflow still produces a debug APK, not a signed Play Store AAB.\n- Do not publish with the Google sample App ID or demo rewarded ad unit.\n

## Phase 13 — Lightweight Video Editing Studio

- Rotate and mirror/flip selected videos with Media3 video transformations.
- Center-crop to common social aspect ratios: 1:1, 4:5, 9:16 and 16:9.
- Precision trim/cut using MediaItem clipping.
- Merge 2–5 selected local clips in picker order.
- Mute the source audio track or add/replace a selected soundtrack.
- Apply warm, cool, vivid and monochrome color presets.
- Adjust brightness, contrast and saturation.
- Burn text or a selected image/logo watermark into the output.
- Downscale to 1080p, 720p or 480p while preserving aspect ratio and avoiding upscaling.
- Export progress, cancellation, error reporting and Android document-provider save flow.

All processing is on-device using the existing Media3 Transformer/Effect dependencies. No FFmpeg dependency is added. The source media is not modified.

### Phase 13 compatibility notes

- Media3 export depends on Android device codec support and the selected input container/track formats.
- Multi-clip merges and music mixing can fail when source audio formats or channel layouts are incompatible; the app reports the export error instead of claiming a successful file.
- Verify rotation, overlays, crop framing, audio mixing and output playback on physical Android devices before release.

## Phase 14 — Premium Home Dashboard & Navigation

- Rebuilt the home dashboard with a responsive VIP hero panel, clear calls to action and consistent card hierarchy.
- Replaced the seven-item bottom bar with five primary destinations: Home, Videos, Music, Tools and More. Secondary areas remain available from More.
- Replaced placeholder library totals with local MediaStore counts, respecting the Android media permissions currently granted.
- Added searchable video filenames and music title/artist/album filtering, reachable from the Home search action.
- Preserved existing playback, media library, tools, VIP pass, theme, storage and security destinations.
- Kept all media queries local to the device; no media is uploaded.

### Phase 14 verification notes

- CI verifies Kotlin compilation, unit tests and debug APK packaging. It does not replace physical-device checks for permission states, small-screen layout, search behavior, playback and navigation.
