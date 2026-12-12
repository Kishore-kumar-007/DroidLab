---
name: droidlab-regression
description: Use when checking DroidLab changes against existing module invariants, Room schemas, manifest permissions, native FileLab limits, or license requirements before completion.
---

# DroidLab Regression Checks

## Overview

DroidLab ships multiple local-first features inside one `:app` module. Changes in one feature must preserve architecture boundaries, privacy guarantees, Room data integrity, and existing module behavior.

**REQUIRED SUB-SKILL:** Use `test-driven-development` when adding regression coverage and `verification-before-completion` before declaring no regressions.

## Core Invariants Checklist

1. **Architecture & Dependencies** (`docs/ARCHITECTURE.md`, `DROIDLAB_MASTER_CONTEXT.md`):
   - Single `:app` Gradle module with `core/` and `feature/` packages, unidirectional state flow, manual DI, DataStore for preferences.
   - No speculative dependencies, root/Shizuku, telemetry, or fake live readings.
2. **Privacy & Manifest Boundaries** (`app/src/main/AndroidManifest.xml`, `README.md`):
   - Existing implemented modules (`Foundation`, `NotiFlow`, `FocusOS`, `FileLab`, `AudioScope`) remain offline with no `INTERNET` permission.
   - Future local-networking features (such as `ArchLink`) require explicit owner approval before introducing `INTERNET` or network permissions and must restrict traffic to approved local interoperability—never telemetry, analytics, ads, or unauthorized external communication.
   - `android:allowBackup="false"` and `dataExtractionRules` intact.
   - Components preserve scoping: `NotiListener` (`exported="false"`, `BIND_NOTIFICATION_LISTENER_SERVICE`), `AudioScopeService` (`exported="false"`, `foregroundServiceType="connectedDevice"`), `FocusAlarm` (`exported="false"`).
3. **Room Schema & Migrations** (`app/schemas/`, `docs/NOTIFLOW.md`):
   - Never use destructive migration fallbacks.
   - Export updated schema JSON and test explicit migrations against prior exported schemas with synthetic rows.
4. **Module Boundaries**:
   - **Foundation:** Registry IDs (`Registry.kt`), profile selection, visibility toggles, theme persistence.
   - **NotiFlow:** Serialized listener queue, persistence before shade actions, protection of ongoing/foreground/critical/auth notifications, `NotiQueries` profile-aware lookup.
   - **FocusOS:** Elapsed-realtime recovery, profile override precedence, session-owned DND rule cleanup.
   - **FileLab:** Path traversal/symlink rejection, size/entry/decoder budgets (`192 MiB` native allocation cap, `5,000` entries), clean rollback on failure/cancellation.
   - **AudioScope:** RFCOMM service lifecycle independent of Compose `ON_STOP`, device-readback confirmation before claiming state changes, A2DP routing left untouched on disconnect.

## Verification Commands

```sh
./gradlew --offline :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain
bash scripts/test-filelab-native.sh
python3 scripts/verify-filelab-fixtures.py
"$ANDROID_HOME/build-tools/34.0.0/aapt" dump permissions app/build/outputs/apk/debug/app-debug.apk
```

Confirm zero test failures/skips, zero lint errors, and that manifest permissions change only with explicit milestone approval.
