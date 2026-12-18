# Codex Handoff — DroidLab `v0.8.4-alpha` & FileLab 2.0 Next Milestone

> Prepared by Antigravity at the handoff of **FocusOS 2.0 (`v0.8.4-alpha`, `versionCode 18`)**.
> Workspace for Codex: **`/home/nammagamingtamil/DroidLab-Codex`** on branch **`feature/filelab-2`**.
> **Do not modify** `/home/nammagamingtamil/Project DroidLab` (older preserved Codex checkout) and keep pre-existing `AGENTS.md` edits excluded from unrelated feature commits unless explicitly requested.

---

## 1. Latest Verified Branch & Commit

- **Latest feature checkpoint:** Branch `feature/focusos-2`, code+QA commit `d9d23ac` (`d9d23acc6f7b592b821b297860d60d90317f4f0d`, `feat(focusos): introduce FocusOS 2.0 timer modes and productivity insights`), followed by this handoff documentation commit at `HEAD` on `feature/focusos-2` (pushed to `origin/feature/focusos-2`).
- **Base release tag:** Annotated tag `v0.8.3-alpha` (`968b919a3a44b653dd89cd2fd562c08ab7a2d873` -> `fef7ea2`) on `fix/audit-hardening`, published as GitHub prerelease https://github.com/Kishore-kumar-007/DroidLab/releases/tag/v0.8.3-alpha.
- **`main` & `develop`:** Still aligned at `17871fe` (`v0.7.1-alpha`). Do not merge/push to `main` or `develop` without explicit owner approval.

---

## 2. Current Architecture & Module Responsibilities

- **Application identity:** `com.nammagamingtamil.droidlab`, `versionName "0.8.4-alpha"`, `versionCode 18`, `minSdk 29`, `compileSdk / targetSdk 34`, single `:app` Gradle module.
- **Core packages (`app/src/main/java/com/nammagamingtamil/droidlab/`):**
  - `app/`: `DroidLabApp` / `LabApplication`, `MainActivity`, `LabViewModel`.
  - `core/designsystem/`: `Theme.kt` (4 themes: `MaterialExpressive`, `CyberNeon`, `FrostedGlass`, `AmoledMinimal` × Light/Dark/System + `VisualEffects` `Standard`/`Reduced`/`Minimal` + lifecycle animator-scale monitoring), `Typography.kt`, `LabIcons.kt`, `Components.kt` (`LabCard`, `LabStatusBadge`, `LabSegmentedSelector`, `LabPrimaryButton`, `LabSecondaryButton`, `LabInfoBanner`, etc.), `ModuleTabBar.kt` (`LabModuleTabBar`).
  - `core/navigation/`: `LabShell.kt` (responsive `NavigationBar` <600dp / `NavigationRail` >=600dp, module `TopAppBar` chrome, `BackHandler`).
  - `core/model/` & `core/preferences/`: `Registry.kt`, `ChoiceStore.kt` (`"foundation"` DataStore).
  - `core/engine/`: `AdaptiveClassifier.kt` (offline DroidEngine interface).
- **Feature modules (`feature/`):**
  - `home/` & `settings/`: Passive-first Dashboard, Automation overview, Theme/VisualEffects Settings with live preview.
  - `notiflow/`: `NotiListener` (event-driven expiry, zero background loop), `NotiRepository`, Room v3 (`NotiDatabase`), nested `AND`/`OR`/`NOT` rules & `Personal Smart Filter` preset, dry-run simulation, offline `NotiAdaptiveLearner` (`FileLearningStore`).
  - `focusos/` (**FocusOS 2.0**): Three timer modes (`Pomodoro`, `DeepFocus`, `Flow`), `FocusDial`, pure-Compose `FocusInsightsView` (`FocusStats`), `Limits` (`UsageAccess`), `Profiles` (colored labels, custom presets, session-owned priority DND, NotiFlow profile override).
  - `archlink/`: KDE Connect v8 LAN/DNS-SD discovery, mutual TLS pairing pins, ping, text/URL/bidirectional file share (`ArchShareActivity`, `cacheDir/archlink_send` staging <= 64 MiB), MPRIS, desktop volume, `ArchLinkService` (`connectedDevice` FGS, `Stop ArchLink` clean shutdown), unpaired flood budget, monotonic socket deadlines, orphaned `IS_PENDING` sweep.
  - `audioscope/`: `connectedDevice` RFCOMM control for paired realme Buds Air 7 (`QuickBuds v6.5.1` adaptation), owner-fenced `AudioSessionJobs`, non-blocking Android 13+ `POST_NOTIFICATIONS` rationale + `ON_RESUME` permission refresh.
  - `filelab/`: Scoped SAF explorer, Java ZIP tools, native `libarchive 3.8.11` RAR4/RAR5/TAR/TAR.GZ reader, `APK Lens` inspector/exporter, SHA-256 `Integrity` comparator (`LabModuleTabBar` tabs).
  - `systemlab/`: Device info, visible-screen monitor, owner-initiated DNS/TCP/ICMP + `/24` calculator, off-main-thread `SensorTest`, privacy-redacted diagnostic report.

