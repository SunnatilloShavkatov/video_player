# Video Player Plugin — Integration & Architecture Guide

## Project Overview

Flutter video player plugin with native **Android (Media3 / ExoPlayer)**, **iOS (AVPlayer)**, and **macOS (AVPlayer)** implementations. Supports HTTPS HLS/MP4 streaming, bundled asset playback, encrypted HLS (`keyRequestHeaders`), embedded platform views, Picture-in-Picture, and native screen protection.

## Architecture (FFI / JNI / Platform Views)

- **Full-Screen Player (`VideoPlayer.instance`)** — no `MethodChannel`:
  - **Android (JNI):** `lib/src/platform/video_player_android.dart` calls `VideoPlayerApi.kt` through `jnigen`-generated bindings (`lib/src/bindings/video_player_api.g.dart`), preserved under R8 by `android/consumer-rules.pro`.
  - **iOS & macOS (Objective-C FFI):** `lib/src/platform/video_player_darwin.dart` calls `Common/VideoPlayerApi.swift` (`@objc(VideoPlayerApi)`) through `ffigen`-generated bindings (`lib/src/bindings/video_player_darwin.g.dart`) and `darwin/video_player/Sources/video_player_c/video_player_api.h`.
  - **Unsupported Platforms (Web / Windows / Linux):** Conditional import returns `PlaybackFailed` with `UnsupportedError` without importing `dart:ffi`.
- **Embedded Player (`VideoPlayerView`)**:
  - Uses `AndroidView` (Android), `UiKitView` (iOS), and `AppKitView` (macOS) with a per-view `MethodChannel` (`plugins.video/video_player_view_<id>`).

## Requirements

- **Flutter SDK:** `>=3.47.0`
- **Dart:** `>=3.13.0 <4.0.0`
- **iOS:** `15.0+` (**Swift Package Manager only**, no CocoaPods / podspec)
- **macOS:** `11.0+` (**Swift Package Manager only**)
- **Android:** `minSdk 26+` (Android 8.0+)

## Installation & Platform Setup

### iOS & macOS (Swift Package Manager)

The plugin ships for Apple platforms strictly via **Swift Package Manager** (`darwin/video_player/Package.swift`). Make sure SwiftPM is enabled in Flutter and set minimum deployment targets (`IPHONEOS_DEPLOYMENT_TARGET = 15.0`, `MACOSX_DEPLOYMENT_TARGET = 11.0`). For macOS streaming, enable `com.apple.security.network.client` in your entitlements.

### Android Setup (MinSDK & HCPP)

1. Set `minSdk 26` in your app's Gradle config.
2. Enable **HCPP (Hybrid Composition++)** in your app's `android/app/src/main/AndroidManifest.xml` inside `<application>` for smoother embedded `VideoPlayerView` (`AndroidView` + Media3 `PlayerView` / `SurfaceView`) rendering with Impeller on supported devices:

```xml
<meta-data
    android:name="io.flutter.embedding.android.EnableHcpp"
    android:value="true" />
```

On unsupported devices or renderers, Flutter automatically falls back to Hybrid Composition.

## Usage

### 1. Full-Screen Playback (`PlaybackResult`)

```dart
import 'package:video_player/video_player.dart';

final result = await VideoPlayer.instance.playVideo(
  playerConfig: PlayerConfiguration.remote(
    videoUrl: 'https://example.com/master.m3u8',
    title: 'Sample Video',
    startPositionSeconds: 30, // Always in integer seconds
    keyRequestHeaders: {'Authorization': 'Bearer $token'}, // Optional AES-128 key headers
  ),
);

switch (result) {
  case PlaybackCompleted(:final lastPositionSeconds, :final durationSeconds):
    debugPrint('Stopped at $lastPositionSeconds / $durationSeconds s');
  case PlaybackCancelled():
    debugPrint('Playback cancelled');
  case PlaybackFailed(:final error, :final stackTrace):
    debugPrint('Playback failed: $error');
}
```

### 2. Embedded Player (`VideoPlayerView`)

```dart
VideoPlayerView(
  url: 'https://example.com/video.m3u8',
  resizeMode: ResizeMode.fit,
  onVideoViewCreated: (controller) {
    controller.play();
    controller.positionStream.listen((seconds) {
      debugPrint('Position: $seconds s');
    });
    controller.statusStream.listen((status) {
      debugPrint('Status: $status');
    });
  },
)
```

Remember to call `controller.dispose()` (note: `VideoPlayerView` also auto-disposes its owned controller on unmount). All embedded durations, seek positions, and `positionStream` values are `double` seconds.

## Troubleshooting

- **Non-HTTPS URL rejected:** Remote URLs must use `https://`. Local bundled videos must use `PlayerConfiguration.asset(...)` (`playVideoFromAsset: true`) or `controller.setAssets(...)`.
- **Android fullscreen protection:** `FLAG_SECURE` is applied to the fullscreen Activity window before creating `SurfaceView`.
- **Example App:** See `example/lib/main.dart`, `example/lib/video_view_page.dart`, and `example/android/app/src/main/AndroidManifest.xml` (HCPP enabled) for a complete reference.
