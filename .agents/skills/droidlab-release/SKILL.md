---
name: droidlab-release
description: Use when preparing a DroidLab release checkpoint, verifying GPL-3.0-or-later and third-party notices, bundling Corresponding Source, or auditing release artifacts.
---

# DroidLab Release & Licensing

## Overview

DroidLab is licensed under **GPL-3.0-or-later** (`LICENSE`) and publishes debug-signed development checkpoints on `main` with verifiable Corresponding Source and checksums.

**REQUIRED SUB-SKILL:** Use `verification-before-completion` before signing off on any release artifact.

## License & Notice Checklist

Verify all upstream obligations before tagging or publishing:

- **Project notices:** `LICENSE` (GPLv3), `NOTICE`, `docs/THIRD_PARTY.md`, `docs/CORRESPONDING_SOURCE.md`.
- **Gradle wrapper:** Retain `gradle/wrapper/LICENSE` and `gradle/wrapper/NOTICE` (Apache 2.0).
- **FileLab native (`libarchive 3.8.11`):** Verify tarball digest (`a3dc0872b1b39da34dc18ef1b944f0f11ffd37425d70ae04be679279f1cf43d2`), keep `app/src/main/assets/licenses/libarchive-3.8.11.txt`, and include `libarchive-3.8.11.tar.xz` in the Corresponding Source bundle.
- **AudioScope (`QuickBuds v6.5.1` commit `3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08`):** Retain `app/src/main/assets/licenses/quickbuds-gpl-3.0.txt` and `quickbuds-notice.txt`.
- **New third-party code:** License compatibility must be reviewed and approved before importing any upstream source (`AGENTS.md`).

## Release Checkpoint Procedure

1. Ensure work is verified on `develop` (clean tree, no `.local/`, keys, APKs, or device IDs tracked).
2. Confirm `app/build.gradle.kts` (`versionCode`, `versionName`), `CHANGELOG.md`, `README.md`, `docs/PROGRESS.md`, and `docs/HANDOFF.md` match the target release.
3. Run clean verification from the isolated environment:
   ```sh
   ./gradlew --offline :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain
   python3 scripts/verify-filelab-fixtures.py
   bash scripts/test-filelab-native.sh
   ```
4. Audit the APK (`aapt dump badging`, `aapt dump permissions`, `apksigner verify --print-certs`) and generate `sha256sum` files for the APK and Corresponding Source tarball (`git archive` at tag + `upstream/libarchive-3.8.11.tar.xz`).
5. Tag and push to `main` / GitHub **only after explicit owner approval**.
