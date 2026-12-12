# Architecture

DroidLab is a single Android application module with feature packages under `app/src/main/java/com/nammagamingtamil/droidlab/`.

| Area | Responsibility |
| --- | --- |
| `app/` | Application dependency wiring, Activity host and Foundation view model |
| `core/` | Module registry, navigation, design system and Foundation preferences |
| `feature/notiflow/` | System listener, capture and rule evaluation, history and inbox |
| `feature/focusos/` | Sessions, history, usage queries, profile overrides and optional DND |
| `feature/archlink/` | User-started LAN service, KDE Connect v8 packet and TLS trust handling, and paired capabilities |
| `feature/home/` and other feature packages | Dashboard, settings, automation screen and planned module pages |

UI events update stores and repositories. Observable state flows back to Compose through Flow or lifecycle-bound state holders. The notification listener serializes mutations, persists records before attempting shade actions, and uses Android callbacks to confirm outcomes. Pending intents live in memory for the active notification only.

Foundation, NotiFlow and FocusOS use separate DataStore files. Room stores NotiFlow data. Version 1 and 2 schemas are checked in, and the explicit 1→2 migration adds global-by-default profile scopes without discarding history. FocusOS provides an effective profile for new rule evaluation and uses an elapsed-realtime timer with persisted checkpoints. A session may own a priority DND rule and removes it on session end.

ArchLink uses Android’s Internet permission for local peer sockets. Other modules retain their existing privacy boundaries. Android-managed access and purpose are documented in the [README](../README.md). See [NotiFlow](NOTIFLOW.md) and [FocusOS](FOCUSOS.md) for lifecycle and platform limitations.
