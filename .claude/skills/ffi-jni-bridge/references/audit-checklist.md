# FFI & JNI Audit Checklist

Use this checklist when auditing Dart <-> Native boundaries in `video_player`.

## Darwin FFI (`ffigen` / `package:objective_c` / SwiftPM)

- [ ] **Header separation:** `video_player_api.h` stays outside `Sources/video_player_c/include/`; `include/video_player_c.h` only imports `<Foundation/Foundation.h>`.
- [ ] **ARC guard:** Regenerated `video_player_darwin.m` retains `#if !__has_feature(objc_arc)` and `__attribute__((visibility("default"))) __attribute__((used))`.
- [ ] **Selector & nullability parity:** Every `+ (...)` method in `video_player_api.h` matches `@objc(VideoPlayerApi)` in `Common/VideoPlayerApi.swift` (names, `NSInteger` <-> `Int`, `_Nullable` <-> `String?`).
- [ ] **Visitor filtering:** `tool/ffigen.dart` includes only `VideoPlayerApi` and preserves sorted package imports (`dart analyze` clean).
- [ ] **Non-blocking blocks:** `DarwinVideoPlayerBridge` uses `.listener(...)` blocks (never `.fromFunction` for multi-thread Swift callbacks).
- [ ] **Exact-once resolution:** Both iOS (`PlaybackSession`) and macOS (`claimResolution()`) cancel/fail cleanly on engine detach (`detachFromEngine`), view dealloc (`deinit`), or busy-presenter failure.
- [ ] **Release build symbols:** Example/app Xcode Release settings keep `Strip Style: Non-Global Symbols` (not `All Symbols`) and `-ObjC` so `@ffi.Native` finds `OBJC_CLASS_$_VideoPlayerApi` and `_wrapListenerBlock_*`.

## Android JNI (`jnigen` / `package:jni` / Kotlin)

- [ ] **Facade isolation:** Only `VideoPlayerApi.kt` is targeted by `tool/jnigen.dart`; registries (`VideoPlayerHosts`) and Media3 types stay out of `VideoPlayerApi`.
- [ ] **No blocking JNI callbacks:** All Dart-implemented callback methods set `<method>$async: true` in `AndroidVideoPlayerBridge`.
- [ ] **Zero JNI global-ref leaks:**
  - Outgoing `JString` bound to `Arena` via `using((Arena arena) => ... ..releasedBy(arena))`.
  - Incoming `JString` converted via `toDartString(releaseOriginal: true)`.
  - Proxy references passed via `handOver(proxy, ...)` with `proxy.release()` inside `finally`.
- [ ] **Thread-safe host lookup:** `HostRegistry` methods are `@Synchronized`; cross-thread flags/fields (`activity`, `pendingCallback`) are `@Volatile`; Activity/Fragment launches post to `mainHandler`.
- [ ] **R8 / ProGuard:** `android/build.gradle.kts` sets `consumerProguardFiles("consumer-rules.pro")`, and `consumer-rules.pro` keeps `VideoPlayerApi` and `VideoPlayerApi$*`.
- [ ] **Web / desktop safety:** `video_player_platform_interface.dart` conditionally imports `native_platform.dart` only under `dart.library.ffi`.
