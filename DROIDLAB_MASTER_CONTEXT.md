# DroidLab — master context
## Vision
Local-first, rootless-first Android control center. No mandatory account, advertising, analytics or cloud. One coherent dashboard with optional features and explicit permissions.
## Baseline (proposed)
App ID com.nammagamingtamil.droidlab; version 0.1.0-alpha, versionCode 1; minSdk 29; stable compile/target SDK and compatible AGP/Kotlin/Gradle chosen from official tooling and recorded. Kotlin, Compose Material 3, feature-oriented MVVM, coroutines/Flow, DataStore. Room only when notification storage is implemented. One Gradle app module initially. Use manual dependency wiring until justified otherwise. Physical phone testing on Arch Linux (Ryzen 3 7320U, 8 GB RAM). Codex primary, Antigravity and OpenCode secondary.
## Modules
- NotiFlow: local notification history, priority inbox, user-authored filtering/snooze rules; explicit notification access; no guarantee of interception before alerts.
- FocusOS: study sessions, usage stats, opt-in DND, optional launcher; no promise of privileged app blocking.
- ArchLink: study KDE Connect compatibility and reuse after license review; secure pairing, transfers, filtered notifications; Linux telemetry may need desktop plugin.
- AudioScope: start with existing open-source QuickBuds/BudsLink research for Realme Buds Air 7; prefer verified supported controls over proprietary app modification. Standard Zebronics support where possible. No firmware changes.
- FileLab: file/archive operations and APK metadata, base/split export, hashes. Evaluate FOSS file managers and libraries before reuse; respect scoped storage.
- SystemLab: device info, network diagnostics, subnet learning, sensors. Real data only.
- DroidEngine: shared profile and rule coordination; explicit consent, reversible actions, no hidden monitoring.
## Architecture
app/src/main/java/com/nammagamingtamil/droidlab/{core,feature,app}; core/designsystem, navigation, preferences, model; feature/{home,settings,automation,notiflow,focusos,archlink,audioscope,filelab,systemlab}. Keep domain logic testable, no Android context in pure models. Introduce integration packages and separate Gradle modules only as needed.
## Milestones
0.1 foundation; 0.2 NotiFlow; 0.3 FocusOS/profile actions; 0.4 SystemLab and FileLab; 0.5 ArchLink; 0.6 AudioScope; 0.7 cross-module automation; 1.0 stabilization. Research can run independently. No promises of device compatibility before testing.
## Upstream research
https://github.com/KDE/kdeconnect-android
https://github.com/KDE/kdeconnect-kde
https://github.com/spizganed/QuickBuds
https://github.com/maniacx/BudsLink
https://github.com/zhanghai/MaterialFiles
https://github.com/srikanth-lingala/zip4j
Evaluate licenses and compatibility before copying or linking code. GPL-3.0 is a candidate, not a finalized project license. Keep attribution and notices.
