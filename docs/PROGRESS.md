# Progress
Initial state before implementation — starter specifications only, with no Android build or device testing.
Record each implementation session here: date, changes, commands, test results, blockers and next task.

## 2026-12-10 · Foundation implementation

The session began on a clean main branch containing the four specification files. Implemented the single-module Kotlin/Compose application, six registry-driven detail routes, dashboard, automation and settings. A lifecycle-aware view model owns the preference flow. DataStore saves module visibility, profile and appearance. The shared detail screen presents each module’s planned features and implementation status.

### Environment and build

- Checked `git status --short --branch`, `git --version`, `java -version`, `javac -version`, local SDK package directories, Gradle distributions and Maven caches. Git is 2.56.1. The system JDK is 27.0.1.1 and the selected build JDK is OpenJDK 17.0.21.1.
- Installed SDK platforms include 34 and 37.0. Installed Build Tools include 34.0.0, 36.0.0 and 37.0.0. Selected platform 34 with Build Tools 34.0.0, AGP 8.5.2 and Gradle 8.9 from the local environment. Pinned Kotlin 1.9.24 and its matching Compose compiler 1.5.14.
- Bootstrapped the wrapper from local Gradle tooling after inspecting its Apache 2.0 licensing. The distribution URL has a pinned SHA-256. Build commands and installation instructions are in the README.
- Compose UI, DataStore and supporting Kotlin dependencies needed downloads. The first sandboxed `./gradlew --offline :app:testDebugUnitTest` exited 1 before task execution with “Could not determine a usable wildcard IP for this machine.” The approved wrapper run resolved dependencies with local sockets and repository access. Build caches are under the ignored project-local `.local/`.
- Reviewed the merged manifest. It has one launcher Activity, AndroidX initialization components and an app-scoped signature permission. It declares no services, Internet permission or sensitive device access.
- The first assembly packaged DataStore’s shared counter native library unstripped. APK signing and test results are recorded below.

### Verification and handoff

- An intermediate rebuild failed at `:app:processDebugResources` with “resource mipmap/ic_launcher (aka com.nammagamingtamil.droidlab:mipmap/ic_launcher) not found.” The incremental merge recorded the moved icon but omitted the merged resource. Restoring its API 26 adaptive-icon folder corrected linking. Added the monochrome launcher layer and explicit backup settings for both Android 12+ and earlier releases.
- `adb devices` returned an empty list. The SDK has no emulator or system image. Physical-device navigation, Back, preference persistence after relaunch, light/dark/system appearance, rotation, compact screens and TalkBack remain unverified.
- Next milestone step is a handset acceptance pass. After device installation approval, open each shortcut and return, hide and re-enable a shortcut, select a profile, change themes, and relaunch. Check that choices persist and controls remain usable after rotation, at large font sizes and with TalkBack. Resolve findings before starting NotiFlow.

Final run from an empty app build directory on December 10:

| Check | Result |
| --- | --- |
| `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` | Exit 0 in 34 seconds. 54 tasks executed, one up-to-date. |
| JUnit XML | 4 passed, 0 failed, 0 errors, 0 skipped. |
| Android lint | 0 errors and 19 warnings. 18 dependency or AGP version advisories and one redundant API qualifier on the launcher icon folder. |
| `apksigner verify --verbose` | Verified APK Signature Scheme v2, one signer. |
| `aapt dump badging` | Package com.nammagamingtamil.droidlab, version 0.1.0-alpha (1), min SDK 29, target SDK 34, launcher MainActivity. |
| Debug artifact | `app/build/outputs/apk/debug/app-debug.apk`, 22,220,189 bytes. |
| SHA-256 | `2d01e75b5c3694dd16a340ea36dcb13f56292716133185dece4a6164a7847d95` |


## Foundation owner acceptance

The owner reports personally installing and testing v0.1.0-alpha on a physical Android phone and that it worked smoothly. This supersedes the earlier pending acceptance status. Individual checks remain unspecified.

## NotiFlow 0.2.0-alpha implementation

Added a system-bound listener, versioned Room storage, independent NotiFlow DataStore preferences, live connection state, inbox, rule editor and simulation, insights and suggestions. Added tests for rule precedence, case-insensitive conditions, midnight ranges, protection, classification, deduplication, retention policy and analytics. Preserved Foundation options and incremented the app version code from 1 to 2. The Gradle, SDK and Compose baseline is unchanged. Room 2.6.1 is pinned and uses Kotlin 1.9.24 kapt.

The first Gradle attempt failed because a versioned kapt plugin alias requested a version for a plugin already on the Kotlin classpath. Applying the existing classpath plugin by ID resolved it. Subsequent builds compiled Room and the integrated app. Final verification and device results follow below.

### Build and package verification

- A later run failed at `:app:compileDebugKotlin` because `NotiRepository` referenced a missing `NotiDao.guardedHistory` method. Added the DAO query and reran all requested tasks.
- `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` exited 0 in 1m 15s. JUnit reported 14 passed (4 Foundation and 10 NotiFlow), zero failures, zero errors and zero skipped.
- Lint reported zero errors and 38 warnings (24 version advisories, 12 plural-resource suggestions, one KSP recommendation and one launcher qualifier warning). The build also reported a kapt test-processor option warning and a Gradle deprecation summary.
- `aapt dump badging` confirmed `com.nammagamingtamil.droidlab`, version 0.2.0-alpha (2), minimum SDK 29 and target SDK 34. The merged manifest declares the signature-protected listener, Room’s unexported invalidation service and the existing AndroidX initialization components. It retains disabled backup and requests no Internet permission.
- `apksigner verify --print-certs` verified the artifact and matched its certificate to the v0.1.0-alpha APK pulled from the phone for inspection. Debug artifact `app/build/outputs/apk/debug/app-debug.apk` is 23,615,589 bytes. SHA-256 `b1fbe7f3cdbcf5f66d907a82722a9ec286f56a2b55efe145b92bc2273785f048`.

### Handset upgrade

ADB identified one authorized handset. `adb -s DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk` returned `Success`. Package inspection confirmed version code 2 and version name 0.2.0-alpha. The SHA-256 of `files/datastore/foundation.preferences_pb` matched before and after the upgrade.

Automated UI checks on the handset observed a cold launch, the Foundation dashboard and appearance page, Back navigation, NotiFlow’s permission-required onboarding, the Rules screen, the empty Insights count, Smart Suggestions and the NotiFlow capture controls. A force-stop and explicit launch reported a second successful cold start. Android’s notification access settings opened for the owner to handle the grant. Live notification checks depend on that manual consent.

After the owner granted notification access through Android Settings, the listener connected on the handset. The first UI automation attempts stopped at the search field and the off-screen onboarding button. Locating the Compose editable field by its accessibility bounds and enabling capture from NotiFlow Settings resolved those harness issues.

The automated handset checks exercised a synthetic shell notification with an exact search filter, College / Work classification, pinning and Android-confirmed snoozing for 15 minutes. A second synthetic notification received Android-confirmed dismissal. The rule editor simulated a synthetic-title Priority rule and showed zero matches before posting the test item. After saving the rule, the posted item displayed its rule name and applied outcome. The automatic shade-action master switch remained off throughout these tests.

A separate in-memory SQLite smoke check used the exported Room schema and the DAO cleanup queries. It confirmed that expired inactive rows are removed, current active rows and unexpired snooze guards survive, and the cap keeps the newest inactive row.

The final correction prevents pausing capture from marking still-present Android notifications as removed. The three Gradle tasks passed again in 1m 8s with 14 tests and the same 38 lint warnings. The final artifact remains 23,615,589 bytes and its verified SHA-256 is `a39ada56419636c795aba8a115796543a15a540c464b463ede430541dbb39569`.

The final APK was installed with a second `install -r`. Version code 2 and listener reconnection were observed, and the Foundation preferences checksum still matched. Capture was restored to off after the smoke tests and the owner’s notification access grant remained active. Filtered crash diagnostics showed zero DroidLab process markers on the handset test date. An earlier PID-only result was from a November 15 crash entry and did not identify DroidLab.

Remaining device coverage includes permission revocation and re-grant, elapsed snooze return, automatic destructive rules with the master switch enabled, and large-font and TalkBack checks. The next milestone remains FocusOS.

## FocusOS + NotiFlow hotfix 0.3.0-alpha

The owner reports that Foundation and NotiFlow work smoothly on the physical handset. Added FocusOS sessions, history, profiles, Usage Access analytics, app limits and optional DND. NotiFlow now opens current notification actions through the active Activity with Android 14 sender options and falls back to the app launcher. Room 1→2 adds a profile scope for rules with a global default for all existing rows. Build tooling and dependencies stay on the previous versions.

