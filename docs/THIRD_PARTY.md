# Third-party licenses

The project-wide DroidLab license is pending. This inventory identifies the terms reported by the checkpoint’s dependency metadata. Each dependency retains its upstream terms.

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
