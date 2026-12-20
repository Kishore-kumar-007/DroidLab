# DroidLab privacy

DroidLab has no account, telemetry or cloud sync. Android backup is disabled. App settings, rules, notification history and pairing pins are stored on-device. Local storage is accessible under Android's application sandbox and is not an additional encrypted vault.

- **NotiFlow** requires Android notification access and an in-app capture switch. Exclusions, metadata-only settings and retention apply locally. Sensitive-text detection is heuristic. Automatic actions have a separate opt-in and protect critical notifications.
- **FocusOS** uses optional Usage Access and Do Not Disturb access for usage reporting and session policy. Notifications are optional for session alerts.
- **FileLab** reads user-selected documents through Android's storage picker and grants temporary access when the user opens or shares a file. FileLab stores view preferences and bookmarked folder URIs locally. Recent locations and clipboard selections stay in memory. Visible entries may request previews through their provider, which can be cloud-backed. Icons only disables thumbnails. APK and archive inspections can use temporary private cache files.
- **AudioScope** uses Bluetooth connection and scanning permissions for supported earbuds. Its foreground service keeps the chosen control session active.
- **ArchLink** uses network state, local sockets, multicast discovery and a foreground service for paired local transfers. Peer trust is pinned. File reception is opt-in. Notification forwarding is not implemented.
- **SystemLab** uses existing network permissions for owner-started diagnostics. Its default report omits IP, gateway and DNS addresses and never collects persistent phone identifiers.

Send privacy reports privately using the procedure in [SECURITY.md](SECURITY.md).
