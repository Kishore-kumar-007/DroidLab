# Changelog
## 0.8.6-alpha (FileLab browser reset, owner accepted, source only)

- Replace the module header and tab strip with one contextual toolbar, a path and a full-height browser. File icons select and long-press opens actions. Folder preferences and storage grants remain in use.
- Browse archives like directories. Extract from the footer, use the overflow for quick destinations and testing, and manage temporary archive limits in settings.
- Switch APK Lens from a continuous report to a short overview, separate metadata lists and on-demand installed APK hashes. Access integrity tools from properties or the browser menu.
- No new archive formats, permissions or dependencies. Owner visual review pending.

## 0.8.5-alpha (FileLab 2.0 candidate, unpublished)

- Browse granted folders with pinned breadcrumbs, selectable density, grid, bookmarks, session recents and cancellable current-folder filtering.
- Select by icon or long press. Use the clipboard, choose a destination, inspect file details, preview text or calculate SHA-256. Cross-provider moves verify ordinary files before source deletion.
- Open archives and APK Lens directly. Choose ZIP compression in View and sort. Share the inspected external APK through Android.
- No new permissions or dependencies. Existing archive limits apply. No 7z, encrypted archives, RAR creation or cross-provider folder moves. See [FileLab](docs/FILELAB.md).

## 0.8.4-alpha (FocusOS 2.0 overhaul)

- **FocusOS visual & timer redesign:** Introduce `FocusDial` (`Canvas` circular arc progress with tabular countdown/count-up digits, distinct Focus / Short Break / Long Break / Flow visuals across all 4 Design System 2.0 themes, Pomodoro round indicators, swipe gestures with haptic toggle paired with `>= 48.dp` accessible button controls, optional Immersive focus dialog, portrait/landscape responsive layout, and `VisualEffects`/animator-scale compliance).
- **Three timer modes & presets:** Support **Pomodoro** (configurable focus, short break, long break, rounds, phase skip/reset without crediting unworked time), **Deep Focus** (single countdown), and **Flow** (count-up tracking with optional proportional break budget and Flow Break transition) on top of the verified `FocusClock`/`FocusStore` elapsed-realtime engine, plus reusable colored task labels and custom presets (`v0.8.3-alpha` sessions and history decode cleanly with zero loss).
- **Four-tab structure & persisted Insights:** Reorganize `FocusTab` into `Focus`, `Insights`, `Limits`, and `Profiles`; add pure JVM-tested `FocusStats` & native Compose `FocusInsightsView` (Daily/7-day/30-day totals, daily goal progress, streak badge, 7-day bar chart, 12-week activity heatmap, colored label breakdown, searchable history, and honest empty states) with zero new dependencies.
- **Notices & attribution:** Document pinned `Splode/pomotroid` (`dda06e6`, MIT) and `adrcotfas/goodtime` (`4907ef0`, GPL-3.0) design/architectural references in `NOTICE`, `docs/THIRD_PARTY.md`, and `docs/FOCUSOS.md`.
- **Verification & Codex handoff (`versionCode 18`):** Expanded to `171` unit tests per variant (`29` suites, `0` failures), `0` lint errors, `21/21` FileLab JNI checks, and `6/6` fixtures; verified FocusOS 2.0 modes/gestures/Insights on `RMX3853` (second same-`versionCode` ADB reinstall of post-QA build hit `INSTALL_FAILED_VERIFICATION_FAILURE`, leaving two minor UI fixes verified offline); added [Codex Handoff](docs/CODEX_HANDOFF.md) for FileLab 2.0.

## 0.8.3-alpha (security and reliability hardening)

