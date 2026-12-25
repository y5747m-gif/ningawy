# FARES BLUR — Limitations (the honest list)

FARES BLUR is built on **public Android APIs and explicit user consent**. Everything below is either an Android platform rule or a property of the target app; none of it is a bug that a future release will "fix" by bypassing the OS.

## A. Platform limits

| # | Limitation | Consequence in the app | Why |
|---|---|---|---|
| A1 | MediaProjection consent is per session | Capture layer stops after reboot, long idle, or app kill and reports `DEGRADED`; the user is asked again | Android 14+ forbids reusing a projection token; a stored token cannot start a session |
| A2 | Detection happens after composition | A fraction of a second of a frame can be visible before the overlay appears | Frames only exist once the display server composites them |
| A3 | Screen recording of secure surfaces is impossible | `FLAG_SECURE` apps are reported `CAPTURE_BLOCKED` | `MediaProjection` cannot capture secure windows; only root/kernel-level tools could |
| A4 | Reading the screen mirrors the whole display | Our own UI is excluded by package, and the app's own window is `FLAG_SECURE` | Avoid recursive capture and self-exposure |
| A5 | Overlay permission can be revoked at any time | Overlay layer goes `STOPPED`; detection keeps running but cannot hide content | `SYSTEM_ALERT_WINDOW` is user-controlled |
| A6 | VPN consent is per enable | DNS tunnel reports `needsVpnConsent`; boot restore only works if consent is still valid | `VpnService.prepare()` must be user-confirmed |
| A7 | `dataSync` foreground services are time-limited on Android 15 | Screen-screening host may need a restart; DNS + accessibility layers keep running | OS background policy |
| A8 | Aggressive OEM battery managers kill background services | `BATTERY_UNRESTRICTED` is offered; the health tick reports gaps | Vendor-specific behaviour |
| A9 | Accessibility cannot modify another app's content | Text hits raise the protective overlay for a few seconds; they cannot rewrite the text | `AccessibilityService` is read-only for foreign windows |
| A10 | Android does not expose a per-region blur API for foreign apps | Full-screen protective layer; "region blur" is only offered as a snapshot-based overlay | No such public API exists |

## B. DNS filtering limits

| # | Limitation | Consequence | Why |
|---|---|---|---|
| B1 | DNS filters domains, not pages | Sub-pages of an allowed domain are not filtered | HTTPS hides the path |
| B2 | Browser DoH bypasses it | Firefox/Edge/Chrome secure DNS must be disabled manually; stated in the UI | Encrypted DNS inside the browser never reaches our resolver |
| B3 | Private DNS / a second VPN bypasses it | Reported as `DEGRADED` when the tunnel is not the active VPN | System-level DNS and single-VPN rules |
| B4 | Proxies and CGNAT relays bypass it | Same | Traffic never resolves the real host |
| B5 | SafeSearch forcing needs provider safe edges | Only Google, YouTube and Bing are enforceable; DuckDuckGo/Yandex are listed as unsupported | They publish no distinct safe IP |
| B6 | IPv6-only networks | The tunnel only advertises an IPv4 resolver; on IPv6-only carriers DNS may bypass the filter — reported as `DEGRADED` | The DNS handler is IPv4/UDP by design (documented, not hidden) |
| B7 | Seed list is curated, not exhaustive | ~130 high-traffic adult domains ship; real coverage needs a maintained list (Website Protection → remote list) | Shipping a giant list would bloat the APK and rot quickly |

## C. Vision engine limits

| # | Limitation | Consequence | Mitigation |
|---|---|---|---|
| C1 | No model bundled by default | Engine reports `Built-in heuristic` | Import a TFLite model (AI settings) or bake one in at build time |
| C2 | Heuristic classifier over-flags | Beaches, portraits, skin-toned artwork may be blurred | Sensitivity presets, uncertainty path, model import |
| C3 | Heuristic classifier under-detects | Heavy colour grading, dark or low-contrast frames | Confidence is reported low → uncertain behaviour applies |
| C4 | Model quality is the user's responsibility | An imported model may be weak or mis-labelled | The app validates the file and shows the label map |
| C5 | Sampling, not per-frame analysis | Fast scene changes can be missed between samples | Blur stays latched; interval adapts to hardware |

## D. Application-specific limits (see in-app registry)

* Snapchat, Netflix and other DRM/secure UI apps: `CAPTURE_BLOCKED`.
* WhatsApp view-once, Telegram secret chats, Instagram disappearing media: secure surfaces inside otherwise capturable apps.
* Opera routes traffic through its own proxy → DNS filtering sees nothing.
* TikTok's hardware-composited video may arrive as a black frame on some GPUs.

## E. What FARES BLUR deliberately does not do

* No root, no Xposed/LSPosed, no shell commands, no hidden API reflection.
* No injection into other apps, no accessibility-based tapping of other apps' buttons.
* No upload of frames, no remote inference, no third-party analytics or ads.
* No cloud sync, no accounts, no telemetry.
* No fake "protected" state anywhere: if a layer is down, the UI says it is down.
