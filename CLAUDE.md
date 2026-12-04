# CLAUDE.md - Video Player Plugin

@AGENTS.md

`AGENTS.md` (imported above) is the single source of truth for architecture, contracts,
folder layout and pitfalls — shared with other coding agents. Edit rules there, not here.
This file only adds Claude Code specifics.

- **Package:** `uz.plugin.video_player`
- **Current Version:** `3.11.0`
- **Repository:** `https://github.com/SunnatilloShavkatov/video_player`

## Claude Code specifics

- **Skills (shared with Antigravity via `.agents/skills.json`):** `native-feature`, `ffi-jni-bridge`,
  `darwin-typecheck`, `android-typecheck`, `dead-code-cleanup`, `swiftpm-only`, `plugin-maintenance`,
  and `release-bump` (see `~/.claude/skills/`).
- **No builds without asking:** don't run `flutter build`, `flutter run`, `xcodebuild`
  or Gradle. iOS/macOS are SPM only — CocoaPods is gone; never suggest `pod install` or a Podfile. `flutter test` and the darwin typecheck script are fine.
- **Hooks** (`.claude/settings.json`): `slow-cmd-guard` blocks builds and raw `flutter test`
  (use `-r failures-only`), `plugin-guard` checks file size / Darwin `#if os` / seconds contract
  after each edit, `token-report` logs each turn's cost; `/token-review` analyzes that log.
- **Moving Swift files:** use `git mv` so history follows; `Package.swift` picks up new
  paths under `Sources/video_player` automatically (SPM only, no podspec). Update the folder map in `AGENTS.md` in the same change.
