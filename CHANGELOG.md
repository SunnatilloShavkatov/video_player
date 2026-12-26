## [3.11.5] - 2026-12-26

### Fixed
- **iOS:** icon buttons no longer rely on the deprecated `imageEdgeInsets`; icons stay centered in the inset area, and the settings sheet close button uses the same button.

## [3.11.4] - 2026-12-25

### Changed
- **Android:** AndroidX Media3 updated from `1.11.1` to `1.11.2`.

### Fixed
- **Android:** closing a screen with an embedded `VideoPlayerView` could freeze the app (ANR in `EmbeddedPlayerController.release`) when the system audio service hangs. The main thread now waits at most 0.5 s instead of 2 s for the video surface to detach.
- **Android:** full-screen playback position survives activity recreation; the error state is no longer hidden by the idle state that follows it; play after a failed load retries it (full-screen and embedded).
- **Android:** embedded video no longer starts behind another screen; `paused` no longer replaces `buffering`, `ended` or `error`; network recovery uses the state reported by the system callback; resize mode is restored after picture-in-picture.
- **iOS:** the selected speed and quality survive stall recovery and returning to the foreground; closing the player with a sheet open closes the player, not only the sheet; a seek while paused no longer starts playback.
- **iOS:** embedded video no longer starts while hidden behind another screen; WebVTT files with CRLF line endings and overlapping cues render; `AVERAGE-BANDWIDTH` is no longer read as `BANDWIDTH`.
- **macOS:** play/pause keeps the selected speed and choosing a speed while paused no longer starts playback; the spinner and play button follow the real player state; keyboard focus returns to Flutter after the player closes.
- **iOS / macOS:** embedded player reports `error` when playback fails midway, `paused` no longer replaces `ended` or `error`, and `play()` reloads a failed video.

## [3.11.3] - 2026-12-16

### Fixed
- **Android:** HLS AES-128 key requests with `keyRequestHeaders` are retried for ~45 s instead of ~3 s, so a key server briefly rejecting a fresh token (e.g. clock skew, HTTP 401) no longer fails playback.

### Changed
- **Android:** playback error toast now explains what went wrong in plain language (access denied / link may have expired, server not responding, no internet), localized in en/uz/ru.

## [3.11.2] - 2026-12-16

### Fixed
- **Android:** `ResizeMode.fill` now crops like iOS (`RESIZE_MODE_ZOOM`) instead of stretching; `ResizeMode.zoom` now stretches like iOS (`RESIZE_MODE_FILL`).

## [3.11.1] - 2026-12-15

### Changed
- **Docs:** README quick start and badges, a note that this package is not the official pub.dev `video_player`, new `llms.txt` guide for AI assistants, internal reports moved to `docs/archive/`.

## [3.11.0] - 2026-12-04

### Changed
- **macOS:** Minimum deployment target raised from `10.15` to `11.0`.
- **Dart / Darwin / Android:** Reorganized source folders by responsibility (`lib/src/{platform,fullscreen,embedded,models,utils,bindings}`, `darwin/video_player/Sources/video_player/Common/{Models,Player,Theme,Utils}`, `macOS/{Embedded,FullScreen}`, `iOS/VideoPlayerPlugin+iOS.swift`, `macOS/VideoPlayerPlugin+macOS.swift`, and Android `fullscreen/PlayerViews.kt`).
- **Dart:** Removed the direct `plugin_platform_interface` dependency (using plain internal `VideoPlayerPlatform`).
- **Example (Android):** Enabled HCPP (`io.flutter.embedding.android.EnableHcpp="true"`) in `example/android/app/src/main/AndroidManifest.xml` for embedded `AndroidView` + `PlayerView`.
- **Testing & Tooling:** Added Patrol E2E stress tests (`example/patrol_test/stress_performance_test.dart`) and host telemetry script (`example/tool/patrol_stress_metrics.sh`).
- **Docs:** Updated documentation and agent guides to reflect JNI (`jnigen`), Objective-C FFI (`ffigen`), SwiftPM-only packaging, and Android HCPP setup.

### Fixed
- **Darwin / Android:** Removed unused dead code across iOS/macOS Swift views/controllers/extensions and Android PiP/fullscreen helpers.

## [3.10.1] - 2026-11-26

### Removed
- `keyRequestHosts` (`PlayerConfiguration`, `VideoPlayerView`, `VideoPlayerViewController.setUrl`). Remove the argument from your calls.

### Fixed
- HLS AES-128 key requests failed with `HlsKeyResourceLoader` (iOS/macOS) or "HLS key request blocked" (Android) when the key was served from a host other than the playlist's. `keyRequestHeaders` now go to the key URI on any host again, as before 3.10.0; they are still sent only over HTTPS and only with key requests.

## [3.10.0] - 2026-11-24

### Migration
Minimum versions are lowered to Dart `>=3.13.0` and Flutter `>=3.47.0` (from 3.14 / 3.50; CI builds on 3.47.0); `jni` `^1.2.1` and `jnigen` `^1.1.0`.

**Breaking (iOS / macOS):** `darwin/video_player.podspec` is removed; the plugin builds through Swift Package Manager only. Apps that disabled SwiftPM (`flutter config --no-enable-swift-package-manager` or `disable-swift-package-manager` in `pubspec.yaml`) must enable it.

### Fixed
- **Android:** several engines (a background `FlutterEngine` for push messages, add-to-app, engine groups) no longer break fullscreen playback. The newest engine with an Activity plays the video; a detaching engine no longer leaves the plugin `NOT_ATTACHED`.
- **iOS / macOS:** each engine registers its own host; on iOS the plugin is published, so a destroyed engine unregisters and cancels its pending session.
- **Android:** `close()` completes after the player has delivered its result, as on iOS and macOS (it used to complete before the player closed).
- **Android:** the player's request codes (`0x5650` / `0x5651`) no longer collide with other plugins' `111` / `222`.
- Web, Windows and Linux: the package compiles without `dart:ffi` (conditional import); `playVideo` returns `PlaybackFailed` with `UnsupportedError` instead of reaching the Objective-C bindings.
- **Android:** fullscreen asset videos (`playVideoFromAsset`) play again; `asset:///` URIs no longer go through the HTTP data source.
- **Android:** the player window is hardware accelerated again (`android:hardwareAccelerated="false"` removed), so controls no longer render on the CPU.
- **Android:** choosing "Auto" after a manual quality lets adaptive bitrate go below the previous pick again.
- **Android:** `close()` called before the player Activity is created now closes it; sharing no longer enters Picture-in-Picture, and PiP is entered only while playing.
- **Android:** immersive mode applies when the player opens in landscape; a locale change no longer restarts playback.
- **iOS:** end-of-playback and item status callbacks reach UIKit on the main thread.
- **iOS:** a presentation refused by a busy presenter resolves with `PRESENT_FAILED` instead of never completing; the player presents from the top-most presented controller of its own engine.
- **iOS:** `PlayerControlsCoordinator` compiles with Swift < 6.1 (trailing comma in a parameter list removed).
- **macOS:** a stream that fails to load or play resolves with `PLAYBACK_FAILED` instead of a spinner forever.
- `VideoPlayerView` owns its controller: it is disposed when the view leaves the tree, and a rebuild with a different `url`, `resizeMode` or key headers loads the new source. Calling `dispose()` yourself is still safe. On web it shows an unsupported message instead of a native view.

