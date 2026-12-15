# DroidLab v0.7.1-alpha final QA

Run date 2026-12-15 (Asia/Kolkata). Application source `ef42c1fcfe81cf04c63dbd7769ae9100fe082b81`, package `com.nammagamingtamil.droidlab`, version code 12.

**PASS** denotes a check observed on this run. **FAIL** denotes an observed result that contradicts the check. **BLOCKED** denotes a known environmental or consent prerequisite. **NOT TESTED** denotes a check without fresh execution evidence. Earlier module results in [PROGRESS](PROGRESS.md) are historical.

## Build, artifact and security

- **PASS** — Clean APK assembly produced a 21,200,422-byte release APK with SHA-256 `d0691b424c5c3ddebd996eabdb20bd1efd19e5620278f93bce5390a5311fb715`.
- **PASS** — Manifest and APK audit confirmed non-debuggable, disabled backup, no instrumentation or tooling receiver and no new requested permissions against the installed 0.7.0 debug APK. Launcher and ArchLink Share are the exported components. The NotiFlow service has its protected notification-listener binding. FileProvider, connected-device services and FocusAlarm are non-exported. Packaged `libfilelabarchive.so` and DataStore shared counter cover arm64-v8a, armeabi-v7a, x86 and x86_64. The APK includes libarchive and QuickBuds license assets. The audit found no test fixtures or signing-key files in the APK.
- **PASS** — APK Signature Scheme v2 verification. Public signer SHA-256 `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2` matches the extracted installed 0.7.0-alpha package.
- **PASS** — Offline JDK 17 command `./gradlew --offline -PdroidlabTransitionalSigning=true clean :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease --console=plain` finished successfully. Both variants ran 95 tests with zero failures, errors or skips. Each lint report had 0 errors and 30 warnings.