- First integrated assembly and unit tests succeeded. Lint failed on the unguarded Android 12 PendingIntent query and the protected-permission check for user-managed Usage Access. Guarded the call and annotated the Usage Access declaration.
- Final `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` passed in 1m 44s. JUnit reported 20 passed, zero failures, zero skipped. Lint reported zero errors and 39 warnings.
- Executed the migration SQL against the exported v1 schema with synthetic legacy history and rule rows. Both survived, the old rule became global, and the resulting column matched Room's exported v2 schema.
- `apksigner` verified the debug APK and matched it to the installed v0.2 certificate. `aapt dump badging` confirmed `com.nammagamingtamil.droidlab`, version 0.3.0-alpha (3), min SDK 29, target 34. The merged manifest retains the protected listener, disables backup and requests no Internet permission. Artifact `app/build/outputs/apk/debug/app-debug.apk` is 23,751,281 bytes, SHA-256 `e2bda4c7170e04931f970f2fdae789fd9fbdc4c45a3eb0d55ef5f24c33058fb3`.
- Installed with `adb -s DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk` on the only authorized device, a physical handset. Install returned Success, package inspection reported version code 3, and the Foundation and NotiFlow DataStore checksums both matched their pre-upgrade values.
- The shell notification command rejected the synthetic activity PendingIntent with `Permission Denial: getIntentSender() ... is not allowed to send as package android`. This prevented reproducing the original failure with that fixture. The source inspection found a sender path without Android 14 opt-in options that accepted a send without an exception as success.

- On the handset, automated UI checks observed FocusOS startup and a Coding session, pause persistence after stopping and relaunching the app, resume, finish, Normal profile restoration and the session in History. Usage Access and DND onboarding controls were visible. These special permissions were left for owner consent.
- A second synthetic shell notification without a content intent exercised Open app. The shell package has no launchable Activity on the handset, and NotiFlow showed the expected launch-error Snackbar.
- The final daily-focus-goal and ownership/retention tests passed the same three Gradle tasks in 1m 33s. Final JUnit totals were 22 passed, zero failures and zero skipped. Lint remained at zero errors and 39 warnings. The final artifact is 23,755,921 bytes, SHA-256 `d6ab0e86ab1dd0245f873044893acddc62a4792afbb04478d8a1019bbe148467`, with the installed signing certificate matched.
- The final `install -r` succeeded after a wait in the device installer. Both preference checksums still matched. The on-device NotiFlow Rules and Inbox screens showed the synthetic rule and the synthetic history row created before the upgrade, verifying representative data survived the migration.

## GitHub checkpoint preparation

The owner reports the current app works well on their handset. This checkpoint packages the verified Foundation, NotiFlow and FocusOS work and leaves UI refinement and broader optimization for later milestones.

The existing Git history contained one documentation commit. The publication copy removes handset identifiers and keeps APKs, caches, signing material and device test data local. Reviewed resolved runtime licensing and retained the Gradle distribution license and notice.

The checkpoint Gradle verification exited 0. The verified reports show 22 unit tests, zero failures or skipped tests, and zero lint errors with 39 warnings. The signed APK uses package `com.nammagamingtamil.droidlab`, version 0.3.0-alpha (3), minimum API 29 and target API 34. The release asset is 23,755,921 bytes with SHA-256 `d6ab0e86ab1dd0245f873044893acddc62a4792afbb04478d8a1019bbe148467`.

## 2026-12-10 · FileLab 0.4.0-alpha

Started `feature/filelab` from `develop` at `4f1c97a`, the commit tagged `v0.3.0-alpha`. Tracked files were clean. Preserved the existing untracked Codex CLI session note. Added the four FileLab tools and advanced the app to version code 4. There are no dependency, Android manifest, DataStore format or Room schema changes.

Explorer works with Android's scoped folder grants and keeps collisions separate. Native moves require provider support. ZIP extraction validates entry paths, conflicts, sizes, expanded bytes and CRC before retaining outputs. APK Lens uses the existing scoped launcher query and inspects user-selected APKs through Android. Exports contain only package files. See [FileLab](FILELAB.md) for limits and provider behavior.

### Build and review

- The first sandboxed offline Gradle attempt failed before task execution with “Could not determine a usable wildcard IP for this machine.” The local-socket retry ran the new tests against the baseline and stopped at `:app:compileDebugUnitTestKotlin` because the FileLab helpers did not yet exist.
- The initial integrated assembly stopped at `:app:compileDebugKotlin` because `androidx.lifecycle.viewmodel.compose` is absent from the existing dependencies. Wired FileLab through the Activity's existing ViewModel mechanism.
- Review identified a potential race when deleting originals after copying a folder and a missing count limit on implicit ZIP paths. Replaced emulated move with provider-native move, capped output paths and added regression cases.
- Final `./gradlew --offline :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` exited 0 in 2m 33s. All 31 tests passed (22 existing and 9 FileLab), with zero failures, errors or skips. Lint returned zero errors and 41 warnings, including two FileLab plural resource suggestions. kapt and Gradle also emitted their existing option and deprecation notices.
- `aapt` identified `com.nammagamingtamil.droidlab` 0.4.0-alpha (4), minimum SDK 29 and target SDK 34. Disabled backup and the absence of Internet, broad storage, full package visibility and installation permissions were confirmed in the APK. `apksigner verify --print-certs` verified the APK; its signer certificate SHA-256 matched the handset's installed v0.3 APK.
- Debug APK `app/build/outputs/apk/debug/app-debug.apk` is 24,481,285 bytes. SHA-256 `fbfad88eb666748e94f093aff93b7bb81774007a49c3edc7ae39877011edbff1`.

### Handset

- `adb install -r` succeeded and the package reported code 4 and version 0.4.0-alpha. The app launched. All three DataStore files and the main NotiFlow database matched their checksums immediately before and after install. The SQLite WAL and shared memory sidecars changed; byte checks on the main database alone do not validate every notification or rule.
- The FileLab entry opened and exposed Explorer, Archives, APK Lens and Integrity. Created a dedicated synthetic folder containing two short matching text fixtures, an empty move destination and the previous DroidLab APK for external inspection.
- At the initial handoff, the Android picker had opened and owner authorization for the synthetic folder was pending. The owner subsequently granted access and opened the folder in Explorer.

#### Handset follow-up · 2026-12-10

Tested the installed v0.4.0-alpha build on the authorized handset. File operations were limited to the dedicated DroidLab synthetic folder.

- **Explorer:** Observed files and folders in the authorized location. Searched for `fixture-abc` and verified that the unrelated matching-content fixture was filtered out. The file detail showed text MIME type, size and modification date, with Open and Share controls.
- **ZIP:** Selected `fixture-abc.txt` in Explorer and chose **Create ZIP**, using the previously authorized folder as the destination. Pulled the resulting `archive.zip` and verified its only entry and exact source bytes. `unzip -t` passed. Opened the ZIP through Archives, observed the entry and used **Extract all**. The extracted file in the new directory matched the fixture's SHA-256.
- **Integrity:** Selected `fixture-abc.txt` and observed SHA-256 `ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad`. Entered the known digest and observed the trusted-reference match. Selected the separate `fixture-match.txt` file and observed the two-file match.
- **APK Lens:** Searched by package name and inspected installed DroidLab. The screen reported `com.nammagamingtamil.droidlab`, version 0.4.0-alpha, minimum SDK 29, target SDK 34 and zero split APKs. Exported its base APK into the authorized folder. `adb shell sha256sum` matched the built APK (`fbfad88eb666748e94f093aff93b7bb81774007a49c3edc7ae39877011edbff1`). Opened the saved DroidLab v0.3 APK via the Android document picker and observed its 0.3.0-alpha version in APK Lens.

Split APK export, provider revocation, cancellation, and launching a separate app from Open or Share were outside this handset run. Only DroidLab APKs were inspected.

## 2026-12-11 · FileLab 0.4.1-alpha

Feature work continues on `feature/filelab`. The v0.4 implementation is checkpointed at `9224568` and its handset results at `c30f3ca`. GitHub reported `main` and `develop` at `4f1c97a` and the published v0.3.0-alpha prerelease at that checkpoint. No v0.4.1 release was published.