---

## 3. Build Environment, Offline Gradle Cache & Signing Setup

Every isolated worktree (`/home/nammagamingtamil/DroidLab-Codex`) seeds gitignored local caches via:
```sh
sh scripts/bootstrap-worktree.sh "/home/nammagamingtamil/Project DroidLab"
```
Then export before running Gradle or native host tests:
```sh
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export ANDROID_HOME="$HOME/Android/Sdk"
export GRADLE_USER_HOME="$PWD/.local/gradle"
export GRADLE_RO_DEP_CACHE="/home/nammagamingtamil/Project DroidLab/.local/gradle/caches"
export ANDROID_USER_HOME="$PWD/.local/android"
```
- **Toolchain pins:** JDK `17`, Gradle Wrapper `8.9`, AGP `8.5.2`, Kotlin `1.9.24`, Compose Compiler `1.5.14`, Compose BOM `2024.06.00`, Android NDK `27.1.12297006`, CMake `3.30.5`, `libarchive 3.8.11` (`a3dc0872b1b39da34dc18ef1b944f0f11ffd37425d70ae04be679279f1cf43d2`).
- **Signing:** Release builds are unsigned by default; pass `-PdroidlabTransitionalSigning=true` only for owner-approved compatibility builds using `.local/android/debug.keystore` (`7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2` SHA-256; `dumpsys package` displays Java `Arrays.hashCode(certDER)` = `d30be4ca`).

---

## 4. Existing Project & Global Skills

- **Project skills (tracked under `.agents/skills/`):**
  - `droidlab-build` — offline Gradle wrapper, `libarchive` preparation, isolated worktree builds.
  - `droidlab-adb-testing` — targeted `adb -s` workflows, synthetic test fixtures, non-destructive upgrade verification.
  - `droidlab-regression` — module invariants, Room schemas, permissions, native FileLab bounds, GPLv3 checks.
  - `droidlab-ui-ux` — Design System 2.0, M3 theming, touch targets, `LabModuleTabBar`, accessibility.
  - `droidlab-agent-handoff` — worktree rules, cross-agent handoff, `PROGRESS.md` / `HANDOFF.md` hygiene.
  - `droidlab-release` — GPL-3.0-or-later notices, Corresponding Source bundling, APK/signer audits.
- **Global skills (`~/.agents/skills/`):** `code-mentor`, `diagnosing-superpowers`, `dispatching-parallel-agents`, `executing-plans`, `finishing-a-development-branch`, `git-commit`, `playwright-cli`, `receiving-code-review`, `requesting-code-review`, `reverse-engineer-anything`, `skill-creator`, `spec-driven-development`, `subagent-driven-development`, `systematic-debugging`, `test-driven-development`, `using-git-worktrees`, `using-superpowers`, `verification-before-completion`, `writing-plans`, `writing-skills`.

---

## 5. Test Commands & Verified Evidence (Separated by Provenance)

```sh
sh scripts/prepare-filelab-native.sh
./gradlew --offline -PdroidlabTransitionalSigning=true :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease --console=plain
bash scripts/test-filelab-native.sh
python3 scripts/verify-filelab-fixtures.py
```

