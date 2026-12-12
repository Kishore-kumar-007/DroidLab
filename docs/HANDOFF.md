# DroidLab Agent Handoff

Concise coordination state for **Codex**, **Antigravity**, and **OpenCode**. Read `AGENTS.md`, `DROIDLAB_MASTER_CONTEXT.md`, and recent entries in [docs/PROGRESS.md](PROGRESS.md) before making changes.

## 1. Current Verified Release

- **Release:** `v0.5.1-alpha` (Git tag `v0.5.1-alpha` at `5a557d2`, published on GitHub under `GPL-3.0-or-later`)
- **App identity:** `com.nammagamingtamil.droidlab` · `versionName "0.5.1-alpha"` · `versionCode 7` · `minSdk 29` · `compileSdk / targetSdk 34`
- **Debug signer SHA-256:** `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2` (from primary `.local/android/debug.keystore`, distinct from `~/.android/debug.keystore`)

## 2. Active Branches and Worktrees

| Worktree | Branch | Base / HEAD | Status and owner |
| --- | --- | --- | --- |
| Primary checkout (`Project DroidLab`) | `develop` (plus `feature/archlink` ref at `5a557d2`) | `5a557d2` + uncommitted WIP | **Codex WIP (DO NOT MODIFY):** interrupted ArchLink implementation (`ArchLink*`, `LabShell.kt`, `AndroidManifest.xml`, `app/build.gradle.kts`, `libs.versions.toml`, local session note). |
| Antigravity worktree (`DroidLab-AG`) | `chore/ag-tooling` | `5a557d2` | **Antigravity worktree:** developer tooling, tracked `.agents/skills/`, `docs/HANDOFF.md`, `scripts/bootstrap-worktree.sh`, and isolated `.local/` cache. |

- `main` holds verified release checkpoints (`5a557d2`).
- `develop` (committed `5a557d2`) is the verified integration checkpoint; branch new feature/tooling work from `develop`.

## 3. Implemented Modules

| Module | Status | Notes |
| --- | --- | --- |
| Foundation | Implemented (`0.1.0-alpha`) | Dashboard, `LabShell` navigation, profiles (`Normal`, `Exam`, `Coding`, `Sleep`), module visibility, Material 3 themes. |
| NotiFlow | Implemented (`0.2.0-alpha`, updated `0.3.0-alpha`) | Notification listener, Room v2 history/rules, DataStore settings, simulation, insights, Activity launch fallback. |
| FocusOS | Implemented (`0.3.0-alpha`) | Timed/Pomodoro sessions, elapsed-realtime recovery, profile override, Usage Access queries, limits, session-owned DND. |
| FileLab & APK Lens | Implemented (`0.4.0` / `0.4.1-alpha`) | Scoped SAF explorer, ZIP create/extract, native `libarchive 3.8.11` RAR4/RAR5/TAR/TAR.GZ, APK inspection/export, SHA-256. |
| AudioScope | Checkpoint (`0.5.1-alpha`) | `connectedDevice` foreground service RFCOMM control for paired realme Buds Air 7 (adapted from QuickBuds v6.5.1). |
| DroidEngine | Partial | Focus sessions supply a temporary profile for NotiFlow rule evaluation; broader automation planned (`0.7`). |
| ArchLink | Interrupted WIP | Prototype changes live uncommitted in `Project DroidLab`; future local networking requires explicit approval. |
| SystemLab | Planned | Placeholder module route only; no fake readings. |

## 4. Known Issues and Pending Verification

- **ArchLink:** Interrupted Codex implementation in `Project DroidLab` must be preserved and resumed/reviewed separately. Existing modules stay offline; ArchLink local networking requires explicit permission and privacy review without telemetry or unauthorized external traffic.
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
