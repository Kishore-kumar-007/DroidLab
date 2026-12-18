# DroidLab Security and Reliability Hardening Audit (`v0.8.3-alpha`)

Revalidation of all 40 findings from OpenCode's earlier `DroidLab Audit Report` against the verified `v0.8.2-alpha` (`versionCode 16`, `dce8112`) baseline on branch `fix/audit-hardening` in `DroidLab-AG` (`27` suites, `148` passing tests per variant).

- **Summary tally:** `33` `CONFIRMED`, `3` `ALREADY FIXED` (`#10`, `#16`, `#17`), `2` partial/conditional (`#4` mitigated by `startService` grant handoff with residual non-persistable URI lifetime exposure; `#32` `CONFIRMED` for missing base-APK output size cap / `NOT REPRODUCED` for single-export cancellation & cleanup), `2` `DEFERRED` (`#29`, `#36`).
- Fixes are partitioned across **Stage A** (Security & Privacy), **Stage B** (Functional Reliability), **Stage C** (Performance & Lifecycle), and **Stage D** (Docs, Lint & Verification). Obsolete findings (`#10`, `#16`, `#17`) are verified preserved without redundant rewrites.
- **Stage D offline verification complete (`v0.8.3-alpha`, `versionCode 17` on `fix/audit-hardening`):** Clean offline build/tests/lint passed across `28` suites / `165` tests per variant (`0` failures, `0` errors, `0` skipped), `0` lint errors (`44` warnings, `0` info), `21/21` FileLab host JNI tests, and `6/6` archive fixtures. All confirmed Stage A/B/C/D code/doc items (`#1–3`, `#4` mitigation/staging, `#5–9`, `#11–15`, `#18–28`, `#30–35`, `#37–40`) are implemented and offline-verified; `#29` and `#36` stay `DEFERRED`; handset verification on `RMX3853` awaits owner install approval (`RMX2156` Android 11 battery/heat stays `BLOCKED`).

---

## Summary Table

