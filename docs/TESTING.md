# FARES BLUR — Testing

Two layers: **automated JVM tests** (every push) and a **manual device matrix** (needed because the interesting behaviour lives in Android services).

## 1. Automated (CI)

`.github/workflows/android.yml` runs on every push:

```
gradle :app:testDebugUnitTest     # 37 unit tests, JVM, no emulator
gradle :app:assembleDebug         # installable APK
gradle :app:assembleRelease :app:bundleRelease   # R8-minified APK + AAB
```

Covered logic:

| Test file | Covers |
|---|---|
| `DnsMessageTest` | query parsing, truncated packets, compressed-name rejection, A/NXDOMAIN/SERVFAIL replies, header flags |
| `DomainMatcherTest` | exact/subdomain matching, lookalike rejection, wildcard & dot rules, IDN → punycode, scheme stripping, empty matcher |
| `ExplicitTextClassifierTest` | Arabic diacritics/tatweel obfuscation, safety-context dampening, negation, blank input, idempotent normalisation |
| `FrameSamplingPolicyTest` | RAM class, thermal thresholds, emergency pause, battery rules, interval bounds, screen-off |
| `DecisionTest` | threshold decisions, uncertain path, blur mapping monotonicity, SafeSearch matching, blocklist line parsing |

Add a test for every new pure function. Android-dependent code is exercised by the manual matrix below.

## 2. Manual device matrix

Use **synthetic, non-explicit test material only** (e.g. a solid skin-tone rectangle in a test image you create). Never use real adult material for testing.

| # | Scenario | Steps | Expected |
|---|---|---|---|
| 1 | Fresh install | launch → onboarding → permission wizard | every capability row shows the real state; no fake "granted" |
| 2 | Overlay permission | grant, return | row flips to granted within 1.5 s; dashboard overlay layer `HEALTHY` |
| 3 | Capture consent | enable protection → grant capture | capture layer `HEALTHY`; notification appears |
| 4 | Capture revocation | Settings → app → revoke screen capture (or reboot) | capture `DEGRADED` + alert notification + `SYSTEM/DEGRADED` event |
| 5 | VPN consent | enable website filter → approve VPN | tunnel running; blocked domain test resolves to 0.0.0.0 |
| 6 | VPN revoke | System UI VPN toggle off | tunnel stops, `needsVpnConsent`/`DEGRADED` shown |
| 7 | Blocked domain | open a seed-list domain in Chrome | page fails to load; `WEBSITE/BLOCKED` event counted |
| 8 | SafeSearch | open `google.com` with SafeSearch on | resolves to 216.239.38.120; explicit-safe results on |
| 9 | Custom domain | add `example.org`, open it | blocked; entry appears under *Your domains*; survives restart |
| 10 | Per-app pause | pause Chrome in the Apps grid | no capture events while Chrome is foreground |
| 11 | FLAG_SECURE app | open Snapchat/Netflix | registry shows `CAPTURE_BLOCKED`; no false "protected" claim |
| 12 | Image blur | show synthetic test image in a capturable app | overlay appears; history `IMAGE/BLURRED`; **no image stored** |
| 13 | Video latch | play a synthetic clip that ends | blur stays for the hold window, then disappears |
| 14 | Static screen dedupe | leave a feed idle 60 s | `duplicatesSkipped` grows; battery impact stays low |
| 15 | Low battery | set battery <5%, unplug | sampling pauses; dashboard still healthy otherwise |
| 16 | Thermal | run under load (`stress-ng` on a test device) | interval increases; no crash |
| 17 | Reboot | reboot with protection on | host + DNS tunnel restored; capture asks for consent |
| 18 | Battery optimisation | enable OEM restriction, wait | health tick reports the gap |
| 19 | Self-test | Settings → Run self-test | every line reflects live state; 0 passed when nothing granted |
| 20 | Erase data | Privacy Center → erase | history + model cleared; settings preserved |
| 21 | Language switch | العربية → English | full RTL↔LTR flip, no clipped strings, no missing translations |
| 22 | Model import | AI settings → import a valid `.tflite` | engine flips to `TFLite model`, inference counters continue |
| 23 | Invalid model | import a random file | honest "Import failed"; engine stays on heuristic |
| 24 | Notification denied | deny POST_NOTIFICATIONS | protection runs; capability row shows denied |

## 3. Regression checklist for releases

1. `./gradlew :app:testDebugUnitTest` green.
2. `aapt2 dump badging` shows `package: com.faresblur.app`, `sdkVersion 26`, `targetSdkVersion 35`.
3. Manual matrix rows 2, 5, 7, 12, 13, 17, 19 green on at least one Android 11 and one Android 14/15 device.
4. `docs/LIMITATIONS.md` unchanged or updated to match behaviour.

## 4. Device classes used for performance

| Class | Example | Expectation |
|---|---|---|
| Low-end | 2 GB RAM, 4 cores, Android 11 | heuristic engine ≥ 4 fps screening, ≤ 6% battery/hour idle |
| Mid | 4–6 GB, 8 cores, Android 13 | ≥ 10 fps, blur overlay under 150 ms |
| High | 8 GB+, Android 15 | TFLite model + 400 ms sampling, overlay under 100 ms |
