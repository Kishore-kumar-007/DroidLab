# DroidLab Agent Handoff

Concise coordination state for **Antigravity** (primary refinement agent), **Codex** (architectural/security escalation), and **OpenCode**. Read `AGENTS.md`, `DROIDLAB_MASTER_CONTEXT.md`, [ANTIGRAVITY_HANDOFF.md](ANTIGRAVITY_HANDOFF.md), [FINAL_QA_REPORT.md](FINAL_QA_REPORT.md), and recent entries in [PROGRESS.md](PROGRESS.md) before making changes.

## 1. Current Integrated Checkpoint

- **Integrated source baseline:** `v0.7.1-alpha` (`ef42c1fcfe81cf04c63dbd7769ae9100fe082b81`, QA/release docs at `17871fe`), published source-only on `main` and `develop`.
- **Active refinement candidate:** `v0.7.2-alpha` (`versionCode 13`) committed locally on `antigravity/refinement` (primary handset `RMX3853` physical checks complete; ready for design-system milestone / Phase C, kept local pending owner push approval).
- **Latest downloadable APK prerelease:** `v0.6.2-alpha` (`82fa65b`). Verified `v0.7.2-alpha` release APK (`21,233,650` bytes, SHA-256 `b165f1a387d943cd5b873014fc0f16f147686926746ade3cfad36d7f9927be94` + local `.sha256`) and earlier `v0.7.1-alpha` artifacts stay local pending affected-device Play Protect verification ([PLAY_PROTECT.md](PLAY_PROTECT.md)).
- **App identity:** `com.nammagamingtamil.droidlab` · `versionName "0.7.2-alpha"` · `versionCode 13` · `minSdk 29` · `compileSdk / targetSdk 34`.
- **Signing identity:** Transitional public signer SHA-256 `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2` (`.local/android/debug.keystore`, distinct from `~/.android/debug.keystore`). Default `release` builds are unsigned; use `-PdroidlabTransitionalSigning=true` only for owner-approved compatibility builds ([RELEASE_SIGNING.md](RELEASE_SIGNING.md)).

## 2. Active Branches and Worktrees

| Worktree | Branch | Base / HEAD | Role and state |
| --- | --- | --- | --- |
| Antigravity worktree (`DroidLab-AG`) | `antigravity/refinement` | Local `v0.7.2-alpha` checkpoint (on `17871fe`) | **Active refinement worktree:** `v0.7.2-alpha` reliability/power fixes verified on `RMX3853`; ready for design-system milestone (unpushed). |
| Primary checkout (`Project DroidLab`) | `feature/systemlab` | `17871fe` + local docs edits | **Codex checkout (DO NOT MODIFY):** retained untouched; holds `.local/gradle/caches` read-only source. |

- `main` and `develop` are aligned at `17871fe` (with `chore/ag-tooling` `95a83fa` integrated).

## 3. Implemented Modules

| Module | Status | Notes |
| --- | --- | --- |
| Foundation | Implemented (`0.1.0-alpha`) | Dashboard, `LabShell` navigation, profiles (`Normal`, `Exam`, `Coding`, `Sleep`), module visibility, Material 3 themes. |
| NotiFlow | Implemented (`0.2.0` / `0.3.0-alpha`) | Protected listener, Room v2 history/rules, DataStore settings, simulation, insights, Activity launch fallback. |
| FocusOS | Implemented (`0.3.0-alpha`) | Timed/Pomodoro sessions, elapsed-realtime recovery, profile override, Usage Access queries, limits, session-owned DND. |
| FileLab & APK Lens | Implemented (`0.4.0` / `0.4.1-alpha`) | Scoped SAF explorer, ZIP create/extract, native `libarchive 3.8.11` RAR4/RAR5/TAR/TAR.GZ, APK inspection/export, SHA-256. |
| AudioScope | Checkpoint (`0.5.1-alpha`) | `connectedDevice` foreground service RFCOMM control for paired realme Buds Air 7 (adapted from QuickBuds v6.5.1). |
| ArchLink | Integrated (`0.6.2-alpha`) | KDE Connect v8 LAN/DNS-SD discovery, mutual TLS pins, ping, text/URL/bidirectional file share (`ArchShareActivity`), MPRIS, desktop system volume. |
| SystemLab | Integrated (`0.7.0-alpha` / `0.7.1-alpha`) | Device info, visible-screen live monitor, bounded user-initiated DNS/TCP/ICMP + `/24` calculator, privacy-redacted local report. |
| DroidEngine | Partial | Focus sessions supply a temporary profile for NotiFlow rule evaluation; broader automation remains deferred. |

