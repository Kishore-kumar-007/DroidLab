# Milestone 0.1 — foundation
## Deliverables
1. Inspect local JDK, SDK, build tools, Git and existing directory; report missing prerequisites. Use an official Compose template or compatible verified build configuration. Preserve all existing files. Include Gradle wrapper and version catalog.
2. Installable app shell: dashboard, Automation and Settings navigation, six module detail routes, back handling, scrollable responsive layout and edge-to-edge insets.
3. Dark-first Material 3 palette: graphite #101418, surface #1B222B, teal #34D399; module accents blue, violet, green, amber, orange, cyan. Light/system themes supported. Accessible contrast, typography, touch targets and content descriptions. No decorative cyberpunk clutter.
4. Central module registry (stable ID, name, description, route, availability); module visibility toggles in Settings persisted via DataStore. Disabling hides dashboard shortcut; re-enable via Settings. No claim of running services.
5. Profile selector Normal, Exam, Coding, Sleep. Persist selection; show clearly that automation actions are not implemented. Automation screen explains future capability.
6. Module pages show description, planned features and explicit not-implemented state. No fake notifications, battery or connected devices. Optional real Android version/device model from standard APIs only.
7. About/version and privacy summary. No sensitive permission requests, services, network, third-party integrations or database in this milestone.
8. README with build/install commands and tooling versions; .gitignore for local.properties, build output, signing files and IDE caches. Never commit secrets.
## Verification
Run ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug (or separate commands if needed). Test registry IDs, profile defaults and module preference mapping. Verify dashboard navigation, back, visibility persistence and profile persistence on real device; only report device tests when actually executed. Check light/dark theme, rotation, small screen and accessibility. Report APK path and size. If SDK or network missing, report blocker and do not claim build passed.
## Out of scope
Actual notification capture, app blocking, KDE Connect, Bluetooth protocols, archive extraction, root/Shizuku, background jobs and custom launcher. No automatic system changes.


## Acceptance

The project owner reports installing v0.1.0-alpha on a physical Android phone and that it worked smoothly. This acceptance is user-reported. Individual test results were not supplied. The [progress log](PROGRESS.md) records the earlier build verification and subsequent NotiFlow update.
