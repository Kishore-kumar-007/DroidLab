# DroidLab Agent Handoff

**Accepted FileLab 2.0** — v0.8.6-alpha (20), feature/filelab-2 from c63658b. Owner accepted the browser reset. Source integration only. No APK release.


Concise coordination state for **Antigravity** (primary refinement agent), **Codex** (architectural/security escalation), and **OpenCode**. Read `AGENTS.md`, `DROIDLAB_MASTER_CONTEXT.md`, [ANTIGRAVITY_HANDOFF.md](ANTIGRAVITY_HANDOFF.md), [FINAL_QA_REPORT.md](FINAL_QA_REPORT.md), and recent entries in [PROGRESS.md](PROGRESS.md) before making changes.

## 1. Current Integrated Checkpoint

- **Integrated source baseline:** `v0.7.1-alpha` (`ef42c1fcfe81cf04c63dbd7769ae9100fe082b81`, QA/release docs at `17871fe`), published source-only on `main` and `develop`.
- **Previous verified refinement checkpoint:** `v0.7.2-alpha` (`versionCode 13`, `0df3bf6`) on `antigravity/refinement` (primary handset `RMX3853` physical checks complete; kept local pending owner push approval).
- **Active FocusOS 2.0 checkpoint (handed off to Codex):** `v0.8.4-alpha` (`versionCode 18`) on `feature/focusos-2` (`d9d23ac`, pushed to `origin` alongside Codex handoff docs; branched from `v0.8.3-alpha` tag `fef7ea2`) in `DroidLab-AG`: FocusOS visual/timer/Insights overhaul (`FocusDial`, 3 modes Pomodoro/Deep Focus/Flow with break budget, colored task labels & custom presets, pure Compose Insights charts/12-week heatmap/searchable history across `Focus`/`Insights`/`Limits`/`Profiles` tabs); clean offline build/tests (`171/171` per variant across `29` suites), lint (`0` errors, `52` warnings), FileLab native JNI (`21/21`), and fixtures (`6/6`) pass; live `RMX3853` `v18` UI/gesture verification complete (see [CODEX_HANDOFF.md](CODEX_HANDOFF.md) for full details and second same-`versionCode` ADB install `INSTALL_FAILED_VERIFICATION_FAILURE` note). Next milestone **`feature/filelab-2`** prepared in `/home/nammagamingtamil/DroidLab-Codex`.
- **Previous committed security hardening prerelease (pushed to `origin`):** `fix/audit-hardening` (`v0.8.3-alpha` `17`, `fef7ea2`, tag `v0.8.3-alpha`).
- **Previous committed feature branches (pushed to `origin`):** `feature/module-navigation` (`v0.8.2-alpha` `16`, `dce8112`), `feature/notiflow-intelligence` (`v0.8.1-alpha` `15`, `0d651f5`), `feature/design-system` (`v0.8.0-alpha` `14`, `3ff8c73`); local `antigravity/refinement` (`0df3bf6`, `v0.7.2-alpha`).
- **Published GitHub prerelease APK:** `v0.8.3-alpha` (`versionCode 17`, tag `v0.8.3-alpha`, non-debuggable `DroidLab-v0.8.3-alpha.apk`). Local `v0.8.4-alpha` APKs (`app-release.apk`: `22,176,306` bytes, SHA-256 `9716b6920b71fa5bde7effec606eb0f341de1b9ec20fa7fb8822f2a21fcb30b2`; `app-debug.apk`: `28,698,528` bytes, SHA-256 `e56b85b4fd0a2eb2e8ae4831f5fd4800c8f74b95f9da56fc45396640ad485c1b`) reflect verified initial `RMX3853` `v18` handset QA + two post-QA UI fixes (`fo_dial_desc_elapsed` and Pomodoro idle round preview); re-installing same `versionCode 18` over ADB returned `INSTALL_FAILED_VERIFICATION_FAILURE` (un-reinstalled on device pending owner-assisted update or commit/push approval).
- **App identity:** `com.nammagamingtamil.droidlab` · `versionName "0.8.4-alpha"` · `versionCode 18` · `minSdk 29` · `compileSdk / targetSdk 34`.
- **Signing identity:** Transitional public signer SHA-256 `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2` (`.local/android/debug.keystore`, distinct from `~/.android/debug.keystore`; `dumpsys package` displays `d30be4ca`, which equals Java `Arrays.hashCode(certDER)` `0xd30be4ca` of that exact certificate). Default `release` builds are unsigned; use `-PdroidlabTransitionalSigning=true` only for owner-approved compatibility builds ([RELEASE_SIGNING.md](RELEASE_SIGNING.md)).

## 2. Active Branches and Worktrees

| Worktree | Branch | Base / HEAD | Role and state |
| --- | --- | --- | --- |
| Codex worktree (`DroidLab-Codex`) | `feature/filelab-2` | `feature/focusos-2` | **Ready for Codex FileLab 2.0:** Seeded via `bootstrap-worktree.sh`; isolated `.local/` & signing cert; see [CODEX_HANDOFF.md](CODEX_HANDOFF.md). |
| Antigravity worktree (`DroidLab-AG`) | `feature/focusos-2` | `v0.8.3-alpha` (`fef7ea2`) → `d9d23ac` (`18`) | **Accepted FocusOS 2.0 checkpoint (pushed to `origin`):** `171/171` unit tests per variant, `0` lint errors, `21/21` JNI, `6/6` fixtures, initial `RMX3853` QA complete. |
| Antigravity worktree (`DroidLab-AG`) | `fix/audit-hardening` | `v0.8.2-alpha` (`dce8112`) → `fef7ea2` (`v0.8.3-alpha`) | **Published GitHub prerelease (`v0.8.3-alpha`):** Stages 0–D + dual-device QA + owner-verified ArchLink/AudioScope; tagged `v0.8.3-alpha`. |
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