- **NotiFlow security & performance:** Protect weather warnings, advisories, emergency alerts, and safety-related notifications (`ContextAnalyzer.isWeatherSafetySignal`, `Rules.evaluateDetailedPreEnriched`) against both preset and manual destructive rules and exclude safety items from `NotInterested` training; fail closed on corrupted/unsupported `conditions` or `conditionTreeJson` entries (blocking wildcard destructive matches while keeping explicit app-scoped `Allow` rules and `And(emptyList())` fail-closed); evaluate pre-rule classification cleanly during simulation (`Entry.simulationNotice()`) and avoid per-rule re-enrichment on the main listener thread (`withContext(Dispatchers.Default)`).
- **ArchLink hardening:** Bound device display names strictly by UTF-8 byte length (`sanitizeArchDisplayName`) and wrap `NsdServiceInfo` attribute construction safely inside `runCatching`; enforce monotonic wall-clock deadlines across frame/handshake reads (`readArchPacket` / `readPacketUntil`) to prevent slowloris byte-trickle stalls; loop `acceptTrustedPayload` past unrelated host connections; stage non-persistable shares (`<= 64 MiB`) safely inside `cacheDir/archlink_send` with `takePersistableUriPermission` support and guaranteed cleanup; cancel active inbound receives immediately on consent withdrawal (`allowFileReception(false)`) and re-check consent right before MediaStore publish; reject Unicode `Character.FORMAT` / bidi controls across filenames and desktop audio sinks while preserving multilingual text; cap unpaired packet bursts (`ArchUnpairedBudget`) and serialize packet dispatch through a bounded `Channel`; move blocking `ArchTransport.close()` off the main thread and track/sweep orphaned `IS_PENDING = 1` receive URIs across process death.
- **FocusOS, AudioScope, FileLab & Core UI reliability:** Reconcile stale session-owned DND across sessions and active ticks (`shouldRemoveOwnedDnd`); validate persisted session numeric invariants (`target`, `work`, `rest`, `elapsed`) against division-by-zero and quarantine corrupted sessions without erasing valid history or preferences; validate active session validity before applying UI profile overrides; compute foreground-only midnight rollover keys (`rememberDayBoundaryKey`); wrap `FocusAlarm` DataStore access in `executeFocusAlarm`; release `AudioScopeController` before clearing `runtime.controller`, add non-blocking Android 13+ `POST_NOTIFICATIONS` rationale, refresh permissions on `ON_RESUME`, and add AudioScope heading semantics; guard newly created FileLab documents immediately after `createDocument` (`verifyAndValidateCreatedDoc`), stop double-closing ZIP streams (`ZipTools.capped.close()`), cap base APK export size (`APK_EXPORT_LIMIT`), bound APK central-directory metadata before `ZipFile` allocation (`readZipCentralDirectoryHeader`), align `verify-filelab-fixtures.py` regex with hyphenated synthetic folders, move main-thread FocusOS label/SensorTest queries off composition, reset `produceState` values across key changes, key FocusOS app rows by package, refresh `animatorScale` on resume (`rememberAnimatorDurationScale`), and sync docs + lint cleanups.
- **Verification & prerelease (`versionCode 17`):** Expanded to `165` unit tests per variant (`28` suites, `0` failures), `21/21` FileLab JNI checks, `6/6` archive fixtures, and `0` lint errors; verified on physical Android 16 (`RMX3853` in-place upgrade) and Android 12 (`vivo V2029`) handsets plus owner-verified `ArchLink` and `AudioScope` checks ([Dual-Device QA](docs/DUAL_DEVICE_QA.md)). `RMX2156` (Android 11) battery/heat & Play Protect checks remain `BLOCKED`.

## 0.8.2-alpha (shared module navigation)

- Add reusable `LabModuleTabBar` and `LabModuleTab<T>` (`core/designsystem/ModuleTabBar.kt`) paired with 12 `LabIcons` section glyphs, `ComponentPolicy.scrollableModuleTabs` responsive policy (`320dp`, landscape, `2.0x` font scaling), `>= 48.dp` touch targets, `Role.Tab` semantics, keyboard focus/hover/press states, non-color indicators (`3.dp` bottom accent pill + border + `SemiBold` text + module accent container), and `VisualEffects`-aware color transitions.
- Update `LabShell` module top app bars to show each module's own title (`module.name`), removing redundant inner module headings across NotiFlow, FocusOS, FileLab, AudioScope, and ArchLink while preserving global `BackHandler` behavior.
- Integrate `LabModuleTabBar` across all six modules with `rememberSaveable` section persistence and `rememberSaveableStateHolder` scroll state: NotiFlow (`Inbox`, `Rules`, `Insights`, `Smart Suggestions`), FocusOS (`Focus`, `Usage`, `Profiles`, `History`), FileLab (`Explorer`, `Archives`, `APK Lens`, `Integrity`), SystemLab (`Device`, `Monitor`, `Network`, `Security & Diagnostics`), AudioScope (`Devices`, `Controls`), and ArchLink (`Devices`, `Settings`).
- Keep value-selection dropdowns (`Profile`, Focus presets, sensor picker, Inbox/rule menus) and module background-service ownership intact; add `ModuleTabBarTest` and expand `LabIconsTest` to 148 unit tests across 27 suites.

## 0.8.1-alpha (NotiFlow adaptive intelligence and advanced rules)

