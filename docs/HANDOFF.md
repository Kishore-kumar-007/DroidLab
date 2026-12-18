# DroidLab Agent Handoff

Concise coordination state for **Antigravity** (primary refinement agent), **Codex** (architectural/security escalation), and **OpenCode**. Read `AGENTS.md`, `DROIDLAB_MASTER_CONTEXT.md`, [ANTIGRAVITY_HANDOFF.md](ANTIGRAVITY_HANDOFF.md), [FINAL_QA_REPORT.md](FINAL_QA_REPORT.md), and recent entries in [PROGRESS.md](PROGRESS.md) before making changes.

## 1. Current Integrated Checkpoint

- **Integrated source baseline:** `v0.7.1-alpha` (`ef42c1fcfe81cf04c63dbd7769ae9100fe082b81`, QA/release docs at `17871fe`), published source-only on `main` and `develop`.
- **Previous verified refinement checkpoint:** `v0.7.2-alpha` (`versionCode 13`, `0df3bf6`) on `antigravity/refinement` (primary handset `RMX3853` physical checks complete; kept local pending owner push approval).
- **Active security & reliability hardening prerelease:** `v0.8.3-alpha` (`versionCode 17`) on `fix/audit-hardening` (code checkpoint `694c694` + QA/release documentation checkpoint) in `DroidLab-AG`: revalidated all 40 OpenCode audit findings ([AUDIT_HARDENING.md](AUDIT_HARDENING.md)), hardened NotiFlow, ArchLink, FocusOS, AudioScope, FileLab, SystemLab, Core UI/theme lifecycle; clean offline build/tests (`165/165` debug & release across `28` suites), lint (`0` errors, `44` warnings), FileLab native JNI (`21/21`), and fixtures (`6/6`) pass; physical verification passed on `RMX3853` (Android 16 in-place upgrade) and `vivo V2029` (Android 12 clean install) alongside owner-verified `ArchLink` and `AudioScope` testing ([DUAL_DEVICE_QA.md](DUAL_DEVICE_QA.md); `M AGENTS.md` stays excluded/uncommitted).
- **Previous committed feature branches (pushed to `origin`):** `feature/module-navigation` (`v0.8.2-alpha` `16`, `dce8112`), `feature/notiflow-intelligence` (`v0.8.1-alpha` `15`, `0d651f5`), `feature/design-system` (`v0.8.0-alpha` `14`, `3ff8c73`); local `antigravity/refinement` (`0df3bf6`, `v0.7.2-alpha`).
- **Published GitHub prerelease APK:** `v0.8.3-alpha` (`versionCode 17`, tag `v0.8.3-alpha`, non-debuggable `DroidLab-v0.8.3-alpha.apk`: `21,961,754` bytes, SHA-256 `84820c1a71e31dccdd8726e0b119d16430fcbc8e585ee27292a6f21d5c2c4919` + `.apk.sha256` + Corresponding Source tarball). `RMX2156` (Android 11) battery/heat & Play Protect checks remain `BLOCKED` due to device unavailability ([PLAY_PROTECT.md](PLAY_PROTECT.md)).
- **App identity:** `com.nammagamingtamil.droidlab` · `versionName "0.8.3-alpha"` · `versionCode 17` · `minSdk 29` · `compileSdk / targetSdk 34`.
- **Signing identity:** Transitional public signer SHA-256 `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2` (`.local/android/debug.keystore`, distinct from `~/.android/debug.keystore`; `dumpsys package` displays `d30be4ca`, which equals Java `Arrays.hashCode(certDER)` `0xd30be4ca` of that exact certificate). Default `release` builds are unsigned; use `-PdroidlabTransitionalSigning=true` only for owner-approved compatibility builds ([RELEASE_SIGNING.md](RELEASE_SIGNING.md)).

## 2. Active Branches and Worktrees

| Worktree | Branch | Base / HEAD | Role and state |
| --- | --- | --- | --- |
| Antigravity worktree (`DroidLab-AG`) | `fix/audit-hardening` | `v0.8.2-alpha` (`dce8112`) → `v0.8.3-alpha` (`17`) | **Published GitHub prerelease (`v0.8.3-alpha`):** Stages 0–D + dual-device QA (`RMX3853` Android 16 + `V2029` Android 12) + owner-verified ArchLink/AudioScope checks complete; tagged `v0.8.3-alpha`. |
| Antigravity worktree (`DroidLab-AG`) | `feature/module-navigation` | `v0.8.1-alpha` (`0d651f5`) → `dce8112` | Verified `v0.8.2-alpha` (`16`) `LabModuleTabBar` & NotiFlow `9/9` preset checkpoint (pushed to `origin`). |
| Antigravity worktree (`DroidLab-AG`) | `feature/notiflow-intelligence` | `v0.8.0-alpha` (`3ff8c73`) → `0d651f5` | Verified `v0.8.1-alpha` (`15`) NotiFlow adaptive intelligence & nested rules checkpoint. |
| Antigravity worktree (`DroidLab-AG`) | `feature/design-system` | `v0.7.2-alpha` (`0df3bf6`) → `3ff8c73` | Accepted `v0.8.0-alpha` (`14`) design-system checkpoint verified offline and on `RMX3853`. |
| Antigravity worktree (`DroidLab-AG`) | `antigravity/refinement` | Local `v0.7.2-alpha` checkpoint (`0df3bf6`, on `17871fe`) | Local `v0.7.2-alpha` reliability/power baseline verified on `RMX3853` (unpushed). |
| Primary checkout (`Project DroidLab`) | `feature/systemlab` | `17871fe` + local docs edits | **Codex checkout (DO NOT MODIFY):** retained untouched; holds `.local/gradle/caches` read-only source. |