| # | Severity | Area | Status (`v0.8.2-alpha`) | Stage |
| --- | --- | --- | --- | --- |
| 1 | High | ArchLink: display name UTF-8 size & mDNS `runCatching` | `CONFIRMED` | Stage A |
| 2 | High | ArchLink: slowloris byte trickle defeats socket read deadlines | `CONFIRMED` | Stage A |
| 3 | High | ArchLink: single `server.accept()` aborts outgoing transfer | `CONFIRMED` | Stage A |
| 4 | High | ArchLink: temporary URI grants lost after activity cancel/finish | `NOT REPRODUCED` (standard `startService` grant handoff) / `CONFIRMED` (non-persistable lazy read & no persistable grant) | Stage A |
| 5 | High | ArchLink: disabling reception does not cancel/block active receive | `CONFIRMED` | Stage A |
| 6 | High | FocusOS: stale DND rule ownership persists across new sessions | `CONFIRMED` | Stage B |
| 7 | High | FocusOS: corrupt session blocks `start()`, strands DND, `/ by zero` | `CONFIRMED` | Stage B |
| 8 | High | FileLab: newly created doc orphaned on post-create validation failure | `CONFIRMED` | Stage B |
| 9 | High | NotiFlow: weather preset can dismiss severe warnings/advisories | `CONFIRMED` | Stage A |
| 10 | High | NotiFlow: `ChannelName`/`Sender` capture, persistence & matching | `ALREADY FIXED` (in `v0.8.1-alpha`; minor residual search/explanation notes) | Verify only |
| 11 | Medium | AudioScope: `runtime.controller` cleared before `stop()` | `CONFIRMED` | Stage B |
| 12 | Medium | AudioScope: `POST_NOTIFICATIONS` never requested on Android 13+ | `CONFIRMED` | Stage B |
| 13 | Medium | Core UI: reduced-motion animator scale cached once, stale on resume | `CONFIRMED` | Stage C |
| 14 | Medium | FocusOS: day totals/limits/goal stale across midnight; missing `from` key | `CONFIRMED` | Stage B |
| 15 | Medium | FocusOS/SystemLab: main-thread `PackageManager`/`SensorManager` work | `CONFIRMED` | Stage C |
| 16 | Medium | NotiFlow: preset/intelligence wiring, Room v3 schema & docs | `ALREADY FIXED` (in `v0.8.1-alpha`) | Verify only |
| 17 | Medium | NotiFlow: preset/tree rules uneditable or flat edits ignored | `ALREADY FIXED` (in `v0.8.1-alpha`) | Verify in Stage B |
| 18 | Medium | NotiFlow: corrupt conditions/tree JSON fails open to match-all | `CONFIRMED` | Stage A |
| 19 | Medium | FocusOS: unkeyed row `produceState` shows wrong app icon on reorder | `CONFIRMED` | Stage B / C |
| 20 | Medium | FocusOS/SystemLab: `produceState` retains stale data across key changes | `CONFIRMED` | Stage B / C |
| 21 | Medium | FileLab: ZIP output double-closed via `capped` stream wrapper | `CONFIRMED` | Stage B |
| 22 | Medium | ArchLink: Unicode `FORMAT`/bidi controls allowed in filenames & sinks | `CONFIRMED` | Stage A |
| 23 | Medium | ArchLink: unauthenticated `kdeconnect.pair` flood launches unbounded coroutines | `CONFIRMED` | Stage A |
| 24 | Low | FocusOS: unmanaged `FocusAlarm` coroutine crashes on DataStore error | `CONFIRMED` | Stage B |
| 25 | Low | FocusOS: UI applies expired/boot-mismatched profile override pre-reconcile | `CONFIRMED` | Stage B |
| 26 | Low | FocusOS: stale DND cleanup not retried while another session is active | `CONFIRMED` (with `#6`) | Stage B |
| 27 | Low | AudioScope: `BLUETOOTH_SCAN` / connect permission state stale after Settings | `CONFIRMED` | Stage B |
| 28 | Low | AudioScope: section titles lack Compose heading semantics | `CONFIRMED` | Stage C |
| 29 | Low | AudioScope: `AudioUpdate.SmartLevel` parsed but unhandled | `DEFERRED` (upstream semantics unverified without hardware evidence) | Document only |
| 30 | Low | FileLab: `ApkLens` `ZipFile(file)` allocates central dir before count check | `CONFIRMED` | Stage C |
| 31 | Low | FileLab: `verify-filelab-fixtures.py` regex rejects valid hyphenated dirs | `CONFIRMED` | Stage C |
| 32 | Low | FileLab: base-only APK export cap / cancellation / rollback | `CONFIRMED` (missing output size cap) / `NOT REPRODUCED` (single-export cancel & cleanup) | Stage B |
| 33 | Low | Docs: `docs/FILELAB.md` claims no `INTERNET` permission while manifest declares it | `CONFIRMED` | Stage D |
| 34 | Low | ArchLink: `ArchTransport` `@Synchronized` `close()` blocks main thread | `CONFIRMED` | Stage C |
| 35 | Low | ArchLink: pending `MediaStore` row leaks on process death/kill | `CONFIRMED` | Stage C |
| 36 | Low | ArchLink: DNS-SD not network-bound on API 29–32 (`minSdk 29`) | `DEFERRED` (API `< 33` `NsdManager` platform restriction; LAN IP filter active) | Stage C review |
| 37 | Low | NotiFlow: simulation `Field.Category` tests historical stored category | `CONFIRMED` | Stage C |
| 38 | Low | NotiFlow: evaluates/re-enriches rules on main thread & per rule | `CONFIRMED` | Stage C |
| 39 | Low | Docs: `README.md`, `DROIDLAB_MASTER_CONTEXT.md`, `SECURITY.md` version drift | `CONFIRMED` | Stage D |
| 40 | Low | Build/Lint: 44 warnings (`PluralsCandidate`, `UnusedResources`, `Modifier*`, `kapt`, etc.) | `CONFIRMED` | Stage D |

---

## Detailed Findings & Remediation Plan

### Stage A — Security & Privacy

#### Finding #1 (High) — ArchLink: display name UTF-8 size & mDNS registration crash
- **Status:** `CONFIRMED`
- **References:** `ArchMdns.kt:20, 39–52`; `ArchLinkService.kt:465–483`; `ArchLinkScreen.kt:171`.
- **Evidence:** `defaultDisplayName()` and `rename()` truncate by UTF-16 `.take(64)` (64 4-byte emoji = 256 UTF-8 bytes > 255-byte TXT record limit for `"name=" + value`), and `NsdServiceInfo` + `setAttribute(...)` execute outside `runCatching` on `handler.post`.
- **Remediation & Test:** Cap sanitized display names strictly by UTF-8 byte budget (e.g. `<= 200` bytes so `"name=" + value` stays safely under `255` bytes without splitting surrogate pairs/graphemes cleanly), move `NsdServiceInfo` creation & `setAttribute` inside `runCatching`, and test multi-byte/emoji UTF-8 truncation (`ArchProtocolTest` / `ArchStabilizationTest`).

#### Finding #2 (High) — ArchLink: slowloris byte trickle defeats read deadlines
- **Status:** `CONFIRMED`
- **References:** `ArchPacket.kt:80–94` (`readArchPacket`); `ArchTransport.kt:32–35, 53–54, 155–156, 197, 215, 230, 250–255`.
- **Evidence:** `readArchPacket` blocks on single-byte `input.read()` resetting `Socket.soTimeout` per byte; `handshakeDeadline` (`8,000 ms`) and `unpairedUntil` (`45_000 ms`) are checked outside frames rather than across the frame read.
- **Remediation & Test:** Pass an absolute monotonic `deadlineMs` (`SystemClock.elapsedRealtime() + ...`, or testable clock/nanoTime source) into bounded `readArchPacket`, tighten remaining `soTimeout` before reads, and close sockets immediately when the monotonic deadline expires. Add synthetic trickle `InputStream` / local loopback socket unit tests (`ArchTransportSecurityTest`).

