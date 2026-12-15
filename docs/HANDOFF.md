# DroidLab Agent Handoff

Concise coordination state for **Codex**, **Antigravity**, and **OpenCode**. Read `AGENTS.md`, `DROIDLAB_MASTER_CONTEXT.md`, and recent entries in [docs/PROGRESS.md](PROGRESS.md) before making changes.

## 1. Current Verified Release

- **Release:** `v0.6.2-alpha` (Git tag `v0.6.2-alpha` at `82fa65b`, published on GitHub under `GPL-3.0-or-later`)
- **App identity:** `com.nammagamingtamil.droidlab` · `versionName "0.6.2-alpha"` · `versionCode 10` · `minSdk 29` · `compileSdk / targetSdk 34`
- **Debug signer SHA-256:** `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2` (from primary `.local/android/debug.keystore`, distinct from `~/.android/debug.keystore`)

## 2. Active Branches and Worktrees

| Worktree | Branch | Base / HEAD | Status and owner |
| --- | --- | --- | --- |
| Primary checkout (`Project DroidLab`) | `feature/systemlab` | `82fa65b` integrated release baseline | SystemLab development and handset verification. |
| Antigravity worktree (`DroidLab-AG`) | `chore/ag-tooling` | `95a83fa` | Antigravity tooling branch. The independent worktree remains intact. |

- `main` holds verified release checkpoints (`82fa65b`).
- `develop` (committed `82fa65b`) is the verified integration checkpoint; branch new feature/tooling work from `develop`.

## 3. Implemented Modules

| Module | Status | Notes |
| --- | --- | --- |
| Foundation | Implemented (`0.1.0-alpha`) | Dashboard, `LabShell` navigation, profiles (`Normal`, `Exam`, `Coding`, `Sleep`), module visibility, Material 3 themes. |
| NotiFlow | Implemented (`0.2.0-alpha`, updated `0.3.0-alpha`) | Notification listener, Room v2 history/rules, DataStore settings, simulation, insights, Activity launch fallback. |
| FocusOS | Implemented (`0.3.0-alpha`) | Timed/Pomodoro sessions, elapsed-realtime recovery, profile override, Usage Access queries, limits, session-owned DND. |
| FileLab & APK Lens | Implemented (`0.4.0` / `0.4.1-alpha`) | Scoped SAF explorer, ZIP create/extract, native `libarchive 3.8.11` RAR4/RAR5/TAR/TAR.GZ, APK inspection/export, SHA-256. |
| AudioScope | Checkpoint (`0.5.1-alpha`) | `connectedDevice` foreground service RFCOMM control for paired realme Buds Air 7 (adapted from QuickBuds v6.5.1). |
| DroidEngine | Partial | Focus sessions supply a temporary profile for NotiFlow rule evaluation; broader automation planned (`0.7`). |
| ArchLink | Development branch (`0.6.0-alpha`, code 8) | LAN v8, certificate pairing, persistent service and paired ping/battery/MPRIS integration. See [ARCHLINK.md](ARCHLINK.md). |
| SystemLab | Development branch (`0.7.0-alpha`, code 11) | See [SYSTEMLAB.md](SYSTEMLAB.md) for measurement and privacy scope. |

## 4. Known Issues and Pending Verification

- **ArchLink:** Run `git log -1 --oneline feature/archlink` for the current checkpoint. Automatic hotspot discovery, mutual TLS, pairing in both directions, trust after relaunch, Home/return, ping, synthetic desktop Play/Pause and unpairing were verified with KDE Connect 26.08.3. The signer-matched shutdown build passed explicit stop and re-enable without a process restart, with AudioScope and A2DP active. Physical network loss, ordinary shared Wi-Fi and isolated DNS-SD-only discovery are pending. Notification synchronization remains pending. Use the owner’s desktop and synthetic media for testing.
- **AudioScope:** Detailed LHDC negotiation (owner reported LHDC working; recorded handset diagnostics measured AAC 44.1 kHz / 16-bit), BLE-sourced case battery reading, and a fresh Nearby devices denial/recovery cycle remain pending.
- **NotiFlow / FocusOS:** Handset checks remain open for automatic destructive rules with master switch enabled, elapsed snooze return, permission revocation/re-grant, valid external content-intent open (`YouTube`/`WhatsApp`), granted Usage Access measurement, DND policy edge cases, and delayed background completion alerts.
- **Accessibility / UI:** TalkBack, large-font, and broader UI optimization remain pending (`docs/ROADMAP.md`).

## 5. Build and Test Commands

In a linked worktree, never point writable `GRADLE_USER_HOME` or `ANDROID_USER_HOME` at another agent's `.local/` directory. Seed the worktree's gitignored `.local/` directory once from the primary checkout (`sh scripts/bootstrap-worktree.sh` auto-detects the primary checkout or accepts `[SOURCE_CHECKOUT]`):

```sh
sh scripts/bootstrap-worktree.sh

export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME="$HOME/Android/Sdk"
export GRADLE_USER_HOME="$PWD/.local/gradle"
export GRADLE_RO_DEP_CACHE="/path/to/primary-checkout/.local/gradle/caches"
export ANDROID_USER_HOME="$PWD/.local/android"
```

