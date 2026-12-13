# ArchLink v0.6.0-alpha

ArchLink is a development module for KDE Connect on a private local network. Open **ArchLink** to start discovery and see **Paired devices** and **Available devices**. Tap an available device to request pairing, then compare the verification codes. Use **Refresh devices** to retry discovery. **Settings → Advanced connection settings** offers optional numeric IPv4 entry. **Stop ArchLink** is available from Settings and the service notification.

## Trust and lifecycle

ArchLink follows KDE Connect LAN protocol version 8. Discovery and the first TCP identity convey routing information. Mutual TLS proves possession of each certificate key. The secure identity must match the pre-TLS device identifier, protocol version and certificate subject. An unknown, valid self-signed peer remains restricted to pairing; the app requires the owner to compare and enter the desktop's short verification code before saving trust. Paired devices are checked against the saved exact certificate SHA-256 pin. A changed certificate requires removing the old trust before pairing again.

The Android KeyStore holds the phone's private key. The corrected TLS credential permits the prehashed ECDSA signing required by Android's TLS provider. It uses a new alias because the previous key's digest authorization cannot be amended. DataStore holds trusted certificate fingerprints. The user-started `connectedDevice` foreground service owns the transport independently of the Compose screen. It restarts listeners when the local network changes, uses bounded discovery attempts, and releases sockets on explicit stop. After process death, open ArchLink again to start discovery. Within the current process, an explicit stop prevents automatic restart when returning to the screen. Refresh starts a stopped service. Stopping the service preserves the trust records. Unpairing removes the local pin and informs the remote peer when reachable.

## Permissions and capabilities

Android's `INTERNET` permission enables local sockets. ArchLink restricts endpoints to site-local or link-local IPv4 peers on the selected Wi-Fi or Ethernet subnet. Discovery uses UDP broadcasts and KDE Connect DNS-SD hints on `_kdeconnect._udp`. `CHANGE_WIFI_MULTICAST_STATE` lets the app hold a multicast lock during the bounded discovery window. DNS-SD results still go through the local subnet filter and mutual TLS. The app uses no cloud discovery. `ACCESS_NETWORK_STATE` supports network availability checks and `CHANGE_NETWORK_STATE` qualifies the local-network foreground service for Android's connected-device service type. ArchLink does not change the owner's network or desktop configuration. Android notification settings control whether the ongoing service notification appears in the drawer.

The foundation includes LAN discovery, manual address discovery, pairing, remembered trust, paired reachability and unpairing. The supported plugin code handles ping, desktop battery reports when available and MPRIS media sessions. Controls depend on paired state and the desktop's reported capabilities. File transfer, NotiFlow synchronization, input devices, clipboard, commands, and system telemetry are outside this initial checkpoint.

## Upstream and licensing

