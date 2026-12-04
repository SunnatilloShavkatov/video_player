import 'dart:io';
import 'dart:ui';

import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:patrol/patrol.dart';
// The failure code type is internal; the plugin's own integration test reads it the same way.
import 'package:video_player/src/platform/native_bridge.dart';
import 'package:video_player/video_player.dart';
import 'package:video_player_example/main.dart';

// Stress & performance E2E tests for simulator/emulator/device.
// Run from `example/` via `patrol test -t patrol_test/stress_performance_test.dart`
// or with OS-level CPU/GPU/RAM/Battery sampling via `./tool/patrol_stress_metrics.sh`.

const _playFullscreen = 'Play Fullscreen Video';
const _openEmbedded = 'Open Embedded View Demo';

const _fullscreenCycles = 5;
const _embeddedCycles = 5;
const _controlBurstIterations = 8;

const _playerStartup = Duration(seconds: 3);
const _settleDelay = Duration(milliseconds: 500);
const _maxAllowedRssGrowthMb = 150.0;

final _sessionEnded = find.textContaining(RegExp('^Playback (cancelled|finished)'));
final bool _isMobile = Platform.isAndroid || Platform.isIOS;

/// Collects Dart-visible RAM (`ProcessInfo.currentRss`) and UI/Raster frame timings
/// (CPU UI build vs GPU Raster duration) while a stress scenario executes.
final class _StressTelemetry {
  new(this.scenario) : baselineRssBytes = ProcessInfo.currentRss, peakRssBytes = ProcessInfo.currentRss;

  final String scenario;
  final int baselineRssBytes;
  int peakRssBytes;
  final List<double> _buildMs = <double>[];
  final List<double> _rasterMs = <double>[];
  int _jankFrames = 0;
  int _severeJankFrames = 0;
  bool _attached = false;

  void start() {
    if (_attached) {
      return;
    }
    _attached = true;
    WidgetsBinding.instance.addTimingsCallback(_onTimings);
  }

  void sampleMemory() {
    final int current = ProcessInfo.currentRss;
    if (current > peakRssBytes) {
      peakRssBytes = current;
    }
  }

  void stopAndReport() {
    if (_attached) {
      WidgetsBinding.instance.removeTimingsCallback(_onTimings);
      _attached = false;
    }
    sampleMemory();

    final int finalRssBytes = ProcessInfo.currentRss;
    final double baselineMb = _toMb(baselineRssBytes);
    final double peakMb = _toMb(peakRssBytes);
    final double finalMb = _toMb(finalRssBytes);
    final double maxProcessMb = _toMb(ProcessInfo.maxRss);
    final double deltaMb = finalMb - baselineMb;

    final double p95Build = _percentile(_buildMs, 0.95);
    final double p95Raster = _percentile(_rasterMs, 0.95);
    final double maxBuild = _max(_buildMs);
    final double maxRaster = _max(_rasterMs);

    debugPrint(
      '[STRESS_METRICS] scenario="$scenario" '
      'frames=${_buildMs.length} jank16ms=$_jankFrames severeJank33ms=$_severeJankFrames '
      'uiBuildP95Ms=${p95Build.toStringAsFixed(2)} uiBuildMaxMs=${maxBuild.toStringAsFixed(2)} '
      'gpuRasterP95Ms=${p95Raster.toStringAsFixed(2)} gpuRasterMaxMs=${maxRaster.toStringAsFixed(2)} '
      'ramBaselineMb=${baselineMb.toStringAsFixed(1)} ramPeakMb=${peakMb.toStringAsFixed(1)} '
      'ramFinalMb=${finalMb.toStringAsFixed(1)} ramDeltaMb=${deltaMb.toStringAsFixed(1)} '
      'ramMaxProcessMb=${maxProcessMb.toStringAsFixed(1)}',
    );
  }

  double get deltaRssMb => _toMb(ProcessInfo.currentRss - baselineRssBytes);

  void _onTimings(List<FrameTiming> timings) {
    for (final FrameTiming timing in timings) {
      final double buildMs = timing.buildDuration.inMicroseconds / 1000.0;
      final double rasterMs = timing.rasterDuration.inMicroseconds / 1000.0;
      final double totalMs = timing.totalSpan.inMicroseconds / 1000.0;
      _buildMs.add(buildMs);
      _rasterMs.add(rasterMs);
      if (totalMs > 16.67) {
        _jankFrames++;
      }
      if (totalMs > 33.33) {
        _severeJankFrames++;
      }
    }
  }

  static double _toMb(int bytes) => bytes / (1024 * 1024);

  static double _percentile(List<double> values, double p) {
    if (values.isEmpty) {
      return 0;
    }
    final List<double> sorted = List<double>.of(values)..sort();
    final int index = ((sorted.length - 1) * p).round().clamp(0, sorted.length - 1);
    return sorted[index];
  }

  static double _max(List<double> values) {
    if (values.isEmpty) {
      return 0;
    }
    double current = values.first;
    for (final double v in values) {
      if (v > current) {
        current = v;
      }
    }
    return current;
  }
}

