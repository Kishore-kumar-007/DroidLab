# DroidLab v0.8.3-alpha — Dual-Device Physical QA Report

- **Tested artifact:** `app/build/outputs/apk/release/app-release.apk` (`versionName=0.8.3-alpha`, `versionCode=17`)
- **Source checkpoint:** `fix/audit-hardening` (verified code checkpoint `694c694`; QA & release docs synced prior to `v0.8.3-alpha` tag)
- **Package & signer:** `com.nammagamingtamil.droidlab`, APK Signature Scheme v2, non-debuggable release APK (`apksigner` certificate SHA-256 `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2`; `dumpsys package` prints `d30be4ca`, which was mathematically verified as `Java Arrays.hashCode(certDER)` `0xd30be4ca` of that exact certificate — no signing incompatibility exists).
- **Test date:** 2026-12-18 (evening IST)

---

## 1. Test Devices & Availability

| Target / Device | Role | Hardware / OS | Storage (`/data`) | Baseline Before Test | Upgrade / Install Result |
| --- | --- | --- | --- | --- | --- |
| **RMX3853** (realme GT 6T, `RE606FL1`) | Primary physical handset | `QTI SM7675`, `11567688 kB` RAM (~12 GB), **Android 16 (API 36)**, `RMX3853_16.0.5.1320(EX01)` | `60G` free (`64.32 GB` SystemLab) | `0.8.2-alpha` (`versionCode=16`), `firstInstallTime=2026-12-10 14:00:04` | **PASS** — In-place `adb install -r` succeeded; preserved data, rules, SAF grant, BT pairing trust, and permissions |
| **vivo V2029** (`2027`) | Substituted secondary physical handset (owner-approved) | `Qualcomm SM4250`, `3794748 kB` RAM (~4 GB), **Android 12 (API 31)**, `SP1A.210812.003` | `4.9G` free (`5.30 GB` SystemLab) | DroidLab **not installed** | **PASS** — Clean `adb install` succeeded (`firstInstallTime=2026-12-18 21:29:27`) |
| **RMX2156** (Realme Narzo 30) | Reported Android 11 battery/heat & Play Protect handset | MediaTek Helio G95, 6 GB RAM, **Android 11 (API 30)** | Unverified (unavailable) | Historical low-storage (`556 MB` free) & Play Protect report | **BLOCKED** — Handset unavailable for USB/wireless ADB during this session |

---

## 2. Side-by-Side Regression Results

Status key: **PASS** (verified by automated/ADB bench run), **PASS (Owner-verified)** (verified directly in manual testing by the project owner, distinct from automated bench checks), **PARTIAL** (core flow verified; sub-flow constrained or synthetic only), **BLOCKED** (missing hardware/peer/device in automated bench), **NOT TESTED** (not executed manually on device UI).

