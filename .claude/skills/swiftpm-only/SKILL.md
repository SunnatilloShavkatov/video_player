---
name: swiftpm-only
description: >-
  Remove CocoaPods dependencies/artifacts and maintain pure Swift Package Manager (SwiftPM)
  configuration for iOS and macOS. Use when auditing pods leftovers, updating Package.swift
  targets or deployment minimums, or checking CI, docs, and ignore files for SwiftPM parity.
---

# SwiftPM-Only (No CocoaPods) Workflow

This plugin uses **Swift Package Manager only** across iOS (`15.0+`) and macOS (`11.0+`). CocoaPods
(`*.podspec`, `Podfile`, `Podfile.lock`, `Pods/`, `.symlinks`, `pod install`) is dropped completely
— never add, restore, or suggest it in code, scripts, CI, or docs.

## 1. Audit & Remove CocoaPods Leftovers

Check the repo and example app for stale CocoaPods files or instructions:

```bash
find . -maxdepth 4 \( -name "*.podspec" -o -name "Podfile*" -o -name "Pods" \) -not -path "./.git/*"
```

- Remove any plugin `.podspec` or example CocoaPods wiring if accidentally re-introduced (note:
  `example/macos/Podfile*` may be listed in `.gitignore` only to ignore Flutter tool regeneration).
- Grep docs, CI (`.github/workflows/`), and scripts for stale pod commands (`pod `, `podspec`,
  `ios/Classes`, `macos/Classes`) and replace with SwiftPM instructions (`darwin/video_player/Package.swift`).

## 2. Verify `Package.swift` & Targets

Inspect `darwin/video_player/Package.swift` and `pubspec.yaml`:
- `pubspec.yaml`: both `ios:` and `macos:` set `sharedDarwinSource: true`.
- `Package.swift`:
  - `platforms`: `.iOS("15.0")`, `.macOS("11.0")`.
  - Target `video_player_c` at `Sources/video_player_c` (`publicHeadersPath: "include"`, `headerSearchPath(".")` for private `video_player_api.h` + `video_player_darwin.m`).
  - Target `video_player` depends on `"video_player_c"`, `FlutterFramework`, and `SnapKit` conditioned on `.when(platforms: [.iOS])`, with `path: "Sources/video_player"` and resources (`Assets`, `PrivacyInfo.xcprivacy`).
- Every Swift file under `iOS/` starts with `#if os(iOS)`, every file under `macOS/` starts with `#if os(macOS)`, and `Common/` has zero top-level `UIKit`/`AppKit`/`Cocoa`/`SnapKit`/`Flutter` imports.

## 3. Keep Typecheck, Ignores & Docs Synced

- If `.iOS(...)` or `.macOS(...)` minimum versions change in `Package.swift`, update `.claude/skills/darwin-typecheck/scripts/typecheck.sh` `-target` triples to match (`arm64-apple-ios15.0-simulator`, `arm64-apple-macos11.0`).
- Ensure `.gitignore` / `.pubignore` ignore `/darwin/video_player/.swiftpm/`, `Package.resolved`, and `**/xcuserdata/`.

## 4. Verify

```bash
bash .claude/skills/darwin-typecheck/scripts/typecheck.sh
bash darwin/video_player/Tests/run-tests.sh
flutter analyze
```
