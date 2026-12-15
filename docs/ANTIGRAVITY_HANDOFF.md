# Antigravity handoff

## Baseline and publication

- Application source baseline `ef42c1fcfe81cf04c63dbd7769ae9100fe082b81` builds DroidLab v0.7.1-alpha (12). GitHub `main` and `develop` contain the integrated source and QA documentation. See [Final QA](FINAL_QA_REPORT.md) for exact artifact and test status.
- The primary checkout is `~/Project DroidLab`. The isolated `~/DroidLab-AG` worktree was listed on `chore/ag-tooling` at `95a83fa`. Check its live branch and status before doing any work there.
- The owner approved Option B. GitHub carries the source checkpoint. The [v0.6.2-alpha prerelease](https://github.com/Kishore-kumar-007/DroidLab/releases/tag/v0.6.2-alpha) remains the latest downloadable APK. The v0.7.1-alpha APK and its release assets are retained locally pending [affected-device Play Protect verification](PLAY_PROTECT.md).

## Move the baseline into the isolated worktree

In DroidLab-AG, inspect its status before switching. If the worktree has changes, coordinate with its owner and preserve them first. From the clean worktree:

```sh
cd "$HOME/DroidLab-AG"
git status --short --branch
git worktree list
git fetch origin develop
git switch -c antigravity/refinement origin/develop
git rev-parse HEAD
```

The expected baseline is the source-publication commit on `origin/develop`. Inspect `git log --oneline HEAD..chore/ag-tooling` for tooling changes that are still missing. Keep the tooling branch and primary checkout intact. If the isolated cache needs seeding, run `sh scripts/bootstrap-worktree.sh` and follow the project build skill for private caches and signing compatibility.

## Build and verify

Use JDK 17, Gradle wrapper 8.9, Android SDK/Build Tools 34, NDK 27.1.12297006, CMake 3.30.5 and the hash-pinned libarchive 3.8.11 source.

```sh
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export GRADLE_USER_HOME="$PWD/.local/gradle"
export ANDROID_USER_HOME="$PWD/.local/android"
./gradlew --offline clean :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease --console=plain
python3 scripts/verify-filelab-fixtures.py
bash scripts/test-filelab-native.sh
```

Use the transitional signing flag only for an approved in-place compatibility check. Verify the APK package, version and certificate against the installed APK before `adb install -r`. Keep the existing identity and production key plan in [Release signing](RELEASE_SIGNING.md). Never remove app data for routine QA.

## Architecture to preserve

| Area | Current capability and boundary |
| --- | --- |
| Foundation | Material 3 shell and stable module registry, navigation, DataStore theme, visibility and profile preferences. Preserve preference keys and route identity. |
| [NotiFlow](NOTIFLOW.md) | Protected Android listener, serialized capture/rule pipeline, Room migrations and opt-in shade actions. Preserve sensitive protections, metadata-only capture and exclusions. |
| [FocusOS](FOCUSOS.md) | Elapsed-realtime sessions, persisted history, Usage Access and session-owned DND/profile overrides. Preserve restoration and manual override ownership. |
| [FileLab](FILELAB.md) | SAF, streaming archives/checksums and scoped APK inspection/export. Preserve decoder limits, safe extraction and URI grants. |
| [AudioScope](AUDIOSCOPE.md) | Device-confirmed Air 7 controls, independent batteries and foreground RFCOMM connection separate from media routing. Preserve session ownership outside the UI and report unknown codec/battery state honestly. |
| [ArchLink](ARCHLINK.md) | KDE Connect local discovery, explicit pairing and TLS pins, streaming files and distinct desktop system/player volumes. Preserve the identity, pins, authenticated payloads and foreground-service lifetime. |
| [SystemLab](SYSTEMLAB.md) | Android device measurements, visible-screen sampling and owner-started bounded network diagnostics. Keep defaults redacted and distinguish unavailable readings. |

Keep one app module, existing packages, unidirectional state and Compose state observation. Respect privacy and storage boundaries in [SECURITY](../SECURITY.md) and [PRIVACY](../PRIVACY.md). Preserve GPL and upstream notices.

## Refinement and escalation

1. Reproduce release blockers with the same signed artifact and resume the pending [Final QA](FINAL_QA_REPORT.md) checks. Confirm hardware and exact settings before reversible tests. Use synthetic data.
2. Validate common flows, contrast, screen-reader labels, focus order, touch targets and large-text layouts. Iterate against the existing navigation and feature responsibilities.
3. Profile measured hot paths and lifecycle behavior before changing scheduling, I/O or background services. Record measurements and compare before/after with the same workload.
4. Escalate a major issue to Codex with branch and commit, artifact hash, isolated reproduction, expected and observed behavior, sanitized evidence, architecture touched and a minimal failing test when practical. Hold cross-module state or data migrations for review first.

Use `droidlab-build` for the pinned environment, `droidlab-adb-testing` for owner-authorized device tests, `droidlab-regression` for module invariants, `droidlab-ui-ux` for accessible UI changes, `droidlab-release` for signing and Corresponding Source, and `droidlab-agent-handoff` for checkpoint updates. Use systematic debugging for reproductions and verification before claiming completion.
