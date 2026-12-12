# ArchLink v0.6.0-alpha

ArchLink is a development module for KDE Connect on a private local network. Open **ArchLink** and choose **Start local connection** while the phone and desktop are on the same eligible IPv4 subnet. Refresh KDE Connect on the desktop, use **Discover devices**, or enter the desktop's numeric local IPv4 address. To end the service, choose **Stop ArchLink** in the module or its notification.

## Trust and lifecycle

ArchLink follows KDE Connect LAN protocol version 8. Discovery and the first TCP identity convey routing information. Mutual TLS proves possession of each certificate key. The secure identity must match the pre-TLS device identifier, protocol version and certificate subject. An unknown, valid self-signed peer remains restricted to pairing; the app requires the owner to compare and enter the desktop's short verification code before saving trust. Paired devices are checked against the saved exact certificate SHA-256 pin. A changed certificate requires removing the old trust before pairing again.

The Android KeyStore holds the phone's private key. DataStore holds trusted certificate fingerprints. The user-started `connectedDevice` foreground service owns the transport independently of the Compose screen. It restarts listeners when the local network changes, uses bounded discovery attempts, and releases sockets on explicit stop. Start the service explicitly after process death. Stopping the service preserves the trust records. Unpairing removes the local pin and informs the remote peer when reachable.

## Permissions and capabilities

Android's `INTERNET` permission enables local sockets. ArchLink restricts endpoints to site-local or link-local IPv4 peers on the selected Wi-Fi or Ethernet subnet. It does not resolve remote hostnames or use cloud discovery. `ACCESS_NETWORK_STATE` supports network availability checks and `CHANGE_NETWORK_STATE` qualifies the local-network foreground service for Android's connected-device service type. ArchLink does not change the owner's network or desktop configuration. Android notification settings control whether the ongoing service notification appears in the drawer.

The foundation includes LAN discovery, manual address discovery, pairing, remembered trust, paired reachability and unpairing. The supported plugin code handles ping, desktop battery reports when available and MPRIS media sessions. Controls depend on paired state and the desktop's reported capabilities. File transfer, NotiFlow synchronization, input devices, clipboard, commands, and system telemetry are outside this initial checkpoint.

## Upstream and licensing

- Android KDE Connect v1.37.6, commit `bd357fe922c3a8578d7277369a4b682ed5e3280b`. Reference implementation for LAN, packets and pairing. ArchLink's packet and pairing adaptations select the upstream GPL-3.0-only option. [Android source](https://github.com/KDE/kdeconnect-android/tree/bd357fe922c3a8578d7277369a4b682ed5e3280b)
- Desktop KDE Connect 26.08.3, commit `69ecd8e5cb07b37d49d696419049f3962d918057`. Interoperability reference for the installed LAN backend and plugins. [Desktop source](https://github.com/KDE/kdeconnect-kde/tree/69ecd8e5cb07b37d49d696419049f3962d918057)
- The packet validator uses Gson 2.10.1 (Apache-2.0). DroidLab's original code remains GPL-3.0-or-later. Distribution of a combined ArchLink build must satisfy the GPLv3 terms selected for the adapted KDE code. [Third-party inventory](THIRD_PARTY.md) · [Project license](../LICENSE)

## Verification

The physical handset and KDE Connect 26.08.3 desktop exchanged LAN discovery and TCP identities over the handset hotspot. Mutual TLS failed before pairing. Pairing, trust persistence, connected-session lifecycle and desktop media commands remain unverified on hardware. See [PROGRESS.md](PROGRESS.md) for build and handset results and [HANDOFF.md](HANDOFF.md) for the current branch and next tests.