1. **Offline Automated Verification (latest source, `v0.8.4-alpha` `versionCode 18`):**
   - Clean + incremental Gradle build/test/lint: `BUILD SUCCESSFUL in 5m 23s`.
   - Unit tests (`testDebugUnitTest` & `testReleaseUnitTest`): **`29` suites / `171` tests passed per variant** (`0` failures, `0` skipped; `FocusTest` `+4`, `FocusStatsTest` `+2`).
   - Android Lint (`lintDebug` & `lintRelease`): **`0` errors**, `52` warnings (`UnusedResources` on retained pre-2.0 `fo_*` strings + `PluralsCandidate`; zero warnings in new FocusOS Kotlin code).
   - FileLab Host JNI (`test-filelab-native.sh`): **`21/21` checks passed**. Archive fixtures (`verify-filelab-fixtures.py`): **`6/6` passed**.
   - Rebuilt local APKs (`v18`): `app-debug.apk` (`28,698,528` bytes, `e56b85b4fd0a2eb2e8ae4831f5fd4800c8f74b95f9da56fc45396640ad485c1b`), `app-release.apk` (`22,176,306` bytes, `9716b6920b71fa5bde7effec606eb0f341de1b9ec20fa7fb8822f2a21fcb30b2`).
2. **Automated / ADB Bench Handset Tests:**
   - **`v0.8.3-alpha` (`versionCode 17`) Dual-Device QA ([DUAL_DEVICE_QA.md](DUAL_DEVICE_QA.md)):** Passed on `RMX3853` (Android 16, in-place upgrade) & `vivo V2029` (Android 12, clean install) across themes, `LabModuleTabBar`, rotation, `NotiFlow` synthetic severe-weather protection & 500-entry rule simulation, `FocusOS`, `FileLab` `APK Lens`, `SystemLab`, idle CPU/thermal (`10–14` / `42–60` jiffies/min, `Thermal Status: 0`, `Wake Locks: size=0`), and clean `ArchLinkService` FGS stop.
   - **`v0.8.4-alpha` (`versionCode 18`) Live QA on `RMX3853`:** Initial `v18` `adb install -r` succeeded cleanly (`firstInstallTime` preserved); verified 4 FocusOS tabs, preserved history in `Insights` (`3 completed · 3 interrupted`), `Pomodoro 25/5` countdown & `Round 1 of 4`, pause/downward-swipe resume/sideways-swipe skip to `Short break`, `Immersive focus`, landscape 2-pane dial, `Reset`, `Flow` count-up, zero `AutomaticZenRule`/FGS/wake-lock leaks, zero crashes, and restored `Frosted Glass · Dark · Standard`.
   - **Second ADB Reinstall Verification Failure (Honest Disclosure):** After two post-QA UI fixes (`fo_dial_desc_elapsed` `"elapsed"` description on `FlowWork` + `idleWorkMinutes` showing round work `25:00` on idle Pomodoro dial), rebuilding and running a second `adb install -r` of same `versionCode 18` onto `RMX3853` failed with `INSTALL_FAILED_VERIFICATION_FAILURE: Install not allowed for file:///data/app/vmdl1429738316.tmp`. No Play Protect or verification bypass was attempted; those two UI fixes are verified by the `171`-test offline suite and remain pending owner-assisted update on `RMX3853`.
3. **Owner Manual Hardware Verification:**
   - The project owner personally verified **`ArchLink`** (LAN transfer/controls) and **`AudioScope`** (earbud workflow) and confirmed satisfactory operation (`PASS (Owner-verified)`), distinct from automated ADB bench checks where earbuds/LAN peer were detached (`BLOCKED`).

---

## 6. Known Bugs, Deferred Features & Unresolved Release Blockers

- **`P0-6` Android 11 (`RMX2156`) Battery Drain & Overheating (`BLOCKED`):** Handset unavailable; Helio G95 / low-storage (`556 MB`) thermal reproduction remains open. USB-connected Android 12/16 measurements do **not** close `RMX2156`.
- **`P0-1` Play Protect Enhanced Fraud Protection (`BLOCKED`):** Sideload/internet install behavior on `RMX2156` unverified; never instruct users to disable Play Protect.
- **`P0-4` Release Key Rotation & API 36 Target Migration:** Transitional signer active; Google Play Scheme v3/v3.1 key rotation and API 36 upgrade pending.
- **`P0-3` `ArchShareActivity` URI Provenance & `Parcelable` Fuzzing:** Internal FileProvider authority blocking and `<= 64 MiB` cache staging shipped, while deeper caller provenance audit remains open for Codex.
- **`P1-1` ArchLink Initial Port `1716` Contention:** Running stock KDE Connect Android concurrently can stall initial discovery until refreshed.
- **Deferred items:** `AUDIT_HARDENING.md` `#29` (`AudioUpdate.SmartLevel` without upstream evidence) and `#36` (API 29–32 mDNS `Network` binding), plus automated multi-step handset flows (`FLAG_ONE_SHOT` third-party PendingIntent reuse, FileLab interactive SAF file mutations in UI, natural 1-minute FocusOS DND completion).

