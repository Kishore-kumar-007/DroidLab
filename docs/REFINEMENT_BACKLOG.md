# DroidLab Refinement Backlog

Baseline: `v0.7.1-alpha` (`ef42c1f` / `17871fe`) → Target milestone: `v0.7.2-alpha` (`antigravity/refinement`).
Confirmed defects and power findings are separated from unverified QA matrix coverage below.

---

## Part 1 — Confirmed Issues, Power Findings, and Owner-Reported Defects

### P0 — Security, Data Loss, Power Drain, and Critical Gates

| ID | Area | Finding | Source / Evidence | Status / Owner |
| --- | --- | --- | --- | --- |
| `P0-1` | Distribution / Security | Secondary affected-device Play Protect Enhanced Fraud Protection block (`App blocked to protect your device`) on internet-sideloaded install remains unresolved (affected handset unavailable). | [PLAY_PROTECT.md](PLAY_PROTECT.md), [FINAL_QA_REPORT.md](FINAL_QA_REPORT.md#L80) | `BLOCKED` · Owner + Codex |
| `P0-2` | Distribution / ADB | Primary-handset `adb install -r` previously failed on `v0.7.1-alpha` (`INSTALL_FAILED_VERIFICATION_FAILURE: Install not allowed`); on `v0.7.2-alpha` (`13`), in-place `adb install -r` succeeded on `RMX3853` with Play Protect active and preserved data (`firstInstallTime` unchanged). | `RMX3853` ADB verification (`v0.7.2-alpha`); [FINAL_QA_REPORT.md](FINAL_QA_REPORT.md#L73-L74) | Resolved for `v0.7.2-alpha` ADB install (`P0-1` external-sideload block remains `BLOCKED`) |
| `P0-3` | ArchLink Security | `ArchShareActivity` rejected `${applicationId}*` authorities (`filelab.preview`, `fileprovider`) and requires `FLAG_GRANT_READ_URI_PERMISSION` (unless `callingPackage == packageName`); tested on `RMX3853` with `content://com.nammagamingtamil.droidlab.fileprovider/root/test.bin` (cleanly rejected/finished). Remaining boundary: `hasStreamReadGrant` is not full URI provenance proof if an untrusted caller holds and delegates a read grant to a shared third-party provider DroidLab can read, and malformed `Parcelable` runtime fuzzing remains open. | `ArchShareActivity.kt`, `ArchShareIntentTest.kt`; `RMX3853` verification | Internal-authority & grant boundary mitigated in `v0.7.2-alpha`; caller URI provenance review retained for Codex |
| `P0-4` | Release Signing | `v0.7.1-alpha` / `v0.7.2-alpha` rely on transitional debug signing; production key rotation (Scheme v3/v3.1 lineage) and Google Play target API 36 migration are unvalidated. | [RELEASE_SIGNING.md](RELEASE_SIGNING.md) | `BLOCKED` · Owner + Codex |
| `P0-5` | Power / NotiListener | **Confirmed background wakeup loop:** `NotiListener.onCreate()` ran an unconditional `while (isActive) { delay(15_000); enqueue { repository.clean(...) } }` loop 24/7 whenever notification access is granted—even with capture OFF and screen OFF—reading DataStore and executing Room write transactions every 15s. | `NotiListener.kt`, `NotiRepository.kt`; `RMX3853` 20s screen-off capture-OFF test: `delta_ticks=1` (~0.05% CPU), zero wakelocks/jobs | **Fixed & verified on `RMX3853` in `v0.7.2-alpha`** (`RMX2156` Android 11 still `BLOCKED`) |
| `P0-6` | Power / Handset Repro | **Affected Android 11 device report:** Realme Narzo 30 (`RMX2156`), MediaTek Helio G95, 6 GB RAM, Android 11 / API 30, Realme UI 2.0, build `RMX2156_11_C.20`, 64 GB storage with only 556 MB free at report time (low free storage is a potential confounding factor, not a confirmed overheating cause). Battery-drain and overheating report remains unresolved until measured on the affected handset. | Owner bug report; `RMX2156` not attached via ADB | `BLOCKED` (device unavailable) |

### P1 — Broken Core Functionality & Confirmed Code Defects

| ID | Area | Finding | Source / Evidence | Status / Owner |
| --- | --- | --- | --- | --- |
| `P1-1` | ArchLink Discovery | **Confirmed FAIL:** When the stock KDE Connect Android app runs concurrently alongside desktop KDE Connect (`26.12.0` on TCP/UDP `1716`), DroidLab's saved paired peer stays offline until the stock Android client is temporarily stopped; root cause of initial discovery contention is unverified. | [FINAL_QA_REPORT.md](FINAL_QA_REPORT.md#L53-L77) | Open for handset repro / isolation |
| `P1-2` | ArchLink Peer Replace | **Confirmed Defect #1:** `ArchLinkService.connected()` replaced an existing `Link` without canceling `old.fileJob` or clearing `old.incomingFiles`. | `ArchLinkService.kt`, `ArchStabilizationTest.kt` | **Fixed + unit-tested in `v0.7.2-alpha`** |
| `P1-3` | ArchLink Share MIME | **Confirmed Defect #2:** `ArchShareActivity` checked `intent.type == "text/plain"` literally, rejecting `text/plain; charset=utf-8` or uppercase MIME parameters. | `ArchShareActivity.kt`, `ArchShareIntentTest.kt` | **Fixed + unit-tested in `v0.7.2-alpha`** |
| `P1-4` | ArchLink Send Files | **Confirmed Defect #3:** `ArchLinkScreen` ignored `ArchLinkService.submitFiles(...)` returning `false`, and `ArchLinkService.onStartCommand` (`SEND_FILES`) / `sendFiles()` silently dropped requests when inactive, unpaired, or busy. | `ArchLinkScreen.kt`, `ArchLinkService.kt`, `ArchShareActivity.kt`; `RMX3853` verification | **Fixed & verified in `v0.7.2-alpha`** (`ArchShareActivity` shows `Start local connection` when inactive and `NGT-Arch` once active) |
| `P1-5` | ArchLink Ping Banner | **Confirmed Defect #4:** Incoming `ArchMediaUpdate.Ping` set `error = R.string.al_ping_received`, rendering a normal ping inside `state.error`. | `ArchLinkService.kt`, `ArchLinkScreen.kt`, `ArchStabilizationTest.kt`; `RMX3853` verification | **Fixed & verified on `RMX3853` in `v0.7.2-alpha`** (`Ping received from a paired device.` rendered via `notice`) |
| `P1-6` | AudioScope Reconnect | **Confirmed Defect #5:** After failure/disconnect, `finishSession()` left `runtime.controller` non-null until async `onDestroy()`, `AudioScopeController.connect()` never cleared `actions` on failure/end, and `AudioSessionJobs` lacked owner fencing against stale cleanup. | `AudioScopeModel.kt`, `AudioScopeService.kt`, `AudioSessionJobs.kt`, `AudioSessionJobsTest.kt`; `RMX3853` verification | **Fixed & unit-tested in `v0.7.2-alpha`**; immediate reconnect after offline failure & clean disconnect verified on `RMX3853` (live A2DP playback/disconnect with Air 7 buds still pending physical earbuds) |
| `P1-7` | FocusOS Receiver | **Confirmed Defect #6:** `FocusAlarm.onReceive()` executed `reconcile()` without validating `intent.action`, and `FocusStore.alarm()` created a PendingIntent without an explicit action. Includes pre-upgrade legacy `action == null` bridge when an active session exists. | `FocusStore.kt`, `FocusTest.kt`; `RMX3853` verification | **Fixed & verified on `RMX3853` in `v0.7.2-alpha`** (background 1-min session fired `com.nammagamingtamil.droidlab.focusos.ALARM` and posted completion notification) |
| `P1-8` | FocusOS Persistence | **Confirmed Defect #7:** `FocusStore` JSON (`limits`, `config`, `readSession`, `rows`) and `Profile.valueOf(...)` decoding crashed on malformed entries/unknown enum values or risked silent overwrite. | `FocusStore.kt`, `FocusTest.kt` | **Fixed & unit-tested via synthetic fixtures in `v0.7.2-alpha`** (not injected on `RMX3853` to preserve non-debuggable owner FocusOS history) |
| `P1-9` | FocusOS Goal UI | **Confirmed Defect #8:** `FocusScreen` `TimerView` displayed `configs[profile].focusGoal` (idle dropdown) instead of the active session's `effectiveProfile(base)` (`HistoryView` also updated consistently). | `FocusScreen.kt`, `FocusTest.kt` | **Fixed & unit-tested in `v0.7.2-alpha`** (verified with default `60 min` profiles on `RMX3853`) |
| `P1-10` | FileLab Job Chaining | **Confirmed Defect #9:** `FileLabModel.run()` invoked `result(value)` while `job?.isCompleted == false` and before `finally` cleared `busy`, dropping chained `run()` calls. | `FileLabModel.kt`, `FileLabTest.kt`; `RMX3853` verification | **Fixed & verified on `RMX3853` in `v0.7.2-alpha`** (Explorer chained create/delete + auto-refresh, archive view, Integrity SHA-256) |
| `P1-11` | NotiFlow Opening | **Confirmed Priority 3:** `NotiAccess.open()` / `LaunchFallback` treated consumed one-shot `PendingIntent` failures identically to missing intents—silently opening the app launcher instead of the notification, keeping `live[entry.id].open = true`, and failing on transient `!hasWindowFocus()`. | `NotiAccess.kt`, `NotiListener.kt`, `LaunchFallback.kt`, `Inbox.kt`, `FocusTest.kt`, `NotiFlowTest.kt`; `RMX3853` verification | **Fixed & partially verified on `RMX3853`** (distinguished `Open notification` vs `Open app`, repeated `Open notification` on `org.kde.kdeconnect_tp`, and transition to `Open app` on dismiss; `FLAG_ONE_SHOT` runtime fallback verified in unit tests) |

### P2 — Usability, Power Hygiene, Accessibility, and Performance

| ID | Area | Finding | Source / Evidence | Status / Owner |
| --- | --- | --- | --- | --- |
| `P2-1` | Power / ArchMdns | `ArchMdns.refresh()` held `WifiManager.MulticastLock` for up to 30s per discovery burst and `close()` released it asynchronously via `handler.post`. | `ArchMdns.kt`; `RMX3853` `dumpsys wifi` telemetry | **Fixed & verified on `RMX3853` in `v0.7.2-alpha`** (`12005`–`12012 ms` bursts vs `30003`–`30009 ms` in `v0.7.1-alpha`, clean release, zero ANR) |
| `P2-2` | Power / UI Retries | `NotiScreen.kt` `observe(flow)` retried failed Flows infinitely every 2s while composed. | `NotiScreen.kt` | **Fixed in `v0.7.2-alpha`** (capped to 3 retries with exponential backoff) |
| `P2-3` | Accessibility & Layout | Large text scaling, compact layouts, and screen rotation outside SystemLab have not been verified or tuned across `LabShell` and the six feature screens. | [FINAL_QA_REPORT.md](FINAL_QA_REPORT.md#L27), [ROADMAP.md](ROADMAP.md#L12) | Phase C · Antigravity |
| `P2-4` | Accessibility Semantics | Systematic TalkBack traversal, focus order, contrast, and touch-target (`>= 48.dp`) audit across all six modules is pending. | [ANTIGRAVITY_HANDOFF.md](ANTIGRAVITY_HANDOFF.md#L56) | Phase C · Antigravity |
| `P2-5` | Performance / Lifecycle | 30-cycle Home/return check showed PSS rising `50,449 → 97,052 KiB` during cycling then settling to `56,628 KiB`; leak and idle CPU behavior under sustained concurrent multi-service load remain unprofiled. | [FINAL_QA_REPORT.md](FINAL_QA_REPORT.md#L75-L79), [ANTIGRAVITY_HANDOFF.md](ANTIGRAVITY_HANDOFF.md#L57) | Phase D · Antigravity |
| `P2-6` | Workspace Tooling | When Antigravity is opened in `Project DroidLab` rather than `DroidLab-AG`, IDE workspace root and automatic `<skills>` discovery resolve to `Project DroidLab` instead of `DroidLab-AG`. | Observed in Antigravity session setup | Owner / Antigravity workflow |

### P3 — Cosmetic Improvements and Documentation Consistency

| ID | Area | Finding | Source / Evidence | Status / Owner |
| --- | --- | --- | --- | --- |
| `P3-1` | UI Consistency | Cross-module Material 3 polish and visual consistency (`Page`, `Section`, `ChoiceMenu`, spacing, typography) remain deferred across the six feature modules. | [ROADMAP.md](ROADMAP.md#L12-L15) | Deferred past `v0.7.2-alpha` |
| `P3-2` | Documentation Sync | Secondary docs (`README.md`, `SECURITY.md` referencing `v0.6.2-alpha` / `versionCode 7` in places) should be updated when `v0.7.2-alpha` stabilizes. | [README.md](../README.md#L53), [SECURITY.md](../SECURITY.md#L5) | Phase E · Antigravity |

### Deferred — New Features and Unavailable Hardware / Policy Gates

| ID | Area | Item | Source |
| --- | --- | --- | --- |
| `DEF-1` | ArchLink | Notification sync, clipboard, remote input (`mousepad`/`remotekeyboard`), presenter, `runcommand`, `sftp`, `findmyphone`, `sms`/`telephony`/`contacts`, phone battery reporting. | [ARCHLINK.md](ARCHLINK.md#L39-L55) |
| `DEF-2` | AudioScope | Find-earbuds, custom EQ, firmware/hearing profile, FocusOS profile automation. | [AUDIOSCOPE.md](AUDIOSCOPE.md#L23-L24) |
| `DEF-3` | FocusOS / DroidEngine | Quick Settings tile, per-session distraction breakdown, broader cross-module automation (`0.7` / `1.0`). | [FOCUSOS.md](FOCUSOS.md#L25), [ROADMAP.md](ROADMAP.md#L12-L13) |
| `DEF-4` | Hardware / External Gates | Affected secondary Android 11 handset for battery/Play Protect repro; LHDC-capable link negotiation; BLE-sourced case battery verification; desktop Bluetooth audio sink switching. | [FINAL_QA_REPORT.md](FINAL_QA_REPORT.md#L49-L87) |

---

## Part 2 — Unverified QA Matrix & Security Coverage (`NOT TESTED` / `BLOCKED` in `FINAL_QA_REPORT.md`)

These are **not confirmed bugs**; they lack fresh execution evidence on `v0.7.1-alpha` (`ef42c1f`):

- **Foundation & Upgrades:** Module visibility & profile persistence; row-level Room DB & full DataStore checksum comparisons across upgrades.
- **NotiFlow:** Classification, filter outcomes, rule precedence/simulation/profile scopes, repeated notification opening vs app-fallback on real apps, snooze/dismiss/auto-actions on synthetic notifications, sensitive-text/disabled-capture/retention/exclusions/metadata-only, access revocation/recovery (`BLOCKED`).
- **FocusOS:** Natural completion, daily goals, cold process kill recovery, effective profile/manual override, Usage Access + DND ownership/denial/recovery (`BLOCKED`).
- **FileLab:** Explorer browse/copy/move/rename/delete/collision/SAF recovery, ZIP creation, corrupt archive/traversal/cancellation via UI, APK Lens/split export UI, debug `ArchiveVerification` instrumentation, malicious DocumentProvider URI boundary checks.
- **AudioScope:** Physical reconnect & permission denial/recovery, fresh all-component battery + stale/case-open + BLE fallback, ANC/transparency/EQ/gaming/high-quality/LHDC (`BLOCKED`), screen-lock audio continuity.
- **ArchLink:** New pairing & peer certificate rejection on device, System Share menu & interrupted-transfer cleanup, desktop output switching / media seek / desktop-side sync, background stop/restart & unauthorized-request rejection, physical network loss.
- **SystemLab:** Sampling stop outside Monitor, DNS/timeout/invalid input/cancellation, live sensors & permission review.
- **Build/Security/Stress:** Exhaustive transitive CVE audit beyond Gson/libarchive spot checks; integrated 20–30 minute concurrent multi-module workload and before/after ADB battery/CPU comparison.