#### Finding #3 (High) — ArchLink: unrelated LAN host can abort outgoing file transfer
- **Status:** `CONFIRMED`
- **References:** `ArchFileTransfer.kt:113–124, 129–141`; `ArchTransport.kt:345–347`.
- **Evidence:** `ArchFileTransfer.send()` calls `server.accept()` once. An unrelated host connecting first causes `peer.encryptPayload(raw, client = false)` to throw `"Payload peer unavailable"` or fail TLS and abort the entire transfer.
- **Remediation & Test:** Accept in a loop bounded by monotonic transfer accept deadline while `checkActive()` holds; validate remote address matches `peer` (and close/reject mismatching sockets without aborting), retrying `accept()` until the legitimate peer completes payload TLS or the deadline expires. Add local loopback test with an interloper client followed by the legitimate peer.

#### Finding #4 (High) — ArchLink: temporary URI grants lost after activity finish/cancel
- **Status:** `NOT REPRODUCED` for standard `startService` grant transfer; `CONFIRMED` for missing `takePersistableUriPermission` & lazy provider access after external revocation/cancel.
- **References:** `ArchLinkService.kt:117–136, 518–556, 675–693`; `ArchShareActivity.kt:93–103`; `ArchLinkScreen.kt:348–352`; `ArchFileTransfer.kt:103–127`.
- **Evidence:** `submitFiles` attaches `ClipData` + `FLAG_GRANT_READ_URI_PERMISSION` to `startService(intent)`, which creates a service-owned `UriPermissionOwner`. However, `ArchLinkScreen` (`OpenMultipleDocuments`) does not take persistable grants when available (`FLAG_GRANT_PERSISTABLE_URI_PERMISSION`), `ArchShareActivity` relies on lazy `resolver.openInputStream` inside `ArchFileTransfer.send` (which runs later on queue/network wait), and cancelling `ArchShareActivity` closes UI without bounding provider loss.
- **Remediation & Test:** Attempt `takePersistableUriPermission(uri, FLAG_GRANT_READ_URI_PERMISSION)` where supported, eagerly open/validate/stage non-persistable readable streams into bounded private `cacheDir/archlink_stage` while grants are live (only inside approved size limits) with guaranteed `finally` cleanup after send or cancellation/startup sweep. Test staging, size limits, and cleanup with unit fixtures.

#### Finding #5 (High) — ArchLink: disabling file reception does not cancel active receive
- **Status:** `CONFIRMED`
- **References:** `ArchLinkService.kt:491–504, 532–536`; `ArchFileTransfer.kt:35–37, 65–101`.
- **Evidence:** `allowFileReception(false)` clears queued `incomingFiles` but leaves active receive `fileJob` running, and `ArchFileTransfer.receive()` never re-checks consent before publishing (`IS_PENDING = 0`).
- **Remediation & Test:** Track send vs. receive `Job` direction on `Link`; on `allowFileReception(false)`, cancel active receive jobs (triggering `finally` partial row cleanup) and re-check `canReceive()` inside `checkActive()` and right before `IS_PENDING = 0`. Add unit test verifying consent revocation aborts publication and cleans up partial output.

#### Finding #9 (High) — NotiFlow: weather preset can dismiss severe warnings/advisories
- **Status:** `CONFIRMED`
- **References:** `ContextAnalyzer.kt:51–76, 212–220, 261–267, 290–300`; `SmartPresets.kt:29–56`.
- **Evidence:** Phrases like `"Heavy Rain Warning"`, `"Heat Advisory"`, and `"Storm Warning"` miss `severeAlertPhrases`; when posted on a routine weather channel or text (`SystemOrOther` + `weather_routine`), `Dismiss Routine Weather` dismisses them.
- **Remediation & Test:** Recognize `\b(alert|alerts|warning|warnings|advisory|advisories|emergency)\b` (excluding benign marketing phrasing only if needed—prefer conservative protection!) across title/body/channel/channelName as `AlertOrSafety` / `severe_weather`, suppress `weather_routine` tagging whenever safety keywords match, and guard uncertain weather notifications. Add regression tests against all `personalSmartFilterPreset()` rules and manual `Dismiss` rules.

#### Finding #10 (High) — NotiFlow: `ChannelName`/`Sender` capture, persistence & matching
- **Status:** `ALREADY FIXED` (in `v0.8.1-alpha`)
- **References:** `NotiListener.kt:198–225, 419–453`; `NotiDatabase.kt:48–49, 70–71, 118, 125–126`; `Rules.kt:26–27, 95–96, 275–276`; `ContextAnalyzer.kt:209–291`; `RulesScreen.kt:319–320`.
- **Evidence:** Ranking channel name and `Person`/messaging sender extras are captured, redacted under `metadata || sensitive`, scrubbed in tombstones, persisted in Room v3, matched in `Rules.kt` and `ContextAnalyzer.kt`, and editable in `RulesScreen.kt`. (Minor UX check: ensure rule explanations and search handle them clearly without exposing sensitive content.)
- **Action:** Retain & verify regression test coverage for `ChannelName`/`Sender` capture redaction and rule matching.

