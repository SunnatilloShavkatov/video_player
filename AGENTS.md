# AI Agent Development Guide — Video Player Plugin

Using the plugin in an app? Read [llms.txt](llms.txt). This file is for working on the plugin itself.

## 1. Project Type & Core Invariants
Flutter plugin with native iOS (Swift), macOS (Swift), and Android (Kotlin) implementations.
- **Three-Layer Sync:** All player features span 3 layers:
  1. `lib/src/platform/video_player_platform_interface.dart` (interface)
  2. `lib/src/platform/video_player_android.dart` (JNI) / `video_player_darwin.dart` (Objective-C runtime), over `native_video_player.dart`; bindings in `lib/src/bindings/` (generated: `dart run tool/jnigen.dart`, `dart run tool/ffigen.dart`; no method channel for fullscreen)
  3. `darwin/.../Common/VideoPlayerApi.swift` + `iOS/VideoPlayerPlugin+iOS.swift` / `macOS/VideoPlayerPlugin+macOS.swift` (must match `Sources/video_player_c/video_player_api.h`) & `android/.../VideoPlayerApi.kt` + `VideoPlayerPlugin.kt` (native)
- **Time Value Contract (STRICT):**
  - Full-screen API: **SECONDS (`int`)**. Never milliseconds.
  - Embedded view API: **SECONDS (`double`)** (`seekTo`, `getDuration`, `positionStream`).
  - Milliseconds across Flutter/native boundaries is a breaking error.
- **File Size Rule:** Native source files must stay under ~500 lines (`PlayerView.swift` under ~450). When logic grows, extract into a subcomponent instead of growing the file.
- **Security & URLs:** HTTPS only for streaming (`UrlValidator.isNotValidHttpsUrl()` in Dart, `URL.isSecureRemote` in Darwin, `https://` checks in Kotlin). Assets use `playVideoFromAsset: true`.

---

## 2. Zero-Hop Feature Dispatch Matrix
Do not search or explore the codebase blindly. Dispatch directly to the component that owns the logic:

| Feature / Concern                    | iOS (UIKit)                                                                                                     | macOS (AppKit)                                                                                | Android (Media3)                                                     | Dart Layer                                                                                                    |
|--------------------------------------|-----------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------|----------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------|
| **Buttons, Slider, Layout**          | `iOS/Player/PlayerOverlayView.swift`                                                                            | `macOS/FullScreen/PlayerControlsView.swift`                                                   | `activity_video_player.xml`                                          | `embedded/video_player_view.dart`                                                                             |
| **Play, Pause, Seek, Rate**          | `iOS/Player/PlayerController.swift`                                                                             | `macOS/FullScreen/VideoPlayerOverlayView.swift`                                               | `player/PlayerController.kt`                                         | `platform/video_player_android.dart` / `platform/video_player_darwin.dart`                                    |
| **KVO, Time, Notifications**         | `iOS/Player/PlayerObserverManager.swift`                                                                        | `macOS/FullScreen/VideoPlayerOverlayView.swift`                                               | `player/PlayerController.kt`                                         | `embedded/video_player_view_controller.dart`                                                                  |
| **Gestures (Tap/Pan/Pinch)**         | `iOS/Player/PlayerGestureHandler.swift`                                                                         | `macOS/FullScreen/VideoPlayerOverlayView.swift`                                               | `player/PlayerGestureHandler.kt`                                     | -                                                                                                             |
| **Controls Visibility & Spinner**    | `iOS/Player/PlayerControlsCoordinator.swift`                                                                    | `macOS/FullScreen/PlayerControlsView.swift`                                                   | `player/PlayerControlsCoordinator.kt`                                | -                                                                                                             |
| **Stall / Network / Audio Recovery** | `iOS/Player/PlaybackRecoveryManager.swift`                                                                      | -                                                                                             | `player/PlaybackRecoveryManager.kt`                                  | -                                                                                                             |
| **Subtitles (WebVTT)**               | `iOS/Subtitles/SubtitleController.swift`                                                                        | -                                                                                             | `subtitles/SubtitleController.kt`                                    | `embedded/video_player_view.dart`                                                                             |
| **Sheets, PiP, Screen Protect**      | `iOS/FullScreen/VideoPlayerViewController.swift` (+ `+Settings.swift`: sheets, quality/speed/subtitle)          | -                                                                                             | `fullscreen/VideoPlayerActivity.kt` (+ `PictureInPictureHandler.kt`) | `fullscreen/video_player.dart`                                                                                |
| **Embedded Platform View**           | `iOS/Embedded/VideoViewController.swift` + `Common/Player/EmbeddedPlayerObserver.swift` (KVO, position; shared) | `macOS/Embedded/VideoPlayerPlatformView.swift` + `Common/Player/EmbeddedPlayerObserver.swift` | `embedded/VideoPlayerView.kt`                                        | `embedded/video_player_view.dart` (widget) + `embedded/video_player_view_controller.dart` (commands, streams) |
| **Shared Darwin Logic**              | `Common/` (Strictly NO UIKit/AppKit imports)                                                                    | `Common/`                                                                                     | -                                                                    | -                                                                                                             |

