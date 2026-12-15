# Video Player

[![CI](https://github.com/SunnatilloShavkatov/video_player/actions/workflows/ci.yml/badge.svg)](https://github.com/SunnatilloShavkatov/video_player/actions/workflows/ci.yml)
[![license](https://img.shields.io/github/license/SunnatilloShavkatov/video_player)](LICENSE)

**Native video player for Flutter with a ready-made full-screen UI.** One call opens a full-screen player
(HLS, quality and speed pickers, Picture-in-Picture, subtitles, resume position), or put the player inline
with `VideoPlayerView`. Built on ExoPlayer (Android) and AVPlayer (iOS, macOS), called directly through
JNI / Objective-C FFI.

| Platform | Minimum version |
|----------|-----------------|
| Android  | API 26          |
| iOS      | 15.0            |
| macOS    | 11.0            |

Web, Windows and Linux return `PlaybackFailed` with an `UnsupportedError`.

> **Not the official `video_player`.** This package has the same name as Flutter's `video_player` from
> pub.dev but a different API. It is installed from Git (see [Installation](#installation)); do not use both in
> one app.

## Quick start

```yaml
dependencies:
  video_player:
    git:
      url: https://github.com/SunnatilloShavkatov/video_player.git
      ref: master
```

```dart
import 'package:video_player/video_player.dart';

final result = await VideoPlayer.instance.playVideo(
  playerConfig: PlayerConfiguration.remote(
    videoUrl: 'https://example.com/video.m3u8', // HTTPS only
    title: 'Sample Video',
  ),
);

switch (result) {
  case PlaybackCompleted(:final lastPositionSeconds): // save it to resume later
  case PlaybackCancelled():
  case PlaybackFailed(:final error):
}
```

Then do the [platform setup](#installation) (iOS: Swift Package Manager; Android: minSdk 26).

AI assistants and MCP tools: see [llms.txt](llms.txt). Working on the plugin: [AGENTS.md](AGENTS.md).

> **⚠️ Upgrading from v2.x?** See the [Migration Guide](#migration-from-v2x-to-v30).

## Features

### Video Playback

- **Multi-source support**: Play videos from HTTPS URLs and Flutter assets
- **Quality selection**: Multiple resolution options with automatic quality detection
- **Playback controls**: Play, pause, seek, and speed control
- **Fullscreen support**: Native fullscreen video playback experience
- **Android reconnect retry**: Full-screen remote playback on Android retries after temporary network loss and shows clearer offline error messaging
- **Encrypted HLS (AES-128)**: Full-screen and embedded players can send headers (e.g. `Authorization: Bearer`) with key requests only

### Screen Protection (iOS)

- **Screenshot prevention**: Prevent screenshots during video playback (Android and iOS only, ignored on macOS)
- **Screen recording detection**: Detect and handle screen recording attempts
- **Secure playback**: Enhanced content protection for sensitive videos

### Platform Support

- **iOS**: Full native implementation with AVPlayer and AVKit (iOS 15.0+)
- **macOS**: Full native implementation with AVPlayer and AVKit (macOS 11.0+)
- **Android**: Native Android implementation with ExoPlayer (API 26+)
- **Flutter integration**: Seamless integration with Flutter widgets

### Android Error Messages

The fullscreen Android player shows localized retry messages for playback failures:

- **English**
- **Uzbek**
- **Russian**

When the device is offline, users see a dedicated no-internet message instead of a generic playback error.

## Installation

Add this to your package's `pubspec.yaml` file:

```yaml
dependencies:
  video_player:
    git:
      url: https://github.com/SunnatilloShavkatov/video_player.git
      ref: master
```

### iOS Setup

The plugin ships for iOS and macOS through **Swift Package Manager only** (no CocoaPods / podspec).
Make sure Swift Package Manager is enabled for your Flutter app — see
[Swift Package Manager for app developers](https://docs.flutter.dev/packages-and-plugins/swift-package-manager/for-app-developers).

1. Set the Runner target's minimum deployment to iOS 15.0 (Xcode → Runner → General → Minimum Deployments,
   i.e. `IPHONEOS_DEPLOYMENT_TARGET = 15.0`).

2. Use **HTTPS** URLs for remote playback.

This plugin validates remote URLs and rejects non-HTTPS streams. No extra ATS override is required
for normal HTTPS playback.

### macOS Setup

1. In your `macos/Runner/DebugProfile.entitlements` and `macos/Runner/Release.entitlements`, make sure network client entitlement is enabled for streaming:

```xml
<key>com.apple.security.network.client</key>
<true/>
```

2. Minimum macOS version is 11.0: set `MACOSX_DEPLOYMENT_TARGET` on the Runner target.

### Android Setup

1. Update minimum SDK version to 26 in `android/app/build.gradle`:

```gradle
android {
    defaultConfig {
        minSdkVersion 26  // Required by video_player
    }
}
```

2. **(Recommended) Enable HCPP (Hybrid Composition++)** for embedded `VideoPlayerView` widgets (`AndroidView` + Media3 `PlayerView` / `SurfaceView`) in your app's `android/app/src/main/AndroidManifest.xml` inside `<application>`:

```xml
<meta-data
    android:name="io.flutter.embedding.android.EnableHcpp"
    android:value="true" />
```

HCPP uses Flutter's `SurfaceControl` composition pipeline on supported devices (Impeller + Android API 34+) for lower latency and smoother platform view synchronization, falling back to Hybrid Composition on older devices.

The plugin automatically configures AndroidX Media3 (ExoPlayer) — no extra setup is required.

## Architecture Overview

- **Full-screen player (`VideoPlayer`)**:
  - **Android**: Direct JNI bridge generated with `jnigen` (`lib/src/bindings/video_player_api.g.dart` → Kotlin `VideoPlayerApi` + Media3).
  - **iOS & macOS**: Direct Objective-C runtime FFI bridge generated with `ffigen` (`lib/src/bindings/video_player_darwin.g.dart` + `Sources/video_player_c/video_player_api.h` → Swift `VideoPlayerApi` + AVPlayer).
  - **Other platforms (Web / Windows / Linux)**: Conditional import returns `PlaybackFailed` with `UnsupportedError` without loading `dart:ffi`.
- **Embedded player (`VideoPlayerView`)**: Platform view (`AndroidView`, `UiKitView`, `AppKitView`) with a per-view `MethodChannel` (`plugins.video/video_player_view_<id>`) for playback commands, status events, and position streams.

## Usage

### Full-Screen Player

Opens a native full-screen video player with built-in controls:

```
import 'package:video_player/video_player.dart';

// Play a remote video (recommended approach)
final result = await VideoPlayer.instance.playVideo(
  playerConfig: PlayerConfiguration.remote(
    videoUrl: 'https://example.com/video.m3u8',
    title: 'Sample Video',
    startPositionSeconds: 30,  // Resume at 30 seconds (optional)
    movieShareLink: 'https://example.com/share',  // Optional
  ),
);

// Handle the result
switch (result) {
  case PlaybackCompleted(:final lastPositionSeconds, :final durationSeconds):
    // User watched the video and closed the player
    print('User stopped at $lastPositionSeconds seconds');

    // Save progress for next time
    await saveWatchProgress(videoId, lastPositionSeconds);

  case PlaybackCancelled():
    // User cancelled before video loaded
    print('User cancelled playback');

  case PlaybackFailed(:final error, :final stackTrace):
    // Playback failed
    print('Playback error: $error');
    showErrorDialog('Unable to play video. Please try again.');
}
```

**Legacy approach (still supported):**

```
// For advanced use cases with full control
final result = await VideoPlayer.instance.playVideo(
  playerConfig: PlayerConfiguration(
    videoUrl: 'https://example.com/video.m3u8',
    title: 'Sample Video',
    qualityText: 'Quality',
    speedText: 'Speed',
    autoText: 'Auto',
    lastPosition: 30,    // Resume position in seconds
    playVideoFromAsset: false,
    assetPath: '',
    movieShareLink: 'https://example.com/share',
  ),
);
```

#### Encrypted HLS (AES-128) with an authorized key endpoint

When the playlist's `#EXT-X-KEY` points at an endpoint that needs a token, pass the token through
`keyRequestHeaders`. Keep `videoUrl` as the plain playlist URL: a `?token=` query on the master
playlist is not forwarded to the key request.

```
final result = await VideoPlayer.instance.playVideo(
  playerConfig: PlayerConfiguration.remote(
    videoUrl: 'https://cdn.example.com/lesson/master.m3u8', // no ?token=
    title: 'Lesson 1',
    keyRequestHeaders: {'Authorization': 'Bearer $token'},
  ),
);
```

The headers are sent only over HTTPS; the key endpoint may be on any host.

- The headers are sent **only** with AES key requests. Playlist and segment requests never carry them.
- The key is fetched when playback starts, so pass a token that is valid at that moment.
  A rejected key (e.g. HTTP 401) returns `PlaybackFailed`. Open the player again with a fresh token.
- Header values are never included in `PlayerConfiguration.toString()`.
- Works on Android, iOS and macOS, in the full-screen player and in the embedded player
  (see [Embedded Player](#embedded-player)). On iOS/macOS the stream is served through an
  `AVAssetResourceLoader`, so AirPlay video output may not work for these streams.
- To try it without writing code, see the "Encrypted HLS" card in the [Example App](#example-app).

### Embedded Player

Inline video playback within your Flutter UI:

```
class VideoWidget extends StatefulWidget {
  @override
  State<VideoWidget> createState() => _VideoWidgetState();
}

class _VideoWidgetState extends State<VideoWidget> {
  late VideoPlayerViewController _controller;

  @override
  Widget build(BuildContext context) {
    return VideoPlayerView(
      url: 'https://example.com/video.m3u8',
      resizeMode: ResizeMode.fit,
      onVideoViewCreated: (controller) {
        _controller = controller;
        
        // Start playback
        controller.play();
        
        // Monitor position
        controller.positionStream.listen((position) {
          print('Position: $position seconds');
        });
        
        // Monitor status
        controller.statusStream.listen((status) {
          if (status == PlayerStatus.ended) {
            print('Video finished');
          }
        });
      },
    );
  }

  @override
  void dispose() {
    _controller.dispose(); // Always dispose!
    super.dispose();
  }
}
```

**Encrypted HLS:** pass `keyRequestHeaders` to the widget, and again to `setUrl` when switching
videos. Headers from the widget are not reused by `setUrl`.

```
VideoPlayerView(
  url: 'https://cdn.example.com/lesson/master.m3u8', // no ?token=
  keyRequestHeaders: {'Authorization': 'Bearer $token'},
  onVideoViewCreated: (controller) => controller.play(),
)

await controller.setUrl(
  url: 'https://cdn.example.com/lesson-2/master.m3u8',
  keyRequestHeaders: {'Authorization': 'Bearer $token2'},
);
```

A rejected key puts the player into `PlayerStatus.error`.

### Playback Control API

```
// Playback control
await controller.play();
await controller.pause();

// Audio control
await controller.mute();
await controller.unmute();

// Seeking
await controller.seekTo(seconds: 30.0);

// Get duration
final duration = await controller.getDuration();

// Change video
await controller.setUrl(url: 'https://example.com/other.m3u8');

// Load video from assets
await controller.setAssets(assets: 'assets/videos/my_video.mp4');
```

## iOS-Specific Features

### Native UI Components

The iOS implementation uses native iOS components for optimal performance:

- **UIActivityIndicatorView**: Native loading indicators for video buffering and loading states
- **AVPlayer & AVKit**: Core video playback functionality
- **Native gestures**: Swipe for volume/brightness, tap to play/pause, double-tap to seek

### Screen Protection

The fullscreen iOS player uses `ScreenProtectorKit` internally.

> **Current behavior:** there is no public Dart toggle for screen protection in the current API.
> The plugin manages the native protection layer itself during fullscreen playback.

### Advanced Configuration

#### Video Quality Selection

The plugin automatically sorts video resolutions and provides quality selection UI during playback.

#### Content Protection

- HLS (HTTP Live Streaming) support with content protection

## API Reference

### PlayerConfiguration

#### Factory Constructors (Recommended)

**`PlayerConfiguration.remote()`** - For remote HTTPS videos

```
PlayerConfiguration.remote({
  required String videoUrl,           // HTTPS URL
  required String title,              // Video title
  int startPositionSeconds = 0,       // Resume position (seconds)
  String movieShareLink = '',         // Share URL (optional)
  String qualityText = 'Quality',     // UI label (optional)
  String speedText = 'Speed',         // UI label (optional)
  String autoText = 'Auto',           // UI label (optional)
  Map<String, String> keyRequestHeaders = const {}, // AES key request headers (optional)
})
```

**`PlayerConfiguration.asset()`** - For bundled asset videos

```
PlayerConfiguration.asset({
  required String assetPath,          // Asset path (as declared in pubspec.yaml, e.g., 'assets/videos/intro.mp4')
  required String title,              // Video title
  int startPositionSeconds = 0,       // Resume position (seconds)
  String qualityText = 'Quality',     // UI label (optional)
  String speedText = 'Speed',         // UI label (optional)
  String autoText = 'Auto',           // UI label (optional)
})
```

#### Properties

- `videoUrl`: HTTPS URL of the video to play
- `title`: Video title displayed in player UI
- `lastPosition`: Resume position in seconds (>= 0)
- `movieShareLink`: Share URL for the video (empty to disable sharing)
- `qualityText`: Label for quality selection button
- `speedText`: Label for speed selection button
- `autoText`: Label for automatic quality option
- `playVideoFromAsset`: Whether to play from app assets
- `assetPath`: Asset file path (when `playVideoFromAsset` is true)
- `keyRequestHeaders`: Headers sent only with HLS AES-128 key requests (default: empty)

### PlaybackResult

Sealed class representing the outcome of video playback:

**`PlaybackCompleted`** - User watched and closed the video

```
case PlaybackCompleted(:final lastPositionSeconds, :final durationSeconds):
  // lastPositionSeconds: Position when closed (seconds)
  // durationSeconds: Total video duration (seconds)
```

**`PlaybackCancelled`** - User cancelled before video loaded

```
case PlaybackCancelled():
  // User dismissed player early
```

**`PlaybackFailed`** - Playback encountered an error

```
case PlaybackFailed(:final error, :final stackTrace):
  // error: Error object
  // stackTrace: Optional stack trace for debugging
```

### VideoPlayerViewController

Controller for embedded player view:

**Playback Control:**

- `play()` - Start/resume playback
- `pause()` - Pause playback
- `seekTo({required double seconds})` - Seek to position

**Audio Control:**

- `mute()` - Mute audio
- `unmute()` - Unmute audio

**Video Source:**

- `setUrl({required String url, ResizeMode resizeMode})` - Change video URL
- `setAssets({required String assets, ResizeMode resizeMode})` - Load asset video

**Information:**

- `getDuration()` - Get video duration in seconds
- `positionStream` - Stream of position updates (seconds)
- `statusStream` - Stream of [PlayerStatus] changes

**Lifecycle:**

- `dispose()` - Clean up resources (always call in widget dispose)

### Enums

**`ResizeMode`** - Video scaling mode

- `fit` - Fit video within view (letterbox if needed)
- `fill` - Fill entire view (crop if needed)
- `zoom` - Zoom to fill while maintaining aspect ratio

**`PlayerStatus`** - Player state

- `idle` - No video loaded
- `buffering` - Loading video data
- `ready` - Ready to play
- `playing` - Currently playing
- `paused` - Paused
- `ended` - Playback finished
- `error` - Error occurred

## Migration from v2.x to v3.0

Version 3.0.0 introduces breaking changes focused on API clarity and type safety. Here's how to
migrate:

### 1. Update PlaybackResult Handling

**Before (v2.x):**

```
final result = await VideoPlayer.instance.playVideo(playerConfig: config);
if (result != null) {
  final position = result[0];  // Unclear units
  final duration = result[1];
  await saveProgress(position);
}
```

**After (v3.0):**

```
final result = await VideoPlayer.instance.playVideo(playerConfig: config);

switch (result) {
  case PlaybackCompleted(:final lastPositionSeconds, :final durationSeconds):
    await saveProgress(lastPositionSeconds);  // Clear: seconds

  case PlaybackCancelled():
    // Handle cancellation

  case PlaybackFailed(:final error):
    // Handle error
    print('Error: $error');
}
```

### 2. Use Factory Constructors

**Before (v2.x):**

```
PlayerConfiguration(
  videoUrl: 'https://example.com/video.m3u8',
  title: 'My Video',
  qualityText: 'Quality',     // Boilerplate
  speedText: 'Speed',         // Boilerplate
  autoText: 'Auto',           // Boilerplate
  lastPosition: 120,          // Seconds (unclear)
  playVideoFromAsset: false,
  assetPath: '',
  movieShareLink: '',
)
```

**After (v3.0):**

```
PlayerConfiguration.remote(
  videoUrl: 'https://example.com/video.m3u8',
  title: 'My Video',
  startPositionSeconds: 120,  // Seconds (clear)
)
```

### 3. Time Units Are Consistent

All time values remain in **seconds (int)** for consistency:

**Before (v2.x):**

```
lastPosition: 120,  // 2 minutes in seconds (unclear)
```

**After (v3.0):**

```
startPositionSeconds: 120,  // 2 minutes in seconds (clear parameter name)
```

**No conversion needed** - the unit is the same, but now explicit in the parameter name.

### 4. Update Error Handling

**Before (v2.x):**

```
try {
  final result = await VideoPlayer.instance.playVideo(playerConfig: config);
} catch (e) {
  // Some errors thrown, some returned as null
}
```

**After (v3.0):**

```
try {
  final result = await VideoPlayer.instance.playVideo(playerConfig: config);

  if (result is PlaybackFailed) {
    // Handle playback/runtime errors
  }
} on ArgumentError catch (e) {
  // Handle validation errors (invalid URL, bad config)
}
```

### 5. Quick Migration Checklist

- [ ] Replace `List<int>?` result handling with `PlaybackResult` pattern matching
- [ ] Update `PlayerConfiguration` to use `.remote()` or `.asset()` factories
- [ ] Rename parameter from `lastPosition` to `startPositionSeconds` for clarity (value stays in
  seconds)
- [ ] Update error handling to distinguish validation vs runtime errors
- [ ] Test video playback and resume functionality
- [ ] Verify position tracking accuracy

**Estimated migration time:** 15-60 minutes depending on app size.

## Example App

The [`example/`](example) app demos every player mode. Run it on a device, simulator or desktop:

```bash
cd example
flutter run
```

After changing native (Swift/Kotlin) code, run `flutter clean` first: native changes don't hot-reload.

The home screen has three cards:

| Card | What it shows | Source |
|------|---------------|--------|
| **Full-Screen Player** | Native full-screen player with quality and speed selection, PiP, sidecar WebVTT subtitles and a resume position | [`example/lib/main.dart`](example/lib/main.dart) |
| **Embedded Platform View** | `VideoPlayerView` inside the Flutter UI with custom play/pause, mute, rotate and seek-bar controls | [`example/lib/video_view_page.dart`](example/lib/video_view_page.dart) |
| **Encrypted HLS (AES-128)** | A stream whose key endpoint needs a token, played full-screen or embedded through `keyRequestHeaders` | [`example/lib/main.dart`](example/lib/main.dart) |

### Trying the encrypted HLS demo

1. Get the playlist URL (`hls_path`) and a **fresh** key token from your backend. Tokens are short-lived.
2. In the **Encrypted HLS (AES-128)** card, enter the playlist URL **without** `?token=`, and paste
   the token into **Key token (JWT)**.
3. Tap **Play Encrypted Full-Screen** or **Open Encrypted Embedded View**.

The app sends the token as `Authorization: Bearer <token>`, and only with the AES key request.
The token field is obscured and the value is kept in memory only: it is never saved or committed.
A missing or expired token makes the full-screen player return `PlaybackFailed`, and the embedded
page shows an error message (`PlayerStatus.error`).

`VideoPlayerPage` in the example takes `url` and `keyRequestHeaders`, so you can reuse it as a starting point:

```
Navigator.of(context).push(
  MaterialPageRoute<void>(
    builder: (_) => VideoPlayerPage(
      url: hlsPath,
      keyRequestHeaders: {'Authorization': 'Bearer $token'},
    ),
  ),
);
```

## Requirements

- **iOS**: 15.0+
- **macOS**: 11.0+
- **Android**: API 26+
- **Flutter**: 3.47.0+
- **Dart**: 3.13.0+

## Dependencies

### Dart Bridge Packages

- **ffi**: FFI types and native memory management for Darwin bindings
- **jni**: Direct JNI interop with Android Kotlin `VideoPlayerApi` (generated via `jnigen`)
- **objective_c**: Objective-C runtime interop with Swift `VideoPlayerApi` (generated via `ffigen`)

### Android

- **AndroidX Media3 (`media3-exoplayer`, `media3-exoplayer-hls`, `media3-ui`, `media3-datasource-okhttp`)**: Video playback and HLS key requests

### iOS & macOS (Swift Package Manager)

**Third-party Libraries:**

- **SnapKit (SwiftPM)**: Swift Auto Layout DSL for iOS fullscreen player overlay and settings UI

**Native Apple Frameworks:**

- **UIKit** (iOS) / **AppKit** (macOS): Native UI and embedded platform view integration
- **AVFoundation**: Core video playback engine
- **AVKit**: Advanced video playback features and Picture-in-Picture
- **MediaPlayer**: Volume controls and media information

## Contributing

Contributions are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) and [AGENTS.md](AGENTS.md).

## License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