Explorer now opens archives and APKs directly. FileLab can browse directories, extract selected files, extract here or into a fresh folder, test an archive and preview eligible individual entries. ZIP retains the Java backend. RAR4, RAR5, TAR and TAR.GZ use pinned libarchive 3.8.11 and platform zlib. The [FileLab guide](FILELAB.md) covers limits and supported variants. [Third-party notices](THIRD_PARTY.md) records the alternatives, advisory review and licenses. The app requires no new Android permissions or data migrations.

### Build and fixture verification

- `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest --console=plain` succeeded with JDK 17. All 38 JVM tests passed, with zero failures, errors or skips. Lint reported zero errors and 43 warnings.
- `python3 scripts/verify-filelab-fixtures.py` verified six independent reference fixtures. The production JNI/Kotlin host suite also passed 21 checks, including known SHA-256 values, selective extraction, cancellation, invalid format, interrupted RAR4 and RAR5 copies, truncated gzip, rejected links and unsupported RAR variants. The fixtures include a 20,131,111-byte compressed RAR4 payload.
- During verification a mismatched gzip payload exposed a crash in error handling after native reader initialization failed. The adapter now reports an invalid archive. The host suite exercises that case. The RAR5 reader now also verifies that declared blocks fit the input and that the archive reaches its end record. Libarchive could otherwise report end-of-file on an interrupted copy. The Android test fixture uses the .tgz extension so Android packages its compressed bytes intact.
- Debug APK: `com.nammagamingtamil.droidlab` 0.4.1-alpha (5), minimum API 29, target API 34. Size 26,163,528 bytes, an increase of 1,682,243 bytes over v0.4.0. SHA-256 `93cfc48c29f40ea7ba3982e486e03f515478eefc5c9ce22d8f6bbbd455bf26fe`. The APK contains the native decoder for all four Android ABIs and the libarchive license asset. Its signing certificate matched the installed v0.4.0 APK. Android backup remains disabled.

### Handset verification

- Verified the completed split export of the Files app. A fresh pull of the ZIP contained exactly the installed base, arm64, English and xxxhdpi APKs. SHA-256 matched the corresponding installed file for all four. The explicitly labeled base-only export independently matched the installed base APK (`0349e6e1bc7de06a1a3663bebfa48c7405f85a0cf4f975f488c777a5ecaef471`).
- The handset installer accepted the test companion separately. After confirming DroidLab was still on code 4, retried the app-only `adb install -r`, which succeeded. Android reported code 5, version 0.4.1-alpha. No uninstall or app data clearing was used. All three Foundation, NotiFlow and FocusOS DataStore files matched their pre-update checksums. The active NotiFlow database, WAL and shared-memory files changed; their file checksums cannot establish row-level preservation.
- The custom instrumentation runner completed eight cases in a new child of the authorized synthetic SAF folder. For each of six archives, the production reader listed entries, read the archive for integrity, extracted everything and separately extracted one selected file. All resulting paths, empty directories and file hashes matched the fixture expectations. Covered stored and compressed RAR4, compressed RAR5, ZIP, TAR and TAR.GZ, including Unicode names. The other two cases verified ZIP collision preservation, readable temporary preview bytes, cancellation cleanup, and rejection of invalid paths and corrupt input without retaining outputs.
- Explorer UI tests on the arm64 Android 16 handset opened RAR4 and RAR5 directly from the file list, ran Test archive, and verified full named extraction and selected extraction against reference SHA-256 values. The RAR4 run included a nested folder and an empty directory.
- On December 12, the corrected APK and updated test companion installed in place. Both installed APK hashes matched the final build outputs. The eight synthetic SAF cases passed again, including rejection of interrupted RAR4 and RAR5 copies without retaining extraction output.
- Explorer Open and Android Share delivered the synthetic `fixture-abc.txt` to the test companion. A separate application UID read the full file for both VIEW and SEND and returned its expected SHA-256 `ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad`.
- Cancelled an Explorer copy of a 384 MiB synthetic file after detecting 8,519,680 bytes in the partial destination. Explorer reported cancellation. The partial file was removed, the original SHA-256 matched its pre-copy hash, and the existing directory entries were unchanged.
- FileLab's Forget access action removed the persisted read/write grant for the synthetic folder, and Explorer removed the location from its list. After the owner reauthorized the same folder in Android's picker, the persisted read/write grant returned and Explorer reopened the synthetic fixture.

## 2026-12-12 · AudioScope 0.5.0-alpha

Created `feature/audioscope` from the verified FileLab commit `f75807a`. The checkpoint and the untracked local session note were preserved. Selected QuickBuds v6.5.1, commit `3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08`, for the Air 7 adaptation. Added its license and attribution to the private build. See [AudioScope](AUDIOSCOPE.md) and [third-party licensing](THIRD_PARTY.md).

AudioScope uses a foreground-only Bluetooth Classic RFCOMM session for the paired Air 7. Android Bluetooth audio and AudioScope's control link are displayed separately. AudioScope verifies the product identifier and capability bitmap, then reads device state. Setting requests require an explicit user action and are checked against device responses. Bluetooth permission is obtained via Android's Nearby devices prompt. Automatic FocusOS/profile writes are deferred.

### In-place update and consent

The first code-6 debug build installed over v0.4.1-alpha using `adb install -r`. The package and signing certificate matched, and the installed APK hash matched the local candidate. Foundation, FocusOS and NotiFlow preference file hashes and the main NotiFlow database hash were identical immediately before and after this install. The Android Nearby devices denial test returned to AudioScope's permission explanation. The app offered the normal Android permission prompt again.

### Build and automated verification

`./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --offline --console=plain` passed with JDK 17. All 57 JVM tests passed, including the 38 FileLab checkpoint tests and 19 AudioScope cases. Lint reported zero errors and 43 warnings. Verified the six existing archive references again and passed all 21 FileLab host JNI checks. The staged milestone leaves FileLab source, Room schemas, instrumentation and native dependencies byte-for-byte at the FileLab checkpoint.

The debug APK is `com.nammagamingtamil.droidlab`, version 0.5.0-alpha (6), min API 29 and target API 34. It is 25,682,737 bytes with SHA-256 `85aa0cb98c1adcf9bd3d90aaa213bfbf3cea217e15f40b33fdcfa2342d02ea70`. The manifest adds the scoped legacy Bluetooth and Android 12+ Bluetooth Connect permissions. The package includes the pinned upstream GPL and attribution assets.


The final APK also installed in place with matching package, signing certificate and artifact hash. All three preferences and the main NotiFlow database matched their checksums across that install. The handset relaunched to the Android Nearby devices prompt. The device-control tests require the owner to grant access in the prompt before a control link can be opened.

### Physical realme Buds Air 7

The owner granted Nearby devices through the Android dialog after the denial test. The final app detected the paired Air 7 and displayed Android audio as connected. Its separate RFCOMM device-control session reached Ready. Observed battery with the case lid open was 100% left, 100% right and 40% case.

Noise control changed from Normal to Noise cancellation, and the earbuds confirmed the change. Restored Normal and verified the restore. EQ changed from Natural to Clear bass, then back to Natural. Both EQ values were confirmed by device readback.
Gaming mode readback changed from off to on, then confirmed the restore to off. The first automation attempt did not confirm a change. The retry and restore were verified with the switch in view.
With both earbuds returned to the case, closing the lid interrupted Bluetooth audio and the control session. After the owner reopened the case, AudioScope transitioned from Reconnecting to Reading device settings to Ready without a manual reconnect.

The existing FileLab Android test companion ran against the final v0.5.0-alpha app. All eight synthetic archive cases passed on the handset, including exact hashes after full and selective extraction and cleanup on collision, cancellation and malformed input.

After the test companion restarted the app process, DroidLab relaunched with the paired device list and waited for an explicit Connect controls action. The new control session read Natural EQ and reported ANC. Restored Normal again and verified both current values.

## 2026-12-12 · AudioScope 0.5.1-alpha

The owner rejected v0.5.0 after earbuds disconnected when switching applications. Reproduced the RFCOMM teardown on the Air 7. Pressing Home closed the same manufacturer control handle; returning showed Control connection closed. Android A2DP stayed connected on AAC at 44.1 kHz / 16-bit during this idle baseline. There was no playback, so it did not reproduce or rule out the reported audible interruption.

Source review traced closure to Compose `ON_STOP` and disposal calling the ViewModel's stop, cancelling the job and closing the vendor socket. Pinned QuickBuds owns its socket in an Android service. AudioScope now owns its socket and bounded reconnect loop in a non-exported `connectedDevice` foreground service. UI stop only releases local discovery resources. The service notification uses existing NotiFlow protection for ongoing foreground services.