#### Finding #18 (Medium) — NotiFlow: corrupt conditions/tree JSON fails open to match-all
- **Status:** `CONFIRMED`
- **References:** `NotiDatabase.kt:97–113, 147–160`; `Rules.kt:164–169, 207–211, 253, 259`.
- **Evidence:** Corrupt `conditions` JSON returns `emptyList()` -> `effectiveTree() == null` -> `matchesIgnoringEnabled` returns `true` (turning a corrupt `pkg="*"` `Dismiss` rule into a wildcard match-all). Likewise `ConditionTreeCodec` decoding `"and"` with all corrupt children returns `And(emptyList())` -> `evaluateNode` returns `true`, and invalid/non-null `conditionTreeJson` falling back to `emptyList()` also matches all.
- **Remediation & Test:** Introduce a fail-closed marker (e.g., an explicit `invalidConditions` / never-matching `ConditionNode` or sentinel `Condition`) whenever non-empty `conditions` or `conditionTreeJson` fails JSON/enum decoding or yields an invalid empty `"and"` group after decoding errors; ensure `evaluateNode` / `matchesIgnoringEnabled` returns `false` on corrupt rules. Add regression tests in `NotiRulesIntelligenceTest`.

#### Finding #22 (Medium) — ArchLink: Unicode `FORMAT` / bidi controls in filenames & sink descriptions
- **Status:** `CONFIRMED`
- **References:** `ArchFileWire.kt:17–19`; `ArchSystemVolume.kt:31–35`; `ArchLinkService.kt:465–472, 559–571`.
- **Evidence:** `safeName()` allows `Character.FORMAT` (`Cf`) such as `U+202E` RLO; `ArchSystemVolume.update` allows both `isISOControl()` and `Character.FORMAT` in sink `name`/`description`; `defaultDisplayName`/`rename` omit `Character.FORMAT` checks.
- **Remediation & Test:** Reject `Character.getType(ch) == Character.FORMAT.toInt()` (alongside control/line/paragraph separators where unsafe) in `ArchFileWire.safeName` (or strip unsafe control/format chars cleanly before display/notification while preserving valid multilingual scripts such as Tamil/Devanagari/CJK/Cyrillic), sanitize sink names/descriptions (`ArchSystemVolume`) and display names (`ArchLinkService`), and verify multilingual filename preservation + bidi/control rejection in tests.

#### Finding #23 (Medium) — ArchLink: unauthenticated `kdeconnect.pair` flood launches unbounded coroutines
- **Status:** `CONFIRMED`
- **References:** `ArchTransport.kt:245–261`; `ArchLinkService.kt:87, 208–212, 295–302`.
- **Evidence:** Any unauthenticated TLS peer can stream `kdeconnect.pair` packets up to 45s without rate limit, spawning unbounded `scope.launch` coroutines on `Dispatchers.Main.immediate`.
- **Remediation & Test:** Bound unpaired peer lifetime/packet count (`maxUnpairedPackets` / pair flood throttle per peer) AND route inbound packets through a bounded serialized `Channel` (dropping/coalescing excess unauthenticated pair bursts safely instead of unbounded `launch`). Add concurrency/flood test verifying bounded queue & responsiveness.

---

### Stage B — Functional Reliability

#### Finding #6 (High) & Finding #26 (Low) — FocusOS: stale DND rule persists into next session / not retried while active
- **Status:** `CONFIRMED`
- **References:** `FocusStore.kt:88–100, 124–143, 182–206`.
- **Evidence:** Starting a new session with `dnd = false` skips `removeDnd()`, and `reconcile()` never checks `dndKey` against `active.dnd` / `conditionUri(active.id)` inside the active `else` branch, leaving prior `dndKey` & OS Zen rules orphaned.
- **Remediation & Test:** Reconcile `dndKey` ownership in `start()` (before writing new session) and on active `reconcile()` (removing stale rule whenever `!active.dnd` or stored marker != `conditionUri(active.id)`), never touching unrelated user-owned `AutomaticZenRule`s. Add unit tests using test-fake Zen rules.

#### Finding #7 (High) — FocusOS: corrupt session permanently blocks `start()`, strands DND & `/ by zero`
- **Status:** `CONFIRMED`
- **References:** `FocusStore.kt:51, 88–91, 121–131, 296–313`; `FocusClock.kt:15–31`.
- **Evidence:** `decodeFocusSession` does not validate `target > 0`, `work > 0`, `rest >= 0`, `elapsed >= 0`, `work == 0` divides by zero in `FocusSession.total`/`focusedAt`, and corrupt `sessionKey` causes `start()` to throw forever while `reconcile()` returns before `removeDnd()`.
- **Remediation & Test:** Enforce numeric invariants in `decodeFocusSession` (returning `corrupt = true`), quarantine/back up corrupt `sessionKey` into a separate recovery slot (without touching valid preferences or history), clear `sessionKey`, run `removeDnd()` even when recovering from corrupt session, and expose recovery notice state to UI if desired. Add unit tests for `work = 0`, negative durations, corrupt JSON recovery, and DND cleanup.