- Extend NotiFlow's rule engine with recursive nested `AND`/`OR`/`NOT` condition groups (`ConditionNode` + Gson `ConditionTreeCodec`), word-boundary operator `ContainsWord`, channel name and sanitized sender capture (`Ranking` + notification extras), deterministic `NotificationOrigin` (`Subscription`, `Recommendation`, `SocialOrComment`, `Transactional`, `AlertOrSafety`, `SystemOrOther`, `Unknown`) and `TopicConfig` extraction, match explanations, and full ordered rule-set simulation (`simulateRuleSet`).
- Add the editable, disabled-by-default `Personal Smart Filter` preset preserving severe weather/safety alerts, Instagram DMs/security channels, BookMyShow bookings/tickets/transactions, YouTube subscriptions, and technical YouTube recommendations while filtering routine weather, clutter promos, and confirmed food recommendations and leaving uncertain origins and unrelated apps untouched.
- Introduce `core/engine/AdaptiveClassifier` (`DroidEngine`) and `NotiAdaptiveLearner` (`FileLearningStore`) maintaining separate Category and Interest (`Keep` / `NotInterested` / `Neutral`) offline incremental weights, rapid 1–2 correction narrow adaptation, broader `>= 3`-signal cross-app generalization, conservative conflict handling, OTP/sensitive/excluded/metadata-only training exclusion, notification-update deduplication and reversible undo, capped feature storage (`<= 512`), corruption quarantine recovery, rule/manual override precedence, and confirmation-gated disabled rule drafts.
- Extend NotiFlow screens with `v0.8.0` Design System 2.0 components: `Simple` / `Advanced (AND / OR / NOT)` editors, preset installer, full rule-set simulation sheet, entry explanations, `Suggested category` accept/override controls, `Keep · More like this` and `Not interested` actions, `Learned rule suggestions`, and an Intelligence settings section for toggles, editable topic lists, pattern removal, and complete learning reset.
- Add explicit backward-compatible Room `2 -> 3` migration (`NOTI_MIGRATION_2_3_STATEMENTS`), export verified `NotiDatabase/3.json`, preserve all 126 existing unit tests, and expand the suite to 145 tests across 26 suites.

## 0.8.0-alpha (design system and UI/UX refinement)

- Add a tokenized Material 3 Compose design system (`ThemeStyle`: Material Expressive default, Cyber Neon, Frosted Glass, AMOLED Minimal) paired with `VisualEffects` (`Standard`, `Reduced`, `Minimal` honoring system `ANIMATOR_DURATION_SCALE`), persisted in DataStore (`ChoiceStore`) with safe fallback on unknown keys.
- Add pure-Kotlin 24.dp `LabIcons` module and UI glyphs, calibrated `LabTypography` and `labShapes(style)`, `LabTokens` (`LocalLabTokens`, `LocalLabThemeActions`), and JVM-verified WCAG 2.1 contrast and module dark-detection threshold invariants across all 8 `(ThemeStyle, Light/Dark)` palettes.
- Add reusable UI kit primitives in `Components.kt` (`LabCard`, `LabStatusBadge`, `LabIconBox`, `LabSegmentedSelector`, `LabSectionHeader`, `LabInfoBanner`, `LabBrandMark`, buttons, rows, slider, menu, dialog, modal sheet, and state cards) enforcing `>= 48.dp` touch targets, `FlowRow` wrapping, hover/focus/press states, and TalkBack heading/role semantics without blur APIs or idle animation loops.
- Consolidate `LabShell` top bar chrome (`LabBrandMark` + tab title + active profile badge on tabs; back action + module icon on module routes), switch `NavigationBar` (`< 600.dp`) to `NavigationRail` (`>= 600.dp`), and update `Automation` and `ModuleDetails`.
- Upgrade `Dashboard` to passive-first status badges (NotiFlow, FocusOS, ArchLink, AudioScope, FileLab SAF grants, and one-shot resume-refreshed sticky battery), responsive 1/2-column module cards, and user-triggered quick actions with zero automatic service starts or polling.
- Upgrade `Settings` with a live `ThemePreviewCard`, responsive 4-style `ThemeStyleSelector`, `VisualEffects` controls with system animator-scale notice, `>= 56.dp` module shortcut toggles, grounded `Privacy` banner, and `About` card (`v0.8.0-alpha`).

## 0.7.2-alpha (reliability and power refinement)

- Remove the unconditional 15-second background cleanup/Room-write loop in `NotiListener`, replacing it with one-shot pending-request expiry scheduling; shorten `ArchMdns` multicast lock timeout to 12 seconds with synchronous main-thread teardown; cap failed UI flow observation retries in `observe()`.
- Fix `ArchLinkService.connected()` peer replacement to cancel active `fileJob` and clear queued offers; separate incoming ping notices from `state.error`; report `SEND_FILES` failures visibly; support `text/plain` MIME parameters and reject DroidLab's internal `FileProvider` authority in `ArchShareActivity`.
- Fix `AudioScope` reconnect blocking and stale teardown cancellation via owner-fenced `AudioSessionJobs`, immediate `runtime.controller` release on `finishSession()`, and `actions` queue cleanup.
- Validate explicit actions in `FocusAlarm`, use corruption-safe Gson decoding in `FocusStore` without erasing stored sessions/history/limits, and show the active session's effective profile goal in `FocusScreen`.
- Fix `FileLabModel` chained `run()` callbacks via `FileTaskRunner` state completion before callback invocation; distinguish `NotiFlow` notification-intent opening vs app-launch fallback, track consumed `PendingIntent`s, and show feedback when an original notification action is unavailable.

