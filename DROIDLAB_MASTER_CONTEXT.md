# DroidLab — master context
## Vision
Local-first, rootless-first Android control center. No mandatory account, advertising, analytics or cloud. One coherent dashboard with optional features and explicit permissions.
## Baseline
App ID com.nammagamingtamil.droidlab; version 0.5.1-alpha, versionCode 7; minSdk 29, compile and target SDK 34. JDK 17, Gradle 8.9, AGP 8.5.2, Kotlin 1.9.24 and Compose compiler 1.5.14. Kotlin, Compose Material 3, feature-oriented MVVM, coroutines/Flow, DataStore. Room 2.6.1 stores NotiFlow history and rules with Kotlin kapt. One Gradle app module initially. Use manual dependency wiring until justified otherwise. Verify upgrades and device-only behavior on an authorized physical handset.
## Modules
- NotiFlow: local notification history, priority inbox, user-authored filtering/snooze rules; explicit notification access; notification alerts can precede listener actions. See [NotiFlow architecture and testing](docs/NOTIFLOW.md).
- FocusOS: study sessions, observed usage, app limits and opt-in DND. See [FocusOS](docs/FOCUSOS.md).
- ArchLink: v0.6.0-alpha (8) development branch. KDE Connect v8 LAN identity, TLS pairing, local trust and a user-started Android service. Ping and supported desktop media are implemented. File transfer, notification sync and telemetry remain pending. See [ArchLink](docs/ARCHLINK.md).
- AudioScope: realme Buds Air 7 control through a foreground RFCOMM session, adapted from pinned QuickBuds v6.5.1. Use device observations for battery and settings. The owner accepted v0.5.1-alpha as a development checkpoint. See [AudioScope](docs/AUDIOSCOPE.md).
- FileLab: scoped folder access, ZIP creation, archive directory browsing, extraction and testing, APK inspection and export, and streaming SHA-256. FileLab pins libarchive 3.8.11 for RAR4, RAR5, TAR and TAR.GZ and uses platform ZIP APIs. Native builds require NDK 27.1.12297006, CMake 3.30.5 and the checksum-verified source prepared by `scripts/prepare-filelab-native.sh`. See [FileLab](docs/FILELAB.md).
- SystemLab: device info, network diagnostics, subnet learning, sensors. Real data only.
- DroidEngine: shared profile and rule coordination; explicit consent, reversible actions, no hidden monitoring.
## Architecture
app/src/main/java/com/nammagamingtamil/droidlab/{core,feature,app}; core/designsystem, navigation, preferences, model; feature/{home,settings,automation,notiflow,focusos,archlink,audioscope,filelab,systemlab}. Keep domain logic testable, no Android context in pure models. Introduce integration packages and separate Gradle modules only as needed.
## Milestones
0.1 foundation; 0.2 NotiFlow; 0.3 FocusOS/profile actions; 0.4 FileLab, with the 0.4.0 handset checkpoint preserved on `feature/filelab` and the verified 0.4.1 archive checkpoint at f75807a; 0.5 AudioScope; 0.6 ArchLink research next; SystemLab remains planned; 0.7 cross-module automation; 1.0 stabilization. UI refinement and broader optimization are deferred. See [the roadmap](docs/ROADMAP.md).
## Upstream research
https://github.com/KDE/kdeconnect-android
https://github.com/KDE/kdeconnect-kde
https://github.com/spizganed/QuickBuds
https://github.com/maniacx/BudsLink
https://github.com/zhanghai/MaterialFiles
https://github.com/srikanth-lingala/zip4j
Evaluate licenses and compatibility before copying or linking code. DroidLab uses GPL-3.0-or-later. Keep attribution and notices.
