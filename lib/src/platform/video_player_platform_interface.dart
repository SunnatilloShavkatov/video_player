import 'package:video_player/src/models/playback_result.dart';
import 'package:video_player/src/platform/native_platform_stub.dart'
    if (dart.library.ffi) 'package:video_player/src/platform/native_platform.dart';

abstract class VideoPlayerPlatform {
  static VideoPlayerPlatform? _instance;

  /// The default instance of [VideoPlayerPlatform] to use.
  ///
  /// Defaults to the JNI player on Android, the Objective-C runtime player on iOS and macOS, and a player that
  /// reports [UnsupportedError] elsewhere (web, Windows, Linux), unless replaced, e.g. by a test.
  static VideoPlayerPlatform get instance => _instance ??= createNativeVideoPlayer();

  /// Replaces the active [VideoPlayerPlatform] implementation (for example in tests).
  static set instance(VideoPlayerPlatform instance) {
    _instance = instance;
  }

  /// Plays a video with the given configuration and returns the playback result.
  ///
  /// **Parameters:**
  /// - [playerConfigJsonString]: JSON-encoded player configuration
  ///
  /// **Returns:**
  /// - [PlaybackResult] indicating the outcome of the playback session
  ///
  /// **Implementation Note:**
  /// Platform implementations should translate native responses into [PlaybackResult]:
  /// - Success with position data → [PlaybackCompleted]
  /// - User cancellation → [PlaybackCancelled]
  /// - Errors → [PlaybackFailed]
  Future<PlaybackResult> playVideo({required String playerConfigJsonString});

  /// Closes the currently active video player.
  ///
  /// If no video player is active, this method completes without error.
  Future<void> close();
}
