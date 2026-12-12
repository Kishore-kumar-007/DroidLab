---
name: droidlab-adb-testing
description: Use when installing, upgrading, inspecting, or executing synthetic ADB and handset verification checks for DroidLab on a physical Android device.
---

# DroidLab ADB & Handset Testing

## Overview

Handset testing verifies upgrade preservation, permissions, hardware Bluetooth/RFCOMM behavior, and Android document providers. All device installs require explicit owner approval (`AGENTS.md`).

**REQUIRED SUB-SKILL:** Use `verification-before-completion` before reporting device test outcomes.

## Hard Safety & Privacy Gates

1. **Owner approval required** before running `adb install` or `adb install -r`.
2. **Never install with a mismatched signing key.** Compare `apksigner verify --print-certs` on the candidate APK against the installed package before `install -r`. Never regenerate a new `debug.keystore` and attempt an in-place upgrade (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`) or uninstall user data.
3. **Synthetic data only.** Never record, screenshot, or commit real notifications, usage history, databases, or device serials (`CONTRIBUTING.md`, `SECURITY.md`). Replace actual serials with `DEVICE_SERIAL` in docs.
4. **Preserve app state across upgrades.** Record pre/post checksums of `files/datastore/*.preferences_pb` and NotiFlow Room DB when verifying `adb install -r` (note WAL/SHM sidecars may update on open).

## Pre-Install & Upgrade Workflow

```sh
adb devices -l
"$ANDROID_HOME/build-tools/34.0.0/apksigner" verify --print-certs app/build/outputs/apk/debug/app-debug.apk
# After owner approval:
adb -s DEVICE_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
adb -s DEVICE_SERIAL shell dumpsys package com.nammagamingtamil.droidlab | grep -E "versionCode|versionName"
```

## Module Handset Procedures

Consult the module guide before running device checks—do not improvise checks that conflict with platform constraints:

- **NotiFlow** (`docs/NOTIFLOW.md`): Use clearly labeled synthetic notifications; keep automatic shade actions off unless explicitly testing destructive rules scoped to the synthetic sender; verify listener connect/disconnect, snooze return, and `Open notification` / `Open app` fallback.
- **FocusOS** (`docs/FOCUSOS.md`): Verify elapsed-realtime pause/resume across process stop/relaunch, Profile override/restore, Usage Access totals, and session-owned DND cleanup.
- **FileLab** (`docs/FILELAB.md`, `docs/testing/FILELAB-FIXTURES.md`): Use an owner-authorized `DroidLab-Synthetic-<suffix>` folder under Documents; run instrumentation (`ArchiveVerification`) and `python3 scripts/verify-filelab-fixtures.py <fixture> --handset-output /sdcard/Documents/DroidLab-Synthetic-.../output`.
- **AudioScope** (`docs/AUDIOSCOPE.md`): Pair realme Buds Air 7 via Android Bluetooth, close competing QuickBuds sessions, verify explicit `Connect controls` FGS survival across app switching/Home, readback-confirmed settings, and clean `Disconnect controls` without dropping A2DP.
