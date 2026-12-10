# DroidLab

**A local-first Android control center for notifications, focus and device tools.**

DroidLab brings opt-in tools into one dashboard. The v0.3.0-alpha checkpoint includes the app foundation, NotiFlow and FocusOS. It targets personal testing on Android 10 and later.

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
| FileLab | Planned | Scoped file tools, archive inspection and APK metadata |
| SystemLab | Planned | Device information and local diagnostics |
| ArchLink | Planned | Android and Linux integration research |
| AudioScope | Planned | Controls for verified compatible audio devices |
| DroidEngine | Partial | Focus sessions can supply a temporary profile for NotiFlow rules. Broader automation is planned. |

**NotiFlow** can capture notifications after the user grants Android notification access and enables capture. The inbox supports search, filters and history actions. Rules can categorize, prioritize, allow, dismiss or snooze future notifications. Automatic shade actions start off. Rule simulation evaluates stored history without changing the notification shade. See the [NotiFlow guide](docs/NOTIFLOW.md).

**FocusOS** supports timed and Pomodoro sessions, pause and resume, daily goals and local history. With Usage Access it can show observed app activity and evaluate daily limits on refresh. Focus sessions can temporarily select a profile for NotiFlow and use a session-owned DND rule with policy access. See the [FocusOS guide](docs/FOCUSOS.md).

## Privacy and permissions

DroidLab works offline. The app has no Internet permission, accounts, ads or telemetry. DataStore and Room data stay on the device, and Android backup is disabled. Keep notification and usage access off for features you do not need.

| Access | Purpose |
| --- | --- |
| Notification listener | Read and manage accessible notifications after the user grants access in Android Settings |
| Usage Access | Read system usage events for observed app activity and limit warnings |
| Do Not Disturb access | Apply and remove FocusOS’s session-owned DND rule |
| Notifications on Android 13+ | Show optional focus completion alerts |
| Boot completed | Reconcile a persisted focus session after a restart |

## Compatibility and architecture

Android 10 or later (minimum API 29). Compile and target SDK are API 34. The package is `com.nammagamingtamil.droidlab`, version code 3.

One Android app module uses Kotlin, Jetpack Compose and Material 3. Feature packages share a Compose shell and manually wired state. Kotlin coroutines and Flow connect UI and storage. Preferences DataStore holds settings and focus sessions, and Room stores NotiFlow history and rules with versioned schemas. See the [architecture guide](docs/ARCHITECTURE.md).

| Component | Version |
| --- | --- |
| JDK | 17 |
| Gradle wrapper and Android Gradle Plugin | 8.9 and 8.5.2 |
| Kotlin and Compose compiler | 1.9.24 and 1.5.14 |
| Compose BOM | 2024.06.00 |
| DataStore and Room | 1.1.1 and 2.6.1 |

## Build

Install JDK 17, Android SDK Platform 34, Build Tools 34.0.0 and platform-tools. Point `JAVA_HOME` and `ANDROID_HOME` to those installations. The first build may need network access for tooling and dependencies.

```sh
export GRADLE_USER_HOME="$PWD/.local/gradle"
export ANDROID_USER_HOME="$PWD/.local/android"
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain
```

The local APK is `app/build/outputs/apk/debug/app-debug.apk`. On Windows, use `gradlew.bat` and the corresponding environment variable syntax.

## Install or update

Download the APK and checksum from the GitHub pre-release. Verify the download with `sha256sum -c DroidLab-v0.3.0-alpha-debug.apk.sha256` from the download directory. The APK is a **debug-signed development build for personal testing**.

With an authorized USB debugging device connected, run `adb install -r DroidLab-v0.3.0-alpha-debug.apk`. Add `-s DEVICE_SERIAL` before `install` if ADB lists multiple devices. An in-place update requires a compatible signing certificate. A locally built APK may use a different debug certificate.

## Testing and known limitations

Version 0.3.0-alpha passed 22 unit tests and assembly. Android lint reported zero errors and 39 warnings. Physical handset checks covered an in-place update, preservation of preferences and representative NotiFlow data, and focus session start, pause, recovery, resume, finish and profile restoration.

- Android may deliver notification alerts before NotiFlow can act. Opening relies on a valid action or a launchable originating app. A successful launch from a valid content intent still needs handset verification.
- Usage totals estimate observed foreground activity. Limits warn on refresh, and Android may delay background completion alerts.
- Granted usage measurement, DND behavior and broader device accessibility checks still need verification. See the [progress log](docs/PROGRESS.md).

## Roadmap and development

`main` holds the verified checkpoint. New work uses feature branches based on `develop`. FileLab and SystemLab are planned for the next milestone. UI refinement and broader optimization are deferred. See the [roadmap](docs/ROADMAP.md), [changelog](CHANGELOG.md), [contribution guide](CONTRIBUTING.md) and [security policy](SECURITY.md).

## License status

DroidLab does not yet have a project-wide license. Access to this private repository does not grant redistribution rights. Dependencies and the Gradle wrapper retain their upstream licenses. See the [third-party license inventory](docs/THIRD_PARTY.md) and the [Gradle wrapper notice](gradle/wrapper/NOTICE).