| Area / Check | RMX3853 (Android 16) | vivo V2029 (Android 12) | RMX2156 (Android 11) | Evidence / Notes |
| --- | --- | --- | --- | --- |
| **APK Install / In-Place Upgrade** | **PASS** | **PASS** | **BLOCKED** | `RMX3853` kept `firstInstallTime=2026-12-10 14:00:04`, signer `d30be4ca`, NotiListener, and data. |
| **Play Protect Check** | **PASS** (no ADB install block) | **PASS** (no ADB install block) | **BLOCKED** | `V2029` & `RMX3853` installed release APK over ADB without Play Protect block; `RMX2156` internet-sideload/Enhanced Fraud Protection remains unverified until handset is available. |
| **Design System 2.0 & 4 Themes** | **PASS** | **PASS** | **BLOCKED** | Verified `Material Expressive`, `Cyber Neon`, `Frosted Glass`, `AMOLED Minimal`, `Dark`/`Light` switch; `V2029` honored animator-off `Reduced` effects default; `RMX3853` restored `Frosted Glass · Dark · Standard`. |
| **LabModuleTabBar & Rotation** | **PASS** | **PASS** | **BLOCKED** | Tested portrait <-> landscape (`user_rotation 1 -> 0`) on `1264x2780` (`RMX3853`) and `720x1600` (`V2029`) and tab switching across all 6 modules without clipping or crash. |
| **Permission Recovery (`ON_RESUME`)** | **PASS** (`BT`/`POST_NOTIFICATIONS`/`NotiListener` preserved) | **PASS** | **BLOCKED** | On `V2029`, AudioScope initially showed `"Allow Nearby devices"` rationale (`BLUETOOTH_CONNECT`/`BLUETOOTH_SCAN` denied), then refreshed on `ON_RESUME` after `pm grant`. |
| **NotiFlow — Listener & Tabs** | **PASS** | **PASS** | **BLOCKED** | Both bound `NotiListener` (`PROC_STATE_PERSISTENT`), all 4 tabs (`Inbox`, `Rules`, `Insights`, `Smart Suggestions`) operational. |
| **NotiFlow — Severe Weather Protection** | **PARTIAL** (unit-tested + rule sim verified; no synthetic shell posts added to owner history) | **PASS** | **BLOCKED** | `V2029` received synthetic `"Heavy Rain Warning"`, `"Heat Advisory"`, `"Storm Warning"` via `cmd notification post`; classified `Origin: Alert or Safety` and `Protected: critical or urgent notification`, never auto-dismissed. |
| **NotiFlow — Personal Smart Filter & Rule Sim** | **PASS** | **PASS** | **BLOCKED** | `V2029`: installed disabled preset (`0 of 9 enabled`), dry-run evaluated 5 entries (`4 protected, 1 untouched, 0 filtered`). `RMX3853`: dry-run evaluated 500 entries (`27 allowed, 1 categorized/priority, 1 filtered, 280 protected, 191 untouched`) without mutating owner rules/history. |
| **NotiFlow — YouTube / Real-App PendingIntent Reuse** | **PARTIAL** | **PARTIAL** | **BLOCKED** | Confirmed `Open app` summary fallback on `V2029` without private data interference; live YouTube/Instagram/BookMyShow stream & repeated `Open notification` tap not triggered without live third-party notifications. |
| **FocusOS — Tabs, Pause/Resume, App Switch & History** | **PASS** | **PASS** | **BLOCKED** | Verified `Focus`, `Usage` (`Observed app usage · 389 min` off-main-thread on `RMX3853`), `Profiles`, `History` (`3 completed · 3 interrupted` preserved). Live start -> pause -> home/reopen -> resume -> cancel passed cleanly. |
| **FocusOS — DND Ownership & Natural Completion** | **PARTIAL** | **PARTIAL** | **BLOCKED** | Confirmed no leaked `AutomaticZenRule` / `FocusAlarm` after cancellation (`RMX3853` kept zero custom Zen rules); 1-minute natural timer alarm wait under `Exam`/`Sleep` DND profile was not waited out on physical UI (`PASS` in `FocusTest` unit suite). |
| **FileLab — Explorer, Archives, APK Lens, Integrity** | **PASS** | **PASS** | **BLOCKED** | `RMX3853` preserved SAF grant `DroidLab-Synthetic-UIHHrT`; `APK Lens` inspected `com.adobe.reader` (`354 MB total`, `22` split APKs, `base.apk 95.53 MB`, SHA-256) off main thread. `V2029` verified all 4 tabs and app inventory. |
| **FileLab — Interactive Archive Extraction / File Mutations** | **PARTIAL** (all 4 tabs + preserved SAF tree verified; multi-step UI dialogs not stepped in v17) | **NOT TESTED** (SAF folder picker not granted manually) | **BLOCKED** | Covered offline by `21/21` host JNI checks, `6/6` FileLab fixture checks, and `FileLabTest` regression tests. |
| **AudioScope — State Accuracy Without Hardware** | **PASS** | **PASS** | **BLOCKED** | Both showed `"Bluetooth is off or unavailable."` when `ConnectionState: STATE_DISCONNECTED`; no fake `Ready` state or polling. |
| **AudioScope — Earbud Connect / Reconnect / LHDC** | **PASS (Owner-verified)** (automated ADB bench: **BLOCKED**, earbuds disconnected) | **BLOCKED** (automated ADB bench: no earbuds connected) | **BLOCKED** | Owner manually tested AudioScope functionality directly and confirmed satisfactory operation; automated ADB bench recorded `BLE_ON`, `STATE_DISCONNECTED`. |
| **ArchLink — Paired State & Service Shutdown** | **PASS** | **PASS** | **BLOCKED** | `RMX3853` preserved paired peer `2cd92dce` (`Paired · Offline`). `Stop ArchLink` cleanly stopped `ArchLinkService` (`id=620` FGS) leaving only `NotiListener` on both handsets. |
| **ArchLink — LAN Discovery, Bidirectional Transfer, Revocation** | **PASS (Owner-verified)** (automated ADB bench: **BLOCKED**, Cellular/peer offline) | **BLOCKED** (automated ADB bench: Wi-Fi off, no LAN peer) | **BLOCKED** | Owner manually tested ArchLink functionality directly and confirmed satisfactory operation; automated offline coverage includes `ArchSecurityHardeningTest` (`6` tests) and `ArchStabilizationTest`. |
| **SystemLab — Device, Monitor, Network, Security, Sensors** | **PASS** | **PASS** | **BLOCKED** | Verified SoC/RAM/storage/battery accuracy (`SM7675` 12 GB Android 16 vs `SM4250` 4 GB Android 12), `Monitor` cleanup off-tab, `Network`, `Security & Diagnostics`, and `Sensor inventory` loading without ANR. |
| **Crash / ANR Logcat (`AndroidRuntime:E`)** | **PASS** | **PASS** | **BLOCKED** | Zero `com.nammagamingtamil.droidlab` exceptions or ANRs across all sessions on both devices (`RMX3853` showed 1 unrelated crash in `app.revanced.android.gms:persistent`). |

