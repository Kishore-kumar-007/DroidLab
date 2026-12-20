# DroidLab — master context

**Accepted FileLab 2.0** — v0.8.6-alpha (20), feature/filelab-2 from c63658b. Owner accepted the browser reset. Source integration only. No APK release.

## Vision
Local-first, rootless-first Android control center. No mandatory account, advertising, analytics or cloud. One coherent dashboard with optional features and explicit permissions.
## Baseline
App ID `com.nammagamingtamil.droidlab`; source checkpoint `0.7.1-alpha`, `versionCode 12` (`ef42c1f` / QA `17871fe`) on `main`/`develop`; refinement branches in `DroidLab-AG` advance through `0.7.2-alpha` (`13`, `0df3bf6`), `0.8.0-alpha` (`14`, `3ff8c73`), `0.8.1-alpha` (`15`, `0d651f5`), `0.8.2-alpha` (`16`, `dce8112`), `0.8.3-alpha` (`17`, `fix/audit-hardening` `fef7ea2`, published GitHub prerelease APK), and **`0.8.4-alpha` (`18`, `feature/focusos-2` `d9d23ac`)**; `minSdk 29`, compile and target SDK `34`. JDK 17, Gradle 8.9, AGP 8.5.2, Kotlin 1.9.24 and Compose compiler 1.5.14. Kotlin, Compose Material 3, feature-oriented MVVM, coroutines/Flow, DataStore 1.1.1, Gson 2.10.1. Room 2.6.1 stores NotiFlow history and rules with Kotlin kapt (exported schema v3 verified offline with test-scoped `sqlite-jdbc 3.41.2.2`). One Gradle app module initially. Use manual dependency wiring until justified otherwise. Verify upgrades and device-only behavior on an authorized physical handset.
## Modules
- NotiFlow: local notification history, priority inbox, nested `AND`/`OR`/`NOT` rules, editable `Personal Smart Filter` preset (disabled by default), full rule-set simulation with explanations, and local adaptive category/interest learning via DroidEngine; explicit notification access; notification alerts can precede listener actions; severe weather & safety alerts hardened against destructive rules. See [NotiFlow architecture and testing](docs/NOTIFLOW.md).
- FocusOS: FocusOS 2.0 interactive circular dial (`FocusDial`), Pomodoro (configurable work/short break/long break/rounds, skip/reset), Deep Focus countdown, and count-up Flow with proportional break budget; colored task labels and custom presets; pure-Compose Insights analytics (`FocusInsightsView`, 7-day bar chart, 12-week heatmap, searchable history), `Limits` (`UsageAccess`), and `Profiles` (opt-in session-owned DND and NotiFlow profile override). See [FocusOS](docs/FOCUSOS.md).
- ArchLink: KDE Connect v8 LAN discovery/DNS-SD, mutual TLS pairing with pinned certificates, user-started `connectedDevice` foreground service, ping, text/URL and bidirectional file share (including `ArchShareActivity` chooser target), MPRIS controls and desktop system volume. Notification sync, clipboard, remote input and SFTP remain deferred. See [ArchLink](docs/ARCHLINK.md).
- AudioScope: realme Buds Air 7 control through a foreground RFCOMM session, adapted from pinned QuickBuds v6.5.1. Use device observations for battery and settings. The owner accepted v0.5.1-alpha as a development checkpoint. See [AudioScope](docs/AUDIOSCOPE.md).
- FileLab: scoped folder access, ZIP creation, archive directory browsing, extraction and testing, APK inspection and export, and streaming SHA-256. FileLab pins libarchive 3.8.11 for RAR4, RAR5, TAR and TAR.GZ and uses platform ZIP APIs. Native builds require NDK 27.1.12297006, CMake 3.30.5 and the checksum-verified source prepared by `scripts/prepare-filelab-native.sh`. See [FileLab](docs/FILELAB.md).
- SystemLab: Android device measurements, visible-screen live monitor, bounded user-initiated network diagnostics (DNS, TCP, ICMP, IPv4 subnet calculator) and privacy-redacted local report. Real data only. See [SystemLab](docs/SYSTEMLAB.md).
- DroidEngine: lightweight offline `AdaptiveClassifier` interface (`core/engine/`) with NotiFlow's bounded incremental category/interest learner (`FileLearningStore`), alongside FocusOS effective-profile supply for NotiFlow rule evaluation; broader cross-module trigger/action automation remains deferred.
## Architecture
`app/src/main/java/com/nammagamingtamil/droidlab/{core,feature,app}`; `core/{designsystem,engine,navigation,preferences,model}`; `feature/{home,settings,automation,modules,notiflow,focusos,archlink,audioscope,filelab,systemlab}`. Keep domain logic testable, no Android context in pure models. Introduce integration packages and separate Gradle modules only as needed.
## Milestones
`0.1` foundation; `0.2` NotiFlow; `0.3` FocusOS/profile actions; `0.4` FileLab (`feature/filelab` and `f75807a`); `0.5` AudioScope (`v0.5.1-alpha`); `0.6` ArchLink (`v0.6.2-alpha`); `0.7` SystemLab (`v0.7.0-alpha`) and release-security hardening (`v0.7.1-alpha` source checkpoint); next: Antigravity refinement & QA closure (`antigravity/refinement`), then broader DroidEngine automation and `1.0` stabilization. See [the roadmap](docs/ROADMAP.md), [antigravity handoff](docs/ANTIGRAVITY_HANDOFF.md) and [refinement backlog](docs/REFINEMENT_BACKLOG.md).
## Upstream research
https://github.com/KDE/kdeconnect-android (pinned v1.37.6 `bd357fe922c3a8578d7277369a4b682ed5e3280b`)
https://github.com/KDE/kdeconnect-kde (desktop 26.08.3 `69ecd8e5cb07b378d49d6057` / tested with 26.12.0)
https://github.com/spizganed/QuickBuds (pinned v6.5.1 `3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08`)
https://github.com/maniacx/BudsLink
https://github.com/zhanghai/MaterialFiles
https://github.com/srikanth-lingala/zip4j
Evaluate licenses and compatibility before copying or linking code. DroidLab uses GPL-3.0-or-later. Keep attribution and notices.
