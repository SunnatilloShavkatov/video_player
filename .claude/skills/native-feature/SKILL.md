---
name: native-feature
description: >-
  Add or change a player feature end-to-end across Dart, FFI (Objective-C runtime on Darwin) / JNI
  (Android), per-view MethodChannel (embedded VideoPlayerView), Darwin (iOS + macOS), and Android.
  Use for any new PlayerConfiguration field, FFI/JNI API change, embedded-controller method, or
  full-screen player behavior (controls, subtitles, recovery, gestures).
---

# Native feature workflow

Read [AGENTS.md](../../../AGENTS.md) first — it holds the contracts (seconds-not-milliseconds, enum stability,
HTTPS-only, HCPP, SwiftPM-only, channel names). For FFI/JNI binding rules, see [ffi-jni-bridge](../ffi-jni-bridge/SKILL.md).

## 1. Dart contract

| Change               | Files                                                                                                                     |
|----------------------|---------------------------------------------------------------------------------------------------------------------------|
| Full-screen option   | `lib/src/models/player_configuration.dart` (field, `toMap`, `toString`, `remote`)                                         |
| Full-screen platform | `lib/src/platform/video_player_platform_interface.dart` (plain abstract class, no `plugin_platform_interface`) → `native_video_player.dart` → `video_player_android.dart` (JNI) / `video_player_darwin.dart` (Objective-C FFI) → `lib/src/fullscreen/video_player.dart` |
| Native FFI / JNI API | Android: `VideoPlayerApi.kt` + `android/consumer-rules.pro` → `dart run tool/jnigen.dart`; Darwin: `Sources/video_player_c/video_player_api.h` + `Common/VideoPlayerApi.swift` → `dart run tool/ffigen.dart` |
| Embedded API         | `lib/src/embedded/video_player_view_controller.dart` + `lib/src/embedded/video_player_view.dart` (per-view channel `plugins.video/video_player_view_<id>`) |

Add or extend a unit test in `test/` for every serialized key, bridge mapping, or channel method.

## 2. Native — put logic in the component that owns it

**iOS full-screen** (`darwin/video_player/Sources/video_player/iOS/`) — `Player/PlayerView.swift` is an orchestrator only (~450 line limit):

| Logic | File |
|---|---|
| Buttons, labels, slider, SnapKit layout | `Player/PlayerOverlayView.swift` |
| play / pause / seek / rate | `Player/PlayerController.swift` |
| KVO, notifications, periodic time | `Player/PlayerObserverManager.swift` |
| tap / pan / pinch | `Player/PlayerGestureHandler.swift` |
| controls visibility, time labels, spinner | `Player/PlayerControlsCoordinator.swift` |
| stall / network / foreground recovery | `Player/PlaybackRecoveryManager.swift` |
| WebVTT subtitles | `Subtitles/SubtitleController.swift` |
| settings sheets, PiP, screen protection, result reporting | `FullScreen/VideoPlayerViewController.swift` (+ `+Settings.swift`) |

**iOS embedded**: `Embedded/VideoViewController.swift` (+ `Embedded/VideoPlayerView.swift` for the channel).
**macOS**: `macOS/FullScreen/VideoPlayerOverlayView.swift` (full-screen), `macOS/Embedded/VideoPlayerPlatformView.swift` (embedded).
**Shared Darwin**: `Common/` (models, loaders, `VideoPlayerApi.swift`, `EmbeddedPlayerObserver.swift` — compiles for iOS 15.0+ and macOS 11.0+, strictly NO UIKit/AppKit imports).
**Android** (`android/src/main/kotlin/uz/plugin/video_player/`): `VideoPlayerApi.kt` (JNI facade), `VideoPlayerPlugin.kt`, `fullscreen/VideoPlayerActivity.kt`, `player/PlayerController.kt`, `embedded/VideoPlayerView.kt` (`AndroidView` + `PlayerView`, kept compatible with `io.flutter.embedding.android.EnableHcpp="true"`), config parsing in `models/PlayerConfiguration.kt`.

Rules:
- Keep native files under ~500 lines (`PlayerView.swift` under ~450); extract focused subcomponents when logic grows.
- A new Darwin file goes in the role subfolder; `Package.swift` compiles everything under `Sources/video_player` (SwiftPM only).
- Wrap every `iOS/` and `macOS/` Swift file in `#if os(iOS)` / `#if os(macOS)`.
- Every fullscreen call must resolve its FFI/JNI callback **exactly once** (`PlaybackSession` on iOS, `claimResolution()` on macOS, `pendingCallback` one-shot cleanup on Android).

## 3. Verify

```bash
flutter analyze
flutter test -r failures-only
bash .claude/skills/darwin-typecheck/scripts/typecheck.sh
bash .claude/skills/android-typecheck/scripts/typecheck.sh
bash darwin/video_player/Tests/run-tests.sh   # when Common/ Swift changes
```

Never run `flutter build`, `flutter run`, `xcodebuild`, or Gradle without asking.
List device checks the user should perform (repeated open/close lifecycle checks, physical iOS device for screen protection, Android HCPP surface check).

## 4. Document

- `CHANGELOG.md`: entry under `## [Unreleased]` (or target version), prefixed with platform(s) in bold.
- `README.md` / `CONTRIBUTING.md` if public API or contributor setup changed.
- `AGENTS.md` if you added a component, folder, or contract.