#### Finding #8 (High) — FileLab: newly created doc orphaned if post-create validation fails
- **Status:** `CONFIRMED`
- **References:** `Documents.kt:98–107`.
- **Evidence:** `DocumentsContract.createDocument` at L98 succeeds before `cleanOnFailure` starts at L103; failures at L99–102 leak the new URI.
- **Remediation & Test:** Track `returned` immediately after `createDocument`; delete `returned` on post-create failure ONLY when `returned.authority == folder.uri.authority` and its document ID differs cleanly from `folder.identity` and pre-existing `siblings`. Add unit/provider-fake tests covering post-create `children()` failure, mismatched authority/ID (must NOT delete existing/folder doc!), and extract rollback.

#### Finding #11 (Medium) — AudioScope: teardown clears `runtime.controller` before `stop()`
- **Status:** `CONFIRMED`
- **References:** `AudioScopeService.kt:102–116`; `AudioScopeModel.kt:117–128, 164–178`.
- **Evidence:** `onDestroy()` sets `runtime.controller = null` before calling `controller.stop()`, and `finishSession()` sets `runtime.controller = null` without `controller.stop()`, causing `runtime.controller === this` in `stop()` to evaluate `false` and strand `Ready` UI state with dead controls.
- **Remediation & Test:** Invoke `controller.stop()` while `runtime.controller === controller` (or check token/ownership explicitly without clearing prematurely before state transition) and ensure `finishSession()` / `onDestroy()` reset `AudioScopeState` cleanly to `Disconnected` when active. Add unit tests for teardown ordering & ownership fencing.

#### Finding #12 (Medium) & Finding #27 (Low) — AudioScope: `POST_NOTIFICATIONS` missing & stale permission state on Settings return
- **Status:** `CONFIRMED`
- **References:** `AndroidManifest.xml:14`; `AudioScopeScreen.kt:57–75, 98–105, 217–236`.
- **Evidence:** `POST_NOTIFICATIONS` is never requested with rationale on Android 13+; `scanGranted` and `denied` are not refreshed on `ON_RESUME`, leaving permission UI stale when returning from system Settings.
- **Remediation & Test:** Refresh `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`, and `POST_NOTIFICATIONS` permission states on `Lifecycle.Event.ON_RESUME`, and add non-blocking `POST_NOTIFICATIONS` rationale + request banner on API 33+ inside `AudioScopeScreen` without blocking Bluetooth control.

#### Finding #14 (Medium) — FocusOS: day totals/limits/goal stale across midnight & missing `from` key
- **Status:** `CONFIRMED`
- **References:** `FocusScreen.kt:174, 237–248, 307–308`; `UsageAccess.kt:44`.
- **Evidence:** `produceState(..., days, request, granted)` omits `from` and lacks midnight/date/timezone refresh on resume/visibility.
- **Remediation & Test:** Include `from` in `produceState` keys (`produceState<...>(null, days, from, request, granted)`), maintain a lifecycle-resumed + foreground event-driven `todayDayKey` (`LocalDate.now()` + `ZoneId.systemDefault()`, computing exact delay until next midnight only while composed in foreground—zero background polling!), and test midnight/timezone boundary rollover.

#### Finding #17 (Medium) — NotiFlow: preset/tree rules uneditable / flat edits ignored
- **Status:** `ALREADY FIXED` (in `v0.8.1-alpha`)
- **References:** `RulesScreen.kt:163–205, 276–295`; `AdvancedRuleEditor.kt:50–184`.
- **Action:** Add/verify regression test ensuring Simple mode clears `conditionTree` and Advanced mode preserves & saves edited ASTs without losing changes.

#### Finding #19 (Medium) & Finding #20 (Medium) — FocusOS/SystemLab: unkeyed row `produceState` & stale `produceState` across key changes
- **Status:** `CONFIRMED`
- **References:** `FocusScreen.kt:238–240, 269–276`; `SystemLabScreen.kt:440–442`.
- **Evidence:** `counts.take(60).forEach` has no `key(app)` wrapper; `observed`, `icon`, and `permissions` `produceState` blocks do not reset `value = null` at block entry when keys change.
- **Remediation & Test:** Wrap rows in `key(app) { ... }` (plus IO icon cache), reset `value = null` before async IO in `produceState` across `FocusScreen` & `SystemLabScreen`, and add key-reset/reorder tests where feasible.

