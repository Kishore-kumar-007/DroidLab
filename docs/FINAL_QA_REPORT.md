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
| Foundation | All module routes and Back | BLOCKED |
| Foundation | Visibility, profile, theme and persistence across relaunch | BLOCKED |
| Foundation | Large text, compact layouts and rotation | BLOCKED |
| NotiFlow | Synthetic capture, classify, search, filter and history | BLOCKED |
| NotiFlow | Rule precedence, simulation and profile rules | BLOCKED |
| NotiFlow | Open, snooze, dismiss and automatic actions scoped to synthetic notifications | BLOCKED |
| NotiFlow | Sensitive text, disabled capture, retention, exclusions and metadata-only | BLOCKED |
| NotiFlow | Access revocation and recovery | BLOCKED |
| FocusOS | Start, pause, resume, complete, cancel, history and goals | BLOCKED |
| FocusOS | Background, process recreation, effective profile and manual override | BLOCKED |
| FocusOS | Usage Access, DND ownership, denial and recovery | BLOCKED |
| FileLab | Browse, copy, move, rename, delete, collision and SAF recovery | BLOCKED |
| FileLab | Handset ZIP create/extract, RAR4/5, TAR/TGZ, preview and selective extraction | BLOCKED |
| FileLab | Handset corrupt archive, traversal rejection and cancellation cleanup | BLOCKED |
| FileLab | APK inspection, split export and SHA-256 in UI | BLOCKED |
| AudioScope | Air 7 connection, reconnection and permissions | BLOCKED |
| AudioScope | Left/right/case, stale and refreshed readings, BLE fallback | BLOCKED |
| AudioScope | ANC, transparency, EQ, gaming, high-quality mode, LHDC negotiation | BLOCKED |
| AudioScope | Background playback, screen lock, explicit control disconnect | BLOCKED |
| ArchLink | Discovery, pairing, trusted reconnection and identity preservation | BLOCKED |
| ArchLink | File transfers in both directions, multi-file, 100 MiB, SHA-256, Share menu and cleanup | BLOCKED |
| ArchLink | Media, seek, slider/mute, output switching and desktop sync | BLOCKED |
| ArchLink | Background, stop/restart and unauthorized-request rejection | BLOCKED |
| SystemLab | Device info, RAM, storage, battery, monitors and sample lifecycle | BLOCKED |
| SystemLab | Network interfaces, DNS, ICMP, TCP, timeouts, invalid inputs and cancellation | BLOCKED |
| SystemLab | Subnets, sensors, permission review and report redaction | BLOCKED |

## Stability, upgrade and installer

- **FAIL** — In-place ADB installation of the signed, hash-verified release. Android returned `INSTALL_FAILED_VERIFICATION_FAILURE: Install not allowed`. The candidate signer and package matched. A subsequent package inspection still showed v0.7.0-alpha (11). The public evidence identifies an installer verification rejection. It does not establish that this rejection was the same Play Protect classification as the earlier Downloads screenshot.
- **BLOCKED** — Final-release module testing, 30 cycles, cold launches, rotation, resource observations and upgrade data-preservation comparisons. The exact release APK did not install through ADB. The older app remains installed, and no data was intentionally removed. Existing notification rows, focus history, preferences and trust were not independently revalidated across an upgrade.
- **BLOCKED** — KDE Connect 26.12.0 was running on the desktop, listening on TCP and UDP 1716. `kdeconnect-cli --list-available` returned zero reachable peers. This establishes the current discovery symptom. Additional diagnosis and actual paired interoperability require the handset running the candidate on a reachable local network.
- **BLOCKED** — Normal installation of the exact candidate. The APK was copied to Downloads, and the handset copy matched SHA-256. Owner-assisted installation and an exact result are pending. Play Protect settings were left in place.

- **NOT TESTED** — Integrated 20–30 minute workload with concurrent Air 7 playback, ArchLink transfers, FocusOS, synthetic NotiFlow capture and SystemLab monitoring. Leak, idle CPU, battery, network and orphaned-job conclusions require that workload. No short-window battery estimate is used.
- **BLOCKED** — The affected secondary device previously reported unavailable. To reproduce the original workflow, use Downloads with the exact candidate on a consenting affected phone with Play Protect enabled. If blocked, record the exact dialog and compare the APK SHA-256. [Play Protect evidence and appeal draft](PLAY_PROTECT.md)

## Release recommendation

Hold the APK until mandatory real-device, KDE Connect and normal-installation checks pass. Hold everything locally by default while awaiting the owner's publication choice. See [Antigravity handoff](ANTIGRAVITY_HANDOFF.md) for resuming the open checks.
