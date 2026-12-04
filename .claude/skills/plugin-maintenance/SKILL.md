---
name: plugin-maintenance
description: >-
  Apply and verify cross-plugin engineering standards after architectural or tooling changes:
  Android HCPP (EnableHcpp), minimum platform/SDK bumps, IDE ignore hygiene, shared Claude/Antigravity
  skills alignment, and full markdown documentation synchronization.
---

# Plugin Maintenance & Sync Workflow

Use this skill when updating cross-cutting plugin configuration, platform minimums, ignores, or
documentation so all layers, docs, and agent configs stay aligned.

## 1. Android HCPP (Hybrid Composition++)

- `lib/src/embedded/video_player_view.dart` renders `AndroidView` backed on native Android by
  Media3 `PlayerView` (`SurfaceView`) in `android/.../embedded/VideoPlayerView.kt`.
- Example/consumer apps opt in via `AndroidManifest.xml`:
  ```xml
  <meta-data android:name="io.flutter.embedding.android.EnableHcpp" android:value="true" />
  ```
- Keep HCPP setup accurately documented in `README.md`, `CONTRIBUTING.md`, `MAINTENANCE.md`,
  `INSTRUCTIONS.md`, `RELEASE_READINESS.md`, `AGENTS.md`, and `example/README.md`.

## 2. Minimum Platform & SDK Floors

Keep SDK/OS minimums consistent everywhere:
- **Dart / Flutter (`pubspec.yaml`):** `sdk`, `flutter` → sync in `README.md`, `CONTRIBUTING.md`, `MAINTENANCE.md`, `INSTRUCTIONS.md`.
- **Android (`android/build.gradle.kts`):** `minSdk` (`26`), `compileSdk` (`37`), Media3 version → sync in `android-typecheck/scripts/typecheck.sh` & docs.
- **Darwin (`darwin/video_player/Package.swift`):** `.iOS("15.0")`, `.macOS("11.0")` → sync in `.claude/skills/darwin-typecheck/scripts/typecheck.sh` (`-target`), dartdocs (`lib/src/fullscreen/video_player.dart`), and docs (`README.md`, `MAINTENANCE.md`, `INSTRUCTIONS.md`).

Grep before finishing to ensure no stale floor remains (excluding historical `CHANGELOG.md` entries).

## 3. IDE, Xcode & SwiftPM Ignore Hygiene

Keep `.gitignore`, `.pubignore`, and `.ignore` synchronized:
- IDEs/editors: `.idea/`, `.kotlin/`, `.vscode/`, `.cursor/`, `.windsurf/`, `.zed/`, `.fleet/`, `.idx/`, `*.code-workspace`, `*.sublime-project`, `*.sublime-workspace`.
- Xcode/SwiftPM: `**/xcuserdata/`, `*.xcuserstate`, `*.xcscmblueprint`, `/darwin/video_player/.swiftpm/`, `Package.resolved`.
- Verify with `git check-ignore -v <path>` and `git status`.

## 4. Shared Claude Code & Antigravity Config

- Canonical project skills live in `.claude/skills/<name>/SKILL.md` and are exposed to Antigravity via `.agents/skills.json` (`entries: [{ "path": ".claude/skills" }]`).
- Canonical shared rules live in `AGENTS.md` (imported by `CLAUDE.md` and read directly by Antigravity).
- Commands inside skills must follow both agents' guards: use `flutter test -r failures-only` (never raw `flutter test`), and never run `flutter build`, `flutter run`, `xcodebuild`, or Gradle without user consent.

## 5. Documentation Sync Checklist

When architecture changes (e.g., FFI/JNI, plain `VideoPlayerPlatform`, HCPP, SwiftPM-only), audit all
root and example `.md` files:
`README.md`, `AGENTS.md`, `CLAUDE.md`, `CONTRIBUTING.md`, `MAINTENANCE.md`, `INSTRUCTIONS.md`,
`RELEASE_READINESS.md`, `DOCUMENTATION_IMPROVEMENTS.md`, `API_CLARIFICATION.md`, `example/README.md`, `CHANGELOG.md`.

## 6. Verify

```bash
flutter analyze
flutter test -r failures-only
bash .claude/skills/darwin-typecheck/scripts/typecheck.sh
bash .claude/skills/android-typecheck/scripts/typecheck.sh
bash darwin/video_player/Tests/run-tests.sh
```
