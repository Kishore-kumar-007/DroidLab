# Corresponding Source for the v0.5.1-alpha debug APK

Get the source bundle from the [v0.5.1-alpha prerelease](https://github.com/Kishore-kumar-007/DroidLab/releases/tag/v0.5.1-alpha), alongside the APK and checksums. The bundle contains the complete Git tree at the annotated release tag and the exact libarchive archive used by FileLab. The [tagged source](https://github.com/Kishore-kumar-007/DroidLab/tree/v0.5.1-alpha) also remains available in Git.

1. Extract the source bundle and enter its top-level directory. The tracked tree contains the app sources, Gradle wrapper and configuration, native build scripts, test fixtures and license notices.
2. Put the supplied libarchive tarball in the location expected by the native build.

   ```sh
   mkdir -p .local/filelab-native
   cp upstream/libarchive-3.8.11.tar.xz .local/filelab-native/
   sh scripts/prepare-filelab-native.sh
   ```

   The preparation script verifies SHA-256 `a3dc0872b1b39da34dc18ef1b944f0f11ffd37425d70ae04be679279f1cf43d2`. CMake independently checks the digest before extracting the source.
3. Use JDK 17, Android SDK Platform 34, Build Tools 34.0.0, NDK 27.1.12297006 and Android SDK CMake 3.30.5. Set `JAVA_HOME` and `ANDROID_HOME` to those installations. Run the Gradle tasks in the [build guide](../README.md#build). Gradle resolves the pinned Maven dependencies from the repositories in [settings.gradle.kts](../settings.gradle.kts). The checkpoint's resolved runtime coordinates are provided with the prerelease.
4. The build produces `app/build/outputs/apk/debug/app-debug.apk`. You can build and install a modified APK using your own Android debug signing key. Android requires the same signer for an in-place update of an existing install. To keep both versions, assign your modified build a separate application ID before building. Release signing material and private runtime data are outside the source bundle.

AudioScope's modified QuickBuds code is present in the tagged tree. The original QuickBuds source remains available at [v6.5.1 commit 3f8e25c](https://github.com/spizganed/QuickBuds/tree/3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08). See the [modification notice](../NOTICE), [GPL text](../LICENSE) and [third-party inventory](THIRD_PARTY.md).

## ArchLink development builds

For any future distributed ArchLink APK, provide the exact corresponding DroidLab source tree and build instructions for that APK, pinned native source, dependency notices, and the license and modification notices for the adapted KDE code. The modified packet, pairing and text-share code is in the ArchLink feature package. The original versions are available at [KDE Connect Android v1.37.6](https://github.com/KDE/kdeconnect-android/tree/bd357fe922c3a8578d7277369a4b682ed5e3280b). This development stage has no release bundle.

The v0.6.2-alpha development tree includes Android KDE Connect LAN payload and system-volume adaptations. If distributed, include those exact modified ArchLink files and the existing pinned native and dependency source information in the corresponding-source bundle. The release remains gated on physical verification and separate owner authorization.

## v0.7.1-alpha release candidate

The private candidate bundle contains the exact local checkpoint and the pinned libarchive tarball under `upstream/`. Follow the native preparation and toolchain instructions above. Build the non-debuggable variant with `./gradlew :app:assembleRelease` and sign it with an owner-controlled key for installation. The private transition candidate uses the existing project signer as documented in [Release signing](RELEASE_SIGNING.md). The signing key is outside the bundle. Publication is pending functional regression and normal installation testing.

## v0.8.3-alpha GitHub prerelease

The [v0.8.3-alpha prerelease](https://github.com/Kishore-kumar-007/DroidLab/releases/tag/v0.8.3-alpha) attaches `DroidLab-v0.8.3-alpha.apk` (the verified non-debuggable release build, `versionCode 17`), `DroidLab-v0.8.3-alpha.apk.sha256`, and the Corresponding Source archive containing the complete Git tree at annotated tag `v0.8.3-alpha` alongside `upstream/libarchive-3.8.11.tar.xz` (SHA-256 `a3dc0872b1b39da34dc18ef1b944f0f11ffd37425d70ae04be679279f1cf43d2`). Follow step 2 above to prepare `.local/filelab-native/`, build with `./gradlew :app:assembleRelease :app:testReleaseUnitTest :app:lintRelease --console=plain`, and sign with an owner-controlled key (passing `-PdroidlabTransitionalSigning=true` only with the project's transitional keystore, or your own keystore for private builds). No signing keys, build caches, or personal data are included in the bundle.