Run verification:

```sh
sh scripts/prepare-filelab-native.sh
./gradlew --offline :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain
bash scripts/test-filelab-native.sh
python3 scripts/verify-filelab-fixtures.py
```

Inspect APK signing/metadata before any owner-approved handset install:

```sh
"$ANDROID_HOME/build-tools/34.0.0/apksigner" verify --print-certs app/build/outputs/apk/debug/app-debug.apk
"$ANDROID_HOME/build-tools/34.0.0/aapt" dump badging app/build/outputs/apk/debug/app-debug.apk | head -n 5
```

## 6. Relevant Skills

- **Workspace (tracked in `.agents/skills/`):** `droidlab-build`, `droidlab-adb-testing`, `droidlab-regression`, `droidlab-ui-ux`, `droidlab-agent-handoff`, `droidlab-release`. Other entries under `.agents/` remain ignored by `.gitignore`.
- **Global (`~/.agents/skills/`):** `using-superpowers`, `using-git-worktrees`, `test-driven-development`, `systematic-debugging`, `verification-before-completion`, `writing-skills`, `skill-creator`, `finishing-a-development-branch`, `git-commit`, `code-mentor`, `writing-plans`, `executing-plans`, `requesting-code-review`, `receiving-code-review`.

## 7. Rules for Switching Between Codex, Antigravity, and OpenCode

1. **Role separation:** Codex owns primary feature implementation; Antigravity owns independent verification, developer tooling, UI refinement, and targeted fixes; OpenCode assists as directed by the owner.
2. **Worktree isolation:** Each agent operates in its own checkout/worktree (`git worktree list`). Never switch, reset, clean, or edit another agent's uncommitted working tree.
3. **Cache & signing safety:** Keep `.local/`, `*.keystore`, APKs, databases, credentials, and device serials out of Git. Never install an APK signed with a different debug certificate (`~/.android/debug.keystore` differs from the project `.local/android/debug.keystore`).
4. **Approval gates (`AGENTS.md`):** Do not run `sudo`, install system packages, download external artifacts, install APKs onto the phone, commit, or push to GitHub without explicit owner approval.
5. **Handoff discipline:** Before ending a session, update `docs/PROGRESS.md` with exact commands, observed test/lint/APK results, blockers, and next steps, and refresh `docs/HANDOFF.md` if branch, release, or issue state changed.


## v0.6.1-alpha integration stage

Recovery checkpoint `1425dab` preserves the verified connection foundation. The current stage adapts the upstream text/URL share packets and MPRIS seek. Continue with authenticated payload channels and FileLab storage grants, remote input, and NotiFlow forwarding with per-peer opt-in. See the full [upstream plugin inventory](ARCHLINK.md#pinned-android-plugin-inventory) and [physical verification log](PROGRESS.md).


## v0.6.2-alpha stabilization

The local recovery point before stabilization is `0a17609`. See [PROGRESS.md](PROGRESS.md) for the actual file and PipeWire checks. Publication requires the file-transfer, system-volume and stability gates and explicit owner approval.

## v0.7.0-alpha SystemLab

The local `feature/systemlab` checkpoint builds app version 0.7.0-alpha (11) on the published `82fa65b` baseline. The tested APK SHA-256 is `7f5cf3f8da04ff671922f3d4f26ec6eb21c91880fed2d8e57921913e1816ff9c`. See [SystemLab](SYSTEMLAB.md) for supported metrics, [PROGRESS.md](PROGRESS.md) for 94 JVM tests and handset evidence, and the branch tip for exact source. AudioScope stayed active during SystemLab. The saved ArchLink desktop was offline during its fresh smoke check. The development checkpoint remains local.

## v0.7.1-alpha release readiness

The accepted SystemLab baseline is `6207718`. The six core modules are implemented. The v0.7.1-alpha checkpoint is local on `feature/systemlab`; use `git log -1 --oneline feature/systemlab` for the tip. The published APK remains v0.6.2-alpha. The supplied warning screenshot identifies Enhanced Fraud Protection. The affected handset is unavailable, so normal install acceptance and repeat functional regression checks remain gated. No NotiFlow permission was removed. Build, signer verification and a disposable-device migration plan are in [RELEASE_SIGNING.md](RELEASE_SIGNING.md). The appeal draft and warning details are in [PLAY_PROTECT.md](PLAY_PROTECT.md).

Before Antigravity UI refinement, confirm normal installer behavior and recheck the saved ArchLink peer, then verify bidirectional transfer and volume. Keep the already documented incomplete plugins and SystemLab platform limitations visible. Preserve the six module workflows and prefer scoped, accessible UI adjustments. Use the project build, ADB, regression, release, UI and handoff skills.

## Final QA and Antigravity transition

Application baseline `ef42c1f` on `feature/systemlab`. See [FINAL_QA_REPORT.md](FINAL_QA_REPORT.md) for fresh results and [ANTIGRAVITY_HANDOFF.md](ANTIGRAVITY_HANDOFF.md) for the isolated-worktree procedure. Public release remains v0.6.2-alpha. The owner selected D, continue testing before deciding. The primary handset installed the exact non-debuggable release through Downloads after the ADB verification rejection. The affected secondary device remains unavailable.
