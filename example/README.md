# video_player_example

Demonstrates the `video_player` plugin across Android (JNI + Media3), iOS (Objective-C FFI + AVPlayer via SwiftPM), and macOS (Objective-C FFI + AVPlayer via SwiftPM).

## What It Includes

- **Full-Screen Player**: Native full-screen playback via direct JNI / Objective-C FFI bindings (`lib/main.dart`)
- **Embedded Platform View**: Inline `VideoPlayerView` (`AndroidView`, `UiKitView`, `AppKitView`) with a per-view `MethodChannel` (`lib/video_view_page.dart`)
  - **Android HCPP**: `android/app/src/main/AndroidManifest.xml` enables `io.flutter.embedding.android.EnableHcpp="true"` for Impeller `SurfaceControl` composition
- **Encrypted HLS (AES-128)**: Token header demo (`keyRequestHeaders`) for key endpoints
- **Patrol E2E & Stress Tests**: Integration tests in `patrol_test/` and host telemetry script in `tool/patrol_stress_metrics.sh`
