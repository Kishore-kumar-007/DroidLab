---
name: droidlab-build
description: Use when building DroidLab, running unit tests or Android lint, preparing FileLab native libarchive dependencies, or configuring an isolated Git worktree build environment.
---

# DroidLab Build

## Overview

DroidLab uses one Android `:app` module with pinned offline-capable tooling and native `libarchive 3.8.11` compilation. In linked Git worktrees, isolate writable Gradle and Android state from other agents' working trees.

**REQUIRED SUB-SKILL:** Use `verification-before-completion` before reporting build or test results. For build failures, use `systematic-debugging`.

## Pinned Toolchain

- **JDK:** 17 (`JAVA_HOME` pointing to JDK 17; system default may differ)
- **Gradle / AGP / Kotlin / Compose Compiler:** `8.9` / `8.5.2` / `1.9.24` / `1.5.14`
- **Android SDK:** `compileSdk 34`, `targetSdk 34`, `minSdk 29`, Build Tools `34.0.0`, NDK `27.1.12297006`, CMake `3.30.5` (`ANDROID_HOME`)
- **Native source:** `libarchive-3.8.11.tar.xz` (`sha256: a3dc0872b1b39da34dc18ef1b944f0f11ffd37425d70ae04be679279f1cf43d2`)

## Worktree Isolation Setup

Never point writable `GRADLE_USER_HOME` or `ANDROID_USER_HOME` at another worktree's `.local/` directory while another agent may use it, and never commit `.local/` or `*.keystore`.

From the worktree root:

```sh
# 1. Seed gitignored .local directories from the primary checkout without modifying it
sh scripts/bootstrap-worktree.sh

# 2. Export isolated environment variables (point JAVA_HOME/ANDROID_HOME/GRADLE_RO_DEP_CACHE to local paths)
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME="$HOME/Android/Sdk"
export GRADLE_USER_HOME="$PWD/.local/gradle"
export GRADLE_RO_DEP_CACHE="/path/to/primary-checkout/.local/gradle/caches"
export ANDROID_USER_HOME="$PWD/.local/android"
```

If bootstrapping without a local cache, request owner approval before downloading dependencies (`sh scripts/prepare-filelab-native.sh` and online `./gradlew`).

## Standard Commands

```sh
# Verify native source digest
sh scripts/prepare-filelab-native.sh

# Full debug build, JVM unit tests, and Android lint (offline)
./gradlew --offline :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain

# Optional: host FileLab JNI smoke suite and archive fixture check
bash scripts/test-filelab-native.sh
python3 scripts/verify-filelab-fixtures.py
```

## Artifact & Signing Verification

```sh
"$ANDROID_HOME/build-tools/34.0.0/apksigner" verify --print-certs app/build/outputs/apk/debug/app-debug.apk
"$ANDROID_HOME/build-tools/34.0.0/aapt" dump badging app/build/outputs/apk/debug/app-debug.apk | head -n 5
sha256sum app/build/outputs/apk/debug/app-debug.apk
```

Confirm the signer SHA-256 matches the installed project debug certificate before any owner-approved `adb install -r`.