- **PASS** — SHA-256 verification of libarchive 3.8.11 and six archive fixture sets. Host native suite emitted 21 passes, including hash-checked RAR and TAR extraction, corrupt and unsupported archives, decoder budget and cancellation. This represents host-side verification.
- **PASS** — Independent review of `6207718..ef42c1f` confirmed no newly introduced security or functional defect in the reviewed changes. The release tooling receiver removal leaves profile initialization enabled. The new share unit test covers URI shape only. The activity-level malformed Parcelable and end-to-end valid SEND/SEND_MULTIPLE paths need runtime coverage. The pre-existing chooser reads through DroidLab's privileges after explicit paired-device confirmation, so caller URI provenance remains a defense-in-depth review item. No unauthorized disclosure was observed or demonstrated.
- **PASS** — Targeted advisory review. Gson 2.10.1 is outside the affected range of CVE-2022-25647. Libarchive 3.8.11 includes the RAR/LZSS fix (3.8.0), TAR reader strftime fix (3.8.2), and ZIP writer fix (3.8.8). FileLab enables libarchive's RAR4, RAR5 and TAR readers, and uses Android's ZIP APIs. The native ZIP writer is outside the selected code path. [Gson advisory](https://github.com/advisories/GHSA-4jrv-ppp4-jm57) · [RAR advisory](https://github.com/libarchive/libarchive/security/advisories/GHSA-6vpf-5947-22g5) · [TAR fix](https://github.com/libarchive/libarchive/releases/tag/v3.8.2) · [ZIP writer advisory](https://github.com/libarchive/libarchive/security/advisories/GHSA-xgqq-r5j8-3mch)
- **NOT TESTED** — Exhaustive transitive advisory matching, upstream fuzzing and malicious-provider URI authorization boundaries. The spot check establishes version and code-path evidence for the cited advisories.
- **NOT TESTED** — Device instrumentation. The existing archive instrumentation targets the debug variant. The final release has no instrumentation declaration, test receiver or bundled fixtures.

## Module matrix

| Module | Check | Result |
| --- | --- | --- |
| Foundation | Opened all six module routes and returned with Android Back | PASS |
| Foundation | Dark, light and system selectable. Alternate appearance persisted across activity relaunch. Original restored. | PASS |
| Foundation | Visibility and profile persistence | NOT TESTED |
| Foundation | Large text, compact layouts and shell rotation outside SystemLab | NOT TESTED |
| NotiFlow | Inbox and search control opened after in-place upgrade | PASS |
| NotiFlow | Captured a synthetic notification and found it by exact title search | PASS |
| NotiFlow | Classification, filter outcomes and history comparison | NOT TESTED |
| NotiFlow | Rule precedence, simulation and profile rules | NOT TESTED |
| NotiFlow | Open, snooze, dismiss and automatic actions scoped to synthetic notifications | NOT TESTED |
| NotiFlow | Sensitive text, disabled capture, retention, exclusions and metadata-only | NOT TESTED |
| NotiFlow | Access revocation and recovery | BLOCKED |
| FocusOS | Existing saved history summary visible after in-place upgrade | PASS |
| FocusOS | Labeled synthetic session started, paused, survived Home/return, resumed and was canceled | PASS |
| FocusOS | Natural completion and daily goals | NOT TESTED |
| FocusOS | Cold process recreation, effective profile and manual override | NOT TESTED |
| FocusOS | Usage Access, DND ownership, denial and recovery | BLOCKED |
| FileLab | Browse, copy, move, rename, delete, collision and SAF recovery | NOT TESTED |
| FileLab | Release opened the existing SAF grant, browsed and tested ZIP/RAR4/RAR5/TAR/TAR.GZ, then extracted selected and full entries with verified hashes | PASS |
| FileLab | ZIP creation | NOT TESTED |
| FileLab | Handset corrupt archive, traversal rejection and cancellation cleanup | NOT TESTED |
| FileLab | APK inspection, split export and SHA-256 in UI | NOT TESTED |
| AudioScope | Air 7 control link reached Ready while Android reported A2DP playing | PASS |
| AudioScope | Physical reconnection and permission handling | NOT TESTED |
| AudioScope | Left, right and case rows visible and one numeric reading seen | PASS |
| AudioScope | Fresh readings for all components, stale/case-open behavior and BLE fallback | NOT TESTED |
| AudioScope | ANC, transparency, EQ, gaming, high-quality mode, LHDC negotiation | BLOCKED |
| AudioScope | Service persisted across Home and other module use. Explicit disconnect stopped controls while A2DP remained playing. | PASS |
| AudioScope | Screen lock while playing | NOT TESTED |
| ArchLink | Saved paired identity, trusted reconnection and real ping after temporarily stopping the original client | PASS |
| ArchLink | Discovery with competing client running | FAIL |
| ArchLink | New pairing and peer certificate rejection on device | NOT TESTED |
| ArchLink | Inbound 711-byte and 100 MiB transfers verified with SHA-256 | PASS |
| ArchLink | Picked two synthetic files and received both on desktop with verified SHA-256 after leaving DroidLab | PASS |
| ArchLink | System Share menu and interrupted-transfer cleanup | NOT TESTED |
| ArchLink | EasyEffects volume up/down and slider changed the actual default sink with readback. Original state restored. | PASS |
| ArchLink | EasyEffects mute and unmute changed the actual sink. Original state restored. | PASS |
| ArchLink | Output switching, media seek and independent desktop-side sync | NOT TESTED |
| ArchLink | Background, stop/restart and unauthorized-request rejection | NOT TESTED |
| SystemLab | Device model matched ADB, RAM/storage and battery readings visible | PASS |
| SystemLab | Monitor remained usable through physical handset rotation; original orientation policy restored | PASS |
| SystemLab | Sampling stops outside the monitor | NOT TESTED |
| SystemLab | Active network section, 3/3 ICMP loopback replies and controlled TCP with listener-side acceptance | PASS |
| SystemLab | DNS, timeouts, invalid inputs and cancellation | NOT TESTED |
| SystemLab | IPv4 /24 calculation | PASS |
| SystemLab | Generated default report omitted IP, gateway and DNS fields | PASS |
| SystemLab | Live sensors and permission review | NOT TESTED |

## Stability, upgrade and installer

- **FAIL** — In-place ADB installation returned `INSTALL_FAILED_VERIFICATION_FAILURE: Install not allowed`. The package and signer matched. The rejection alone does not identify the verifier policy that made the decision.
- **PASS** — The owner completed normal installation from Downloads on the primary handset with Play Protect enabled. ADB confirmed installer `com.google.android.packageinstaller`, v0.7.1-alpha (12), no debug flag, and exact APK SHA-256. The first-install timestamp remained unchanged. The owner-installed file was staged locally over USB, so this covers the primary handset's normal installer path.
- **PASS** — The release completed 30 Home/return cycles in the same process during an approximately 20-minute device observation window (18:39:25 to 18:59:16 IST). No DroidLab crash entries in the crash buffer or crash/ANR events in the inspected Android event window. Process PSS was 50,449 KiB initially, then 64,198, 77,030 and 97,052 KiB after 10, 20 and 30 cycles. Two service records were observed at each sample. Follow-up PSS samples declined from 85,586 to 69,048, 62,602 and 59,791 KiB. The final spot sample was 56,628 KiB. A short CPU sample reported 8.8% during test activity. Neither a leak nor idle CPU behavior can be established from these samples.
- **PASS** — ArchLink displayed the saved paired desktop after the update and re-established trust without re-pairing. Existing FocusOS history and FileLab’s saved SAF grant remained visible. NotiFlow opened its inbox and search control. Row-level notification and focus history comparisons plus broader settings comparison remain pending.
- **FAIL** — Initially, KDE Connect 26.12.0 listened on TCP and UDP 1716 and listed the original phone client, while DroidLab's saved desktop stayed offline despite a shared IPv4 subnet. With owner approval, temporarily stopping the original phone client and refreshing from the desktop made the existing DroidLab peer reachable. This establishes the coexistence symptom and the successful A/B intervention. The original client was reopened after testing. DroidLab stayed paired and reachable over the already established link. The exact cause of initial discovery contention remains unverified.
- **PASS** — AudioScope and ArchLink each had one service record with A2DP playing at both endpoints of a repeated 711-byte and 100 MiB inbound transfer. Both files matched their SHA-256. Subjective audio continuity was not measured from the device.
- **NOT TESTED** — Integrated 20–30 minute workload with concurrent Air 7 playback, ArchLink transfers, FocusOS, synthetic NotiFlow capture and SystemLab monitoring. Leak, idle CPU, battery, network and orphaned-job conclusions require that workload. No short-window battery estimate is used.
- **BLOCKED** — The affected secondary device previously reported unavailable. To reproduce the original workflow, use Downloads with the exact candidate on a consenting affected phone with Play Protect enabled. If blocked, record the exact dialog and compare the APK SHA-256. [Play Protect evidence and appeal draft](PLAY_PROTECT.md)

## Owner-assisted checks

- On an affected phone, obtain the exact candidate through the original distribution path with Play Protect enabled. Open it from Downloads. Record the warning verbatim and confirm the hash. Consent is required before external submission or APK upload.
- For battery and codec, open and close the case with the bud positions recorded. Match fresh and stale readings against the actual device, then verify Android's negotiated codec independently from the earbud preference. Keep QuickBuds control closed during the DroidLab test.
- Exercise screen lock/unlock, physical network interruption and recovery, permission denial/recovery, and DND/profile restoration where those actions affect active user settings. Use the existing synthetic fixture folder for further FileLab and Share tests.
- Repeat the built-in desktop output and verify switching away from and back to EasyEffects. Preserve the original output, gains and mute state.

## Release recommendation

After this QA run the owner approved Option B. The source and documentation are integrated on GitHub. The APK and its release assets remain local pending the affected-device installation check and remaining functional verification. See [Antigravity handoff](ANTIGRAVITY_HANDOFF.md) for resuming the open checks.