#### Finding #21 (Medium) — FileLab: ZIP output double-close via `capped` stream
- **Status:** `CONFIRMED`
- **References:** `ZipTools.kt:53–72`; `Documents.kt:133, 200`; `ApkLens.kt:98`.
- **Evidence:** `capped.close()` calls `output.close()`, then `Documents.write` calls `output.close()` a second time inside `.use`.
- **Remediation & Test:** Make `capped.close()` flush only (`output.flush()`), keeping single stream close ownership in `Documents.write`. Add test with a strict single-close `OutputStream` verifying `close()` executes exactly once.

#### Finding #24 (Low) — FocusOS: unmanaged `FocusAlarm` coroutine crashes on DataStore error
- **Status:** `CONFIRMED`
- **References:** `FocusStore.kt:209–223`.
- **Evidence:** `CoroutineScope(Dispatchers.IO).launch` has no `try/catch` or `CoroutineExceptionHandler` around DataStore reads.
- **Remediation & Test:** Catch `Exception` inside `goAsync()` block (logging/recording safely while rethrowing only `CancellationException`? No—in `goAsync()` log/handle gracefully and always call `pending.finish()` within bounded timeout `withTimeoutOrNull`), with unit test mocking throwing store.

#### Finding #25 (Low) — FocusOS: UI applies expired/boot-mismatched profile override pre-reconcile
- **Status:** `CONFIRMED`
- **References:** `FocusClock.kt:33`; `FocusScreen.kt:103–125, 165, 174–175`.
- **Evidence:** `FocusSession.effectiveProfile` ignores `boot` mismatch and expiry (`elapsedAt >= total`), unlike `FocusStore.effectiveProfile`.
- **Remediation & Test:** Check session active validity (`boot == bootNow && elapsedAt(now, bootNow) < total`) before applying UI override in `FocusScreen` / `focusGoalForView` / effective-profile helpers. Add tests for expired and reboot-mismatched sessions.

#### Finding #32 (Low) — FileLab: base-only APK export cap, cancellation & rollback
- **Status:** `CONFIRMED` (missing output size cap); `NOT REPRODUCED` (single-export cancellation & `cleanOnFailure` cleanup).
- **References:** `ApkLens.kt:91–96`; `FileStreams.kt:36–49`; `Documents.kt:129–137`; `ApkScreen.kt:59`.
- **Evidence:** `ApkLens.export` calls `pump(it, out, progress = progress)` with `Long.MAX_VALUE` limit; split ZIP enforces `ZIP_EXPANDED_LIMIT`.
- **Remediation & Test:** Pass an explicit bounded APK export limit (e.g. matching `ZIP_EXPANDED_LIMIT` / `APK_EXPORT_LIMIT`) to `pump`, verify cancellation & partial cleanup in `FileLabTest`, and document/handle multi-app batch error reporting cleanly.

---

### Stage C — Performance & Lifecycle

#### Finding #13 (Medium) — Reduced-motion animator scale cached once, stale on resume
- **Status:** `CONFIRMED`
- **References:** `Theme.kt:664–668`; `Settings.kt:83–87`; `ThemePreview.kt:122, 293`; `Components.kt:195, 239`.
- **Evidence:** `remember(context) { readAnimatorDurationScale(context) }` never refreshes on `ON_RESUME`.
- **Remediation & Test:** Centralize `rememberAnimatorDurationScale()` using `LifecycleEventObserver` (`ON_RESUME`) so `LabTheme`, `Settings`, and `ThemePreview` pick up system animator changes immediately on resume.

#### Finding #15 (Medium) — Main-thread `PackageManager` & sensor queries during composition
- **Status:** `CONFIRMED`
- **References:** `FocusScreen.kt:278, 284`; `UsageAccess.kt:39–41`; `SystemLabScreen.kt:472`; `AndroidMeasurements.kt:44`.
- **Evidence:** `usage.label(app)` runs `PackageManager` IPC inline per row in `UsageView`; `SensorTest` runs `readings.sensors()` on main thread in `remember`.
- **Remediation & Test:** Load app labels on `Dispatchers.IO` alongside usage/icons (keyed & reset cleanly) and move `SensorTest` sensor listing into `produceState` + `Dispatchers.IO` matching `Device` tab.

#### Finding #16 (Medium) — NotiFlow intelligence/schema/docs status
- **Status:** `ALREADY FIXED` (in `v0.8.1-alpha`).

#### Finding #28 (Low) — AudioScope: section titles lack heading semantics
- **Status:** `CONFIRMED`
- **References:** `AudioScopeScreen.kt:115, 150, 225, 311, 384`.
- **Remediation & Test:** Add `Modifier.semantics { heading() }` consistently across AudioScope section titles.

#### Finding #29 (Low) — AudioScope: `AudioUpdate.SmartLevel` parsed but unhandled
- **Status:** `DEFERRED`
- **References:** `AudioProtocol.kt:79, 117, 125, 267`; `AudioControlSession.kt:128`.
- **Note:** Upstream packet semantics are unverified without handset+earbud traces; per milestone constraints, do NOT implement speculative UI/control behavior.

