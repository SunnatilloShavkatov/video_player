---
name: darwin-typecheck
description: >-
  Typecheck the plugin's Swift sources (iOS 15.0+ and macOS 11.0+) with swiftc without running
  flutter build or xcodebuild. Use after any change under darwin/ — new files, moved files,
  refactors, or @objc FFI signature changes — to verify compilation.
---

# Darwin typecheck

Native Swift changes can't be hot-reloaded, and this repo's rule is **not** to run
`flutter build ios/macos` or `xcodebuild` without asking. Use [typecheck.sh](./scripts/typecheck.sh) for a fast compile signal instead.

## Run

```bash
bash .claude/skills/darwin-typecheck/scripts/typecheck.sh        # iOS + macOS
bash .claude/skills/darwin-typecheck/scripts/typecheck.sh ios
bash .claude/skills/darwin-typecheck/scripts/typecheck.sh macos
```

When `darwin/video_player/Sources/video_player/Common/` changes, also run the SwiftPM Common unit tests:

```bash
bash darwin/video_player/Tests/run-tests.sh
```

The script typechecks what `Package.swift` compiles per platform (`#if os(...)` splits the files; C/ObjC FFI bridge header and trampoline live in `Sources/video_player_c/`):
- **iOS (`arm64-apple-ios15.0-simulator`)**: `Common/**` + `iOS/**` (including `iOS/VideoPlayerPlugin+iOS.swift`), against `Flutter.framework` and SnapKit (SwiftPM only).
- **macOS (`arm64-apple-macos11.0`)**: `Common/**` + `macOS/**` (including `macOS/VideoPlayerPlugin+macOS.swift`), against `FlutterMacOS.framework`.

## Reading the result

- Success prints `iOS: OK` / `macOS: OK`. Any `error:` line is a real failure — fix it.
- Pre-existing `imageEdgeInsets` (iOS 15) deprecation warnings in `BottomSheetViewController.swift` and `IconButton.swift` are known; do not introduce new warnings in files you touch.
- A warning like *"nearly matches optional requirement"* means an Objective-C protocol method (`FlutterPlugin`, `FlutterSceneLifeCycleDelegate`) has the wrong signature and **will never be called** — treat it as an error.
- If you changed `Common/VideoPlayerApi.swift`, also verify selector/nullability parity with `Sources/video_player_c/video_player_api.h` (`swiftc` does not compile the Objective-C trampoline).

## If SnapKit isn't found

The script looks for SnapKit SwiftPM checkouts in `example/build/ios/SourcePackages` and Xcode DerivedData. If none exist, SwiftPM dependencies have not been resolved on this machine (SwiftPM only, no CocoaPods). Ask the user before running a build; the `macos` target check still works.

## Limits

This is a compile check only. Runtime behavior (playback, gestures, PiP, screen protection, FFI Release archive symbol retention) still requires running `example/` on a device.