## 4. Known Issues and Prioritized Backlog

See [REFINEMENT_BACKLOG.md](REFINEMENT_BACKLOG.md) for full `P0`–`P3` and `Deferred` classification separating confirmed defects from unverified QA matrix entries:

- **Distribution / Security gates:** Secondary affected-device Play Protect Enhanced Fraud Protection block ([PLAY_PROTECT.md](PLAY_PROTECT.md)), `ArchShareActivity` caller URI provenance review (beyond rejecting `${applicationId}*` and requiring `FLAG_GRANT_READ_URI_PERMISSION`) + malformed `Parcelable` runtime fuzzing, and production release key migration ([RELEASE_SIGNING.md](RELEASE_SIGNING.md)).
- **Blocked / Hardware-dependent items:** Android 11 (`RMX2156`) battery-drain/overheating reproduction remains `BLOCKED` (device unavailable; note 556 MB available storage is a potential confounding factor, not a confirmed root cause). Connected `realme Buds Air7` A2DP playback switching/disconnect verification and live third-party `FLAG_ONE_SHOT` notification consumption remain open pending physical earbuds/app fixtures.
- **Confirmed open functional defect:** ArchLink initial discovery contention when stock KDE Connect Android (`org.kde.kdeconnect_tp`) holds UDP/TCP `1716` (mitigated via UDP/mDNS/manual IPv4 discovery after refresh; shared trust survived upgrade).
- **Next milestone readiness:** Ready for the UI/UX design-system & accessibility milestone (Phase C: `P2-3`, `P2-4`, `P3-1` in [REFINEMENT_BACKLOG.md](REFINEMENT_BACKLOG.md)), leaving remaining QA stress checks noted in [FINAL_QA_REPORT.md](FINAL_QA_REPORT.md).

## 5. Build and Test Commands

In `DroidLab-AG`, never point writable `GRADLE_USER_HOME` or `ANDROID_USER_HOME` at the primary checkout's `.local/` directory. Ensure `.local/` is seeded (`sh scripts/bootstrap-worktree.sh`) and run:

```sh
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME="$HOME/Android/Sdk"
export GRADLE_USER_HOME="$PWD/.local/gradle"
export GRADLE_RO_DEP_CACHE="/path/to/primary-checkout/.local/gradle/caches"
export ANDROID_USER_HOME="$PWD/.local/android"

sh scripts/prepare-filelab-native.sh
./gradlew --offline -PdroidlabTransitionalSigning=true clean :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease --console=plain
bash scripts/test-filelab-native.sh
python3 scripts/verify-filelab-fixtures.py
```

## 6. Relevant Skills

- **Workspace (`.agents/skills/`):** `droidlab-build`, `droidlab-adb-testing`, `droidlab-regression`, `droidlab-ui-ux`, `droidlab-agent-handoff`, `droidlab-release`.
- **Workspace discovery note:** Open the IDE/session directly in `DroidLab-AG` so Antigravity's active workspace root and automatic `<skills>` injection resolve to `DroidLab-AG/.agents/skills/` rather than `Project DroidLab/.agents/skills/`.
- **Global (`~/.agents/skills/`):** `using-superpowers`, `using-git-worktrees`, `test-driven-development`, `systematic-debugging`, `verification-before-completion`, `finishing-a-development-branch`, `git-commit`, `code-mentor`, `writing-plans`, `executing-plans`, `requesting-code-review`, `receiving-code-review`.

## 7. Rules for Switching Between Antigravity, Codex, and OpenCode

1. **Role separation:** Antigravity owns refinement (bug fixes, UI/UX, design consistency, accessibility, performance, regression testing, maintenance); Codex is reserved for major architectural problems, complex security issues, and substantial new features; OpenCode assists as directed by the owner.
2. **Worktree isolation:** Never switch, reset, clean, or edit another agent's checkout (`Project DroidLab` vs `DroidLab-AG`).
3. **Cache & signing safety:** Keep `.local/`, `*.keystore`, APKs, databases, credentials, and device serials out of Git. Never install an APK signed with a mismatched certificate.
4. **Approval gates (`AGENTS.md`):** Do not run `sudo`, install system packages, download external artifacts, install APKs onto the phone, commit, or push to GitHub without explicit owner approval.
5. **Handoff discipline:** Update `docs/PROGRESS.md` and `docs/HANDOFF.md` / `docs/REFINEMENT_BACKLOG.md` before ending a session.
