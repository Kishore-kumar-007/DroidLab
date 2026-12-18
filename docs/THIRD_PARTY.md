# Third-party licenses

The project-wide DroidLab license is GPL-3.0-or-later. This inventory identifies the terms reported by the checkpoint’s dependency metadata. Each dependency retains its upstream terms.

| Component | Use | License |
| --- | --- | --- |
| Gradle wrapper 8.9 | Checked-in wrapper scripts and JAR | Apache License 2.0. The Gradle distribution license and notice are retained in [gradle/wrapper](../gradle/wrapper/). |
| AndroidX, including Compose, Material 3, Activity, Lifecycle, DataStore, Room runtime and SQLite | Android runtime libraries | Apache License 2.0 |
| Kotlin runtime, JetBrains annotations and Kotlin coroutines | Language and concurrency runtime | Apache License 2.0 |
| Square Okio 3.4.0 | DataStore dependency | Apache License 2.0 |
| Guava ListenableFuture 1.0 | AndroidX dependency | Apache License 2.0, inherited from the Guava parent POM |
| Android Gradle Plugin and Kotlin Gradle plugin | Build tooling | Apache License 2.0 |
| Room compiler 2.6.1 | Build-time annotation processor | Apache License 2.0. Its POM also declares a BSD license for ANTLR. |
| JUnit 4.13.2 and Hamcrest Core 1.3 | Host unit testing | Eclipse Public License 1.0 and New BSD License, respectively |

The runtime entries were checked against the resolved `debugRuntimeClasspath` and cached Maven metadata. The tagged source retains the wrapper’s [LICENSE](../gradle/wrapper/LICENSE) and [NOTICE](../gradle/wrapper/NOTICE). The APK release includes a separate third-party license and attribution attachment. Planned-module research references do not add those projects as dependencies.

## FileLab archive backend in 0.4.1-alpha

FileLab pins **libarchive 3.8.11** for the RAR4, RAR5 and TAR readers. The APK statically links the selected readers into one JNI library per ABI. Android's system zlib handles the gzip stream around TAR. ZIP reading and writing continue to use Android's Java ZIP APIs. The app uses an original SAF adapter and archive UI.