### Security
- **Android:** invalid player configuration errors no longer echo the configuration JSON, which could carry `keyRequestHeaders`, into `NativeFailure.message` and the error log.
- **Android:** `keyRequestHeaders` no longer travel in the player Activity's Intent extras; they stay in process memory under a session id, and a session lost to process death fails with `SESSION_LOST` instead of playing without them. Release logs carry only error codes.
- **iOS:** AES-128 key responses are fetched with an ephemeral session and never written to the URL cache; key-header requests refuse redirects to non-https or unlisted hosts.
- **iOS:** with screenshots disabled, Picture-in-Picture and AirPlay are off in fullscreen. **macOS:** the player window is excluded from screen capture (`sharingType = .none`) while the overlay is shown.
- Invalid-URL errors no longer include the URL (signed query tokens).

### Changed
- JNI bindings regenerated with `jnigen` 1.1.0; the facade adds `VideoPlayerApi.CloseCallback`.
- **Performance / battery (Android):** the screen stays on only while playing; Media3 handles audio focus (transient loss pauses, music resumes after) and pauses when headphones disconnect; brightness swipes start from the real level and update the window only when the step changes.
- **Performance / battery (iOS):** fullscreen uses the `.playback` / `.moviePlayback` audio session and restores the previous one on close; screen brightness is restored on close; the HLS parser reuses one session; media loads once per presentation.
- **iOS / macOS:** `PrivacyInfo.xcprivacy` declares UserDefaults (CA92.1).

## [3.9.1] - 2026-11-14

### Fixed
- Declare `ffi` in `pubspec.yaml`; the generated Darwin bindings import it, so pub.dev validation rejected the package.
- Apply `dart format` to `tool/jnigen.dart` so the CI format check passes.
- CI: unified workflow aligned with audio_player.

## [3.9.0] - 2026-11-13

### Changed
- Fullscreen `playVideo` and `close` no longer use a method channel: Android calls the Kotlin `VideoPlayerApi` through JNI (`jni`, `jnigen`), iOS and macOS call the Swift `VideoPlayerApi` through the Objective-C runtime (`objective_c`, `ffigen`). The public Dart API is unchanged.
- The embedded `VideoPlayerView` keeps its per-view platform channel.
- `NativeFailure` carries `code` and `message` only.
- **Android:** `consumer-rules.pro` keeps the JNI facade through R8; media3 and lifecycle dependencies are declared explicitly.
- Example: Gradle daemon on JDK 21, foojay resolver 1.0.0, no `android.enableJetifier` or `android.nonFinalResIds=false`.

## [3.8.0] - 2026-11-13

### Migration
Minimum versions are now Dart `>=3.14.0` and Flutter `>=3.50.0`; the example app uses AGP 9.3.1, Gradle 9.5.0 and Kotlin 2.4.20.

`keyRequestHeaders` are now sent only to the playlist's own host. If your HLS key endpoint is on a different host, add it to the new `keyRequestHosts` (`PlayerConfiguration.remote`, `VideoPlayerView`, `setUrl`); otherwise the key request fails.

### Security
- **Android / iOS / macOS:** HLS key requests carrying `keyRequestHeaders` are limited to the playlist host plus `keyRequestHosts`; Android additionally rejects non-HTTPS key URIs.

### Fixed
- **Android:** the plugin no longer swallows other plugins' `onActivityResult` and `onNewIntent` events.
- **Android:** HLS is detected by `.m3u8` in the URL path only (was any URL containing "hls"), matching iOS.
- **iOS:** observers are removed when the player observer manager is released off the main thread.
- Fixed `setAssets` / `assetPath` docs: pass the path as declared in `pubspec.yaml` (`assets/videos/intro.mp4`).

## [3.7.0] - 2026-10-28

### Migration
Subtitle URLs must now be HTTPS, like the video URL. `VideoPlayer.playVideo` throws an `ArgumentError` (named `playerConfig.subtitles[i].url`) for an `http://`, `file://` or malformed subtitle URL instead of passing it to native.

### Fixed
- Fixed full-screen playback that native cannot play (iOS `AVPlayerItem` status `.failed`, e.g. a 404 or a rejected HLS key) returning `PlaybackCompleted` with `[0, 0]`. It now closes the player and returns `PlaybackFailed` (`PLAYBACK_FAILED`).
- Fixed iOS full-screen reporting a duration of `0` when closed from Dart (`close`) or by swipe-to-dismiss; only the back button reported the real duration.
- Fixed Android `playVideo` futures that never completed when the host activity was recreated by a configuration change, when it detached, or when `playerConfigJsonString` was missing. A detach now completes the future as `PlaybackCancelled`, and a missing config returns `INVALID_CONFIG`.
- Fixed `PlaybackCompleted` turning into `PlaybackFailed` when native returns position/duration as doubles, and `VideoPlayerViewController.getDuration`, `positionStream` and `onDurationReady` throwing when native sends whole numbers as ints. A missing duration now defaults to `0` (was `1`).
- Fixed iPad crash when tapping Share in the iOS full-screen player (`UIActivityViewController` popover had no source view).

### Security
- Subtitle sidecars are only fetched over HTTPS on iOS and Android as well; non-HTTPS tracks are skipped. iOS no longer parses a non-2xx response as WebVTT.

## [3.6.2] - 2026-10-19

### Fixed
- Fixed iOS `NSInternalInconsistencyException` ("Sending a message before the FlutterEngine has been run") on app termination: the embedded `VideoPlayerView` now closes its method channel before detaching, so the `paused` event fired by `viewWillDisappear` no longer reaches an already destroyed engine.
- Fixed iOS embedded player loading its view (and starting playback) during teardown when it was never attached to a host view controller.

## [3.6.1] - 2026-10-18

### Fixed
- Fixed iOS `VideoPlayerViewController` presentation crash by temporarily pinning orientation during modal present transition.
- Fixed macOS AppInfo `PRODUCT_MODULE_NAME` configuration to prevent import shadowing in example app.

### Changed
- Updated `material_ui` dependency in example app.
- Added `flutter build apk` config-only verification step to CI workflow.

## [3.6.0] - 2026-09-29