---

## 7. FocusOS 2.0 Implementation Details

- **Files:** `FocusClock.kt`, `FocusStats.kt`, `FocusStore.kt`, `FocusDial.kt`, `FocusInsightsView.kt`, `FocusScreen.kt`, `FocusOS.kt`, `UsageAccess.kt`, `res/values/focusos.xml`, `FocusTest.kt`, `FocusStatsTest.kt`.
- **Modes & Persistence:** `FocusMode` (`Pomodoro`, `DeepFocus`, `Flow`), `FocusPhase` (`Focus`, `ShortBreak`, `LongBreak`, `FlowWork`, `FlowBreak`), `FocusLabel`, `FocusPreset`. `decodeFocusSession` & `decodeFocusHistory` decode legacy `v0.8.3-alpha` JSON without triggering `corrupt_session_backup`. `skipPhaseAt` records skipped focus delta in `skippedWorkMs` so unworked time is never credited. `Flow` accrues proportional break budget (`flowBreakRatio`, `takeFlowBreak()`), suspends alarms during unconstrained count-up until break/finish, and stays reboot-safe via `boot != bootNow` & `SystemClock.elapsedRealtime()`.
- **Upstream References & Notices:** `Splode/pomotroid` (`dda06e6`, MIT) & `adrcotfas/goodtime` (`4907ef0`, GPL-3.0) documented in `NOTICE`, `docs/THIRD_PARTY.md`, and `docs/FOCUSOS.md` (clean-room Kotlin/Compose adaptation, no new dependencies).

---

## 8. FileLab & APK Lens Architecture, Capabilities & Limitations

- **Four `LabModuleTabBar` tabs:** `Explorer` (SAF folder tree explorer, multi-select copy/move/rename/delete/share/ZIP creation, bookmark grants), `Archives` (browse/extract/test ZIP, RAR4, RAR5, TAR, TAR.GZ, preview eligible entries `<= 32 MiB`), `APK Lens` (visible launcher apps + standalone `.apk` inspection up to `512 MiB`, split APK ZIP export, `-base-only.apk` export capped at `APK_EXPORT_LIMIT`), `Integrity` (streaming SHA-256 single-file or two-file/hex comparison).
- **Task orchestration:** `FileLabModel` + `FileTaskRunner` serialize cancellable background jobs (`Dispatchers.IO`), tracking progress and resetting busy state cleanly before callbacks run.
- **Limitations:** No write support for RAR/TAR/7z, no encrypted/solid/multi-volume RAR, no root/raw `File` traversal outside SAF (`Android/data`/`Android/obb` restricted by Android provider policy), no APK installer, no background indexing or history of browsed files.

---

## 9. Relevant FileLab Source Files & Native JNI Boundaries

- **Kotlin sources (`app/src/main/java/com/nammagamingtamil/droidlab/feature/filelab/`):**
  - `FileLab.kt` (module metadata), `FileLabModel.kt` (`FileTaskRunner` state/cancellation/selection), `FileLabScreen.kt` (shell + `LabModuleTabBar`), `ExplorerScreen.kt`, `ArchiveScreen.kt`, `ApkScreen.kt`, `IntegrityScreen.kt`, `Documents.kt` (SAF tree traversal, `verifyAndValidateCreatedDoc`, copy/move/delete/rename), `FileStreams.kt` (capped IO/cancel checks), `ZipTools.kt` (Java `ZipInputStream`/`ZipOutputStream`, `capped.close()` guard), `ArchiveDirectory.kt` & `ArchiveBackend.kt` (central-directory header check + format routing), `NativeArchive.kt` (JNI bridge + allocation/size/count limits), `ApkLens.kt` (PackageManager / APK parsing / bounded exports).
