# Release signing

Build with the pinned toolchain and Gradle wrapper. `./gradlew --offline :app:assembleRelease :app:testReleaseUnitTest :app:lintRelease` produces an unsigned APK by default. For a private transitional compatibility candidate only, build with `-PdroidlabTransitionalSigning=true` and the established project-local Android build environment. This uses the existing development signing configuration while keeping release debugging disabled. Confirm the signer against the installed APK before any in-place update and abort on mismatch. Keep keystores and credential inputs out of source and publication artifacts.

Use `aapt dump badging`, `aapt dump xmltree <apk> AndroidManifest.xml`, `apksigner verify --verbose --print-certs <apk>` and `sha256sum <apk>` on the exact candidate. Check that no debug flag, test runner, private keys or test fixtures are shipped and that license assets are present.

## Proposed owner-approved migration

1. Make a secured backup of the existing signing identity and generate a separate owner-managed production key with an encrypted offline backup.
2. In a disposable environment, create and verify the APK Signature Scheme v3 signing lineage with the existing and new keys. Evaluate rotation from API 28 explicitly for this app's API 29 minimum. The default v3.1 rotation applies from API 33 and uses the original key below its configured rotation point.
3. Verify upgrades on API 29–32 and API 33+ from the currently published identity, including data retention and follow-up updates. Confirm retail-device behavior with Play Protect enabled before rollout.
4. Proceed only after owner approval. Preserve the package name and existing user data. The current milestone retains the existing signer until that plan is validated. [Android signing guidance](https://developer.android.com/studio/publish/app-signing) · [apksigner rotation reference](https://developer.android.com/tools/apksigner)

The current target is API 34. Google Play's published requirements for new phone apps and updates now call for API 36. A future Play submission requires a planned SDK/toolchain migration and runtime regression testing, independent of investigating the current GitHub sideload block. [Google Play target requirements](https://support.google.com/googleplay/android-developer/answer/11926878)