- `main` and `develop` are aligned at `17871fe` (with `chore/ag-tooling` `95a83fa` integrated).

## 3. Implemented Modules

| Module | Status | Notes |
| --- | --- | --- |
| Foundation | Implemented (`0.1.0-alpha`) | Dashboard, `LabShell` navigation, profiles (`Normal`, `Exam`, `Coding`, `Sleep`), module visibility, Material 3 themes. |
| NotiFlow | Enhanced (`0.8.1-alpha`) | Protected listener, Room v3 (`2 -> 3` migrated) history/rules, nested `AND`/`OR`/`NOT` rules, disabled `Personal Smart Filter` preset, full rule-set simulation with explanations, DataStore + topic lists, offline adaptive Category/Interest learner. |
| FocusOS | Implemented (`0.3.0-alpha`) | Timed/Pomodoro sessions, elapsed-realtime recovery, profile override, Usage Access queries, limits, session-owned DND. |
| FileLab & APK Lens | Implemented (`0.4.0` / `0.4.1-alpha`) | Scoped SAF explorer, ZIP create/extract, native `libarchive 3.8.11` RAR4/RAR5/TAR/TAR.GZ, APK inspection/export, SHA-256. |
| AudioScope | Checkpoint (`0.5.1-alpha`) | `connectedDevice` foreground service RFCOMM control for paired realme Buds Air 7 (adapted from QuickBuds v6.5.1). |
| ArchLink | Integrated (`0.6.2-alpha`) | KDE Connect v8 LAN/DNS-SD discovery, mutual TLS pins, ping, text/URL/bidirectional file share (`ArchShareActivity`), MPRIS, desktop system volume. |
| SystemLab | Integrated (`0.7.0-alpha` / `0.7.1-alpha`) | Device info, visible-screen live monitor, bounded user-initiated DNS/TCP/ICMP + `/24` calculator, privacy-redacted local report. |
| DroidEngine | Adaptive Foundation (`0.8.1-alpha`) | Reusable `core/engine/AdaptiveClassifier` + bounded offline NotiFlow Category/Interest learner, alongside FocusOS effective-profile supply for NotiFlow rule evaluation; cross-module trigger/action automation remains deferred. |

## 4. Known Issues and Prioritized Backlog

See [REFINEMENT_BACKLOG.md](REFINEMENT_BACKLOG.md) for full `P0`–`P3` and `Deferred` classification separating confirmed defects from unverified QA matrix entries:

- **Distribution / Security gates:** Secondary affected-device Play Protect Enhanced Fraud Protection block ([PLAY_PROTECT.md](PLAY_PROTECT.md)), `ArchShareActivity` caller URI provenance review (beyond rejecting `${applicationId}*` and requiring `FLAG_GRANT_READ_URI_PERMISSION`) + malformed `Parcelable` runtime fuzzing, and production release key migration ([RELEASE_SIGNING.md](RELEASE_SIGNING.md)).
- **Blocked / Hardware-dependent items:** Android 11 (`RMX2156`) battery-drain/overheating reproduction remains `BLOCKED` (device unavailable; note 556 MB available storage is a potential confounding factor, not a confirmed root cause). Connected `realme Buds Air7` A2DP playback switching/disconnect verification and live third-party `FLAG_ONE_SHOT` notification consumption remain open pending physical earbuds/app fixtures.
- **Confirmed open functional defect:** ArchLink initial discovery contention when stock KDE Connect Android (`org.kde.kdeconnect_tp`) holds UDP/TCP `1716` (mitigated via UDP/mDNS/manual IPv4 discovery after refresh; shared trust survived upgrade).
- **Next milestone readiness:** `v0.8.2-alpha` (`16`) Shared Module Navigation passed clean offline verification (`148/148` unit tests, `0` lint errors) and `RMX3853` upgrade/6-module checks (before/after screenshots, `Cyber Neon`/`Frosted Glass`/`AMOLED Minimal`/`Material Expressive` Light & Dark, landscape `FocusOS`, `2.0x` `SystemLab`, Room `2 -> 3` & data preservation, zero service churn, zero crashes). `P2-3`/`P2-4`/`P3-1` remain open for TalkBack audio traversal and remaining module interior layouts (`FocusOS`, `FileLab`, `AudioScope`, `ArchLink`, `SystemLab`).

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
