# Security

Report suspected vulnerabilities or privacy leaks directly to the repository maintainer through a private channel. Include the affected version, Android version, expected behavior and steps to reproduce with synthetic data. Avoid attaching real notifications, usage records, databases, signing material, credentials or device identifiers.

The latest published development checkpoint is `v0.6.2-alpha` (with `v0.7.1-alpha` source on `main`/`develop` and `v0.8.3-alpha` security/reliability hardening verified on `fix/audit-hardening`). The pre-release APK uses development signing and is intended for authorized personal testing. For potentially destructive NotiFlow actions, reproduce only on synthetic notifications you control.

## Release readiness

The v0.7.1-alpha release candidate is an unpublished security review checkpoint. Report installation blocks with the full warning and candidate hash. Keep Play Protect enabled. See [Play Protect investigation](docs/PLAY_PROTECT.md) and [signing procedures](docs/RELEASE_SIGNING.md).

The review covers the protected notification listener, non-exported connected-device services and boot receiver, scoped FileProvider, immutable PendingIntents, and the exported chooser target. The chooser now rejects malformed stream extras and invalid content URI shapes before offering a paired destination. NotiFlow separately checks capture and automatic-action settings. ArchLink validates paired certificates and streams files into pending storage entries. FileLab applies extraction limits and scoped grants. SystemLab performs connections only when the owner starts a check. Backup remains disabled.

The dependency spot check included the pinned libarchive 3.8.11 and Gson 2.10.1 versions. FileLab selects RAR4, RAR5 and TAR readers and uses Android ZIP APIs. Older libarchive advisories covering other parser paths do not by themselves establish reachability in FileLab. This review does not constitute a complete transitive CVE or upstream native fuzzing audit. [libarchive releases](https://github.com/libarchive/libarchive/releases) · [Gson advisories](https://github.com/google/gson/security/advisories)

Release removes the AndroidX Profile Installer tooling broadcast receiver while retaining the startup initializer. The AndroidX receiver was protected by Android's DUMP permission. The release manifest does not require it for normal operation. [AndroidX receiver reference](https://developer.android.com/reference/androidx/profileinstaller/ProfileInstallReceiver)

See [Final QA](docs/FINAL_QA_REPORT.md) for the latest manifest and signature audit, advisory version checks and unresolved runtime coverage. Normal installation with Play Protect enabled is a separate publication gate.