### Migration
`VideoPlayerViewController` commands now throw instead of failing silently. If you call them without a `try/catch`, a native failure (or `setUrl` with a non-HTTPS URL) becomes an unhandled async error:

```dart
try {
  await controller.setUrl(url);
  final seconds = await controller.getDuration();
} on ArgumentError {
  // not a valid HTTPS URL
} on PlatformException catch (e) {
  // native failure, see e.code / e.message
} on StateError {
  // controller already disposed
}
```

### Added
- **CI**: `.github/workflows/ci.yml` runs `flutter analyze` + `flutter test`, Android Gradle unit tests, and debug builds of the example on iOS and macOS for every push to `master` and pull request.
- **Android**: JVM unit tests (`android/src/test`, JUnit 4) for the `UrlPolicy` HTTPS rules and the new `PlaybackIntent` recovery rules.
- **Darwin**: XCTest unit tests (`darwin/video_player/Tests`, run with `Tests/run-tests.sh`) for HTTPS URL checks, `PlayerConfiguration` / `SubtitleTrack` parsing and time formatting.

### Fixed
- **Dart**: `VideoPlayerViewController` commands (`play`, `pause`, `seekTo`, `getDuration`, `setUrl`, ...) no longer swallow errors. Native failures surface as `PlatformException`, a disposed controller throws `StateError`. `getDuration` no longer returns `0` on failure; `0.0` now only means "unknown".
- **Dart**: `VideoPlayerViewController.setUrl` validates the URL like the widget does and throws `ArgumentError` for anything but a valid HTTPS URL.
- **Android / iOS / macOS**: Remote playback is HTTPS-only on the native side too. `http://` URLs are rejected (`INVALID_URL` / `IllegalArgumentException`) in the full-screen and embedded players. Android used to accept them, and iOS/macOS accepted any URL scheme.

### Changed
- **iOS**: Split `VideoPlayerViewController.swift` (623 → ~380 lines): the settings sheet, quality / speed / subtitle bottom sheets and their selection handling moved to `VideoPlayerViewController+Settings.swift`. Some state became internal instead of `private` so the extension can reach it. No behavior change.
- **Android**: Split `VideoPlayerActivity.kt` (515 → ~470 lines): Picture-in-Picture moved to `PictureInPictureHandler`. No behavior change.
- **Android**: The HTTPS checks live in one place, `utils/UrlPolicy`.
- **Android**: `PlayerController` keeps its play / pause / network-recovery state in `PlaybackIntent` (pure Kotlin, unit tested). `PlayerController.kt` 487 → ~475 lines. No behavior change.

## [3.5.8] - 2026-09-27

### Fixed
- **Android**: Added `PlayerRenderersFactory` configuring ExoPlayer decoder fallback and deprioritizing emulator-specific `c2.goldfish.*` decoders to prevent SELinux `memfd:MessageQueue` BufferPool crashes on Android 15/16 emulators (e.g. 16 KB page-size images).
- **Android**: Replaced `com.google.code.gson` dependency with Android standard `org.json.JSONObject` parsing for `PlayerConfiguration` and `SubtitleTrack`.
- **Dart**: `VideoPlayerViewController.setEventListener` no longer throws `type 'Null' is not a subtype of type 'Object'` when the native `finished` event arrives without arguments; the callback now receives an empty map.
- **Android**: The embedded player sends `playerStatus: ended` before `finished`, matching iOS and macOS.
- **iOS**: Subtitle cues are only redrawn when the cue text changes, instead of on every 0.2s subtitle tick.
- **iOS**: Dragging the full-screen time slider now uses "chase time" scrubbing (Apple QA1820) instead of starting a new seek on every `.valueChanged` event: fast keyframe seeks for a live frame preview, at most one in flight, then one precise seek on release. Playback pauses during the drag and resumes afterwards if it was playing. Playback updates no longer move the thumb, overwrite the time label or hide the controls while the user drags.
- **iOS**: The embedded player sends `playerStatus`, `positionUpdate` and `durationReady` again after its screen reappears. `viewWillDisappear` (e.g. presenting the full-screen player over the Flutter screen) stopped the observers and nothing restarted them. Playback also resumes automatically if it was running when the screen disappeared, unless Dart called `pause()` in the meantime.
- **Android**: The embedded player follows the host activity's lifecycle, like iOS does when its screen is covered. It used to keep playing, with sound, behind the full-screen player and while the app was in the background. It now pauses on `ON_STOP` and resumes on `ON_START` if it was playing (or buffering to play), unless Dart called `pause()` in the meantime.
- **Android**: The full-screen player reports `duration: 0` instead of an overflowed value when it is closed before the media is prepared (`C.TIME_UNSET`), and seeking forward in that state no longer targets a negative position.

### Changed
- **Dart**: Split `lib/src/video_player_view.dart` into the widget, `video_player_view_controller.dart` (a `part`, so the controller constructor stays private) and `models/resize_mode.dart` / `models/player_status.dart`. `video_player_view.dart` re-exports the enums, so the public API and existing imports are unchanged.
- **macOS**: Moved the full-screen controls out of `VideoPlayerOverlayView` into `PlayerControlsView`, mirroring iOS `PlayerOverlayView`: hierarchy and layout (top bar, center controls, bottom bar, spinner), fade and the 3.5s auto-hide timer, and the settings/speed menu. `VideoPlayerOverlayView` keeps playback, mouse and keyboard input, and result delivery, and decides when auto-hide is allowed (`canAutoHide`: playing and not scrubbing). No behavior change.
- **iOS / macOS**: The embedded player's KVO, end-of-item notification and position ticks moved out of iOS `VideoViewController` and macOS `VideoPlayerPlatformView` into one shared, Flutter-agnostic `Common/EmbeddedPlayerObserver` with status / duration / position / finished callbacks (like Android `EmbeddedPlayerController.Listener`). The two copies of this code were identical except that macOS could register the item observers twice; the shared version skips `start()` while already observing. Both views keep the method channel and playback commands. Event names and order are unchanged.

## [3.5.7] - 2026-09-27

### Fixed
- **iOS**: `scene(_:willConnectTo:options:)` in `VideoPlayerPlugin` now matches `FlutterSceneLifeCycleDelegate` (returns `Bool`, optional `options`). The old signature compiled but was never called, so the presenting view controller was only picked up on `sceneDidBecomeActive` / `sceneWillEnterForeground`.
- **iOS**: The full-screen player no longer registers two pinch recognizers (one on the video view, one in `PlayerGestureHandler`); only the gesture handler's remains.
- **iOS**: `NetworkMonitor.startMonitoring()` is idempotent. Each full-screen session used to call `start` again on the shared `NWPathMonitor`. The unused `stopMonitoring()` is removed, because a cancelled `NWPathMonitor` cannot be restarted.
- **Android**: Removed package-private `enableLazyLoadingWithSingleTrack` invocation in `PlayerController.kt`, resolving Kotlin compiler incompatibility with Media3.