| Candidate | Compatibility, licensing and decision |
| --- | --- |
| libarchive 3.8.11 | The C API supports streamed entry reads and custom input callbacks, which the adapter uses for progress, cancellation and byte limits. The existing NDK builds the C code. The predominantly BSD-licensed upstream distribution has per-file notices. The selected release includes security fixes. [Release](https://github.com/libarchive/libarchive/releases/tag/v3.8.11) · [Upstream license inventory](https://github.com/libarchive/libarchive/blob/v3.8.11/COPYING) |
| Junrar 8.1.2 | Its Java implementation supports RAR5 and avoids shipping native libraries. Version 8.1.2 includes a link-handling fix. It is RAR-specific, would require an Android runtime compatibility check with its Java dependencies, and carries the UnRAR license restriction on developing a RAR-compatible archiver. [Tagged changelog](https://github.com/junrar/junrar/blob/v8.1.2/CHANGELOG.md) · [License](https://github.com/junrar/junrar/blob/v8.1.2/LICENSE) |
| Material Files | Android file manager with archive browsing and extraction. Its GPL-3.0 application is a reference for Android workflows. DroidLab uses its own code for those workflows. [Repository and license](https://github.com/zhanghai/MaterialFiles) |
| KArchiver | Its Android application is GPL-3.0-only and its Rust core is Apache-2.0. Adopting the core requires Rust, cargo-ndk and its codec dependencies in addition to this project's Android toolchain. [Build and license](https://github.com/sysrv64/KArchiver#license) |

For a fresh checkout, run `sh scripts/prepare-filelab-native.sh` after authorizing the upstream source download. The script verifies the release tarball and CMake rechecks it before using the cached source. Expected SHA-256 for `libarchive-3.8.11.tar.xz` is `a3dc0872b1b39da34dc18ef1b944f0f11ffd37425d70ae04be679279f1cf43d2`. The SDK configuration pins NDK 27.1.12297006 and CMake 3.30.5. The default APK includes arm64-v8a, armeabi-v7a, x86 and x86_64 libraries. See the [build instructions](../README.md) and [APK measurements](PROGRESS.md).

The shipped notice includes upstream COPYING, per-file copyright and license notices, and the Apache 2.0 license selected for libarchive's BLAKE2 reference code. The PPMd implementation carries public-domain notices. The source tarball and native build outputs are local build inputs and artifacts. [APK license asset](../app/src/main/assets/licenses/libarchive-3.8.11.txt) · [Test fixture provenance and notices](testing/FILELAB-FIXTURES.md)

### Decoder scope and updates

The JNI adapter selects a single format reader from the file signature, accepts regular files and directories, and rejects links, sparse files, encrypted entries, solid RAR and multi-volume RAR. Gzip input goes exclusively to the TAR reader and is drained through zlib to check the trailer. The adapter uses 64 KiB chunks and imposes a cumulative 192 MiB budget on allocation requests from the statically linked decoder per pass. TAR input includes a separate 32 MiB allowance for headers and padding above the payload budget. A large dictionary or many small allocations can exhaust the decoder budget even for an archive with small output. 7z and additional filters are outside this build's enabled reader set. [FileLab compatibility and limits](FILELAB.md)

The release and security review included the earlier RAR5 memory-management issue CVE-2026-14164. The security tracker records the fix in the 3.8.8 line. For a pin change, check advisories affecting the enabled readers, review source notices and the new digest, and rerun the fixture and handset checks. [Upstream security advisories](https://github.com/libarchive/libarchive/security/advisories) · [Debian CVE record](https://security-tracker.debian.org/tracker/CVE-2026-14164)

The Linux host JNI smoke suite uses the same C and Kotlin readers as Android. After Gradle has resolved the project's Kotlin compiler dependencies and the source has been prepared, run `JAVA_HOME=/path/to/jdk17 scripts/test-filelab-native.sh` with host CMake, Ninja, a C compiler, zlib development files and Python 3 available. The suite also checks unsupported archives, stream cancellation and byte limits. [Host tests](../scripts/native-tests/NativeSmoke.kt)

## AudioScope QuickBuds protocol adaptation

| Component | Use | License |
| --- | --- | --- |
| QuickBuds v6.5.1 at `3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08` | Air 7 model capabilities, OPPO/realme RFCOMM protocol and Android connection reference adapted for AudioScope | GNU GPL-3.0-or-later. Copyright © 2026 spizganed and QuickBuds contributors. [Pinned source and notices](https://github.com/spizganed/QuickBuds/tree/3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08) |

The v6.5.1 tag was verified through the GitHub API and resolves directly to the commit above. The local source archive SHA-256 is `59a1f3f91a90c2a8ae667d350beed2e60128dd498810de1ef56f6c59bf339150`. The original GPL text is packaged verbatim. The adapted source preserves upstream attribution and identifies the port. Its sources include the Android RFCOMM and Bluetooth advertisement implementations, the Classic Bluetooth wire protocol code and documentation in the upstream Rust core, and the Android model catalog. Upstream gives protocol research credit to OppoPodsManager, Pods-Protocol-Reverse-Engineering and OppoPods. Those projects are research provenance. [GPL text in the APK](../app/src/main/assets/licenses/quickbuds-gpl-3.0.txt) · [APK attribution](../app/src/main/assets/licenses/quickbuds-notice.txt) · [Upstream credits](https://github.com/spizganed/QuickBuds/blob/3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08/README.md#credits)

This is an adaptation inside the existing app module. The QuickBuds application, Rust binaries, updater, telemetry, graphics, fonts and Soundcore port are outside the integration. The existing Android/Kotlin dependencies use Apache-2.0, which is compatible with GPLv3. Preserve the FileLab and Gradle notices and all per-component license information. The FileLab build continues to link the selected libarchive code subject to the licenses listed above.

The owner approved GPL-3.0-or-later for DroidLab and distribution of the combined checkpoint. The APK prerelease provides the exact corresponding source, including the pinned native source archive, with build and installation instructions. APK recipients can build and install their own variants using their own debug signing key. [Project license](../LICENSE) · [Modification notices](../NOTICE) · [Corresponding Source](CORRESPONDING_SOURCE.md) · [GPLv3 sections 4–6](https://www.gnu.org/licenses/gpl-3.0.html)


## ArchLink KDE Connect compatibility

ArchLink references Android KDE Connect v1.37.6 (`bd357fe922c3a8578d7277369a4b682ed5e3280b`) and desktop KDE Connect v26.08.3 (`69ecd8e5cb07b37d49d696419049f3962d918057`). The Android upstream packet, identity and pairing files offer GPL-2.0-only, GPL-3.0-only or the KDE alternate terms. ArchLink selects GPL-3.0-only for the packet and pairing adaptations. The adapted files retain upstream notices. The rest of DroidLab remains under its existing terms. A future combined release must honor GPLv3 compatibility, notices and Corresponding Source obligations. The prototype imports no KDE Connect app shell or binary. Gson 2.10.1 is the sole additional runtime dependency and is Apache-2.0. [ArchLink source references](ARCHLINK.md#upstream-and-licensing)

The v0.6.1-alpha text and URL sharing adaptation selects the GPL-3.0-only option of KDE Connect Android's `SharePlugin.kt` and retains Albert Vaca Cintora's 2026 copyright notice. MPRIS seek follows the source and wire fields of the pinned Android and desktop MPRIS plugins. This stage adds no dependency. [Android SharePlugin](https://github.com/KDE/kdeconnect-android/blob/bd357fe922c3a8578d7277369a4b682ed5e3280b/src/main/java/org/kde/kdeconnect/plugins/share/SharePlugin.kt)

The v0.6.2-alpha stabilization adapts the pinned Android LAN payload and SharePlugin framing and Nicolas Fella's SystemVolumePlugin and Sink protocol. ArchLink selects GPL-3.0-only for the adapted code and retains the upstream attribution. No runtime dependency was added.

## FocusOS 2.0 visual and architectural references (`0.8.4-alpha`)

| Component | Reference Scope | Pinned Commit & License |
| --- | --- | --- |
| `Splode/pomotroid` | Visual circular dial progress/round-state cues and daily/weekly/heatmap statistics structure (reference only; Svelte/Rust desktop source is not imported) | `dda06e6bf412bebe5ef8668a4357c52d974dc874` (`2026-10-09`), **MIT** |
| `adrcotfas/goodtime` | Multi-mode timer (Pomodoro, Countdown, Count-up Flow + proportional break budget), swipe/haptic controls, immersive focus mode, and colored task labels (clean-room Kotlin/Compose adaptation on top of DroidLab `FocusClock`/`FocusStore` under `GPL-3.0-or-later`; no verbatim source imported) | `4907ef09a9b3b3d49fd59d90ba94bbf4082039c2` (`2026-11-21`), **GPL-3.0** |

No third-party chart, haptic, or timer libraries were added for FocusOS 2.0.
