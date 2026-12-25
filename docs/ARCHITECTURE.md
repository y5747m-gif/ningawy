# FARES BLUR — Architecture

## 1. Principles

1. **No lying layers.** Each subsystem exposes an explicit `LayerStatus` (`HEALTHY`, `DEGRADED`, `STOPPED`) and a human-readable reason. The dashboard renders that state directly; there is no "green light" constant anywhere in the codebase.
2. **Pure logic is separated from Android.** DNS codec, domain matching, text classification, sampling policy, threshold decisions and blur mapping are plain Kotlin and unit-tested on the JVM. Android-specific code is a thin shell around them.
3. **Single owner per resource.** One overlay view, one MediaProjection session, one VPN tunnel, one inference mutex. Nothing is created per frame.
4. **Fail visible, fail safe.** A crashed worker, a revoked consent or an unusable model produces a *degraded* state plus an event — never a silent pass-through to "safe".

## 2. Runtime object graph (`AppContainer`)

| Component | Lifetime | Notes |
|---|---|---|
| `FaresDatabase` | process | Room; two tables (`protection_events`, `blocked_domains`) |
| `SettingsRepository` | process | DataStore, single JSON blob → atomic writes, trivial migration |
| `SecureConfigStore` | process | Keystore AES-256-GCM, StrongBox when available |
| `FaresVisionAi` | process | Owns the active `VisionClassifier`; swaps engines live |
| `BlurOverlayManager` | process | Owns the single `ProtectiveOverlayView` + WindowManager attachment |
| `ScreenScreeningPipeline` | process | Consumes frames, decides, drives overlay + history |
| `ProtectionManager` | process | Aggregates state, starts/stops services, performs safe recovery |
| `BlocklistRepository` | process | Holds the immutable `DomainMatcher` snapshot for the DNS thread |

## 3. Frame pipeline (image + video)

```
MediaProjection ─► VirtualDisplay(≤720px long edge) ─► ImageReader(2 buffers)
      │                                                    │ acquireLatestImage + close
      ▼                                                    ▼
ScreenFrameSource ── Frame(bitmap) ──► ScreenScreeningPipeline.offer()
                                             │
                        ┌────────────────────┴─────────────────────┐
                        │ 1. protection enabled? app excluded?     │
                        │ 2. never screen our own package          │
                        │ 3. 64-bit average-hash dedupe (≤3 bits)  │
                        │ 4. SamplingPlan (battery/thermal/RAM)    │
                        │ 5. FaresVisionAi.classify (mutex)        │
                        │ 6. ProtectionDecision.shouldProtect      │
                        └────────────────────┬─────────────────────┘
                                             ▼
                     BlurOverlayManager.show(blurred snapshot) / hide()
                                             ▼
                          HistoryRepository.record(metadata only)
```

Backpressure: a frame that arrives while inference is running is **dropped**, not queued (`droppedWhileBusy` counter). Static screens are skipped entirely by the signature dedupe (`duplicatesSkipped`). Blur is **latched** for `protectiveHoldMillis` so a short gap between samples can never expose content that was already detected.

## 4. DNS-only VPN

```
app ──DNS query──► 10.111.222.1:53 (route /32 inside tun) ──► FaresVpnService
                                                                 │
        blocked ──► A: 0.0.0.0 (TTL 30) / other: NXDOMAIN ───────┤
        SafeSearch host ──► A: provider safe edge ───────────────┤
        otherwise ──► protected DatagramSocket ──► device resolver
                                                                 ▼
                                            response written back into tun
```

* Only the virtual resolver address is routed into the tunnel; no other traffic is taken over, so there is no traffic shaping, no proxying and no interception of content.
* `/32` route + `protect(socket)` guarantees no DNS loop.
* The DNS codec (`DnsMessage`) rejects compressed question names instead of guessing; it never emits malformed replies.
* Blocked lookups are recorded as `WEBSITE / BLOCKED` events (domain + rule hit count only).

## 5. Accessibility layer

`FaresAccessibilityService` reports `TYPE_WINDOW_STATE_CHANGED` foreground packages to `ForegroundAppTracker` and, at most once per 1.2 s, walks the accessibility tree (≤80 nodes, ≤4 levels, ≤2000 chars) to feed `ExplicitTextClassifier`. A strong match raises the protective overlay for 8 s and records a `TEXT` event with match count and score — never the text itself.

## 6. Lifecycle & recovery

| Trigger | Behaviour |
|---|---|
| User enables protection | foreground host starts; VPN starts if consent is valid; capture must be re-authorised by the user (OS rule) |
| Reboot / app update | `BootReceiver` restores the host and the DNS tunnel when the user had protection on; capture is reported as needing consent |
| Consent revoked | `MediaProjection.Callback.onStop` / `onRevoke` → layer becomes `DEGRADED`, alert notification, event recorded |
| Health tick (30 s) | `ProtectionManager.refresh()` + `recoverIfPossible()` restart only what Android allows |
| Maintenance worker (6 h, battery ≥ low) | prune history, rebuild matcher, refresh health, safe recovery |
| Blocklist worker (24 h, unmetered) | download the user's list **only** if auto-update is on and a URL is set |

## 7. Threading

| Work | Dispatcher |
|---|---|
| Frame conversion | capture `HandlerThread` |
| Inference | `Dispatchers.Default` behind a `Mutex` |
| Room / DataStore / network | `Dispatchers.IO` |
| Overlay attachment, animations | `Dispatchers.Main` |
| DNS handling | 3-thread pool + reader thread per tunnel |

## 8. Why a single `FaresViewModel`

The protection stack is a single state machine: enable/disable, capability state, engine status, layer health and stats must never disagree across screens. One view model consumes the repositories and exposes narrow state slices; screens keep only their own transient UI state. This avoids the classic multi-view-model drift where the dashboard shows "active" while Settings believes otherwise.

## 9. Extension points

* **New vision backend** — implement `VisionClassifier`, register it in `FaresVisionAi.rebuildEngine()`.
* **New protected app** — add a `SupportedApp` entry to `SocialAppRegistry` (honest compatibility + limitation required).
* **New blocklist format** — extend `BlocklistRepository.parseListLine`.
* **New locale** — implement `FaresStrings`; the compiler then forces every string to be translated.