#### Finding #30 (Low) — FileLab: `ApkLens` `ZipFile` allocates central directory before entry-count bound
- **Status:** `CONFIRMED`
- **References:** `ApkLens.kt:109–114`; cf. `ArchiveBackend.kt:71, 126–152` (`checkZipDirectory`).
- **Remediation & Test:** Run `checkZipDirectory(file)` (central-directory header bound check before `ZipFile(file)`) or shared bounded EOCD inspector before opening `ZipFile(file)` in `ApkLens.inspect`, with synthetic ZIP test.

#### Finding #31 (Low) — FileLab: fixture verifier regex rejects valid hyphenated folder names
- **Status:** `CONFIRMED`
- **References:** `scripts/verify-filelab-fixtures.py:32` (`[A-Za-z0-9]+`) vs `ArchiveVerification.kt:27` & `FixtureReceiver.java:59` (`[A-Za-z0-9-]+`).
- **Remediation & Test:** Align `verify-filelab-fixtures.py` with `DroidLab-Synthetic-[A-Za-z0-9-]+` and re-run `python3 scripts/verify-filelab-fixtures.py`.

#### Finding #34 (Low) — ArchLink: `ArchTransport` `@Synchronized` `close()`/`start()` blocks main thread
- **Status:** `CONFIRMED`
- **References:** `ArchTransport.kt:64–87, 286–297`; `ArchLinkService.kt:185–191, 224–226, 631–643`.
- **Evidence:** Calling `@Synchronized` `transport?.close()` synchronously on `Dispatchers.Main.immediate` contends with `next.start()` on `Dispatchers.IO` (and races `running` flag if `close` acquires monitor before `start`).
- **Remediation & Test:** Split socket/selector closing or dispatch blocking transport teardown off main thread without deadlocking `generation` transitions, guard `start()` with `closed` atomic state so a closed transport never starts, and verify with unit concurrency test.

#### Finding #35 (Low) — ArchLink: pending `MediaStore` row leaks on process death
- **Status:** `CONFIRMED`
- **References:** `ArchFileTransfer.kt:65–101`; `ArchLinkService.kt:631–643`.
- **Remediation & Test:** Track active inbound `MediaStore` content URI strings in lightweight ArchLink DataStore state during receive (`try/finally` clears normally), and sweep orphaned tracked URIs (`IS_PENDING = 1` still owned by DroidLab) once on service startup off main thread without touching unrelated Downloads files.

#### Finding #36 (Low) — ArchLink: DNS-SD network binding on API 29–32
- **Status:** `DEFERRED` (Platform API limit investigated)
- **References:** `ArchMdns.kt:43, 77–79, 93–97`; `ArchTransport.kt:94`; `app/build.gradle.kts:21`.
- **Evidence:** Android's `NsdManager` `Network` binding overloads were added in API 33; on API 29–32, `ArchTransport.discover` already filters resolved peer addresses through `local::allows` subnet verification before connecting. Document limitation cleanly without rewriting mDNS architecture for API 29–32.

#### Finding #37 (Low) — NotiFlow: simulation `Field.Category` evaluates historical stored `assignedCategory`
- **Status:** `CONFIRMED`
- **References:** `NotiDatabase.kt:74`; `NotiRepository.kt:87–106`; `Rules.kt:277`.
- **Evidence:** `Entry.notice()` copies historical `category` into `assignedCategory` so simulation tests historical post-rule/manual categories rather than simulating fresh pre-rule classification, unlike live `NotiListener`.
- **Remediation & Test:** Add `Entry.simulationNotice()` (or parameter `forSimulation: Boolean`) clearing `assignedCategory` (or explicitly evaluating fresh arrival semantics) so simulation accurately predicts arrival-time rule matching, with regression test.

#### Finding #38 (Low) — NotiFlow: evaluates/re-enriches per rule and runs listener evaluation on `Main.immediate`
- **Status:** `CONFIRMED`
- **References:** `NotiListener.kt:25–26, 42–53, 228–237`; `NotiRepository.kt:87–106`; `Rules.kt:252, 333–350`; `ContextAnalyzer.kt:340–347`.
- **Evidence:** `NotiListener` serialized queue runs on `Dispatchers.Main.immediate`, and `evaluateDetailed` -> `matches` -> `matchesIgnoringEnabled` calls `enrichNotice` redundantly for every rule in `ordered`.
- **Remediation & Test:** Move notification evaluation, classification, and rule simulation (`simulate`/`simulateAll`) onto `Dispatchers.Default`, and skip redundant re-enrichment (`evaluateDetailed` enriches once and calls an already-enriched matcher helper, while `enrichNotice` skips re-scanning when `origin != Unknown` / topics already computed). Preserve existing `19` intelligence + `12` NotiFlow tests and add parity/performance check.

---

### Stage D — Documentation, Lint & Release Verification