---

## 3. Battery, Thermal, CPU & Memory Observations

### Conditions
- **Power / Charging State:** Both devices remained **USB-connected (`USB powered: true`, ~5.0V USB port)** throughout measurements.
- **Screen-off idle windows:** `60s` (`W2` Capture OFF, `W3` Capture ON, `W5` post-cleanup idle).
- **Active workload window (`W4`):** `180s` (3 minutes) foreground `SystemLab Monitor` + `NotiFlow Capture ON` (+ `ArchLink` opened; Wi-Fi was inactive on both bench devices so `ArchLinkService` stayed cleanly idle rather than starting unneeded LAN FGS traffic).
- **Limitation:** Because both devices were USB-powered over a short bench window (3m active, 60s idle steps) and `RMX2156` (Android 11 Helio G95 with historic `556 MB` free space) was unavailable, **these results do NOT prove the RMX2156 overheating issue is resolved**.

### Comparable Telemetry Summary

| Workload Phase | Device | CPU Delta (`jiffies` @ 100 Hz) | Total PSS (`KB`) | Java / Native Heap (`KB`) | Battery Level / Temp | Thermal HAL (`RMX3853`) & Status | Active DroidLab Services | Wake Locks |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| **W1: Baseline** (Idle Dash, Capture OFF, ArchLink OFF) | `RMX3853` | — | `71,757` | `16,500` / `21,604` | `38%` / `31.8°C` | Status `0`; `skin=33.9–35.7°C`, `CPU0=37.0°C` | `NotiListener` only | `size=0` |
| **W1: Baseline** | `V2029` | — | `114,069` | `18,808` / `15,008` | `54%` / `29.6°C` | Status `0` (`HAL Ready: false`) | `NotiListener` only | `size=0` |
| **W2: Screen-Off Idle, Capture OFF (`60s`)** | `RMX3853` | **`14`** (`0.14s` = `~0.23%` 1-core) | `64,805` | `10,288` / `20,316` | `38%` / `31.5°C` | Status `0`; `skin=34.3°C` | `NotiListener` only | `size=1` (`*launch*` system transition only, cleared in W3) |
| **W2: Screen-Off Idle, Capture OFF (`60s`)** | `V2029` | **`56`** (`0.56s` = `~0.93%` 1-core) | `101,405` | `22,372` / `14,564` | `54%` / `29.7°C` | Status `0` | `NotiListener` only | `size=0` |
| **W3: Screen-Off Idle, Capture ON (`60s`)** | `RMX3853` | **`10`** (`0.10s` = `~0.17%` 1-core) | `63,297` | `9,904` / `20,060` | `38%` / `31.2°C` | Status `0`; `skin=35.0°C` | `NotiListener` only | `size=0` |
| **W3: Screen-Off Idle, Capture ON (`60s`)** | `V2029` | **`42`** (`0.42s` = `~0.70%` 1-core) | `100,689` | `22,164` / `7,204` | `54%` / `29.8°C` | Status `0` | `NotiListener` only | `size=0` |
| **W4: Active `Monitor` + `NotiFlow ON` (`180s`)** | `RMX3853` | **`384`** (`3.84s` / 180s = `~2.1%` 1-core) | `88,383 -> 68,918` | `15,692` / `20,020` | `38%` / `31.3 -> 31.4°C` | Status `0`; `skin=34.8 -> 34.3°C`, `CPU0=41.0 -> 38.2°C` | `NotiListener` only | `size=0` |
| **W4: Active `Monitor` + `NotiFlow ON` (`180s`)** | `V2029` | **`501`** (`5.01s` / 180s = `~2.8%` 1-core) | `125,469 -> 126,147` | `29,784` / `11,808` | `54 -> 55%` / `29.9 -> 29.8°C` | Status `0` | `NotiListener` only | `size=0` |
| **W5: Post-Cleanup Idle (`60s`)** | `RMX3853` | **`12`** (`0.12s` = `~0.20%` 1-core) | `61,155` | `8,324` / `20,004` | `38%` / `31.3°C` | Status `0`; `skin=34.2°C` | `NotiListener` only | `size=0` |
| **W5: Post-Cleanup Idle (`60s`)** | `V2029` | **`60`** (`0.60s` = `~1.00%` 1-core) | `106,170` | `26,484` / `7,444` | `55%` / `29.8°C` | Status `0` | `NotiListener` only | `size=0` |