### Changed
- **iOS**: `PlayerView.swift` is split by responsibility (955 → ~450 lines, no behavior change intended). Controls and their layout move to `PlayerOverlayView`, stall/network/foreground recovery to `PlaybackRecoveryManager`, and sidecar subtitles to `SubtitleController`. Duplicate item-replacement, close, and thumb-image code is merged, and unused methods (`changeUrl`, `stop`, `setPlayButton`, `setDuration`, `hasSubtitleTracks`, `PlayerController.preroll`, `PlayerControlsCoordinator.setSliderValue`) are removed.
- **iOS**: Sources are grouped into `FullScreen/`, `Player/`, `Embedded/`, `Subtitles/`, `BottomSheet/`, `Settings/`, `Views/` and `Utils/`. The podspec globs are unchanged.
- **Android**: `VideoPlayerActivity.kt` is split by responsibility (1461 → ~508 lines). Extracted `AudioFocusHandler`, `PlaybackRecoveryManager`, `PlayerControlsCoordinator`, `PlayerGestureHandler`, `SubtitleController`, `PlayerBottomSheets`, and `WindowExtensions`.
- **Android**: Sources are grouped into `fullscreen/`, `player/`, `embedded/`, `subtitles/`, `bottomsheet/`, and `utils/`. Updated `AndroidManifest.xml` activity declaration to `.fullscreen.VideoPlayerActivity`.
- **Tooling & Agent Architecture**: Integrated Antigravity workspace configuration in `.agents/` (`skills.json`, `hooks.json` lifecycle guards for slow commands, token context flooding, and plugin contracts). Refactored `AGENTS.md` by 62% (~2,300 tokens saved per turn) with a Zero-Hop Feature Dispatch Matrix.

### Removed
- **iOS**: `VGPlayerSlider`, which nothing used.

## [3.5.6] - 2026-09-27

### Changed
- **Android, iOS, macOS**: **Breaking** - The native package id is renamed from `uz.shs.video_player` to `uz.plugin.video_player`. On Android this changes the Gradle `group`, the `namespace`, the Kotlin package and source path (`kotlin/uz/plugin/video_player/`) and `pluginClass` in `pubspec.yaml`. On iOS/macOS it changes the dispatch queue labels and the `HlsKeyResourceLoader` error domain. The Dart API and channel names (`video_player`, `plugins.video/video_player_view_<id>`) are unchanged. Host apps must run `flutter clean && flutter pub get` so `GeneratedPluginRegistrant` picks up `uz.plugin.video_player.VideoPlayerPlugin`, and must update any ProGuard/R8 rules or native code that refer to `uz.shs.video_player`.
- **Example**: App ids follow the rename. Android `applicationId` / `namespace` is now `uz.plugin.video_player_example` (it installs as a new app next to the old one), and the iOS/macOS bundle id is `uz.plugin.videoPlayer` (tests: `uz.plugin.example.RunnerTests`).
- **Android**: The plugin manifest no longer sets `android:allowBackup="false"` and `android:largeHeap="true"` on `<application>`. Library manifest attributes merge into the host app, so every app using the plugin had backup disabled and a large heap forced on (or hit a manifest merge conflict when it declared `allowBackup="true"`). Host apps now keep their own values.
- **Android (embedded)**: `VideoPlayerView` polls the position only while the player is actually playing. Polling used to start on `STATE_READY` and kept sending `positionUpdate` every second while paused. It now starts and stops in `onIsPlayingChanged`, and a single `positionUpdate` is sent on pause, on `STATE_READY` without autoplay, and after a seek while paused (`onPositionDiscontinuity`). This matches the iOS/macOS periodic time observer, which does not tick while paused.

### Removed
- **Android**: The `WAKE_LOCK` entry with `tools:node="remove"` from the plugin manifest. It did not add a permission; it stripped `WAKE_LOCK` from the merged manifest, which could silently break host dependencies that need it (WorkManager, FCM). The plugin never uses `WAKE_LOCK` itself (no `setWakeMode`), so it now leaves the permission to the host. `INTERNET` and `ACCESS_NETWORK_STATE` stay: streaming needs the first, and `NetworkChangeReceiver` needs the second for `registerDefaultNetworkCallback` / `getNetworkCapabilities`.
- **Android**: The `package` attribute from the plugin manifest. The namespace comes from `namespace = "uz.shs.video_player"` in `build.gradle.kts`, which AGP uses to resolve `.activities.VideoPlayerActivity` and generate `R`.
- **Android**: `multiDexEnabled` and the `androidx.multidex:multidex` dependency from the plugin and the example app. With `minSdk 26` multidex is native to the runtime, so the library was unused.

## [3.5.5] - 2026-09-26

### Added
- **All platforms (embedded)**: `keyRequestHeaders` on `VideoPlayerView` (sent in the creation params) and on `VideoPlayerViewController.setUrl`, so the embedded player can play encrypted HLS too. The headers go only with AES-128 key requests. Each `setUrl` call carries its own headers, and `setAssets` clears them. A rejected key shows up as `PlayerStatus.error` on `statusStream`.
- **Android**: `hlsMediaSourceFactory(dataSourceFactory, keyRequestHeaders)` helper in `player/KeyAuthorizedHls.kt`, shared by the full-screen `PlayerController` and the embedded `VideoPlayerView`.
- **iOS, macOS**: The embedded `VideoViewController` (iOS) and `VideoPlayerPlatformView` (macOS) load assets through `HlsKeyResourceLoader`, like the full-screen players.
- **Example**: "Encrypted HLS (AES-128)" card with playlist URL and token fields. It opens the stream in the full-screen player or the embedded view. The token is typed in at runtime and never stored. `VideoPlayerPage` now takes `url` and `keyRequestHeaders` and shows a message on `PlayerStatus.error`. Documented in the new "Example App" section of the README.

## [3.5.4] - 2026-09-26

### Added
- **All platforms (full-screen)**: `keyRequestHeaders` on `PlayerConfiguration` and `PlayerConfiguration.remote`, a `Map<String, String>` defaulting to `{}` and serialized under the `keyRequestHeaders` key. The headers go only with HLS AES-128 key requests (`#EXT-X-KEY` URI), never with playlist or segment requests. This lets encrypted streams whose key endpoint needs `Authorization: Bearer <token>` play. `toString()` prints header names only, never their values.
- **Android**: For HLS with key headers, `HlsMediaSource` uses a custom `HlsDataSourceFactory`, which gives the key loader (`C.DATA_TYPE_DRM`) a `DefaultHttpDataSource` carrying the headers. With sidecar subtitles, the source is merged by hand using the same `SubtitleExtractor` route `DefaultMediaSourceFactory` takes. Playback without headers is unchanged.
- **iOS, macOS**: New `HlsKeyResourceLoader`. It serves playlists through `AVAssetResourceLoader` under a custom scheme and rewrites key URIs so the loader fetches keys over https with the headers. Segments stay on plain https. Keys are cached in memory for the session. A rejected key fails the item, which surfaces as `PlaybackFailed`.

