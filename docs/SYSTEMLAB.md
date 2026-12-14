# SystemLab

SystemLab has four sections inside the existing module route. It adds no permissions, dependencies, background service or network traffic of its own. Network actions run only when the user chooses DNS lookup, TCP connect or ICMP ping.

| Section | Data and scope |
| --- | --- |
| Device | Android Build fields, SDK, patch, kernel release, ABI list, processors available to the app, display mode, logical density and sensor and feature inventory. OpenGL ES renderer is measured with a disposable EGL context. Readable CPU frequency policies are sampled in kHz and displayed in MHz. |
| Monitor | Android available and total RAM; estimated used RAM is their difference. Internal and additional mounted app-accessible volumes use StatFs. Android supplies charge state, percentage, temperature, voltage and signed current. Power is estimated into the battery only when Android reports charging and valid positive current and voltage. Android thermal status is a severity level. TrafficStats reports cumulative device totals, and upload/download rates use the difference between adjacent samples. |
| Network | Android's currently active transport, metered and validation state, LinkProperties, and readable interface addresses. Wi-Fi RSSI, frequency and negotiated link rate are shown when Android exposes them. DNS and TCP use Android's active Network. The IPv4 subnet calculator is offline. |
| Security & Diagnostics | Security patch, secure-lock setting, package visibility-limited permission review, live sensor testing, and a previewable local report. The same grant flags are used by APK Lens and SystemLab. |

## Network checks

DNS uses Android DnsResolver with cancellation and a five-second limit. A numeric address is recognized locally. TCP connects only to the supplied port and first resolved address, with a one- to five-second connect timeout. ICMP runs the Android ping executable directly with a validated numeric address and no shell, with a count of one to five and bounded process lifetime. ICMP uses the kernel's routing and may be unavailable on some builds. A no-reply result is not proof that a destination is offline. TCP connection time is labeled separately.

The network view exposes interfaces permitted by Android, including readable interfaces outside the active Internet network. Some hotspot interfaces, Wi-Fi metrics and routes can be hidden by platform policy. There is no subnet sweep or automatic probe. For a scoped IPv6 link-local address, use another reachable address for a diagnostic.

## Lifecycle and privacy

Monitor samples every two seconds while its section and activity are resumed. Counter baselines reset when sampling restarts or a counter becomes invalid. Network snapshots refresh every three seconds while visible, without sending a probe. The selected sensor listener unregisters on pause, section exit or Stop sensor. Its values are Android sensor outputs. Leaving the activity cancels an active check.

The report always omits serial, IMEI, advertising ID, SSID, BSSID, MAC address, app inventory and sensor samples. IP addresses, gateways and DNS addresses appear only when explicitly selected. The report is generated locally and copied or sent through Android Share only on request. Package visibility and grants follow Android, and permission information is descriptive.

SystemLab does not estimate system-wide CPU/GPU load, per-component temperatures or battery degradation from inaccessible or ambiguous data. Android can withhold frequency, sensor, radio and battery properties. Unsupported sensor selection and unavailable readings are shown separately. Additional storage uses mounted app-accessible paths and requires no broad storage permission.

See [verification and handoff](PROGRESS.md) for the results from the physical test handset.

API references for the units and measurement scope are available from Android. [BatteryManager](https://developer.android.com/reference/android/os/BatteryManager) · [TrafficStats](https://developer.android.com/reference/android/net/TrafficStats)