### Key Resource Findings
1. **No background polling or FGS leak on either tested device:** Screen-off CPU usage (`10–14` jiffies/min on `RMX3853`, `42–60` jiffies/min on `V2029`) includes ADB `KEYCODE_SLEEP`/`KEYCODE_WAKEUP` wakeup edges and stays under ~1% of one core. `ArchLinkService` (`id=620` FGS) terminates cleanly when stopped (`Stop ArchLink`), leaving zero active foreground services or partial wake locks (`size=0`).
2. **No thermal escalation during active telemetry:** Over 3 minutes of `SystemLab Monitor` + `NotiFlow Capture ON`, battery temperature changed by at most `+0.1°C` (`31.3 -> 31.4°C` on `RMX3853`) or `-0.1°C` (`29.9 -> 29.8°C` on `V2029`), and Android `Thermal Status` stayed `0` on both handsets.
3. **Android 11 Helio G95 remains unverified (`BLOCKED`):** Low-memory MediaTek behavior (`RMX2156`, `556 MB` free storage at time of user report) could not be measured.

---

## 4. Remaining Defects, Open Blocks & Audit Status

| ID / Area | Severity | Status | Details |
| --- | --- | --- | --- |
| **P0-1: RMX2156 Play Protect Enhanced Fraud Protection** | **P0** (Distribution / Sideload) | **BLOCKED** | Not triggered via ADB on `RMX3853` or `V2029`; unverified on `RMX2156` (Android 11) and for internet-sideloaded installs until production Play/distribution signing or Play App Signing policy applies. |
| **P0-6: RMX2156 Android 11 Battery Drain & Overheating** | **P0** | **BLOCKED** | Hardened against polling, multicast/socket/job leaks, and DB/classification churn in `v0.8.3-alpha`, and confirmed clean on Android 12 (`V2029`) & Android 16 (`RMX3853`), but direct `RMX2156` reproduction + 20–30m unpowered benchmark remains pending device availability. |
| **AudioScope Live Earbud Hardware Matrix** | **P1** (Hardware-dependent) | **Owner-verified / Bench-BLOCKED** | Permission flow & disconnected state accuracy passed in ADB bench checks on both phones; owner personally verified AudioScope functionality. Automated bench live A2DP/LHDC checks require earbuds attached during ADB session. |
| **ArchLink Live LAN / KDE Connect Interop** | **P1** (Peer-dependent) | **Owner-verified / Bench-BLOCKED** | Verified offline (`ArchSecurityHardeningTest`) plus live start/stop FGS lifecycle on both phones; owner personally verified ArchLink functionality. Automated bench live LAN pairing/transfer/volume capture requires an active LAN peer during ADB session. |
| **v0.8.3-alpha Audit Findings (`docs/AUDIT_HARDENING.md`)** | Tracking | **38 / 40 addressed offline (`2` deferred)** | `#1–#28`, `#30–#35`, `#37–#40` resolved/already-fixed offline (`165` unit tests per variant, `21` JNI tests, `6` fixture checks, `0` lint errors); `#29` (`SmartLevel`) and `#36` (`API 29–32 mDNS Network`) remain intentionally deferred. No new `v0.8.3-alpha` regressions were discovered on `RMX3853` or `V2029`. |

---

## 5. Release Readiness Verdict

- **Prerelease Readiness (`v0.8.3-alpha`, `versionCode 17`):** **APPROVED FOR GITHUB PRERELEASE (`fix/audit-hardening`, tag `v0.8.3-alpha`)** — Verified across `165` unit tests per variant, `0` lint errors, `21/21` FileLab JNI tests, `6/6` archive fixtures, clean in-place upgrade on `RMX3853` (Android 16), clean fresh install/smoke test on `vivo V2029` (Android 12) with zero DroidLab crashes, zero wake-lock leaks, clean FGS teardown, and owner manual verification of ArchLink & AudioScope.
- **Production-Stable / Play Gate (`main` / Play Store release):** **HOLD** — Because:
  1. `RMX2156` (Android 11 battery/heating & Play Protect handset) remains unavailable (`BLOCKED`),
  2. Additional automated multi-step edge cases (live third-party `FLAG_ONE_SHOT` notification reuse, FileLab interactive SAF mutations, natural 1-minute FocusOS DND completion) remain `PARTIAL` / `NOT TESTED` in ADB scripts, and
  3. Transitional APK signing (`7bfa4430...`) remains active rather than production key rotation / API 36 target migration.