- **Native C / JNI (`app/src/main/cpp/`):**
  - `archive_reader.c` (statically linked `libarchive 3.8.11` RAR4/RAR5/TAR + platform zlib reader callbacks supporting streamed reads, byte budgets, and cooperative cancellation) and `CMakeLists.txt` (digest-verified extraction from `.local/filelab-native/libarchive-3.8.11.tar.xz`).
- **Tests:** `app/src/test/.../filelab/FileLabTest.kt`, `app/src/androidTest/.../filelab/ArchiveVerification.kt`, `scripts/native-tests/NativeSmoke.kt`, `scripts/test-filelab-native.sh`, `scripts/verify-filelab-fixtures.py`.

---

## 10. Archive Format Support, SAF Restrictions & Security Invariants

| Invariant / Guard | Current Enforcement (Must Preserve) |
| --- | --- |
| **Supported Formats** | ZIP (Java APIs); unencrypted non-solid single-volume RAR4/RAR5, TAR (`ustar`), TAR.GZ/TGZ (`libarchive 3.8.11` read-only JNI). |
| **Rejected Formats & Entry Types** | Solid RAR, multi-volume RAR, encrypted RAR/ZIP, 7z, symlinks, hardlinks, device nodes/special entries. |
| **Traversal & Collision Safety** | Rejects absolute paths, `..`, drive letters, ambiguous names, duplicates, and conflicting directory/file types before writing; provider writes occur strictly inside the user-selected destination document tree; `verifyAndValidateCreatedDoc` cleans newly orphaned files without deleting siblings/parent directories. |
| **Size, Entry & Memory Budgets** | Default: `512 MiB` compressed / `1 GiB` declared expanded; raised opt-in mode ("Allow larger archives"): `2 GiB` / `4 GiB` (reset when leaving); leaves `>= 128 MiB` cache headroom; `192 MiB` native decoder heap cap per pass + `32 MiB` TAR header allowance; max `5,000` entries, `10,000` output paths, `32` path depth; `8 MiB` ZIP central-directory limit pre-checked (`readZipCentralDirectoryHeader`) prior to `ZipFile` allocation; `512 MiB` standalone APK / `APK_EXPORT_LIMIT` base export caps; `32 MiB` temporary preview cap. |
| **Cleanup & Rollback** | Interrupted extractions roll back newly created documents in reverse order and report incomplete provider removals honestly. |

---

## 11. Next Milestone for Codex — Comprehensive FileLab 2.0 Redesign

- **Scope:** Redesign the FileLab & APK Lens UI/UX experience in `feature/filelab/` (starting in `/home/nammagamingtamil/DroidLab-Codex` on `feature/filelab-2`) onto cohesive DroidLab Design System 2.0 components (`LabCard`, `LabStatusBadge`, `LabSegmentedSelector`, `LabPrimaryButton`, `LabSecondaryButton`, `LabInfoBanner`, `LabModuleTabBar`, all 4 themes Light/Dark/VisualEffects, accessible `>= 48.dp` touch targets, responsive portrait/landscape layouts) while improving file browsing, archive inspection/extraction clarity, APK Lens hierarchy, and Integrity workflows.
- **Hard Guardrails:** Preserve `FileLabModel` task cancellation/chaining invariants, `ArchiveBackend` / `NativeArchive` / `archive_reader.c` JNI limits, `verifyAndValidateCreatedDoc` SAF guards, `libarchive 3.8.11` notices/Corresponding Source obligations, and all existing `FileLabTest` + `21/21` JNI + `6/6` fixture assertions.

---

## 12. Long-Term Architectural Goal — Simplicity-First Refinement

Across every module (`NotiFlow`, `FocusOS`, `FileLab`, `SystemLab`, `AudioScope`, `ArchLink`), eliminate nested card clutter, redundant chrome, hidden essential controls, and unnecessary service/animation overhead before expanding cross-module `DroidEngine` automation or preparing a `1.0` production release (Scheme v3/v3.1 key rotation, API 36 target update, and full `RMX2156` Android 11 thermal/Play Protect validation).