- Android KDE Connect v1.37.6, commit `bd357fe922c3a8578d7277369a4b682ed5e3280b`. Reference implementation for LAN, packets and pairing. ArchLink's packet and pairing adaptations select the upstream GPL-3.0-only option. [Android source](https://github.com/KDE/kdeconnect-android/tree/bd357fe922c3a8578d7277369a4b682ed5e3280b)
- Desktop KDE Connect 26.08.3, commit `69ecd8e5cb07b37d49d696419049f3962d918057`. Interoperability reference for the installed LAN backend and plugins. [Desktop source](https://github.com/KDE/kdeconnect-kde/tree/69ecd8e5cb07b37d49d696419049f3962d918057)
- The packet validator uses Gson 2.10.1 (Apache-2.0). DroidLab's original code remains GPL-3.0-or-later. Distribution of a combined ArchLink build must satisfy the GPLv3 terms selected for the adapted KDE code. [Third-party inventory](THIRD_PARTY.md) · [Project license](../LICENSE)

## Verification

The physical handset and KDE Connect 26.08.3 desktop exchanged LAN discovery and TCP identities over the handset hotspot. The original build failed with `SSLHandshakeException` and a native ECDSA signing error. An otherwise unchanged transport completed mutual TLS and accepted the encrypted identity after authorizing prehashed ECDSA signing. This confirms the cause of the original handshake failure. With the final build, opening ArchLink discovered the real desktop on the handset hotspot without a manually entered address. Both pairing directions completed, trust survived relaunch, and a desktop ping appeared on the phone. Android Play and Pause changed the state of a synthetic MPRIS player running on the desktop. Explicit stop, re-enable and unpair were verified without a DroidLab process restart. AudioScope and A2DP playback remained active across explicit ArchLink stop. Physical network loss, ordinary shared Wi-Fi and isolated DNS-SD-only discovery remain open checks. See [PROGRESS.md](PROGRESS.md) for build and handset results and [HANDOFF.md](HANDOFF.md) for the current branch and next tests.

## v0.6.1-alpha integration stage

Open a paired device to send text or an HTTP(S) URL, read the latest text sent by that desktop, or control a reported MPRIS session. Android's Share menu accepts plain text via **Share with ArchLink** and requires a destination tap. Incoming text and URLs are shown in memory for the connected peer. Incoming links never open automatically on Android. File payloads are rejected at this stage. KDE Connect uses the same capability string for text and files, so its desktop UI can still offer to send a file.

**Settings → Device display name** changes the advertised label without changing the Keystore identity or pairing pins. The default uses Android's device name when present. The original KDE Connect Android package was present with its own service. The desktop had a separate remembered phone record and a reachable DroidLab record. Pair and verify DroidLab independently, then unpair or disable the original client yourself if desired after feature parity is verified.

The pinned Android subsystem uses annotated plugins, a plugin factory, per-device lifecycle and capability negotiation. Share file jobs depend on the upstream device link's separate TLS payload channels, URI grants and persistent receive jobs. The current port retains verified ArchLink identity and transport and adapts the plugin packet and lifecycle boundaries in stages. The share text and URL packet logic comes from the pinned `SharePlugin.kt`. MPRIS seek uses the pinned `MprisPlugin.kt` fields and millisecond units. No Kotlin, SDK or dependency upgrade is required for this stage.

### Pinned Android plugin inventory

“Pending” below means missing or awaiting hardware verification. Features without a working implementation have no DroidLab control or advertised dedicated capability.

| Upstream plugin | ArchLink status |
| --- | --- |
| `ping` | Implemented. Desktop-to-handset ping verified on the ArchLink connection checkpoint. |
| `battery` | Partial. Desktop readings can be displayed when supplied. Phone reporting and physical battery verification are pending. |
| `mpris` | Partial. Play and Pause verified on the connection checkpoint. Seek and volume verified on the v0.6.1 stage against a synthetic desktop player. Previous and next require physical verification. |
| `share` | Partial. Desktop-to-handset text and HTTP(S) URLs verified. Android plain-text Share target registered and opened with a synthetic payload. Bidirectional files, batching and cancellation require authenticated payload channels and authorized storage. |
| `clipboard` | Pending. Needs explicit foreground exchange and Android clipboard restrictions. |
| `mousepad`, `remotekeyboard` | Pending. Needs upstream input packet and UI adaptation. |
| `presenter` | Pending. Needs a scoped presentation control screen and desktop verification. |
| `notifications`, `receivenotifications` | Pending. Needs NotiFlow policy, loop prevention and consent for each peer. |
| `runcommand` | Pending. Needs the desktop's approved command list and explicit execution controls. |
| `findmyphone`, `findremotedevice` | Pending. Needs device opt-in and audible-action controls. |
| `sftp` | Pending. Requires constrained filesystem grants, compatible SFTP server lifecycle and licensing review. |
| `sms`, `telephony`, `contacts` | Pending. Requires individual opt-in and applicable Android platform permissions. |
| `mousereceiver`, `inputdevicesreceiver`, `remotekeyboardime`, `digitizer` | Pending. Requires Android input architecture, with separate consent for any accessibility service or input method. |
| `mprisreceiver`, `systemvolume` | Pending. Requires phone media or desktop system-volume integration and dedicated verification. |
| `connectivityreport` | Pending. Requires scoped connectivity reporting and privacy review. |

Verification details for this stage are recorded in [PROGRESS.md](PROGRESS.md).

## v0.6.2-alpha stabilization

**Desktop output** is separate from MPRIS player volume. ArchLink requests the KDE Connect System Volume sink list after connecting, uses the desktop's reported default output, and applies subsequent volume, mute, and default-sink updates. System volume controls use the maximum reported by the selected sink. The desktop's actual audio routing remains under KDE Plasma and PipeWire.

**Send files** opens Android's document picker from the paired-device dashboard. ArchLink also accepts file selections from Android's Share menu, including multiple files. In **Settings → Advanced connection settings**, enable **Receive paired files in Downloads/DroidLab** to persist consent for the app-scoped Downloads destination. Android MediaStore assigns collision-free on-disk names. Pending entries are published after a complete copy and deleted on a transfer error or in-app cancellation. A received-file notification requires Android notification consent. The dashboard also offers an Open file action.

The main pinned KDE Connect session carries file names, byte counts and negotiated ports. Separate TLS 1.2 payload connections bind to the selected LAN and require the same certificate as the paired control peer. The sender listens and the receiver connects. Streaming copies check the announced byte count, refuse unsafe filenames, and limit individual files to 4 GiB. A single share can select up to 32 files. Transfers do not modify private app storage on the other device.

The handset and KDE Connect 26.08.3 passed SHA-256 checks in both directions, including batches, duplicate names, an empty file, a Unicode filename and 100 MiB reception. The system Share menu produced a matching desktop file. EasyEffects and the built-in speaker each passed volume up, down, slider and mute; the original default output was restored. See the [verification log](PROGRESS.md) for stability checks and remaining limits.