## [3.5.3] - 2026-09-10

### Changed
- Version bumped to `3.5.3`.

## [3.5.2] - 2026-09-10

### Added
- **All platforms**: `subtitleText`, `subtitleSizeText`, and `subtitleOffText` on `PlayerConfiguration` (defaults `'Subtitles'`, `'Subtitle Size'`, `'Off'`), so the subtitle rows, bottom sheet titles, and the "off" option can be localized by the host app the same way `qualityText` / `speedText` / `autoText` already are.

### Changed
- **Android**: The subtitle size row now shows a small "A" beside a large "A", matching the `textformat.size` symbol iOS uses, instead of the crop/fit glyph.
- **iOS**: The subtitle size row keeps the `textformat.size` symbol but renders it white instead of picking up the blue tint colour.
- **iOS**: The Subtitle and Subtitle Size rows are shown only when the configuration carries subtitle tracks. They previously also appeared for a stream whose HLS manifest happened to declare its own text tracks, even with an empty `subtitles` list. (Android already gated both rows this way.)
- **Android, iOS**: Subtitle cues now sit a fixed 8dp/8pt above the bottom edge of the video frame on both platforms. iOS previously used a 16pt margin; Android let Media3 place cues flush with the bottom of the video. Android now sets `setBottomPaddingFraction(0f)` plus an explicit 8dp bottom padding on the `SubtitleView`, iOS pins the cue label with `SubtitleOverlayView.bottomMargin`.

## [3.5.1] - 2026-09-10

### Changed
- **All platforms**: **Breaking** - `SubtitleTrack.id` is now a `String` instead of an `int`, matching API payloads that return non-numeric subtitle ids. Native models follow (`String` on Android, `String` on iOS/macOS); the iOS decoder still accepts a numeric id from older payloads and converts it. Callers constructing `SubtitleTrack` must quote the id: `id: '227017'`.
- **Dart**: Removed the unused `SubtitleTrack.fromMap` factory - tracks are built from API models by the host app, and only `toMap()` crosses the platform channel.

## [3.5.0] - 2026-09-10

### Added
- **All platforms**: Sidecar WebVTT subtitle support. New `SubtitleTrack` model (`id`, `label`, `lang`, `isDefault`, `url`) and a `subtitles` field on `PlayerConfiguration` (also on the `PlayerConfiguration.remote` and `PlayerConfiguration.asset` factory constructors), serialized to native as a list under the `subtitles` key. An empty list means no subtitles and hides every subtitle control.
- **Android**: Sidecar WebVTT tracks are attached as `MediaItem.SubtitleConfiguration` with `MimeTypes.TEXT_VTT`, language, label, and `C.SELECTION_FLAG_DEFAULT` for the `isDefault` track; rendered through Media3's `SubtitleView`.
- **iOS**: AVPlayer cannot read a sidecar WebVTT alongside an HLS stream, so subtitles are parsed in-app (`WebVTTParser`) and drawn by a `SubtitleOverlayView` above the video, driven by a dedicated 0.2s periodic time observer. Cue lookup is a binary search over the sorted cue list.
- **All platforms**: Subtitle selection (off / per language) and subtitle font size (50 / 75 / 100 / 150 / 200 / 300 %) in the settings sheet. Both are persisted (`UserDefaults` on iOS, `SharedPreferences` on Android) and restored across movies and app restarts. The `isDefault` track is preselected and subtitles are on by default on first run.

### Changed
- **All platforms**: Subtitles are toggled from the settings sheet only — the CC button was removed from the player's top bar.
- **iOS**: Subtitle cues now draw a background box per line, sized to that line's text, matching the Android and web player look.
- **All platforms**: Redrew the captions glyph in YouTube style ("CC" in a rounded box). Enabled renders a filled box with knocked-out letters, disabled an outlined box, so the state reads from the shape rather than from colour alone.

### Fixed
- **Android**: Sidecar subtitles never reached the player. `HlsMediaSource.Factory` ignores `MediaItem.subtitleConfigurations` — only `DefaultMediaSourceFactory` merges the subtitle sources and parses them into `application/x-media3-cues` samples. Subtitle-bearing items now go through `DefaultMediaSourceFactory`; without it Media3 1.11 also throws `IllegalStateException: Legacy decoding is disabled, can't handle text/vtt samples`.
- **iOS**: Subtitle cues were driven by the shared 0.5s position observer and could lag a cue boundary by up to 500 ms. A dedicated 0.2s observer now drives them, removed on deallocation along with any in-flight subtitle download.
- **iOS**: The settings sheet clipped its last row. `UITableView.grouped` adds implicit section header/footer space that the sheet height calculation did not account for; header, footer, and top padding are now zeroed and the height is capped at 80 % of the screen with scrolling as a fallback.

## [3.4.2] - 2026-09-02

### Changed
- **Darwin (iOS & macOS)**: Consolidated `ios/` and `macos/` plugin folders into a unified `darwin/` directory with `sharedDarwinSource: true` in `pubspec.yaml`, shared `video_player.podspec`, and shared SPM `Package.swift`.
- **iOS**: Renamed iOS plugin class from `SwiftVideoPlayerPlugin` to `VideoPlayerPlugin` for consistent multi-platform plugin naming (`VideoPlayerPlugin` on Android, iOS, macOS).
- **Example App**: Upgraded example app to `material_ui: ^1.1.0` and Material 3 design, adopting pattern matching for `PlaybackResult` (`PlaybackCompleted`, `PlaybackCancelled`, `PlaybackFailed`).
- **Tests**: Replaced placeholder example test with robust widget tests verifying UI components and buttons.
- **Documentation**: Updated `AGENTS.md` and `README.md` to reflect Darwin unified structure and latest SDK requirements.

## [3.4.1] - 2026-09-01

### Fixed
- **macOS**: Fixed invalid video URL handling in fullscreen overlay player (`VideoPlayerOverlayView`) to trigger `onPlaybackFailed` with `INVALID_URL` error code and message instead of failing silently.
- **macOS**: Resolved potential memory leaks and hanging Dart futures on player dismissal or deallocation by delivering completion events on main thread without capturing `self` and releasing callbacks after resolution.
- **macOS**: Fixed thread safety and potential deadlocks during `VideoPlayerPlatformView` cleanup.
- **macOS**: Added finite check `seconds(from:)` to prevent potential crashes on `NaN` or infinite playback time/duration values.

