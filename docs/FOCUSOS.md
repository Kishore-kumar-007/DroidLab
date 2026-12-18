# FocusOS 2.0 (`0.8.4-alpha`)

FocusOS provides an interactive offline productivity timer, persisted analytics (`Insights`), observed app usage limits (`Limits`), and distraction/profile rules (`Profiles`) built on DroidLab Design System 2.0 (`LabModuleTabBar`, `LabTokens`, `VisualEffects`).

## Timer modes, controls, and reliability (`FocusClock` & `FocusStore`)

1. **Pomodoro:** Configurable focus duration, focus work chunk (`work`), short break (`rest`), long break (`longBreak`), and rounds before long break (`roundsBeforeLongBreak`). Breaks run automatically between rounds; every Nth break (`round % roundsBeforeLongBreak == 0`) uses the long break.
2. **Deep Focus:** Continuous single countdown without intermediate breaks.
3. **Flow:** Count-up concentration timer tracking continuous elapsed focus time with an optional proportional break budget (`flowBreakRatio`, e.g. `1:5` = 1 minute earned break per 5 minutes focused). Users can transition to **Take break** (`FlowBreak`) once at least 1 minute of break budget accrues, or finish directly with full real focused credit.

Controls on `FocusDial.kt`:
- Accessible `>= 48.dp` buttons for **Start**, **Pause / Resume**, **Skip phase / Take break**, **Reset**, **Finish session**, **Cancel**, and **Immersive focus** overlay.
- Horizontal swipe across the dial skips the current countdown phase or enters earned Flow break; downward swipe pauses or resumes. Both trigger configurable haptic feedback (`hapticsEnabled`).
- `VisualEffects` (`Reduced`, `Minimal`) and system animator scale are respected automatically (arc progress snaps without transition animations when motion is off, with zero continuous background animation loops).
- Skipping a focus phase early advances cleanly to the next segment without crediting unworked minutes (`skippedWorkMs`).

## Persistence, Insights, Limits, and Profiles

- **Backward-compatible DataStore (`focus`):** `session`, `history` (last 1,000 sessions), `limits`, `owned_dnd`, and `profile_*` decode `v0.8.3-alpha` JSON cleanly without corruption warnings; new trailing fields (`mode`, `longBreak`, `roundsBeforeLongBreak`, `flowBreakRatio`, `labelColorHex`) and dedicated `labels` / `custom_presets` keys validate strictly on decode.
- **Elapsed-realtime recovery:** Same-boot elapsed calculation (`SystemClock.elapsedRealtime()`), boot-count mismatch reconciliation (`boot != bootNow` ends interrupted with last checkpoint), `FocusAlarm` (`ACTION_FOCUS_ALARM` + `BOOT_COMPLETED`), and session-owned DND `AutomaticZenRule` cleanup remain unchanged.
- **Insights (`FocusStats.kt`, `FocusInsightsView.kt`):** Pure persistence-derived metrics (zero fake data): daily goal progress, Today / 7-day / 30-day totals, completion rate, continuous streak days, native Compose `Canvas` 7-day bar chart and 12-week activity heatmap, duration breakdown by colored task label, and searchable history.
- **Limits (`UsageAccess.kt`):** On-demand observed foreground usage (`UsageStatsManager`), overlapping interval union, distraction tagging, and per-app daily limit warnings without continuous background polling or app blocking.
- **Profiles & DroidEngine (`NotiFlow` + DND):** Per-profile timer modes, goals, distraction packages, optional session-owned priority DND, custom colored task labels, and custom quick presets. Active sessions supply their temporary effective profile to NotiFlow while preserving protected/safety rules.

## Verification boundaries

FocusOS 2.0 adds no external libraries, accessibility services, telemetry, or persistent foreground services. Unit tests in `FocusTest.kt` and `FocusStatsTest.kt` cover legacy JSON compatibility, Pomodoro long-break/skip/reset invariants, Flow count-up + break budget + boot boundary checks, colored labels/presets codec resilience, DST day boundaries, empty/populated analytics, and DND ownership isolation. Physical handset checks require explicit owner installation approval.
