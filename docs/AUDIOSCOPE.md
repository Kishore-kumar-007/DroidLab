# AudioScope 0.5.1-alpha

AudioScope controls supported paired earbuds from the DroidLab dashboard. Pair the realme Buds Air 7 in Android Bluetooth settings first. Close the QuickBuds control session on the phone or computer before connecting AudioScope. Android manages A2DP media routing separately from the manufacturer RFCOMM control link. Tap **Connect controls** to start a persistent control session. To end it, choose **Disconnect controls** in AudioScope or its ongoing notification.

## Upstream and architecture

The reference is QuickBuds v6.5.1, tag commit `3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08`. The upstream model catalog identifies realme Buds Air 7 as `064812` and realme Buds Air 7 Pro as the distinct `064C12`. QuickBuds lists controls for both. This milestone targets the Air 7. The owner previously confirmed Air 7 operation in QuickBuds on Android and Arch Linux, including the case battery. That confirmation applies to QuickBuds. [Pinned release](https://github.com/spizganed/QuickBuds/releases/tag/v6.5.1) · [Android model catalog](https://github.com/spizganed/QuickBuds/blob/3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08/app/src/main/assets/models.json) · [Upstream model verification](https://github.com/spizganed/QuickBuds/blob/3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08/docs/MODELS.md)

The feature adapts the Air 7 portion of the OPPO/realme protocol, including framing, product identification, the model capability table, and the Classic RFCOMM connection approach. The Android byte transport, command/state reconciliation and Compose screen stay in the AudioScope feature package. QuickBuds' Android build uses API 37 and bridges to its Rust protocol core. DroidLab uses its existing Kotlin, Compose, SDK and FileLab native configuration. [Upstream protocol](https://github.com/spizganed/QuickBuds/blob/3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08/docs/OPPO-PROTOCOL.md) · [Upstream Android connection manager](https://github.com/spizganed/QuickBuds/blob/3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08/app/src/main/kotlin/com/spizganed/quickbuds/bluetooth/BudsConnectionManager.kt)

## Connection lifecycle

An explicitly started, non-exported Android `connectedDevice` foreground service owns the control session. It survives app switches, navigation, eligible screen locks and Activity recreation. The service ends on explicit disconnect, Bluetooth loss of availability, permission loss or exhausted retries. Physical link loss gets two attempts with backoff. The app starts no session after a force-stop or process restart without a new user request. The ongoing notification is low importance and protected by NotiFlow's existing foreground-service rule. Android notification settings control whether its action appears in the drawer. [Android service types](https://developer.android.com/develop/background-work/services/fgs/service-types#connected-device)

## Device behavior and limitations

- Air 7 control uses an RFCOMM session with the paired device. A device can already be playing audio while AudioScope is disconnected. Unsupported devices can be listed using Android Bluetooth information. Manufacturer controls depend on the supported product ID and the corresponding protocol capabilities.
- RFCOMM reads and subscribed events are the primary battery source. Left, right and case have independent timestamps. A partial report preserves omitted values. Explicit unknown keeps a previous valid value marked stale. A reading ages into Last reading at two minutes and Stale at seven minutes. Closing the control link also marks readings stale.
- Android 12+ offers a short case-only BLE fallback with separate consent. A scan lasts up to 10 seconds and retries at most once per five minutes during the session. It accepts the already verified Air 7's exact paired address and supported advertisement formats. Manufacturer frames also require the Air 7 product ID. Randomized advertisements without a verifiable address and undecoded realme layouts are ignored. This is intentionally narrower than QuickBuds' fallback. Opening the case may still be necessary to obtain a fresh reading.
- The Air 7 upstream noise map uses Normal, Transparency and ANC, with Light, Medium, Deep and Smart ANC choices. The Air 7 catalog lists Nature Balance, Bass Boost, Clear Vocals and Clear Bass EQ presets. Its three-band dynamic sound feature is distinct from programmable custom EQ.
- AudioScope supports low-latency mode, spatial audio, dual-device connection, wear detection, wind reduction and voice enhancement when those switches appear in supported device responses. Double and triple taps are editable only when a compatible gesture assignment is reported. Setup reads settings and subscribes to status updates without applying presets.
- Changes require device evidence from a valid reply or subsequent update. An Android socket write alone gives no evidence that the device applied the setting. Hardware may reject a write when an earbud is out of the ear or when a device setting is unavailable.
- Find-earbuds playback is deferred because the upstream Air 7 protocol documents start and stop without a confirmed on-device cutoff. Custom EQ, firmware changes and hearing profile changes are outside this milestone.
- Profile-driven changes are deferred until AudioScope can reliably identify which changes a focus session owns and restore them without replacing later manual changes.

## Advanced Audio

The Air 7 model lists LHDC 5.0, AAC and SBC. **High-quality audio** is a device preference. AudioScope asks for confirmation before a change that may require renegotiation, sends the documented switch, and verifies device readback. The phone's active codec can differ from the supported list and the high-quality preference. AudioScope shows a current link codec only from a device codec read backed by a valid codec-list response and an Android A2DP connection. Android manages the negotiated codec, bitrate, sample rate and bit depth. Use the paired-device Bluetooth settings or Developer Options on a compatible phone for codec selection when Android exposes it. [QuickBuds audio protocol](https://github.com/spizganed/QuickBuds/blob/3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08/docs/OPPO-PROTOCOL.md#18-sound-and-device-settings)

## Bluetooth permissions

Pairing is managed by Android. Nearby devices access exposes paired-device names and allows AudioScope to open the control link on Android 12 and later. Android 10 and 11 provide paired-device access through the legacy Bluetooth permission. Grant is requested through Android when needed. The app retains its offline permission model. [Android Bluetooth permissions](https://developer.android.com/develop/connectivity/bluetooth/bt-permissions)

## Licensing

QuickBuds copyright © 2026 spizganed and its contributors. Its adapted source in AudioScope is GPL-3.0-or-later. The pinned source's full GPL version 3 text accompanies the build. See the third-party inventory for planned distribution obligations. [QuickBuds license](https://github.com/spizganed/QuickBuds/blob/3f8e25c1fc953fd3683fa88a00d6a5ba7d28bf08/LICENSE) · [DroidLab third-party inventory](THIRD_PARTY.md#audioscope-quickbuds-protocol-adaptation)

## Verification

On v0.5.0, the owner’s Air 7 connected to the debug build and reported left, right and case battery. On-device readback confirmed Noise cancellation, Clear bass EQ and gaming mode changes, then confirmed the original Normal, Natural and gaming-off settings were restored. The Android Nearby devices denial and owner grant both worked. Closing and reopening the case dropped the link and AudioScope recovered automatically. A fresh launch waited for an explicit connection. After reconnecting, the earbuds reported ANC and Natural EQ. The final readback confirmed Normal and Natural after restoring Normal again. Other controls remain code-level or upstream-verified. [Build and handset results](PROGRESS.md)

1. Pair the Air 7 through Android Bluetooth settings, disconnect QuickBuds' control session, then open AudioScope in the locally installed DroidLab build.
2. Deny Nearby devices first on a fresh permission state. Verify the permission explanation, then grant access using Android's permission prompt. If Android requires Settings for recovery, grant Nearby devices on DroidLab's app-permissions page and return to AudioScope.
3. Select the Air 7 and connect with the case open. Observe the control connection and the independent left, right and case battery levels. Note any component omitted by the earbuds. Put one or both buds in your ears for the noise-control checks.
4. Record the current noise mode and EQ. Change to another supported setting, observe the device's reported value, and restore the original setting. For another toggle, choose a reversible setting and restore it before ending the test.
5. Disconnect the earbuds at the Bluetooth device level or close the case and observe how AudioScope handles the lost session. Reconnect the earbuds and check that the control session recovers and reads the real settings again. Relaunch DroidLab and verify the existing modules still open.

For v0.5.1, the owner confirmed audible playback through app switches and lock/unlock. Handset diagnostics recorded ten app-switch cycles and over five minutes on Home with A2DP playing over AAC and a single open control socket. Disconnecting controls left A2DP playing. With the empty case closed, the previous case value stayed visible as stale. BLE-sourced case readings and LHDC negotiation remain pending. [Verification record](PROGRESS.md)
