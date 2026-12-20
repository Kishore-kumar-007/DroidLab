# DroidLab

**A local-first Android control center for notifications, focus and device tools.**

DroidLab brings opt-in tools into one dashboard on Android 10 and later. The `v0.7.1-alpha` (`versionCode 12`) source checkpoint remains on `main` and `develop`, while `v0.8.3-alpha` (`versionCode 17` on `fix/audit-hardening`, tag `v0.8.3-alpha`) is published as a GitHub prerelease APK (`DroidLab-v0.8.3-alpha.apk`). See [Dual-Device QA](docs/DUAL_DEVICE_QA.md), [Audit Hardening](docs/AUDIT_HARDENING.md), and [Final QA](docs/FINAL_QA_REPORT.md) for current verification details.

## Project objectives

- Make notification triage and focus sessions useful offline.
- Keep history and preferences on the device, with clear controls for capture, retention and deletion.
- Use standard Android APIs and explain what each permission enables.
- Keep future integrations modular and leave unfinished tools visibly marked as planned.

## Modules

| Module | Status | Scope |
| --- | --- | --- |
| Foundation | Implemented | Dashboard, navigation, profile selection, theme and shortcut settings |
| NotiFlow | Implemented | Searchable notification history, rules, simulation, insights and suggestions |
| FocusOS | Implemented | Focus and Pomodoro sessions, history, observed usage, app limits and optional DND |
| FileLab | Implemented | Scoped explorer, ZIP creation, archive browsing and extraction, APK inspection and export, and SHA-256 |
| SystemLab | Development branch | Device information, live resource monitor, owner-initiated network checks, and local diagnostics |
| ArchLink | Development branch | KDE Connect LAN pairing, file sharing, media and desktop volume on the development branch. |
| AudioScope | Development checkpoint | Paired realme Buds Air 7 battery, noise mode, EQ and supported device controls |
| DroidEngine | Partial | Focus sessions can supply a temporary profile for NotiFlow rules. Broader automation is planned. |

**NotiFlow** can capture notifications after the user grants Android notification access and enables capture. The inbox supports search, filters and history actions. Rules can categorize, prioritize, allow, dismiss or snooze future notifications. Automatic shade actions start off. Rule simulation evaluates stored history without changing the notification shade. See the [NotiFlow guide](docs/NOTIFLOW.md).

**FocusOS** supports timed and Pomodoro sessions, pause and resume, daily goals and local history. With Usage Access it can show observed app activity and evaluate daily limits on refresh. Focus sessions can temporarily select a profile for NotiFlow and use a session-owned DND rule with policy access. See the [FocusOS guide](docs/FOCUSOS.md).

**[FileLab 2.0](docs/FILELAB.md)** opens as a single file browser. Tap a folder, archive or APK to explore it. Tap an icon to select or long-press a row for actions. The overflow opens installed apps, verification and settings. It works with folders and files selected in Android’s system picker. Open an archive directly in Explorer to browse its folders or extract selected files. The readers cover standard ZIP, single-volume RAR4 and RAR5, TAR and TAR.GZ. FileLab can also create ZIPs, inspect APKs, export accessible installed APKs and compare SHA-256 hashes. See the [FileLab guide](docs/FILELAB.md).

**AudioScope** opens a separate Bluetooth Classic control connection to paired realme Buds Air 7 earbuds. It shows observed battery and settings, and exposes controls that the earbuds report. Tap Connect controls to start a persistent foreground-service session with an ongoing notification and a disconnect action. Pair through Android and close competing earbud-control apps before connecting. [AudioScope guide](docs/AUDIOSCOPE.md)

## Privacy and permissions

DroidLab has no accounts, ads or telemetry. Existing modules operate locally. ArchLink uses Android’s Internet permission for private local peer sockets. SystemLab uses the same permission when the user starts a network check. DataStore and Room data stay on the device, and Android backup is disabled. Keep notification and usage access off for features you do not need.

| Access | Purpose |
| --- | --- |
| Notification listener | Read and manage accessible notifications after the user grants access in Android Settings |
| Usage Access | Read system usage events for observed app activity and limit warnings |
| Do Not Disturb access | Apply and remove FocusOS’s session-owned DND rule |
| Notifications on Android 13+ | Show optional focus completion alerts |
| Boot completed | Reconcile a persisted focus session after a restart |
| Local network sockets and network state | Discover and connect to a paired KDE Connect desktop when ArchLink is started |
| Nearby devices on Android 12+ | List paired devices, open the AudioScope control socket and optionally run a brief case-battery scan |
| Android file and folder picker | Grant access to individual FileLab files and folders |
| Launcher package visibility | List visible launchable apps for APK Lens |

## Compatibility and architecture

Android 10 or later (minimum API 29). Compile and target SDK are API 34. The package is `com.nammagamingtamil.droidlab`, version `0.8.3-alpha` (`versionCode 17`) on `fix/audit-hardening` (with `v0.7.1-alpha` / `12` integrated on `main` and `develop`).