### Documentation
- **macOS**: Clarified `isScreenshotEnabled` in `PlayerConfiguration` and `README.md` noting that screen capture protection is ignored on macOS.

## [3.4.0] - 2026-09-01

### Added
- **macOS**: Added full native macOS platform support using AVKit and AVPlayer.
  - Custom in-window fullscreen video player overlay (`VideoPlayerOverlayView`) with native top bar, center controls (play/pause, 10s rewind/forward), seek slider, speed settings (0.5x–2.0x), and keyboard navigation (Space, Arrows, Esc, F).
  - Embedded platform view support via `AppKitView` (`VideoPlayerView` widget) with per-view controller method channels (`setUrl`, `setAssets`, `play`, `pause`, `mute`, `unmute`, `getDuration`, `seekTo`) and stream events.
  - Swift Package Manager (SPM) and CocoaPods dual-compatibility support for macOS.
- **Android, iOS, macOS**: Unified multi-platform support across Android (API 26+), iOS (15.0+), and macOS (10.15+).

## [3.3.0] - 2026-08-24

### Changed
- **Dart/Flutter**: Raised minimum SDK constraints to Dart `>=3.13.0` and Flutter `>=3.47.0`.
- **Android**: Upgraded Gradle to `9.3.1`, Android Gradle Plugin to `9.1.0`, Kotlin to `2.4.0`, and `compileSdk` to `37`.
- **Android**: Bumped AndroidX Media3 (ExoPlayer) from `1.10.1` to `1.11.0`.
- Updated `analysis_lints` dev dependency to `^1.1.0`.

## [3.2.3] - 2026-08-12

### Fixed
- **Android**: Fixed fatal crash on video open when `PlayerController.initialize()` throws synchronously (malformed manifest URL, ExoPlayer/codec init failure, or OOM on low-end devices). `startPlaybackSafely()` now wraps initialization in try/catch and routes failures through the existing `PlaybackState.ERROR` UI path instead of crashing the whole app process.

## [3.2.2] - 2026-07-10

### Fixed
- **iOS**: Fixed memory leaks and a `-[UITextField dealloc]` crash on iOS 17+ by utilizing a static shared `UITextField` instance for screen protection, and resolved black screen rendering issues during secure state toggles by temporarily detaching the root `UIWindow` layer around `isSecureTextEntry` updates.
- **iOS**: Removed the strict 5-second buffer size limitation (`preferredForwardBufferDuration = 0`) to allow dynamic buffering based on network quality, resolving video freezes during long playback.
- **iOS**: Suspended the control panel auto-hide mechanism during playback stalls and buffering states, keeping the controls (including the close button) visible on the screen.

## [3.2.1] - 2026-06-20

### Fixed
- **Android**: Fixed white scrim overlay on system navigation bar in portrait mode on Android 15+ (API 35+, edge-to-edge enforced). `navigationBarColor` setter became a no-op under mandatory edge-to-edge, so the system's auto contrast scrim showed through. Now explicitly disabled via `window.isNavigationBarContrastEnforced = false` in `onCreate()`, `setFullScreen()`, and `cutFullScreen()`.

## [3.2.0] - 2026-06-12

### Added
- **All platforms**: New `isScreenshotEnabled` field in `PlayerConfiguration` (also available in `PlayerConfiguration.remote` and `PlayerConfiguration.asset` factory constructors). Defaults to `false` — screenshots and screen recording are blocked during playback (Android `FLAG_SECURE`, iOS ScreenProtectorKit), matching previous behavior. Set `isScreenshotEnabled: true` to allow screen capture.

### Changed
- **Android**: `PlayerConfiguration` is now parsed before window setup in `VideoPlayerActivity.onCreate()` so `FLAG_SECURE` can be applied conditionally while still preceding `setContentView` (MTK EGL crash fix preserved).
- **iOS**: ScreenProtectorKit is only initialized when screen capture is disabled, avoiding startup overhead when `isScreenshotEnabled: true`.

## [3.1.1] - 2026-06-08

### Fixed
- **Android**: Fixed `IllegalArgumentException` crash in `PlayerController.initialize()` caused by calling `seekTo()` before `prepare()` on Media3 1.10.x. Initial seek position is now passed via `setMediaSource(source, startPositionMs)`.
- **Android**: Updated AndroidX Media3 (ExoPlayer) from `1.10.0` to `1.10.1`.

### Changed
- **iOS**: Removed `SnapKit` dependency from `video_player.podspec` — now resolved exclusively via SPM `Package.swift`.
- **iOS**: Enabled Swift Package Manager support (`flutter config --enable-swift-package-manager`).

## [3.1.0] - 2026-05-19

### Changed
- **iOS**: Migrated iOS native code to Swift Package Manager (SPM). `ios/video_player/` package added with `Package.swift`.
- **iOS**: Source files moved from `ios/Classes/` to `ios/video_player/Sources/video_player/` — standard SPM layout.
- **iOS**: `Bundle(for: SwiftVideoPlayerPlugin.self)` replaced with `Bundle.module` for SPM resource loading; CocoaPods path preserved via `#if SWIFT_PACKAGE` conditional.
- **iOS**: Added missing `import UIKit` and `import Flutter` to `TitleLabel.swift`, `Colors.swift`, `IconButton.swift`, `PlayerView.swift`, and `VideoViewController.swift` — required for SPM explicit module imports.
- **iOS**: `pluginClass` changed from `VideoPlayerPlugin` (ObjC bridge) to `SwiftVideoPlayerPlugin` — ObjC bridge excluded from SPM target.
- **iOS**: SnapKit dependency upgraded from `~> 4.0` (CocoaPods) to `>= 5.0.0` (SPM).
- **Example**: Removed CocoaPods integration from example app (`Podfile` deleted, `pod deintegrate` applied, xcconfig Pods includes removed). Example app now builds exclusively via SPM.
- **Android**: Updated version reference to `3.1.0`.

## [3.0.6] - 2026-04-27

### Changed
- **Android**: Updated AndroidX Media3 (ExoPlayer) from `1.9.3` to `1.10.0`.

## [3.0.5] - 2026-03-30