Battery timestamps are independent. Partial reports keep earlier observations, and a stale or missing case can trigger a 10-second identity-filtered scan on Android 12+ if scan consent is granted. Advanced Audio uses the verified Air 7 quality switch and separates model support from codec status. See [AudioScope](AUDIOSCOPE.md).

### Build and installation

The requested offline Gradle assembly, unit tests and lint succeeded with JDK 17. All 66 JVM tests passed, including the existing 57. Lint reported zero errors and 44 warnings. The additional warning is the Android 31+ `neverForLocation` manifest attribute on the Android 29 minimum build.

The signed APK is `com.nammagamingtamil.droidlab`, 0.5.1-alpha (7), 25,242,081 bytes. SHA-256 `026e8cd3ffcd88a802272060b161a6bff0c3f6a531f8f4e5574120688f4bf3bc`. Package and signer matched the prior installation. The in-place update succeeded and the installed APK matched the local artifact. The three preference files and main NotiFlow database matched their pre-update checksums.

### Handset

The final build connected its foreground service to the Air 7 and showed 100% left, 100% right and 40% case. Android reported active A2DP playback on AAC, 44.1 kHz and 16-bit. Ten switches between DroidLab and the owner's media player retained the same open RFCOMM handle and active A2DP playback across all sampled transitions.
During a Home-screen run, all 26 diagnostic samples over 5 minutes 8 seconds reported active A2DP playback, the foreground service and the same open RFCOMM handle. The owner confirmed playback remained audible during switching and lock/unlock. Returning from Home, opening FileLab and returning to AudioScope reused the same control connection. Disconnect controls closed that RFCOMM handle and stopped the foreground service while A2DP stayed connected and playing. Reconnect opened a new vendor handle and reported the three battery readings again.

Advanced Audio showed the Air 7 model codec list and the high-quality preference as off. The device did not return a trustworthy negotiated codec to AudioScope, which showed Unknown. Android diagnostics separately verified AAC 44.1 kHz / 16-bit during playback.
ANC, Transparency, EQ and gaming mode each changed and were restored with device readback. The owner closed the empty case with the buds outside. AudioScope retained the earlier 40% reading with its timestamp and marked it stale through a refresh. The optional case scan request used Android's normal permission flow. Android extended the existing Nearby devices grant without a separate dialog. A BLE-sourced reading and a fresh denial/recovery cycle were not confirmed. The service notification was present on the low-importance channel with ongoing and foreground-service flags.

LHDC negotiation and a successful high-quality write remain to be tested on a confirmed compatible link. The A2DP stream on this handset was AAC during the media runs.

With both buds inside, closing and reopening the case produced Reconnecting, Reading device settings, and Ready. All three fresh levels returned at 100%, 100% and 40%. The earbuds reported ANC after their case cycle. AudioScope restored and confirmed the original Normal mode. Natural EQ also matched the original readback.

### Release checkpoint

The owner accepted v0.5.1-alpha as a development checkpoint after testing application switching, media playback and AudioScope. The owner also reported LHDC working. The recorded diagnostics measured AAC. Detailed LHDC negotiation and BLE-sourced charging-case readings remain open verification items.