void main() {
  patrolTest('stress: full-screen native bridge rapid open-play-close churn and RAM stability', ($) async {
    await $.pumpWidgetAndSettle(const MyApp());
    final telemetry = _StressTelemetry('fullscreen_churn_${_fullscreenCycles}x')..start();

    try {
      for (var i = 0; i < _fullscreenCycles; i++) {
        await $(_playFullscreen).scrollTo().tap();
        await Future<void>.delayed(_playerStartup);
        telemetry.sampleMemory();

        await VideoPlayer.instance.close().timeout(const Duration(seconds: 12));
        await $(_sessionEnded).waitUntilVisible(timeout: const Duration(seconds: 15));
        await Future<void>.delayed(_settleDelay);
        await $.pumpAndSettle();
        telemetry.sampleMemory();
      }
    } finally {
      telemetry.stopAndReport();
    }

    expect(
      telemetry.deltaRssMb,
      lessThan(_maxAllowedRssGrowthMb),
      reason: 'Fullscreen RSS growth exceeded ${_maxAllowedRssGrowthMb}MB across $_fullscreenCycles cycles',
    );
  });

  patrolTest('stress: embedded PlatformView mount-unmount churn and leak check', ($) async {
    await $.pumpWidgetAndSettle(const MyApp());
    final telemetry = _StressTelemetry('embedded_mount_churn_${_embeddedCycles}x')..start();

    try {
      for (var i = 0; i < _embeddedCycles; i++) {
        await $(_openEmbedded).scrollTo().tap();
        await $(VideoPlayerView).waitUntilExists(timeout: const Duration(seconds: 10));
        await Future<void>.delayed(_playerStartup);
        telemetry.sampleMemory();

        await $.tester.pageBack();
        await $.pumpAndSettle();
        expect($(VideoPlayerView), findsNothing);
        await Future<void>.delayed(_settleDelay);
        telemetry.sampleMemory();
      }
    } finally {
      telemetry.stopAndReport();
    }

    expect(
      telemetry.deltaRssMb,
      lessThan(_maxAllowedRssGrowthMb),
      reason: 'Embedded RSS growth exceeded ${_maxAllowedRssGrowthMb}MB across $_embeddedCycles cycles',
    );
  });

  patrolTest('stress: embedded playback controls burst (play, pause, mute, seek, rotate)', ($) async {
    await $.pumpWidgetAndSettle(const MyApp());
    final telemetry = _StressTelemetry('embedded_controls_burst_${_controlBurstIterations}x')..start();

    try {
      await $(_openEmbedded).scrollTo().tap();
      await $(VideoPlayerView).waitUntilExists(timeout: const Duration(seconds: 10));
      await Future<void>.delayed(_playerStartup);

      for (var i = 0; i < _controlBurstIterations; i++) {
        final Finder pauseBtn = find.byIcon(Icons.pause_rounded);
        final Finder playBtn = find.byIcon(Icons.play_arrow_rounded);
        if (pauseBtn.evaluate().isNotEmpty) {
          await $(pauseBtn).tap();
        } else if (playBtn.evaluate().isNotEmpty) {
          await $(playBtn).tap();
        }

        final Finder muteBtn = find.byIcon(Icons.volume_up_rounded);
        final Finder unmuteBtn = find.byIcon(Icons.volume_off_rounded);
        if (muteBtn.evaluate().isNotEmpty) {
          await $(muteBtn).tap();
        } else if (unmuteBtn.evaluate().isNotEmpty) {
          await $(unmuteBtn).tap();
        }

        final Finder slider = find.byType(Slider);
        if (slider.evaluate().isNotEmpty) {
          await $.tester.drag(slider, Offset(i.isEven ? 60 : -40, 0));
        }

        await $.pump(const Duration(milliseconds: 250));
        telemetry.sampleMemory();
      }

      if (_isMobile) {
        final Finder rotateBtn = find.byIcon(Icons.screen_rotation_rounded);
        if (rotateBtn.evaluate().isNotEmpty) {
          await $(rotateBtn).tap();
          await Future<void>.delayed(const Duration(seconds: 1));
          await $(rotateBtn).tap();
          await Future<void>.delayed(const Duration(seconds: 1));
        }
      }

      await $(find.byIcon(Icons.close_rounded)).tap();
      await $.pumpAndSettle();
      expect($(VideoPlayerView), findsNothing);
    } finally {
      telemetry.stopAndReport();
    }
  });

  patrolTest('stress: concurrent playVideo rejection while full-screen session is active', ($) async {
    await $.pumpWidgetAndSettle(const MyApp());
    final telemetry = _StressTelemetry('concurrent_play_rejection')..start();

    try {
      await $(_playFullscreen).scrollTo().tap();
      await Future<void>.delayed(_playerStartup);

      for (var i = 0; i < 5; i++) {
        final PlaybackResult rejected = await VideoPlayer.instance
            .playVideo(
              playerConfig: PlayerConfiguration.remote(
                videoUrl: 'https://example.com/concurrent_$i.m3u8',
                title: 'Concurrent $i',
              ),
            )
            .timeout(const Duration(seconds: 10));
        expect(rejected, isA<PlaybackFailed>());
        expect(((rejected as PlaybackFailed).error as NativeFailure).code, 'PLAYER_ALREADY_ACTIVE');
        telemetry.sampleMemory();
      }

      await VideoPlayer.instance.close().timeout(const Duration(seconds: 12));
      await $(_sessionEnded).waitUntilVisible(timeout: const Duration(seconds: 15));
    } finally {
      telemetry.stopAndReport();
    }
  });

  patrolTest('stress: repeated background and foreground lifecycle during playback', skip: !_isMobile, ($) async {
    await $.pumpWidgetAndSettle(const MyApp());
    final telemetry = _StressTelemetry('background_foreground_cycles')..start();

    try {
      await $(_playFullscreen).scrollTo().tap();
      await Future<void>.delayed(_playerStartup);

      for (var i = 0; i < 3; i++) {
        await $.platform.mobile.pressHome();
        await Future<void>.delayed(const Duration(seconds: 2));
        await $.platform.mobile.openApp();
        await Future<void>.delayed(const Duration(seconds: 2));
        telemetry.sampleMemory();
      }

      await VideoPlayer.instance.close().timeout(const Duration(seconds: 12));
      await $(_sessionEnded).waitUntilVisible(timeout: const Duration(seconds: 15));
    } finally {
      telemetry.stopAndReport();
    }
  });
}
