---
name: release-bump
description: >-
  Prepare a video_player release by synchronizing the version across package, Android, changelog,
  and agent/maintenance docs, turning Unreleased into a dated release. Use when the user asks to
  bump the version, cut a release, or prepare X.Y.Z. Stops before git commit, tag, or publish.
---

# Release bump

The package version lives in three canonical build/release files (Darwin is SwiftPM only; there is no `.podspec`) plus versioned docs:

| File | What to update | Required |
|---|---|---|
| `pubspec.yaml` | `version: X.Y.Z` | Always |
| `android/build.gradle.kts` | `version = "X.Y.Z"` | Always |
| `CHANGELOG.md` | `## [X.Y.Z] - YYYY-MM-DD` (replaces `## [Unreleased]`) | Always |
| `CLAUDE.md` | `Current Version: X.Y.Z` | Always if present |
| `MAINTENANCE.md` | `Current Plugin Version` / release history | If present |
| `RELEASE_READINESS.md` | Release version header / status | If present |

## Steps

1. Ask for the target version if the user did not provide one (patch for fixes, minor for features; ask on **Breaking** changes).
2. Edit all matching files above using today's date (`YYYY-MM-DD`). Preserve historical `[X.Y.Z]` changelog entries below the new section.
3. Verify no stale previous version remains where current version is expected:
   ```bash
   grep -n "^version" pubspec.yaml android/build.gradle.kts; head -10 CHANGELOG.md
   grep -rn "<OLD_VERSION>" --exclude-dir=.git --exclude-dir=build --exclude-dir=.dart_tool --exclude=CHANGELOG.md .
   ```
4. Run fast verification checks (never run raw `flutter test`, `flutter build`, or Gradle without consent):
   ```bash
   flutter analyze
   flutter test -r failures-only
   bash .claude/skills/darwin-typecheck/scripts/typecheck.sh
   bash .claude/skills/android-typecheck/scripts/typecheck.sh
   bash darwin/video_player/Tests/run-tests.sh
   ```
5. **Stop.** Summarize the diff and checks. Never run `git commit`, `git tag`, `git push`, or `flutter pub publish` unless explicitly requested.