### Fixed
- **Android**: Added try-catch around `PlayerController.release()` to prevent rare crashes during player cleanup.
- **Android**: Removed unused `Handler`/`Runnable` dead code from `VideoPlayerPlugin`.
- **iOS**: Replaced `assert(Thread.isMainThread)` with `guard`-based main thread dispatch in `PlayerObserverManager` and `VideoViewController` — thread safety now enforced in Release builds, not just Debug.
- **iOS**: Added `[weak self]` captures and `view.window != nil` guard to all `asyncAfter` bottom sheet presentations, preventing "view not in window hierarchy" crashes on force dismiss.
- **iOS**: `disablePreventScreenshot()` is now called in `deinit` before releasing `ScreenProtectorKit`, ensuring screen protection is always disabled even on force dealloc.
- **iOS**: HLS parser now uses a 15-second request timeout and returns a cancellable `URLSessionDataTask`; the task is cancelled in `deinit` to stop in-flight network requests when the player is deallocated.
- **iOS**: Added `isNetworkMonitoringSetup` flag to prevent `NetworkMonitor` from registering duplicate callbacks when `loadMedia` is called multiple times.
- **iOS**: Added `guard` checks on `ScreenProtectorKit` layer sublayer access to prevent nil crashes on unexpected layer structure changes.
- **iOS**: Empty KVO observer removal `catch {}` blocks now log a `debugPrint` warning instead of silently swallowing errors.
- **Dart**: `_setupMethodHandler()` is now guarded with `_isMethodHandlerSetup` flag, preventing duplicate method channel handler registration when both `setEventListener` and `onDurationReady` are called.
- **Dart**: `logMessage` now logs errors in Release builds (when `error != null`), not only in Debug mode.
- **Dart**: Factory constructors `PlayerConfiguration.remote()` and `PlayerConfiguration.asset()` now throw `ArgumentError` in all build modes instead of debug-only `assert`.

## [3.0.4] - 2026-03-16

### Fixed
- **Android**: Simplified fullscreen reconnect retry flow so temporary network loss resumes through a lighter `prepare() + play()` path instead of a more aggressive recovery state machine.
- **Android**: Changed fullscreen replay behavior to be explicit and user-driven after playback ends, avoiding immediate auto-replay jumps back to `0` seconds.
- **Android**: Improved fullscreen playback error handling with a dedicated no-internet message when the device is offline.
- **iOS**: Scoped fullscreen playback results to the active session and unified dismiss handling, preventing duplicate or lost results when the native player closes.
- **iOS**: Fixed fullscreen and embedded asset source resolution by resolving Flutter asset keys to local file URLs before creating `AVPlayerItem`s.
- **iOS**: Tightened fullscreen settings and quality logic so HLS parsing only runs for HLS sources, subtitle actions only appear when tracks exist, and MP4 streams skip unnecessary playlist parsing.
- **iOS**: Attached and detached embedded player controllers with proper child view controller containment during platform-view lifecycle changes.
- **iOS**: Improved player cleanup and stall recovery around observer teardown, app foregrounding, and network restoration to reduce stuck playback states during fullscreen playback.
- **iOS**: Restored fullscreen controls auto-hide behavior by fading the shared overlay layer again, fixing playback buttons and the portrait title remaining visible after controls should hide.

### Added
- **Android**: Added localized fullscreen retry/no-internet error messages for English, Uzbek, and Russian users.

### Documentation
- Synchronized release metadata and package docs for `3.0.4`, including podspec metadata and release-readiness notes.

## [3.0.3] - 2026-03-05

### Fixed
- **Android**: Fixed a critical native EGL driver crash (`eglMakeCurrent`) on MediaTek (MTK) devices (like Redmi 9A/10A) by correcting the initialization order of `FLAG_SECURE` against `SurfaceView`.
- **Android**: Safely detach and hide `PlayerView` prior to ExoPlayer release during activity destruction, preventing background hardware surface leaks on low-end devices.
- **Android**: Added dynamic media source detection in `PlayerController` to correctly support both HLS (`.m3u8`) and Progressive (e.g. `.mp4`) streams, fixing crashes on direct video links.
- **Android**: Reduced ExoPlayer `LoadControl` buffer limits to prevent Out-Of-Memory (OOM) crashes and startup freezes on low-RAM (2GB/3GB) devices.

## [3.0.2] - 2026-03-02
### Fixed
- **iOS**: Fixed dangling observers for `AVPlayerItemPlaybackStalled` and `AVPlayerItemFailedToPlayToEndTime` during video source switching (`changeUrl`).
- **iOS**: Improved stall detection and error propagation in `PlayerObserverManager`.
- **Android**: Improved HLS buffering by increasing LoadControl parameters to prevent playback freezes on slow networks.
- **Android**: Implemented retry logic on playback errors (tap play to retry).
- **Core**: Added `PlaybackState.ERROR` for better internal state tracking of failures.

### Added
- **UI**: Added visual feedback (loading indicators) when playback stalls on iOS.
- **UI**: Added error toast message and play button retry state on Android failures.

## [3.0.1] - 2026-01-31

### Changed
- Incremental maintenance update.

## [3.0.0] - 2026-01-30

### 🚨 BREAKING CHANGES

This is a major version release focused on API clarity, type safety, and developer experience improvements. No new features are added, but the public API has changed to eliminate ambiguity and prevent common misuse patterns.

**IMPORTANT: All time values remain in SECONDS (int) to match the native platform contract.**

#### 1. PlaybackResult replaces nullable List<int>?

**Before (v2.x):**
```
final result = await VideoPlayer.instance.playVideo(playerConfig: config);
if (result != null) {
  final position = result[0];  // What unit? Seconds? Milliseconds?
  final duration = result[1];
  // Is null = cancelled or error? Who knows!
}
```

**After (v3.0):**
```
final result = await VideoPlayer.instance.playVideo(playerConfig: config);

switch (result) {
  case PlaybackCompleted(:final lastPositionSeconds, :final durationSeconds):
    // Clear semantics: position and duration in seconds
    print('Watched ${lastPositionSeconds}s of ${durationSeconds}s');
    await saveProgress(videoId, lastPositionSeconds);

  case PlaybackCancelled():
    // User cancelled - not an error
    print('User cancelled playback');

  case PlaybackFailed(:final error, :final stackTrace):
    // Actual error with debuggable info
    print('Error: $error');
    logError(error, stackTrace);
}
```

**Migration:**
- Replace `result != null` checks with pattern matching on `PlaybackResult`
- Time units remain in seconds (no conversion needed)
- Handle all three cases: `PlaybackCompleted`, `PlaybackCancelled`, `PlaybackFailed`

#### 2. PlayerConfiguration factory constructors

**Before (v2.x):**
```
final config = PlayerConfiguration(
  videoUrl: 'https://example.com/video.m3u8',
  title: 'My Video',
  qualityText: 'Quality',  // Boilerplate
  speedText: 'Speed',      // Boilerplate
  autoText: 'Auto',        // Boilerplate
  lastPosition: 0,         // Seconds? Milliseconds? Unclear.
  playVideoFromAsset: false,
  assetPath: '',           // Always empty for remote videos
  movieShareLink: '',
);
```

