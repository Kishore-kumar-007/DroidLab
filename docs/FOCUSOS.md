# FocusOS 0.3.0-alpha

FocusOS provides an offline timer, local session history, profile settings and an observed app-usage view. It uses the existing Compose shell and Foundation profile preference.

## Sessions and profile behavior

Choose a preset or custom focus duration and optionally give the session a label. Profile settings can divide the focus goal into Pomodoro work periods separated by breaks. A single active session persists in its own DataStore. Same-boot recovery uses Android elapsed realtime, so wall-clock changes and process suspension do not advance or reset the timer incorrectly. Pausing saves an elapsed checkpoint. A boot-count change interrupts the session and credits its last saved checkpoint, since time before shutdown cannot always be recovered. History retains the last 1,000 sessions and the screen shows the most recent 100. Finishing early records a completed session with actual work time. Canceling records an interrupted session. History totals group credited work by the local day on which the session ended.

An active session temporarily supplies its selected profile while the Foundation preference matches the previously selected profile. A changed Foundation selection takes precedence. Ending removes the override without writing back to the Foundation preference. Normal, Exam, Coding and Sleep have independent FocusOS settings. Rule scopes are configured in NotiFlow. An empty scope is global and the existing protection, Allow precedence and automatic shade-action switch still apply.

An inexact elapsed-realtime alarm reconciles completion in the background. Android may delay delivery. Android 13 and later require optional notification permission for completion alerts. In-app history records completion independently of that permission.

## Usage, limits and DND

Grant Usage Access through Android Settings. FocusOS reads Android foreground events on demand. It unions overlapping activities within each package, clips those intervals to local day boundaries and shows daily totals for the seven-day view. The result is approximate application foreground activity. Missing events, screen transitions and overlap between different apps can affect totals. Application labels and icons depend on package visibility. Detailed usage events are held in memory for the query.

Usage limits warn when refreshed records meet the configured limits. Limits neither run continuously in the background nor enforce app blocking. Distraction apps are highlighted in the usage list. Profile goal and usage-limit progress are based on observed usage.

Optional DND requires Android notification policy access. A focused session can add a session-specific priority rule using the device priority policy. It removes only its own rule at the session end and leaves Android’s manual filter and other rules intact. When Android revokes policy access before cleanup, FocusOS retains its ownership marker until access is restored. Existing device and policy restrictions still apply.

## Technical boundaries and verification

FocusOS adds no library dependencies. It uses DataStore for session, history and profile preferences, an inexact AlarmManager broadcast for expiration and a boot broadcast to reconcile a persisted session. No persistent foreground service or Internet permission is required. The NotiFlow Room migration adds one rule-scope column with an empty default and leaves notification rows in place.

Tests cover elapsed anchors, pause and resume, reboot recovery, profile precedence, global and scoped rule eligibility, app-overlap aggregation, local day boundaries and launch fallback decisions. The progress log records handset checks and any manual coverage still required. The Quick Settings tile and per-session distraction breakdown are deferred.

The Focus and History screens show progress toward the configured daily focus goal. The Usage screen shows the separate observed app-usage goal. Unit tests also check session-history finalization and select only the exact session-owned DND condition for cleanup. Android policy behavior, actual usage measurement after a grant and delayed background delivery still need permission-dependent handset checks.