## 0.7.1-alpha (development candidate)

- Harden the exported ArchLink share target and establish a non-debuggable release build.
- Document notification privacy, signing migration and Play Protect diagnostic steps. Record the candidate’s [final QA evidence](docs/FINAL_QA_REPORT.md) and [Antigravity handoff](docs/ANTIGRAVITY_HANDOFF.md).

## 0.7.0-alpha (development)

- Add SystemLab device and sensor inventory, a foreground-only resource monitor, and local diagnostic reports.
- Add user-initiated DNS, TCP and ICMP checks, active network information, and an offline IPv4 subnet calculator.
- Add visible-app permission review with the same Android grant flags used by APK Lens.

## 0.6.2-alpha (development)

- Add paired file payload channels, document-picker and Share menu sending, Downloads reception, progress and cancellation.
- Add KDE Connect default desktop system-volume controls separately from MPRIS player volume.

## 0.6.1-alpha (development stage)

- Add paired text and web-link sharing and a plain-text Android Share target.
- Add configurable device display names while retaining the existing certificate identity and pins.
- Add seek controls for desktop media sessions that expose a seekable timeline.

## 0.6.0-alpha (development branch)

- Add the ArchLink KDE Connect v8 LAN foundation with certificate validation and a pairing-code flow, persistent trust and a user-started local service.
- Correct Android Keystore signing for KDE Connect TLS, add local DNS-SD discovery hints, and move optional address entry to Advanced connection settings. Keep TLS shutdown writes off Android’s main thread.
- Add paired ping, battery readouts when the peer supplies them, and supported desktop media controls.
- Integrate Antigravity’s six DroidLab workspace skills and worktree bootstrap tooling.

## 0.5.1-alpha

- Keep an explicitly started AudioScope control session in a connected-device foreground service across app and screen changes.
- Preserve per-component battery observations and offer a short, identity-filtered case-battery scan.
- Show the Air 7 high-quality audio preference separately from its supported and reported link codecs.

- Owner accepted app switching, playback and general AudioScope operation. The owner reports LHDC working. Detailed codec negotiation and BLE case-battery fallback remain pending.
- Publish the checkpoint under GPL-3.0-or-later with the signed debug APK, checksums and Corresponding Source.

## 0.5.0-alpha (development checkpoint)

- Add a foreground Bluetooth Classic control session for paired realme Buds Air 7 earbuds, using the pinned QuickBuds wire protocol.
- Show separate left, right and case battery observations and expose confirmed noise, EQ and other supported settings.
- Request Nearby devices only in AudioScope. Settings changes require device readback and start with an explicit owner action.

## 0.4.1-alpha (feature branch)

- Add libarchive 3.8.11 readers for single-volume RAR4/RAR5, TAR and TAR.GZ. Retain stored/deflated ZIP reading and ZIP creation.
- Browse archive directories, select individual files, test readability and open eligible entries with temporary read access. Explorer opens archives and APK Lens directly and offers extraction here, into a named folder or to a chosen destination.
- Validate declared entries before extraction, check streamed sizes, keep existing files on collisions and roll back documents created by a failed extraction where the provider allows it. Add an opt-in larger archive budget and reserve local cache space.
- Add synthetic archive fixtures and expected member hashes. See the [format matrix](docs/FILELAB.md#archive-compatibility) and [verification log](docs/PROGRESS.md).

## 0.4.0-alpha

- Add FileLab Explorer with authorized folders, file actions, multi-selection and collision-safe copies.
- Create, list and extract standard ZIP archives, including selected files.
- Inspect visible installed apps and selected APK files. Export a base APK or a ZIP containing the base and splits.
- Stream SHA-256 checks and compare two selected files or a trusted reference hash.

## 0.3.0-alpha

- Add FocusOS timers, Pomodoro sessions, daily goals, history, observed app usage, limit warnings and opt-in DND.
- Scope NotiFlow rules to selected profiles. The Room 1→2 migration keeps existing rules global.
- Send notification open actions from the foreground Activity with Android 14 sender options, an app launcher fallback and a visible failure message.
- Verify 22 unit tests, debug assembly, zero lint errors and an in-place handset update.

## 0.2.0-alpha

- Add NotiFlow capture, searchable history, notification actions, rules and simulation, insights, suggestions and local privacy controls.
- Add versioned Room storage while preserving Foundation preferences.

## 0.1.0-alpha

- Add the Compose dashboard, module registry, navigation, profiles, visibility settings and light, dark and system themes.