**After (v3.0):**
```
// Recommended: Use factory constructor
final config = PlayerConfiguration.remote(
  videoUrl: 'https://example.com/video.m3u8',
  title: 'My Video',
  startPositionSeconds: 120,  // Clear: 2 minutes in seconds
);

// For assets (if needed)
final assetConfig = PlayerConfiguration.asset(
  assetPath: 'videos/intro.mp4',
  title: 'Introduction',
);
```

**Migration:**
- Use `PlayerConfiguration.remote()` for HTTPS videos (recommended)
- Use `PlayerConfiguration.asset()` for asset videos
- Rename `lastPosition` to `startPositionSeconds` for clarity (value stays in seconds)
- Old constructor still works but is marked as advanced-use-only

#### 3. Stable enum serialization

**Before (v2.x):**
```
enum ResizeMode { fit, fill, zoom }
// Used enum.name for platform communication
// Renaming enum would break native code
```

**After (v3.0):**
```
enum ResizeMode {
  fit('fit'),
  fill('fill'),
  zoom('zoom');

  const ResizeMode(this.value);
  final String value;  // Stable platform contract
}
```

**Migration:**
- No code changes required
- Enums now use explicit `value` field for platform communication
- Safe to refactor enum names without breaking platforms

#### 4. Error handling normalization

**Before (v2.x):**
- Some errors threw exceptions
- Some errors returned null
- Some errors were swallowed silently

**After (v3.0):**
- **Validation errors** (invalid URL, bad config): Throw `ArgumentError` or `StateError`
- **Runtime/platform errors**: Return `PlaybackFailed` with error details
- **No silent failures**: All errors are either thrown or returned as `PlaybackFailed`

**Migration:**
```
// Before
try {
  final result = await VideoPlayer.instance.playVideo(playerConfig: config);
  if (result == null) {
    // Was this an error or cancellation? Unknown.
  }
} catch (e) {
  // Some validation error
}

// After
try {
  final result = await VideoPlayer.instance.playVideo(playerConfig: config);
  if (result is PlaybackFailed) {
    // Clear error case
    handleError(result.error);
  }
} on ArgumentError catch (e) {
  // Invalid configuration - fix before deploying
  print('Configuration error: $e');
}
```

#### 5. Hardened lifecycle guards

**Before (v2.x):**
```
controller.dispose();
controller.play(); // May cause undefined behavior
```

**After (v3.0):**
```
controller.dispose();
controller.play(); // Throws StateError with clear message
// StateError: VideoPlayerViewController is disposed and cannot be used
```

**Migration:**
- Ensure you don't call methods after `dispose()`
- If you hit `StateError`, fix your lifecycle management

### Changed

- **API**: `playVideo()` now returns `Future<PlaybackResult>` instead of `Future<List<int>?>`
- **API**: Added `PlayerConfiguration.remote()` and `PlayerConfiguration.asset()` factory constructors
- **API**: Renamed `lastPosition` to `startPositionSeconds` for clarity (unit remains seconds)
- **API**: All time values remain in seconds (int) for consistency with native platforms
- **Error Handling**: Invalid URLs now throw `ArgumentError` instead of `Exception`
- **Error Handling**: All runtime errors return `PlaybackFailed` instead of throwing or returning null
- **Enums**: `ResizeMode` and `PlayerStatus` now use explicit `value` field for serialization
- **Lifecycle**: All controller methods throw `StateError` after `dispose()`
- **Type Safety**: Eliminated nullable return types from playback methods

### Added

- **Type**: `PlaybackResult` sealed class with `PlaybackCompleted`, `PlaybackCancelled`, `PlaybackFailed` variants
- **Factory**: `PlayerConfiguration.remote()` for creating remote video configs with sensible defaults
- **Factory**: `PlayerConfiguration.asset()` for creating asset video configs
- **Method**: `ResizeMode.fromValue(String)` for stable deserialization
- **Method**: `PlayerStatus.fromValue(String)` for stable deserialization
- **Documentation**: Comprehensive API documentation for all breaking changes
- **Documentation**: Migration guide in CHANGELOG and README

### Removed

- **Type**: No longer return `List<int>?` from `playVideo()` (use `PlaybackResult` instead)

### Migration Time Estimate

- **Small apps** (1-5 call sites): ~15 minutes
- **Medium apps** (5-20 call sites): ~30-45 minutes
- **Large apps** (20+ call sites): ~1 hour

### Migration Checklist

- [ ] Replace `List<int>?` result handling with `PlaybackResult` pattern matching
- [ ] Update `PlayerConfiguration` to use `.remote()` or `.asset()` factories
- [ ] Rename `lastPosition` to `startPositionSeconds` for clarity (no value conversion needed)
- [ ] Update error handling to catch `ArgumentError` for validation errors
- [ ] Test all video playback flows
- [ ] Verify position tracking and resume functionality

## [2.1.0] - 2026-01-24

### Fixed
- **iOS**: Fixed critical memory leaks in AVPlayer observer lifecycle management
- **iOS**: Resolved KVO crashes when removing observers during deallocation
- **iOS**: Eliminated deadlock risk in observer cleanup on main thread
- **Android**: Fixed lifecycle crashes caused by Handler callbacks after disposal
- **Android**: Resolved null pointer exceptions through proper null handling
- **Android**: Fixed EGLSurfaceTexture cleanup sequence
- **Flutter**: Corrected method channel result handling (replaced undocumented fallback with proper error handling)
- **Flutter**: Fixed silent failures - all errors now propagate with logging

### Changed
- **Error Handling**: Standardized error propagation across all platforms with debug-mode logging
- **iOS**: Centralized observer lifecycle management with atomic disposal guards
- **Android**: Improved activity attachment safety and resource cleanup ordering
- **Android**: Enhanced Handler and Runnable cleanup to prevent memory leaks
- **Security**: Enforced HTTPS-only URL validation at API boundary
- **API**: Clarified return value contracts and error behavior in documentation
- **Documentation**: Updated platform-specific behavior notes for production use

### Removed
- **Download functionality**: Completely removed offline playback and download features
- **Unsafe code patterns**: Eliminated force unwraps and unchecked null assertions
- **Deprecated APIs**: Removed unused download-related interfaces and models

### Added
- **Testing**: Regression test suite covering URL validation, method channel contracts, and error propagation
- **Documentation**: Added comprehensive deployment and monitoring guidelines
- **Security**: Added test coverage for HTTPS enforcement and URL injection prevention

## 2.0.0

* Comprehensive dartdoc documentation added for all public APIs
* README updated with accurate usage examples and platform requirements
* Removed references to discontinued download features
* Added clear error documentation and platform-specific behavior notes
* Improved developer experience with detailed API documentation

## 1.0.4

* TODO: Describe initial release.

## 1.0.3

* TODO: Describe initial release.

## 1.0.2

* TODO: Describe initial release.

## 0.0.1

* TODO: Describe initial release.