#### Finding #33 (Low) — `docs/FILELAB.md` offline/no-Internet statement vs `INTERNET` permission
- **Status:** `CONFIRMED`
- **References:** `docs/FILELAB.md:3`; `docs/NOTIFLOW.md:32`; `app/src/main/AndroidManifest.xml:2`.
- **Remediation:** Clarify module docs (`FILELAB.md`, `NOTIFLOW.md`) that FileLab and NotiFlow perform zero network calls and keep `INTERNET` scoped strictly to ArchLink LAN/mDNS pairing as documented in `ARCHLINK.md` & `PRIVACY.md`.

#### Finding #39 (Low) — Docs/version drift vs `app/build.gradle.kts`
- **Status:** `CONFIRMED`
- **References:** `app/build.gradle.kts:23–25`; `README.md:5, 53, 81–97`; `DROIDLAB_MASTER_CONTEXT.md:5`; `SECURITY.md:5, 9`.
- **Remediation:** Sync `README.md`, `DROIDLAB_MASTER_CONTEXT.md`, `CHANGELOG.md`, `PROGRESS.md`, `HANDOFF.md`, and `REFINEMENT_BACKLOG.md` to `v0.8.3-alpha` (`versionCode 17`) in Stage D after final verification.

#### Finding #40 (Low) — Lint baseline (`44` warnings, `1` info)
- **Status:** `CONFIRMED`
- **References:** `app/build/reports/lint-results-{debug,release}.xml` (`44` Warning, `1` Information: `PluralsCandidate` `26`, `UnusedResources` `7`, `ModifierParameter` `3`, `UsableSpace` `2`, `UnusedAttribute` `1`, `QueryPermissionsNeeded` `1`, `ModifierFactoryExtensionFunction` `1`, `CustomX509TrustManager` `1`, `ObsoleteSdkInt` `1`, `KaptUsageInsteadOfKsp` `1`, `AutoboxingStateCreation` `1`).
- **Remediation:** Review and fix clean non-invasive items (e.g. `ModifierParameter`, `ModifierFactoryExtensionFunction`, `UnusedResources` if genuinely dead vs reserved intentionally, `UsableSpace`/`PluralsCandidate` where trivial) without mass `@SuppressLint` or risky KSP Gradle migration in this hardening pass.

---

## Stage D Final Offline Verification (`v0.8.3-alpha`, `versionCode 17`)

- **Clean Gradle offline suite:** `sh scripts/prepare-filelab-native.sh` (`OK`) + `./gradlew --offline -PdroidlabTransitionalSigning=true clean :app:assembleDebug :app:assembleRelease :app:testDebugUnitTest :app:testReleaseUnitTest :app:lintDebug :app:lintRelease --console=plain` exited `0` in `6m 29s` (`142` tasks).
- **Unit tests (`testDebugUnitTest` & `testReleaseUnitTest`):** Each variant passed **`28` suites / `165` tests** (`0` failures, `0` errors, `0` skipped), preserving all `148` baseline tests and adding `17` targeted hardening tests across `ArchSecurityHardeningTest` (`6`), `NotiRulesIntelligenceTest` (`+5`), `FocusTest` (`+2`), `AudioSessionJobsTest` (`+1`), and `FileLabTest` (`+3`).
- **Lint (`lintDebug` & `lintRelease`):** `0` errors, `44` warnings, `0` Information (`AutoboxingStateCreation` and `ModifierFactoryExtensionFunction` resolved; `InlinedApi` noted on gated `AudioScopeScreen.kt:133`; `PluralsCandidate` `26`, `UnusedResources` `7`, `ModifierParameter` `3`, `UsableSpace` `2`, `UnusedAttribute` `1`, `QueryPermissionsNeeded` `1`, `CustomX509TrustManager` `1`, `ObsoleteSdkInt` `1`, `KaptUsageInsteadOfKsp` `1`).
- **FileLab native & fixture checks:** `bash scripts/test-filelab-native.sh` (`21/21` host JNI checks), `python3 scripts/verify-filelab-fixtures.py` (`6/6` archive fixtures including hyphenated folder regex parity).
- **Artifacts, permissions & signer:**
  - `app/build/outputs/apk/debug/app-debug.apk`: `27,329,908` bytes, SHA-256 `2879174d7a855affbe150a2ef6882c3f11bb72ef3fa6d77551c41ad6b92261d4`.
  - `app/build/outputs/apk/release/app-release.apk` (+ `.sha256` `OK`): `21,961,754` bytes, SHA-256 `84820c1a71e31dccdd8726e0b119d16430fcbc8e585ee27292a6f21d5c2c4919`.
  - `aapt dump badging` & `apksigner verify`: `com.nammagamingtamil.droidlab` `0.8.3-alpha` (`17`), SDK `29`–`34`, Scheme v2 signer `7bfa4430ed004bb6d6b257cdf7fd9494cab241cdc9bdd5729231013a18686ae2` (matches installed `RMX3853` package signer); `aapt dump permissions` unchanged.