One Android app module uses Kotlin, Jetpack Compose and Material 3. Feature packages share a Compose shell and manually wired state. Kotlin coroutines and Flow connect UI and storage. Preferences DataStore holds settings and focus sessions, and Room stores NotiFlow history and rules with versioned schemas. See the [architecture guide](docs/ARCHITECTURE.md).

| Component | Version |
| --- | --- |
| JDK | 17 |
| Gradle wrapper and Android Gradle Plugin | 8.9 and 8.5.2 |
| Kotlin and Compose compiler | 1.9.24 and 1.5.14 |
| Compose BOM | 2024.06.00 |
| FileLab native reader | libarchive 3.8.11, Android NDK 27.1.12297006 and CMake 3.30.5 |
| DataStore and Room | 1.1.1 and 2.6.1 |

## Build

Install JDK 17, Android SDK Platform 34, Build Tools 34.0.0, platform-tools, Android NDK 27.1.12297006 and Android SDK CMake 3.30.5. Point `JAVA_HOME` and `ANDROID_HOME` to those installations. Before the first native build, approve the libarchive source download and run the preparation script below. It verifies the pinned archive digest and caches the source under `.local/filelab-native`. Subsequent builds can reuse it offline.

```sh
sh scripts/prepare-filelab-native.sh
export GRADLE_USER_HOME="$PWD/.local/gradle"
export ANDROID_USER_HOME="$PWD/.local/android"
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain
```

The local APK is `app/build/outputs/apk/debug/app-debug.apk`. On Windows, use `gradlew.bat` and the corresponding environment variable syntax.

## Install or update

Download the APK and checksum from the [v0.8.3-alpha prerelease](https://github.com/Kishore-kumar-007/DroidLab/releases/tag/v0.8.3-alpha). Verify the download with `sha256sum -c DroidLab-v0.8.3-alpha.apk.sha256` from the download directory. The prerelease includes [Corresponding Source](docs/CORRESPONDING_SOURCE.md) and license notices. The published APK is a non-debuggable `release` build signed with the project's transitional key for personal testing.

For local builds, run `adb install -r app/build/outputs/apk/release/app-release.apk` (or `app-debug.apk` for debug builds) with an authorized USB debugging device connected. Add `-s DEVICE_SERIAL` before `install` if ADB lists multiple devices. An in-place update requires a matching signing certificate (`7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2` SHA-256).

## Testing and known limitations

The `v0.8.3-alpha` checkpoint passed `165` unit tests per build variant (`28` suites), clean debug and release assembly, `0` lint errors (`44` warnings), `21/21` FileLab host JNI tests, and `6/6` archive fixtures. Dual-device physical verification passed on `RMX3853` (Android 16) and `vivo V2029` (Android 12) for ADB installation/upgrade, Design System 2.0 themes, `LabModuleTabBar` & rotation, `NotiFlow` synthetic safety alerts & rule simulation, `FocusOS` session/history checks, `FileLab` `APK Lens`, `SystemLab`, idle wake-lock/CPU hygiene, and zero DroidLab crashes; the owner manually verified `ArchLink` and `AudioScope`. See [Dual-Device QA](docs/DUAL_DEVICE_QA.md) and the [progress log](docs/PROGRESS.md).

- **Affected Android 11 device (`RMX2156`):** Unavailable during QA; Android 11 Helio G95 battery/thermal testing and Play Protect compatibility on that handset remain `BLOCKED`.
- **Signing & target API:** Transitional key signing stays active pending production key rotation and API 36 target migration ([Release signing](docs/RELEASE_SIGNING.md)).
- Android may deliver notification alerts before NotiFlow can act; opening relies on a valid `PendingIntent` or a launchable originating app, and live third-party `FLAG_ONE_SHOT` reuse remains partially verified.
- Usage totals estimate observed foreground activity; daily limits evaluate on refresh and Android may delay background focus completion alerts.

## Roadmap and development

`main` holds the release checkpoint. The v0.3.0-alpha tag and FileLab v0.4.1 commit `f75807a` remain in history. ArchLink development is on `feature/archlink`. [ArchLink guide](docs/ARCHLINK.md) SystemLab is integrated in the v0.7.1-alpha source checkpoint. [SystemLab guide](docs/SYSTEMLAB.md) UI refinement and broader optimization are deferred. See the [roadmap](docs/ROADMAP.md), [changelog](CHANGELOG.md), [contribution guide](CONTRIBUTING.md) and [security policy](SECURITY.md).

## License status

DroidLab is licensed under [GNU GPL v3 or later](LICENSE). AudioScope adapts QuickBuds under the same terms. Separately licensed dependencies and the Gradle wrapper retain their upstream terms. See the [copyright and modification notice](NOTICE). See the [third-party license inventory](docs/THIRD_PARTY.md) and the [Gradle wrapper notice](gradle/wrapper/NOTICE).

Review [privacy](PRIVACY.md), [security reporting](SECURITY.md), [Play Protect guidance](docs/PLAY_PROTECT.md), and [release signing](docs/RELEASE_SIGNING.md) before distributing an APK.