---

## 3. Fast-Path Decision & Execution Rules

1. **No Blind Exploration:** Use the Dispatch Matrix above to open the exact file. Never search repository-wide when the owning file is in the table.
2. **Selective File Reading (Token Conservation):**
   - For files > 300 lines (`VideoPlayerActivity.kt`, `VideoPlayerViewController.swift`, `video_player_view_controller.dart`), read only target line ranges (`StartLine`/`EndLine`).
   - Never read `CHANGELOG.md`, `INSTRUCTIONS.md`, `API_CLARIFICATION.md`, `pubspec.lock`, or generated files in full. Use `rg -n` for lookups.
3. **No Builds Without User Consent:**
   - Never run `flutter build`, `flutter run`, `xcodebuild`, or `./gradlew`.
   - For Swift compile check: `bash .claude/skills/darwin-typecheck/scripts/typecheck.sh`
   - For Android compile check: `bash .claude/skills/android-typecheck/scripts/typecheck.sh`
   - For Dart unit tests: `flutter test -r failures-only [test/<file>_test.dart]`
   - E2E tests: Patrol in `example/patrol_test/` (config: `patrol:` block in `example/pubspec.yaml`; native runners `example/android/app/src/androidTest/.../MainActivityTest.java`, `example/ios/RunnerUITests/RunnerUITests.m`). They build and run the app on a device — the developer runs `patrol test` from `example/`; agents only write them and run `flutter analyze`.
   - Android JVM unit tests live in `android/src/test/kotlin` (pure Kotlin, no `android.*`); CI runs them with Gradle. Recovery/intent rules live in `player/PlaybackIntent.kt` (unit tested). Swift unit tests for `Common/` live in `darwin/video_player/Tests`; run `bash darwin/video_player/Tests/run-tests.sh` (add new pure `Common/` files to that script). CI (`.github/workflows/ci.yml`) also analyzes Dart and compiles the example on iOS/macOS.
4. **iOS & macOS Darwin Rules:**
   - **Swift Package Manager only — CocoaPods is dropped completely.** No podspec, no `Podfile` in `example/`, no `pod install`: never add, restore or suggest them (code, docs, CI, scripts). Native dependencies (SnapKit) go in `darwin/video_player/Package.swift` only.
   - `Package.swift`: one target over `Sources/video_player`; `#if os(...)` picks `iOS/**` or `macOS/**`, `Common/**` builds on both.
   - Wrap platform files in `#if os(iOS)` or `#if os(macOS)`.
   - Never put UIKit/AppKit/Cocoa imports in `Common/`.
5. **Android Rules:**
   - **Imports, not fully-qualified names:** write `import uz.plugin.video_player.utils.KeyHeaderSessions` and call `KeyHeaderSessions.put(...)`; never inline `uz.plugin.video_player.utils.KeyHeaderSessions.put(...)` in code.
   - Media3 buffer tuning: `DefaultLoadControl.Builder().setBufferDurationsMs(15000, 30000, 1000, 2000)`.
   - Call `window.setFlags(FLAG_SECURE, ...)` **before** creating `SurfaceView`.
   - **HCPP (Hybrid Composition++):** `VideoPlayerView` uses `AndroidView` + Media3 `PlayerView` (`SurfaceView`); opt in at the app level via `<meta-data android:name="io.flutter.embedding.android.EnableHcpp" android:value="true" />` in `AndroidManifest.xml` (enabled in `example/android/app/src/main/AndroidManifest.xml`).
6. **Results & Channels:**
   - Fullscreen returns sealed `PlaybackResult` (`PlaybackCompleted`, `PlaybackCancelled`, `PlaybackFailed`).
   - Platform view ID: `plugins.video/video_player_view`. Per-view channel: `plugins.video/video_player_view_<id>`.
   - Never send embedded player commands over the main `video_player` channel.

---

## 4. Skills (Progressive Runbooks)
Detailed step-by-step procedures are offloaded to local on-demand skills (`.claude/skills/`, git-ignored; shared with Antigravity via `~/.agents/skills/` and `.agents/skills.json`):
- `native-feature`: Cross-layer workflow for new configs, methods, or controls.
- `ffi-jni-bridge`: Darwin Objective-C FFI (`ffigen`) & Android JNI (`jnigen`) generation and audit.
- `darwin-typecheck`: `swiftc` compiler check for iOS (15.0+) & macOS (11.0+) without building.
- `android-typecheck`: Kotlin compiler check against cached jars without Gradle.
- `dead-code-cleanup`: Safe dead-code, unused-dependency, and folder cleanup across Dart/Swift/Kotlin.
- `swiftpm-only`: CocoaPods removal and Swift Package Manager parity verification.
- `plugin-maintenance`: HCPP, platform floors, IDE ignores, and cross-doc sync.
- `release-bump`: Version synchronization across build files, changelog, and docs.
