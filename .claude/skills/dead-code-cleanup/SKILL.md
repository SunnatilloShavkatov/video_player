---
name: dead-code-cleanup
description: >-
  Audit and remove unused Dart/Swift/Kotlin code, redundant dependencies (such as
  plugin_platform_interface), orphaned files/exports, and disorganized folders while preserving
  FFI/JNI/PlatformView entry points. Use when cleaning up technical debt or reorganizing modules.
---

# Dead Code & Structure Cleanup

Use this workflow to prune unused code, dependencies, and legacy artifacts safely across Dart,
Darwin (SwiftPM), and Android (Kotlin/Media3).

## 1. Preserve Required External Entry Points

Never delete symbols that Dart FFI/JNI, Flutter plugins, or XML/manifests look up dynamically:
- **Dart:** `lib/video_player.dart` public exports (`VideoPlayerView`, `VideoPlayer`, `PlayerConfiguration`, `SubtitleTrack`, etc.), `VideoPlayerPlatform.instance`.
- **Darwin:** `@objc(VideoPlayerApi)` methods matching `video_player_api.h`, `VideoPlayerPlugin.register(with:)`, `VideoPlayerViewFactory` / `VideoPlayerPlatformViewFactory`, `FlutterSceneLifeCycleDelegate` signatures, `video_player_c` trampolines (`video_player_darwin.m`).
- **Android:** `VideoPlayerApi` (`@JvmStatic`, `PlayCallback`, `CloseCallback`, kept by `consumer-rules.pro`), `VideoPlayerPlugin`, `VideoPlayerViewFactory`, `VideoPlayerActivity`, XML-inflated views in `res/`.

## 2. Audit Candidates

1. **Dependencies (`pubspec.yaml` & `android/build.gradle.kts` & `Package.swift`):**
   - Search imports across `lib/`, `test/`, `tool/` before removing any dependency (for example,
     `plugin_platform_interface` is unnecessary when `VideoPlayerPlatform` is a plain abstract class).
   - Keep `ffi`, `jni`, `objective_c` (generated bindings depend on them even if handwritten Dart files only import one).
2. **Dead Dart files, classes, and methods:**
   - Run `flutter analyze` and grep for internal symbols across `lib/`, `test/`, `example/` (watch for
     conditional imports like `native_platform_stub.dart` / `native_platform.dart`).
   - Ensure obsolete `MethodChannel` fullscreen handlers/tests are gone cleanly while preserving
     per-view embedded channel (`plugins.video/video_player_view_<id>`).
3. **Dead Swift / Kotlin files & methods:**
   - Check every file under `darwin/video_player/Sources/` and `android/src/main/kotlin/` for
     unreferenced helpers, unused `MethodChannel` switches, and leftover CocoaPods scaffolding.
4. **Clean folder layout (use `git mv` so history stays intact):**
   - Dart: `lib/src/{platform,fullscreen,embedded,models,utils,bindings}/`
   - Darwin: `darwin/video_player/Sources/video_player/{Common,iOS,macOS}/...` (keep files under
     ~500 lines, `PlayerView.swift` under ~450; `Package.swift` compiles all Swift sources under
     `Sources/video_player` automatically).
   - Android: `android/src/main/kotlin/uz/plugin/video_player/{fullscreen,embedded,player,subtitles,models,utils}/`.
   - Keep `AGENTS.md` Dispatch Matrix in sync if any file moves.

## 3. Verify After Cleanup

```bash
flutter analyze
flutter test -r failures-only
bash .claude/skills/darwin-typecheck/scripts/typecheck.sh
bash .claude/skills/android-typecheck/scripts/typecheck.sh
bash darwin/video_player/Tests/run-tests.sh
```
