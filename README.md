# RecFree — Development Plan

Developer: Kaif Alvi
Package: com.kaifalvi.recfree
Stack: Kotlin + Jetpack Compose + Material 3
Min SDK: 30 (Android 11), test device: Samsung Galaxy A20
Structure: flat, single-folder per Kaif's preference (no deep nested package tree — adapt Part 25's suggested structure into a flatter layout)

## Important constraint (non-negotiable)
Android's MediaProjection "Start now" system dialog cannot be bypassed, auto-clicked, or simulated. Every recording flow below assumes:
1. Tile tap → app requests MediaProjection intent
2. Android shows its own system consent dialog (outside our control)
3. User taps "Start now"
4. We receive the result and start recording immediately

"Instant Recording Mode" only removes *our own* extra dialogs/confirmations — never Android's.

## Phased plan (matches Part 31 roadmap)

### Phase 1 — Foundation
- Gradle (Kotlin DSL) project setup, Compose, Material 3 theme (dark violet palette from spec)
- Navigation graph (Home, Recording, Settings, Library, Studio, Utilities)
- Basic app architecture: ViewModel + Repository skeletons, StateFlow for recording state

### Phase 2 — Core Recording Engine
- MediaProjectionManagerHelper (handles the real consent flow, caches token only for the current session)
- VideoEncoder (MediaCodec, H.264/H.265 where supported)
- RecordingEngine + RecordingService (foreground service, mandatory notification)
- MP4 muxing, save via MediaStore to Movies/RecFree/

### Phase 3 — Quick Settings Tile
- RecordingTileService (TileService), IDLE/RECORDING/STOPPED states
- **Single tap** → instant record start/stop (consent dialog shown by Android only once per session — never bypassed, hidden, or minimized; this is a hard OS requirement, not a limitation we can remove)
- **Double tap** (detected by timestamp gap between onClick() calls, ~300–400ms window) → opens the Quick Action Radial Menu
- Fast Stop action from tile

### Phase 3.5 — Quick Action Radial Menu
- Since TileService cannot inject custom views into the system Quick Settings panel (no public API allows this — platform limitation, not something any third-party app can do), the radial menu is a **floating overlay** (SYSTEM_ALERT_WINDOW) that appears right after the QS panel auto-closes on double-tap
- Positioned near the top of the screen (where the panel just closed) with a "bloom" animation so it reads as an extension of the QS tile
- 6 petals around the RecFree center icon: Record Screen, Screenshot, Pause Recording, Stop Recording, Settings, Open Videos
- Visual language: dark violet glow, flower/petal shape, matches app theme (#7138D8 / #A879FF)
- Dismisses on outside tap or after a short idle timeout

### Phase 4 — Audio
- AudioPlaybackCapture (internal audio), AudioRecord (mic), mixing
- Audio mode selector: internal / mic / both / silent

### Phase 5 — Recording Library
- MediaStore-backed grid/list view, thumbnails, search, sort, rename/delete/share, favorites, recently deleted

### Phase 6 — Gaming Recorder
- Gaming preset, floating controls, Performance Guard (storage/memory/encoder checks before recording)
- **Instant Replay — priority feature.** Solves the "missed moment while waiting for Start now" problem without touching the consent dialog: once the session starts (consent given once), a rolling buffer (15/30/60s) runs continuously in the background (mandatory foreground-service notification stays visible, per Android policy). A single shortcut (radial menu "Record Screen" petal, held/re-tapped) saves the last N seconds instantly — no new consent prompt, no delay
- Bookmarks, Recording Health Monitor, Facecam, touch indicators

### Phase 7 — Creator Studio
- Trim/split/merge/crop/rotate/speed, text & title cards, voiceover, background audio, subtitles (optional local model), file-based processing (no full video in RAM)

### Phase 8 — Export & Utilities
- Social export presets (YouTube/Instagram/Facebook/X/Reddit), safe-zone guides
- Thumbnail Maker, compressor, converter, GIF maker, audio extractor, metadata viewer

### Phase 9 — Optimization
- Memory/CPU profiling on Galaxy A20, leak checks, resource cleanup audit

### Phase 10 — Release
- GitHub Actions CI (`.github/workflows/android.yml`): JDK + SDK setup, build, lint, unit tests, debug APK artifact
- README, release docs, installable debug APK

## Current status: all 10 phases delivered (not yet device-verified)

Per Part 30's own rule ("never claim a feature works without testing"), the
honest state of this build:

### One manual step required before building
`gradle-wrapper.jar` is a compiled binary and isn't included in this ZIP.
Open the project once in Android Studio (auto-generates it on sync) or run
`gradle wrapper --gradle-version 8.7` locally — see
`gradle/wrapper/README_WRAPPER_SETUP.md`. `gradle-wrapper.properties` is
already included and pins Gradle 8.7 to match.

### Implemented and reasoned through, but NOT yet compiled/run on a device
This sandbox has no Android SDK/emulator, so nothing here has been through
an actual `./gradlew assembleDebug` or on-device run. Expect some first-pass
build errors (library version mismatches are the most likely).

### Known weak points to check first, in priority order
1. **GL rendering pipeline** (`VideoTranscoder.kt`, `CropRotateProcessor.kt`,
   `TextOverlayRenderer.kt`) — EGL/texture setup is there, but the actual
   per-frame textured-quad draw call (shader + vertex buffer) is left as a
   clearly marked stub. Crop, rotate, text overlay, and Social Export all
   depend on this — it's the single highest-value thing to finish and test.
2. **Speed change** (`SpeedChangeProcessor.kt`) only rescales the video
   track's timestamps; audio isn't time-stretched, so a sped-up/slowed clip
   with audio will desync. Fine for silent gameplay clips today.
3. **Subtitles** (`SubtitleManager.kt`) has no bundled speech model —
   `generateFromAudio()` returns an empty list until a local ASR model is
   wired into the `OfflineSpeechRecognizer` interface.
4. **Audio volume in Creator Studio** (`AudioTrackMixer.kt`) copies tracks
   as-is; the volume/gain scaling math already exists in `AudioMixer.kt`
   (Phase 4) but isn't yet wired into this particular mux path.
5. **GIF encoder** (`GifMaker.kt`) is a from-scratch GIF89a/LZW writer with
   a fixed 216-color palette (nearest-color, no dithering) — functionally
   complete but not verified against a real GIF viewer yet.
6. **Radial menu / overlay lifecycle** — `RadialMenuOverlayService`'s
   ComposeView lifecycle wiring should be watched for leaks across repeated
   open/close cycles (see `ResourceCleanupUtils.kt` for the full audit list).

### Solid / lower-risk (straightforward MediaStore, MediaExtractor+MediaMuxer sample-copy, or Bitmap-based code)
Tile + radial menu double-tap logic, RecordingService/Engine lifecycle,
Library (search/sort/favorite/soft-delete), trim/split/merge, video
compressor, format converter (MP4/WEBM remux-or-transcode), thumbnail maker,
metadata viewer, storage dashboard, Performance Guard, Health Monitor,
Instant Replay's segment-rotation logic, Bookmarks.

### CI
`.github/workflows/android.yml` runs lint, unit tests, and
`assembleDebug`, uploading the APK as a workflow artifact on every push/PR
to `main` — this will immediately surface any compile errors once pushed
to GitHub, which is the fastest way to get a real (non-sandbox) build check.

## Next step
Push this to a GitHub repo and let Actions run — that's the first real
compiler we've had access to in this whole conversation. Send me the error
log from a failed run and I'll fix it directly.
