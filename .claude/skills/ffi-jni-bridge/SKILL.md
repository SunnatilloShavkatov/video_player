---
name: ffi-jni-bridge
description: >-
  Implement, regenerate, or audit Darwin Objective-C runtime FFI (ffigen + package:objective_c +
  SwiftPM video_player_c) and Android JNI (jnigen + package:jni + Kotlin) bridges. Use when
  changing VideoPlayerApi, callbacks, native memory/reference cleanup, threading, R8/Xcode
  stripping, or reviewing FFI/JNI best practices.
---

# FFI & JNI Bridge Workflow

Full-screen playback crosses Dart → native directly via FFI (`ffigen`) on Darwin and JNI (`jnigen`)
on Android — **no** main `MethodChannel`. Embedded `PlatformView` keeps per-view `MethodChannel`
(`plugins.video/video_player_view_<id>`) because Flutter manages view creation by `viewId`.

Read [references/audit-checklist.md](./references/audit-checklist.md) for detailed memory,
threading, and Release build stripping checks.

## 1. Architecture & Minimal Facade Rule

- **Keep the native facade tiny:** Only expose static primitives/`String` entry points (`playVideo`,
  `close`) and thin completion callbacks; keep internal state (`VideoPlayerHosts` / `HostRegistry`,
  AVPlayer/Media3 controllers) outside the generated facade so `ffigen`/`jnigen` bindings stay small.
- **Testability (`VideoPlayerBridge`):**
  - `VideoPlayerPlatform` (`lib/src/platform/video_player_platform_interface.dart`) is a plain
    abstract class (no `plugin_platform_interface`) using conditional import:
    `native_platform_stub.dart if (dart.library.ffi) native_platform.dart`.
  - `NativeVideoPlayer` translates `VideoPlayerBridge` responses into sealed `PlaybackResult` (`test/`
    installs `FakeVideoPlayerBridge`).

## 2. Darwin Objective-C Runtime FFI (`ffigen` + `package:objective_c`)

1. Edit `darwin/video_player/Sources/video_player_c/video_player_api.h` (outside `include/` so it
   never collides with Swift `@objc(VideoPlayerApi)`). Keep `NS_ASSUME_NONNULL_BEGIN/END` and
   `_Nullable` exact.
2. Keep `darwin/video_player/Sources/video_player/Common/VideoPlayerApi.swift` selector-for-selector
   identical (`@objc(VideoPlayerApi)` + `@objc public static func ...`).
3. Regenerate bindings (`tool/ffigen.dart` uses programmatic `FfiGenerator` filtered by `Visitor`
   to `VideoPlayerApi` and sorts `package:` imports):
   ```bash
   dart run tool/ffigen.dart
   ```
4. **Callbacks & one-shot delivery:**
   - Use `ObjCBlock_*.listener(...)` in `lib/src/platform/video_player_darwin.dart` (safe on any
     native thread; avoids wrong-thread `fromFunction` crashes).
   - Guarantee every call resolves **once** (`PlaybackSession` on iOS; `claimResolution()` +
     `resolutionQueue` + `deliverOnMain` capturing local closures without `self` on macOS).
5. **Release symbol safety:** `@ffi.Native` resolves `OBJC_CLASS_$_VideoPlayerApi` and
   `_wrapListenerBlock_*` at runtime. Target Release configs must keep `-ObjC` / `Non-Global Symbols`
   so Xcode does not strip `video_player_c` trampolines or ObjC classes.

## 3. Android JNI (`jnigen` + `package:jni`)

1. Edit `android/src/main/kotlin/uz/plugin/video_player/VideoPlayerApi.kt` (`object VideoPlayerApi`,
   `@JvmStatic` methods, callback interfaces). Keep `VideoPlayerHosts` outside `VideoPlayerApi`.
2. Regenerate bindings (`tool/jnigen.dart` uses programmatic `JniGenerator` with `SummarizerBackend.asm`
   and `_newestClasses` supporting both AGP 9 `built_in_kotlinc` and `kotlin-android`):
   - Ask the user/developer to compile Kotlin first (`./gradlew :video_player:compileDebugKotlin`),
     then run:
   ```bash
   dart run tool/jnigen.dart
   ```
3. **Reference hygiene & deadlock prevention (`video_player_android.dart`):**
   - Outgoing `JString`: `using((Arena arena) => VideoPlayerApi.playVideo(json.toJString()..releasedBy(arena), proxy))`.
   - Incoming `JString`: `code.toDartString(releaseOriginal: true)`.
   - Callback proxies: pass through `handOver(callback, ...)` which calls `proxy.release()` in
     `finally` right after Kotlin retains it (JVM `PortCleaner` closes Dart's `RawReceivePort` when dropped).
   - Always set `<method>$async: true` on implemented void JNI callbacks so JVM threads never deadlock waiting on Dart.
4. **Thread visibility & R8:**
   - Fields read synchronously from JNI caller threads (`activity`, `pendingCallback`) must be
     `@Volatile` (or guarded by `@Synchronized` like `HostRegistry`).
   - Keep `android/consumer-rules.pro` (`-keep class uz.plugin.video_player.VideoPlayerApi { *; }` and
     `-keep interface uz.plugin.video_player.VideoPlayerApi$* { *; }`).

## 4. Verify

```bash
flutter analyze
flutter test -r failures-only
bash .claude/skills/darwin-typecheck/scripts/typecheck.sh
bash .claude/skills/android-typecheck/scripts/typecheck.sh
```