The owner approved GPL-3.0-or-later and publication through the existing public repository. The release includes project and upstream notices, a debug-signed APK with its SHA-256, and the exact tagged Corresponding Source with the pinned libarchive archive. Runtime components and upstream notices are documented in [THIRD_PARTY.md](THIRD_PARTY.md). [Corresponding Source](CORRESPONDING_SOURCE.md) · [v0.5.1-alpha prerelease](https://github.com/Kishore-kumar-007/DroidLab/releases/tag/v0.5.1-alpha)

The checkpoint Gradle invocation completed with JDK 17 and the unchanged offline toolchain. The test reports show 66 tests, zero failures, errors or skips. Lint reported zero errors and 44 warnings. The release APK matched the verified handset checkpoint hash and reports version 0.5.1-alpha (7), min SDK 29 and target SDK 34.

## 2026-12-12 · Antigravity onboarding and developer tooling

Onboarded Antigravity in the isolated `DroidLab-AG` worktree on `chore/ag-tooling` from the `v0.5.1-alpha` checkpoint (`5a557d2`), preserving the primary `Project DroidLab` working tree and its interrupted ArchLink prototype untouched. Verified discovery of all 21 global skills under `~/.agents/skills/` plus built-in Antigravity skills, and created six workspace skills under `.agents/skills/`: `droidlab-build`, `droidlab-adb-testing`, `droidlab-regression`, `droidlab-ui-ux`, `droidlab-agent-handoff`, and `droidlab-release`. Updated `.gitignore` (`/.agents/*` + `!/.agents/skills/`) to track the six skills while keeping other local agent configs, credentials, caches, and session files ignored.

Added `docs/HANDOFF.md`, `scripts/bootstrap-worktree.sh` (auto-detecting the primary checkout, refusing overwrites, and enforcing `0700`/`0600` permissions on copied `.local/android/debug.keystore`), and `GRADLE_RO_DEP_CACHE` fallback support in `scripts/test-filelab-native.sh`. Refined `droidlab-regression` so existing modules stay offline while allowing explicitly approved local networking for ArchLink without telemetry or unauthorized external communication. Bootstrapped `DroidLab-AG/.local/` (cached `libarchive-3.8.11.tar.xz`, Gradle wrapper `8.9`, and the project's `.local/android/debug.keystore` matching the `v0.5.1-alpha` signer SHA-256 `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2`, distinct from `~/.android/debug.keystore`) while reading Maven artifacts via `GRADLE_RO_DEP_CACHE` without modifying Codex's `.local/` files.

### Verification

- `sh scripts/prepare-filelab-native.sh`: verified `libarchive-3.8.11.tar.xz` SHA-256 (`OK`).
- `./gradlew --offline :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` (JDK 17, `GRADLE_RO_DEP_CACHE`, prior to final docs/`.gitignore`/skill cleanup with no application or build changes afterward): exit 0 in 6m 1s (`67 actionable tasks: 67 executed`); 66 JUnit tests passed (0 failures, 0 errors, 0 skipped); lint reported 0 errors and 20 warnings (`PluralsCandidate` 15, `UsableSpace` 2, `UnusedAttribute` 1, `ObsoleteSdkInt` 1, `KaptUsageInsteadOfKsp` 1; online dependency-version checks skipped offline).
- `app/build/outputs/apk/debug/app-debug.apk`: 25,242,081 bytes, SHA-256 `b2dcda63a5f165e3a3c90055925df0036c6df8e34028c9a75feaccb84a160576`; `aapt dump badging` reports `com.nammagamingtamil.droidlab` `0.5.1-alpha` (`7`), min SDK 29, target SDK 34; `apksigner verify --print-certs` confirmed the matching `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2` debug certificate.
- `bash scripts/test-filelab-native.sh` (with `GRADLE_RO_DEP_CACHE`): exit 0; all 21 host FileLab JNI smoke checks passed.
- `python3 scripts/verify-filelab-fixtures.py`: exit 0; all 6 archive fixtures verified.
- Post-edit checks: all 6 skills passed `quick_validate.py`; `sh scripts/bootstrap-worktree.sh` and `git check-ignore` verified `.gitignore` and script idempotency.
- `adb devices -l` showed one connected handset; no APK was installed on the phone per onboarding constraints. Next steps: review/merge `chore/ag-tooling` when appropriate and separately resume/review Codex's ArchLink WIP in `Project DroidLab`.

## 2026-12-12 · ArchLink prototype checkpoint

Moved the existing ArchLink changes onto `feature/archlink` from the integrated `v0.5.1-alpha` checkpoint (`5a557d2`). Reviewed and fast-forwarded the independent developer tooling commit `95a83fa` onto the feature branch. The published checkpoint, `main` and `develop` were left intact. The prototype is version `0.6.0-alpha` (8).

The resumed implementation adds local IPv4 discovery, a user-controlled connected-device service, a KDE Connect protocol 8 transport, certificate and pairing-code checks, persisted certificate pins and paired-only plugin dispatch. It can use an eligible Wi-Fi network while cellular is the handset's default. The peer certificate validation and pairing-code requirement stay in place during troubleshooting.

- JDK 17, pinned SDK and native toolchain: `./gradlew --offline :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` passed. All 80 JVM tests passed, including 66 existing tests and 14 ArchLink tests. Lint reported 0 errors and 23 warnings. All six FileLab archive fixture hashes and the pinned libarchive archive checksum verified.
- The handset accepted the update with `adb install -r`. The package, version code and signing certificate matched expectations. The installed APK was 26,282,261 bytes with SHA-256 `871b784f978f6d47d44b131a7ee66b26a023812bd09c281d656fff35dcc49642` at `app/build/outputs/apk/debug/app-debug.apk`. No application data was cleared. Three existing DataStore files matched before and after the diagnostic update. The active NotiFlow database checksum changed during that update, so this run does not establish row-level preservation.
- With the existing Arch Linux KDE Connect 26.08.3 installation, the handset started its foreground service and opened the TCP listener over the phone hotspot. UDP discovery and TCP identity exchange reached the TLS stage in both connection directions. The TLS handshake failed before pairing. No device trust was added.
- Full KDE pairing and unpairing, persisted trust after restart, connected-session lifecycle, actual desktop media controls and coexistence with active AudioScope playback remain unverified. File transfer and NotiFlow synchronization remain unimplemented. Resolve the TLS handshake before expanding the module.

## 2026-12-12 · ArchLink connection correction

- Reproduced the original hotspot failure with KDE Connect 26.08.3. The handset logged `SSLHandshakeException` and Android NativeCrypto reported `Could not sign message in EcdsaMethodDoSign!`. The pinned Android and desktop LAN providers confirmed the existing inverted TCP/TLS roles and v8 identity exchange. DroidLab's Android Keystore EC key lacked `DIGEST_NONE`, which Conscrypt needs to sign a digest computed by TLS. An isolated change to the key specification and alias completed mutual TLS and accepted the encrypted identity on the same phone and desktop. Certificate validation and verification-code confirmation were retained.
- Adapted the upstream `_kdeconnect._udp` DNS-SD convention and its resolved-address-to-UDP flow. Opening ArchLink starts discovery. Optional IPv4 entry moved to Settings → Advanced connection settings. Available devices initiate pairing on tap and paired devices reveal controls on tap.
- The corrected discovery APK installed in place with the matching signer. Opening ArchLink on the phone hotspot made the real desktop reachable without address entry or a desktop refresh. This test did not isolate DNS-SD from UDP broadcast. The desktop and phone produced matching pairing codes. The intermediate build did not establish stable paired reachability on both devices.
- The discovery build passed the pinned JDK 17 offline `assembleDebug`, `testDebugUnitTest` and `lintDebug` invocation. All 81 tests passed, including the new subnet regression. Lint reported 0 errors and 25 warnings. The updated signer-matched APK was version `0.6.0-alpha` (8), 26,283,461 bytes, SHA-256 `375ecb09ed1b60271dff9e6c4377d605854035a1a552ad8593d81d007a0c9d50`. Three existing DataStore checksums matched across this install. The active NotiFlow database checksum differed, and row-level preservation was not measured.
- The pairing correction serializes TLS promotion per device and suppresses plugin dispatch until certificate trust is persisted. It passed the same three Gradle tasks (81 tests, zero failures or skips, lint 0 errors and 25 warnings). The pairing correction APK was 26,283,461 bytes, SHA-256 `d51737bc6bc49c99358e8054892d139734d072bed8a139365e797b0cb2ade3ec`. The in-place update matched the installed signing certificate and package. The three checked DataStore files and NotiFlow database checksum matched across that install.
- The pairing correction rediscovered the desktop without address entry. After the phone-originated code confirmation and a DroidLab force-stop/relaunch, the phone showed **Paired and reachable** and KDE Connect reported the peer paired and reachable. The UI automation initially missed the confirmation transition, but the subsequent independent endpoint checks established persisted trust.
- The desktop sent a real KDE Connect ping which appeared in ArchLink before and after a forced stop and relaunch. The desktop kept the phone paired and reachable across Home and return. DroidLab's Play and Pause each changed the playback state of the synthetic MPRIS player running on the actual desktop session.
- Unpairing in DroidLab removed trust on both endpoints, closed the connection, and made paired controls unavailable. A new request initiated on the desktop completed after comparing the handset and desktop verification codes. Both endpoints again reported paired and reachable. An unpaired wire-level plugin injection was not part of this handset test.
- A physical hotspot interruption could not be arranged during this run. Normal shared Wi-Fi and isolated DNS-SD-only discovery remain unverified. A completed KDE Connect connection with cellular data still available was verified on the phone hotspot.
- Later crash-buffer inspection showed that the initial unpair and explicit-stop actions also threw `NetworkOnMainThreadException` from Conscrypt's TLS shutdown write. AudioScope and ArchLink had coexisted before that crash: the Air 7 was playing over A2DP, both service records were present, and a real KDE Connect ping arrived in ArchLink. The lifecycle correction closes the underlying TCP socket to wake the reader and lets the reader thread clean up the TLS wrapper.
- The shutdown correction passed offline JDK 17 assembly, all 81 unit tests (zero failures or skips), and lint (0 errors, 25 warnings). All six FileLab fixture hashes verified. The installed signer-matched APK at `app/build/outputs/apk/debug/app-debug.apk` is version `0.6.0-alpha` (8), 26,283,461 bytes, SHA-256 `682e0234d1b890273b07c1c0a619104078236323e9cf8341a70da5caab96076f`. The ArchLink pins and the three existing module DataStore files matched across the final update, as did the NotiFlow database checksum. No data was cleared.
- On the shutdown correction, **Stop ArchLink** made the desktop report the phone unreachable while retaining trust and the same DroidLab process. AudioScope's service and A2DP playback were active before and after stop. **Refresh devices** reconnected with the existing pin. Unpair then removed trust on both endpoints and hid the paired controls without restarting DroidLab. A desktop-initiated pairing with matching verification codes restored a paired, reachable connection on both endpoints.

## 2026-12-13 · ArchLink v0.6.1-alpha integration stage

- Saved the handset-verified connection foundation on `feature/archlink` as recovery commit `1425dab`. Audited the pinned Android v1.37.6 plugin inventory against desktop 26.08.3. The stage adapts the upstream GPLv3 text/URL packet and MPRIS seek behavior using the existing verified LAN connection. The inventory documents remaining work and required permissions.
- The handset has the original KDE Connect Android package and service. The desktop had a remembered **realme GT 6T** record and a separate reachable **DroidLab** record. After updating, the same desktop device object reconnected with the saved pairing. The new display-name preference leaves the existing Android Keystore alias untouched. The original client was left in place.
- JDK 17 offline `assembleDebug`, `testDebugUnitTest` and `lintDebug` passed. All 84 unit tests passed without failures or skips. Lint reported 0 errors and 24 warnings. Version `0.6.1-alpha` (9) installed with the matching signer using `adb install -r`. The 25,854,689-byte APK has SHA-256 `7f52c746c4ad97b8a884bcb4ad30aa68a0047d2562e0e5afa227e5e198429761`. ArchLink pins, existing preference checksums and the NotiFlow database checksum matched across the update.
- KDE Connect 26.08.3 sent a synthetic text message and web URL. Both appeared in the paired device card. The Android resolver included ArchLink for plain-text sharing, and a synthetic ACTION_SEND payload reached the confirmation screen. Outbound clipboard-changing text and browser-opening URL tests were kept pending unless the corresponding desktop effects could be scoped to synthetic data.
- The synthetic MPRIS player on the actual desktop reported a 10-second seek and a volume change from 30% to 35% after the corresponding DroidLab actions. This exercised KDE Connect's desktop MPRIS plugin and left personal media sessions untouched.
- The outbound Android Share confirmation was exercised with synthetic text. A matching desktop notification could not be observed, so outbound receipt remains unverified. The test did not inspect the desktop clipboard. The remaining milestone work includes authenticated bidirectional file transfer, remote input, NotiFlow forwarding and the other pending plugins in the compatibility matrix.

## 2026-12-13 · ArchLink v0.6.2-alpha stabilization

- Adapted KDE Connect v1.37.6 Share and LAN payload framing. Payload connections require the same pinned certificate as the control connection and bind to the current local interface. Downloads reception uses pending MediaStore entries, an explicit saved receive preference, filename validation, exact byte counts, and partial-entry cleanup. Existing identity and pairing storage remain in place.
- Adapted the upstream System Volume plugin separately from MPRIS player volume. For the first handset build, desktop diagnostics showed EasyEffects at 60%, unmuted. DroidLab reported EasyEffects, and real desktop volume up, down and mute each changed the active sink. Restored the original sink state.
- The first handset build received a synthetic Unicode-named file (2,800 bytes) matching the desktop SHA-256. The empty file exposed a pending-entry creation issue. The correction opens the MediaStore output even for an empty offer and explicitly inserts on the primary shared media volume.
- Final build passed pinned offline JDK 17 assembly, all 87 JVM tests, and lint with 0 errors and 25 warnings. All six FileLab fixture hashes verified. Installed version 0.6.2-alpha (10) with the matching signer and no data clearing. The 26,396,185-byte APK SHA-256 is `346a909ee1dc232f23e21164b292382ef2c13c1245ebdebd0ff5c834899a40ee`. The checked DataStore files matched across installation. The live NotiFlow database checksum changed, so this update does not establish row-level preservation.
- On the final build, KDE Connect sent Unicode (2,800 bytes), empty and 100 MiB files to Downloads/DroidLab with matching SHA-256. Sending the Unicode file back through the Android document picker produced the original SHA-256 in desktop Downloads. A two-file desktop batch with identical filenames and distinct contents produced two separate matching files while DroidLab was outside the foreground. The same app process and paired endpoint stayed reachable across ten Home/app cycles.
- A handset-selected two-file batch also reached the desktop with both SHA-256 hashes intact after leaving DroidLab. The final APK changed real EasyEffects volume through up, down, slider and mute. On the temporary built-in speaker output, ArchLink followed the default change and volume up changed the physical sink. The initial speaker volume-down retest did not produce a measurable change. The original default and volume state were restored.
- After waiting for UI readback, the built-in speaker passed up, down, slider and mute on the final APK. Both sink states were restored and EasyEffects was returned as the default. The handset received a real KDE Connect ping with ArchLink and AudioScope services active and the Air 7 playing over A2DP. A second 100 MiB file matched SHA-256 with the handset screen asleep and A2DP still active.
- Incoming transfer cancellation was exercised on an active payload. The UI reported an incomplete transfer and the synthetic final path did not exist.
- Stopping ArchLink during a separate synthetic transfer left no final file. The desktop stayed paired and a restart of ArchLink re-established the trusted connection. The handset crash and ANR buffers showed no new DroidLab records during these checks. Android registered the file `ACTION_SEND_MULTIPLE` target.
- The owner opened the synthetic text file and shared it using the Android system Share menu. The desktop receipt matched SHA-256 and both synthetic copies were removed. Existing NotiFlow, FocusOS and FileLab screens passed handset smoke checks, and the FileLab native smoke suite and pinned archive checksum passed. EasyEffects again passed buttons, slider and mute after the trusted reconnection, and its original 60% unmuted state was restored.
- The verified checkpoint uses the existing `com.nammagamingtamil.droidlab` package and signer SHA-256 `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2`. Physical Wi-Fi/link interruption and desktop Bluetooth output were unavailable for separate checks. The stop/re-enable check exercised transport interruption and cleanup. APK and corresponding-source release assets are held locally pending the owner's publication decision.

## 2026-12-14 · SystemLab v0.7.0-alpha

- Created `feature/systemlab` from integrated `82fa65b`, the tagged v0.6.2-alpha release. Added Device, Monitor, Network and Security & Diagnostics to the existing module route. Android APIs and readable platform fields provide the measurements. Sampling is resumed-screen-only. Network requests are bounded, cancellable and initiated by an explicit action. The default report excludes network addresses and identifiers.
- Initial JDK 17 offline `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` succeeded, with 93 unit tests and 0 lint errors. The v0.7.0-alpha (11) APK installed in place with the original signer. Checked DataStore files, ArchLink pins and the NotiFlow database checksum matched across the update.
- Initial handset checks matched the device model to Android's system property, displayed RAM, internal storage and battery percentage, connected to a controlled TCP loopback listener through a temporary ADB reverse mapping, received three ICMP loopback replies, and calculated the expected IPv4 subnet mask. A DNS lookup for the reserved example.com test domain returned both IPv4 and IPv6 addresses. The default report omitted IP, gateway and DNS fields, permission review showed DroidLab's granted Internet permission, and the handset accelerometer displayed three live values.
- Pinned native source verification, all six fixture checks and the FileLab host native smoke suite passed.
- Final APK reverified with the same package and signer at version 0.7.0-alpha (11). It is 26,516,497 bytes with SHA-256 `7f5cf3f8da04ff671922f3d4f26ec6eb21c91880fed2d8e57921913e1816ff9c`. The checked preferences, ArchLink pins and NotiFlow database checksum again matched across the final in-place install. Final assembly, all 94 unit tests and lint completed with 0 errors and 30 warnings.
- On the final APK, the controlled TCP connection, three ICMP loopback replies with measured average round-trip time, and the subnet mask all passed again. No SystemLab permission or manifest additions were required.
- On the final handset build, SystemLab Monitor recovered in the same process after Home and return and remained usable after rotation. The original automatic rotation policy was restored. Checked crash and ANR buffers contained no new DroidLab records in this test window.
- The Air 7 control connection reached Ready and Android reported A2DP playback while SystemLab Monitor was active. ArchLink retained the saved desktop pairing on the handset and desktop, but the peer stayed offline after refresh and directed LAN discovery. A new ArchLink ping remained unverified and no unrelated ArchLink changes were made. No new runtime-permission prompt was introduced. Physical permission revocation and recovery were not exercised.

## 2026-12-14 · v0.7.1-alpha release-security review

- The owner's screenshot shows Play Protect's sensitive-data fraud-protection block in Downloads. Google's guidance identifies notification listener access as a signal for internet-sideloaded apps in India. NotiFlow's legitimate listener is the likely trigger. The original APK version and hash remain unknown.
- Reviewed listener consent, retention and automation, exported components, intent grants, paired ArchLink TLS, archive safeguards, public network diagnostics, disabled backup and release packaging. The release removes the DUMP-protected tooling receiver while retaining AndroidX profile initialization. ArchLink's externally launched share target now handles malformed stream extras and accepts file streams only from valid content URI candidates.
- The release variant is non-debuggable and unsigned by default. The opt-in local transition build uses the existing signer. Production key rotation remains pending owner decision and disposable-device testing.
- The affected handset was unavailable. Normal installation with Play Protect enabled, the final six-module handset regression and a fresh ArchLink desktop interoperability run remain pending. GitHub source and the downloadable candidate are held. No appeal, external scan or developer registration was submitted.
- JDK 17 and the pinned native toolchain passed `./gradlew --offline -PdroidlabTransitionalSigning=true :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease`. Each variant passed 95 tests with zero failures and skips. Each lint run reported 0 errors and 30 warnings. Pinned FileLab native source checksum, all six fixtures and 21 host native checks passed.
- Verified `app/build/outputs/apk/release/app-release.apk` as `com.nammagamingtamil.droidlab`, v0.7.1-alpha (12), non-debuggable with backup disabled. The APK is 21,200,422 bytes with SHA-256 `f8445aa5a3496655d86d013cf3e9c00890938ee49a401f9c91e1e1c504e35a78`. APK signature verification passed and matched the previously verified signer `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2`. No installation was performed for this candidate.

## 2026-12-15 · Final QA and Antigravity handoff

- From `feature/systemlab` at application commit `ef42c1f`, ran pinned JDK 17 clean debug/release assembly, both unit suites and both lint tasks offline. Each unit suite passed 95 tests with no skips or failures. Each lint variant had 0 errors and 30 warnings. The native source digest, all six fixture sets and 21 host native checks passed.
- Inspected the exact signed release (21,200,422 bytes) in [Final QA](FINAL_QA_REPORT.md). It is non-debuggable with backup disabled, and its certificate matches the installed package. Independent code review and the targeted dependency advisory review identified no confirmed new defect in the reviewed changes.
- The authorized `adb install -r` returned `INSTALL_FAILED_VERIFICATION_FAILURE: Install not allowed`. Version 0.7.0-alpha (11) remained installed. The exact v0.7.1-alpha (12) APK was staged in Downloads for normal installation with Play Protect enabled. Final handset, data-preservation and stress checks remain blocked. KDE Connect 26.12.0 reported zero reachable devices.
- Prepared a local QA handoff. GitHub and the downloadable release await explicit owner direction and applicable gates. See [ANTIGRAVITY_HANDOFF.md](ANTIGRAVITY_HANDOFF.md).

### Physical follow-up on the same release APK

- Owner chose D to continue testing. The primary handset accepted the APK through the normal Downloads installer with Play Protect enabled. Package Manager reported v0.7.1-alpha (12) and the Google package installer. The installed APK hash matched the clean build and the first-install timestamp was unchanged. The affected secondary handset was unavailable, so the original internet-sideload case remains open.
- All six module routes and Back passed. NotiFlow captured and found a synthetic title. FocusOS retained existing history and passed a labeled synthetic session start, pause, return, resume and cancellation. FileLab reused the saved synthetic grant and verified selected and full extraction hashes for ZIP, RAR4/5, TAR and TAR.GZ.
- SystemLab passed device-model matching, live RAM/storage/battery display, three local ICMP replies, controlled TCP connection with listener acceptance, /24 calculation and Monitor rotation. Thirty Home/return cycles kept the same process. The [QA report](FINAL_QA_REPORT.md) records observed PSS and sampled CPU.
- The desktop saw the original KDE Connect Android client while DroidLab's saved peer was offline. Temporarily stopping the original client with owner approval restored trusted reachability without re-pairing. Verified a real ping, SHA-256 on inbound 711-byte and 100 MiB transfers, two outbound picked files, and EasyEffects volume buttons and slider with the original desktop state restored.
- AudioScope reached Ready while A2DP was playing. AudioScope and ArchLink each had one service record before and after another verified 100 MiB transfer, with A2DP still playing. Detailed battery fallback, LHDC negotiation and the complete cross-module stress run remain open. Source and APK stay local.
- Follow-up confirmed real EasyEffects mute and unmute with original state restored, and explicit AudioScope control disconnect left A2DP playing. Reopened the original KDE Connect client. The already established DroidLab link remained paired and reachable. No DroidLab crash or ANR events were found in the observed window. The full integrated stress protocol and remaining owner-assisted checks are listed in the QA report.
- Foundation appearance choices persisted across activity relaunch, and the original appearance was restored. SystemLab generated a default report without IP, gateway and DNS fields. The release device observation window was about 20 minutes. No DroidLab ANR or crash events were observed.

### v0.7.1-alpha source-only publication

- The owner approved Option B. Integrated verified application commit `ef42c1f` and QA checkpoint `bc5b275` into GitHub `develop` and `main` by fast-forward. The existing release tags and v0.6.2-alpha download are preserved. The tested v0.7.1-alpha APK, checksums and Corresponding Source remain local.
- The primary handset normal installation passed. Affected-device internet-sideload verification, detailed Bluetooth battery/codec checks, full integrated stress coverage, initial KDE Connect coexistence, and the security review items in [Final QA](FINAL_QA_REPORT.md) are open. See [Antigravity handoff](ANTIGRAVITY_HANDOFF.md) to start refinement from the integrated checkpoint.

## 2026-12-15 · Antigravity Phase A baseline verification and backlog

- Verified worktree isolation in `DroidLab-AG` on `antigravity/refinement` at `17871fe` (`origin/develop` / `origin/main`), leaving the primary `Project DroidLab` checkout (`feature/systemlab`) and its `.local/` cache untouched (`modules-2.lock` timestamp unchanged). Verified `DroidLab-AG/.local/android/debug.keystore` matches the primary keystore byte-for-byte (`7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2`).
- Verified all 21 global skills and all 6 workspace skills under `.agents/skills/`. Noted that when the IDE session was launched in `Project DroidLab`, Antigravity's active workspace root and automatic `<skills>` injection still pointed to `Project DroidLab` rather than `DroidLab-AG` (currently identical content via `diff -rq`, but the IDE should be opened directly in `DroidLab-AG` for refinement).
- Reconciled [DROIDLAB_MASTER_CONTEXT.md](../DROIDLAB_MASTER_CONTEXT.md) and [HANDOFF.md](HANDOFF.md) with the integrated `v0.7.1-alpha` (`12`) checkpoint, and created [REFINEMENT_BACKLOG.md](REFINEMENT_BACKLOG.md) separating confirmed findings (`P0`–`P3`, `Deferred`) from unverified `FINAL_QA_REPORT.md` matrix items.

### Verification

- `sh scripts/prepare-filelab-native.sh`: `libarchive-3.8.11.tar.xz: OK`.
- `python3 scripts/verify-filelab-fixtures.py`: exit 0; all 6 archive fixtures verified.
- `bash scripts/test-filelab-native.sh` (with `GRADLE_RO_DEP_CACHE`): exit 0; all 21 host FileLab JNI checks passed.
- `./gradlew --offline -PdroidlabTransitionalSigning=true clean :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease --console=plain`: exit 0 in 9m 11s (`142 actionable tasks: 142 executed`); `testDebugUnitTest` 95/95 passed, `testReleaseUnitTest` 95/95 passed (0 failures, 0 errors, 0 skipped); `lintDebug` and `lintRelease` each reported 0 errors and 30 warnings (+ 1 informational entry).
- `app/build/outputs/apk/debug/app-debug.apk`: 26,257,221 bytes (SHA-256 `1ef38adae01ee564c902c6f1afc8746a7f10032655c6e7b6c09629c785170258`); `app/build/outputs/apk/release/app-release.apk`: 21,200,422 bytes (SHA-256 `cd008bad22bb748c4022ef05b3a5c91c0096c1891c78af41a24a902da727683f`); `aapt dump badging` confirms `com.nammagamingtamil.droidlab` `0.7.1-alpha` (`12`), SDK 29–34, and `apksigner verify --print-certs` confirmed signer SHA-256 `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2` on both APKs.
- Next step: await the owner's collected bug/usability list before beginning Phase B code changes.

## 2026-12-15 · Antigravity v0.7.2-alpha reliability and power optimization

Audited power/lifecycle paths across all modules, revalidated all nine owner-reported code defects, investigated NotiFlow repeated notification opening, added TDD regression tests, implemented fixes in `DroidLab-AG` on `antigravity/refinement`, and bumped `app/build.gradle.kts` to `0.7.2-alpha` (`versionCode 13`).

### Changes implemented

- **Power & lifecycle (`P0-5`, `P2-1`, `P2-2`):** Removed the unconditional 15-second background cleanup loop in `NotiListener.onCreate()` (which ran DataStore reads and Room write transactions 24/7 whenever notification access was granted) and replaced it with a targeted one-shot 21-second `pendingExpiryJob` scheduled only when `issue()` leaves a pending request (`MainActivity.onResume`, settings updates, and fresh captures still run `clean()`). Reduced `ArchMdns` multicast lock timeout from 30s to 12s with synchronous main-thread `close()`. Capped `NotiScreen` `observe(flow)` error retries to 3 attempts with exponential backoff.
- **ArchLink (`P1-2`–`P1-5`, `P0-3`):** `ArchLinkService.connected()` now cancels `old.fileJob` and clears `old.incomingFiles` via `ArchPeerSlot.replace` when replacing an existing peer; incoming pings update `ArchViewState.notice` rather than `error`; `SEND_FILES` and `ArchLinkScreen` surface `al_share_failed` instead of silently dropping requests when inactive, unpaired, or busy; `ArchShareActivity` uses `isPlainTextMime` for MIME parameters (e.g., `text/plain; charset=utf-8`) and `validShareStream` rejects DroidLab's internal `${applicationId}.filelab.preview` `FileProvider` authority.
- **AudioScope (`P1-6`):** Added owner-fenced `start`/`release`/`stop` to `AudioSessionJobs`, cleared `runtime.controller` immediately inside `AudioScopeService.finishSession()`, cancelled prior `notificationJob` on `enterForeground()`, and cleared `actions` in `AudioScopeController.connect()` `finally` so immediate reconnect after failure works while stale `onDestroy()` cannot cancel a newer session.
- **FocusOS (`P1-7`–`P1-9`):** Added explicit `ACTION_FOCUS_ALARM` validation in `FocusAlarm.onReceive()`; replaced unguarded `org.json`/enum decoding in `FocusStore` with corruption-safe Gson helpers (`decodeFocusSession`, `decodeFocusHistory`, `appendFocusHistory`, `decodeFocusLimits`, `decodeFocusConfig`) that skip individual corrupt rows while preserving unparseable stored data; updated `FocusScreen` (`TimerView` and `HistoryView`) via `focusGoalForView` to read the running session's `effectiveProfile(base)`.
- **FileLab (`P1-10`):** Extracted `FileTaskRunner` with `CoroutineStart.LAZY` job assignment and `finally` owner fencing so `result(value)` runs after `job` and `busy` clear, enabling chained `model.run()` callbacks.
- **NotiFlow opening (`P1-11`):** Added `OpenOutcome` (`OpenedNotification`, `OpenedApp`, `OpenedAppFallback`, `Unavailable`) and `ConsumedIntentTracker` so consumed/expired one-shot `PendingIntent`s are marked unavailable in `live`, the button updates to `Open app`, `Inbox` shows `nf_open_fallback` when opening the app instead of an unavailable notification action, and transient `!hasWindowFocus()` no longer blocks valid foreground launches.

### Verification

- `sh scripts/prepare-filelab-native.sh`: `libarchive-3.8.11.tar.xz: OK`.
- `python3 scripts/verify-filelab-fixtures.py`: exit 0; 6/6 archive fixtures verified.
- `bash scripts/test-filelab-native.sh` (with `GRADLE_RO_DEP_CACHE`): exit 0; 21/21 host FileLab JNI checks passed.
- `./gradlew --offline -PdroidlabTransitionalSigning=true clean :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease --console=plain`: exit 0 in 6m; `testDebugUnitTest` 104/104 passed, `testReleaseUnitTest` 104/104 passed (0 failures, 0 errors, 0 skipped); `lintDebug` and `lintRelease` each reported 0 errors and 30 warnings (+ 1 informational entry).
- `app/build/outputs/apk/debug/app-debug.apk`: 26,750,373 bytes (SHA-256 `7289c000c3f0b79c9954b1f27e02fdcf8a63d0958431575db6fc89acc6ca023c`); `app/build/outputs/apk/release/app-release.apk`: 21,233,650 bytes (SHA-256 `b165f1a387d943cd5b873014fc0f16f147686926746ade3cfad36d7f9927be94`); `./gradlew --offline -PdroidlabTransitionalSigning=true :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease --console=plain` exited 0 (`139 actionable tasks`, 5m 42s); `testDebugUnitTest` 105/105 passed, `testReleaseUnitTest` 105/105 passed (0 failures, 0 errors, 0 skipped); `lintDebug` and `lintRelease` each reported 0 errors and 30 warnings (+ 1 informational entry); `aapt dump badging` confirms `com.nammagamingtamil.droidlab` `0.7.2-alpha` (`13`), SDK 29–34, unchanged manifest permissions, and `apksigner verify --print-certs` confirmed matching signer `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2`.

### Physical verification on RMX3853 (`v0.7.2-alpha` in-place upgrade)

- **Follow-up hardening included before physical verification:** Added legacy pre-upgrade `action == null` bridge inside `FocusStore.isValidFocusAlarmAction(action, hasActiveSession())` for `FocusAlarm.onReceive()`, added `PendingExpiryScheduler` in `NotiListener` / `LaunchFallback` so overlapping `PendingAction` expiries queue one follow-up sweep without unbounded rescheduling, and strengthened `ArchShareActivity.hasStreamReadGrant` / `validShareStream` to require `FLAG_GRANT_READ_URI_PERMISSION` (unless `callingPackage == packageName`) and reject `${applicationId}*` authorities.
- **In-place upgrade & state preservation:** `adb install -r app/build/outputs/apk/release/app-release.apk` succeeded on `RMX3853` (`Android 16`, `API 36`) with matching signer (`7bfa4430...`) and preserved `firstInstallTime` (`2026-12-10 14:00:04`), `lastUpdateTime` (`2026-12-15 21:43:47`), installed `base.apk` SHA-256 (`b165f1a387d943cd5b873014fc0f16f147686926746ade3cfad36d7f9927be94`), notification access/permissions (`POST_NOTIFICATIONS`, `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`, `GET_USAGE_STATS`), `Selected profile: Normal`, NotiFlow history (`202 today · 22 priority`), FocusOS history (`2 completed · 1 interrupted`), FileLab SAF grant (`DroidLab-Synthetic-UIHHrT`), and ArchLink paired trust (`2cd92dce`).
- **NotiFlow:** Synthetic notification without `contentIntent` showed `Open app`; real `org.kde.kdeconnect_tp` ping notification showed `Open notification` and launched `org.kde.kdeconnect_tp` (`NGT-Arch`) repeatedly (2/2 attempts) with no silent drops; dismissing from Android transitioned the entry cleanly to `Dismissed in Android` and updated the button to `Open app`, which launched `org.kde.kdeconnect_tp`. Posted and dismissed overlapping synthetic notifications (`synth_b1`/`synth_b2`/`synth_nointent_1`) cleanly. Toggled Capture OFF to verify zero background cleanup wakeups. Runtime `FLAG_ONE_SHOT` third-party consumption remains unit-test verified only (not observed live with a single-shot third-party notification).
- **AudioScope:** With `realme Buds Air7` powered off/out of range, initial `Connect controls` started `AudioScopeService` FGS (`517`), timed out cleanly into `Control connection failed` with FGS stopped, immediately accepted a retry tap (`Connect controls` -> `Connecting to earbuds…` + FGS `517`), and `Disconnect controls` stopped FGS `517` immediately with zero lingering service. Connected A2DP playback switching and explicit disconnect while audio plays remain open pending live earbuds.
- **ArchLink:** Connected paired desktop (`NGT-Arch`), verified incoming ping displays notice `Ping received from a paired device.` (not an error banner), verified bidirectional file SHA-256 (`262,144` B inbound `ce7360883b511828fd68833714b90bf686f3cd6382532b5dbf3dd4ff9b858d1f`; `26,396,185` B outbound `346a909ee1dc232f23e21164b292382ef2c13c1245ebdebd0ff5c834899a40ee`), verified parameterized `text/plain; charset=utf-8` share handling (`ArchShareActivity`) both active and inactive (`Start local connection`), verified `content://com.nammagamingtamil.droidlab.fileprovider/root/test.bin` rejection, and confirmed `dumpsys wifi` multicast lock duration dropped from `30003`–`30009 ms` (`v0.7.1-alpha`) to `12005`–`12012 ms` (`v0.7.2-alpha`) with clean release and no main-thread stalls. Note: caller URI grant boundary does not constitute complete URI provenance proof if an untrusted app delegates a read grant to a third-party provider DroidLab can read (retained for Codex security review).
- **FocusOS, FileLab, SystemLab:** Background 1-min FocusOS session scheduled explicit `com.nammagamingtamil.droidlab.focusos.ALARM`, fired on time in background, posted `focus_completion` notification, and updated FocusOS totals (`1 of 60 min goal`); synthetic corrupted `FocusStore` fixtures remain unit-test verified to preserve owner history. FileLab verified SAF browsing in `DroidLab-Synthetic-UIHHrT`, chained Explorer create/delete + auto-refresh (`SmokeTmp`), `archive.zip` entry listing (`fixture-abc.txt`, 3 B), and Integrity SHA-256 (`app-debug.apk`: `346a909ee1dc232f23e21164b292382ef2c13c1245ebdebd0ff5c834899a40ee`). SystemLab `/proc/<pid>/stat` sampling confirmed `36` CPU ticks over 4s on `Monitor`, dropping to `4` ticks on `Device` and `5` ticks on `Dashboard`.
- **Power & lifecycle (`RMX3853`):** 20s screen-off (`Doze`) capture-OFF idle run measured `delta_ticks=1` (~0.05% CPU), `TOTAL PSS` `52,659 KiB`, `Thermal Status: 0` (`skin 37.2 °C`, `CPU0 43.4 °C`), zero wake locks, zero multicast locks, zero scheduled jobs/alarms, and only system-bound `NotiListener` (`startForegroundCount=0`). 20s active ArchLink discovery FGS (`620`) run measured `delta_ticks=18` (~0.9% CPU), `TOTAL PSS` `59,291`–`60,049 KiB`, `12,005 ms` multicast lock burst, and full cleanup (`ArchLinkService` stopped, `Wake Locks: size=0`) after `Stop ArchLink`.

### Blockers and next steps

- **Android 11 battery/heating reproduction (`P0-6`):** `BLOCKED` — `RMX2156` (MediaTek Helio G95, 6 GB RAM, Android 11 / API 30, Realme UI 2.0, build `RMX2156_11_C.20`, 64 GB storage / 556 MB available at report time; low storage noted as a confounding factor, not confirmed root cause) was not attached; battery drain and overheating cannot be claimed resolved on `RMX2156`.
- **Other remaining gates:** Secondary-device Play Protect sideload block (`P0-1`), production signing rotation (`P0-4`), Codex security review of ArchShare caller URI provenance (`P0-3`), live Air 7 A2DP playback/disconnect checks, and live third-party `FLAG_ONE_SHOT` consumption. Source and verified `v0.7.2-alpha` APK (`app/build/outputs/apk/release/app-release.apk` + `.sha256`) remain local on `antigravity/refinement`, ready for owner review and the next UI/UX design-system milestone.
