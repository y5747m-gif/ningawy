# FARES BLUR — فارس بلور

**Protect your eyes. Control what you see.**
احمِ عينيك. تحكّم في ما تراه.

A native Android (Kotlin + Jetpack Compose) content-protection system that screens supported apps on-device, blurs explicit visual content, filters adult domains at the DNS layer, and classifies Arabic/English text — **without uploading a single frame**.

> **Honest by design.** FARES BLUR reports exactly what each Android version and each target app allows. It never injects code into other apps, never claims pre-exposure detection, never ships fake "success" indicators, and never simulates AI results with random values. Every limitation is documented in [`docs/LIMITATIONS.md`](docs/LIMITATIONS.md) and shown inside the app.

---

## Brand / الهوية البصرية

The brand mark is the glowing winged **F** on void black (`assets/brand/logo-source.jpg`, the master artwork). Every surface derives from it — the website header/footer, favicons, Open Graph image, PWA icons, the Android launcher icon (legacy + adaptive + monochrome themed layer), the in-app splash logo, and both color themes (web tokens in `index.html`, `FaresPalette` + `res/values/colors.xml` in the app) — so the APK, the site, and the app always match.

| Token | Value | From the artwork |
|---|---|---|
| Void black | `#000000` | background |
| Deep navy | `#0A44B8` | smoke / shadow blues |
| Electric blue | `#2693FF` | core glow |
| Sky glow | `#54C8FF` | bright edges |
| Ice highlight | `#A5DCFF` | white-hot rim light |

Regenerate every derived asset (web + Android) from the master artwork with:

```bash
python3 tools/generate_brand_assets.py   # requires Pillow
```

---

## 1. Download / التحميل

| Artifact | Where | Notes |
|---|---|---|
| `fares-blur-debug.apk` | **Releases** page (tag `v1.0.0`) or the `fares-blur-apk` Actions artifact | debug-signed, package `com.faresblur.app.debug` |
| `fares-blur-release.apk` | same download | R8-minified, signed with the debug key until you configure a release keystore |
| `fares-blur-release.aab` | same download | Play-ready bundle |

Binaries are intentionally **not** committed to git (see `.gitignore`); they are built by CI from the tagged commit, so what you install always matches the source.

Install with `adb install -r fares-blur-debug.apk`, or copy the APK to the phone and tap it (allow "install unknown apps" for your file manager).

Build it yourself in three commands:

```bash
git clone <this repo> && cd ningawy
./gradlew :app:assembleDebug        # APK → app/build/outputs/apk/debug/
./gradlew :app:testDebugUnitTest    # 37 JVM unit tests
./gradlew :app:bundleRelease        # AAB → app/build/outputs/bundle/release/
```

Requirements: JDK 17, Android SDK with `compileSdk 35`, Gradle 8.9+ (the wrapper pins 8.11.1).

---

## 2. What actually works (اندرويد: ما يعمل فعلاً)

| Layer | Mechanism | Works without capture consent? |
|---|---|---|
| **Website filtering** | `VpnService` DNS-only tunnel: blocked domains answered with `0.0.0.0` / `NXDOMAIN`; everything else relayed to the device resolver | ✅ yes |
| **SafeSearch** | DNS answer rewriting to Google / YouTube / Bing safe edges | ✅ yes |
| **Foreground app awareness** | Accessibility service (event-driven, no polling) | ✅ yes |
| **Explicit text scan** | Bounded accessibility-tree walk + on-device Arabic/English classifier | ✅ yes |
| **Image protection** | `MediaProjection` → `ImageReader` → FARES VISION AI → protective overlay | ❌ needs per-session consent |
| **Video protection** | Adaptive frame sampling, blur latched while content stays explicit | ❌ needs per-session consent |
| **Search query classification** | Pure on-device contextual classifier (Arabic + English) | ✅ yes |
| **Cross-app coverage** | One pipeline for every capturable app; per-app registry tells you the truth per app | depends on app |

**Nothing** is uploaded. There is no account, no telemetry, no analytics SDK, no ads, no remote inference.

---

## 3. Architecture

```
app/src/main/java/com/faresblur/app/
├── core/            dispatchers, clock, logging ring buffer, outcome types, rate limiter
├── ai/              FARES VISION AI: categories, TFLite engine, heuristic engine,
│   ├── text/        model specs, model store, Arabic/English text classifier
│   └── video/       adaptive frame-sampling policy (battery/thermal aware)
├── database/        Room: protection events (metadata only), blocked domains, DAOs
├── network/         FARES SAFE WEB: domain matcher, DNS codec, blocklist repository,
│                    SafeSearch policy
├── security/        Keystore AES-GCM secret store, FLAG_SECURE guard
├── permissions/     capability model + live OS inspection
├── monitoring/      MediaProjection frame source, frame signature dedupe,
│                    foreground app tracker, smart-protection pipeline, device profiler
├── blur/            BlurIntensity mapping, stack-blur kernel, protective overlay view,
│                    single-instance overlay manager
├── services/
│   ├── accessibility/  foreground + text detection
│   ├── vpn/            DNS-only tunnel (IPv4/UDP + DNS wire format)
│   ├── screen_capture/ MediaProjection foreground service (mediaProjection type)
│   └── protection_manager/ coordinator, health, foreground host, boot receiver, workers
├── features/        dashboard, social registry, AI settings, image/video/search modules,
│                    website protection, history, privacy center, settings, onboarding,
│                    permission wizard, splash
├── ui/              theme (black + electric blue), components, navigation, view model,
│                    bilingual strings (Arabic RTL / English LTR — compiler-enforced parity)
├── AppContainer.kt  manual DI graph
└── FaresApplication.kt
```

Full detail: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

---

## 4. FARES VISION AI

* **Engines** — `TFLite` when a model is present (bundled at build time via `-PfaresVisionModelUrl=…`, or imported at runtime from AI Detection Settings), otherwise a real built-in classifier.
* **Built-in classifier** (no model file) — YCbCr dual-rule skin mask → largest connected region → edge-energy texture test → centre-weighted composition → calibrated score. Pure Kotlin, ~0 allocations per frame, documented maths, deterministic — *not* a random generator and *not* a placeholder.
* **Categories** — `SAFE`, `SUGGESTIVE`, `PARTIAL_NUDITY`, `EXPLICIT_NUDITY`, `SEXUAL_CONTENT`, each with a confidence value and a decision margin.
* **Uncertainty is first-class** — ties and low margins produce `uncertain = true`, which drives the user-configured cautious behaviour instead of a false verdict.
* **Device-aware** — inference is serialized, threads scale with cores, frame sampling adapts to RAM class / battery / thermal status (`FrameSamplingPolicy`), and critical battery or thermal-emergency pauses inference entirely.

Importing a model (AI Detection Settings → *Import TFLite model*):

```json
{
  "name": "fares-vision-mobilenet",
  "normalization": "ZERO_ONE",
  "labels": [
    { "index": 0, "label": "drawings", "category": "SUGGESTIVE" },
    { "index": 2, "label": "neutral",  "category": "SAFE" },
    { "index": 3, "label": "porn",     "category": "EXPLICIT_NUDITY" },
    { "index": 4, "label": "sexy",     "category": "SUGGESTIVE" }
  ]
}
```

Input size is read from the model's own tensors, so 160×160 and 224×224 both work; float32, uint8 and quantized outputs are supported.

---

## 5. Cross-app compatibility registry

`SocialAppRegistry` declares, per application, the compatibility level (`CAPTURE_SUPPORTED`, `PARTIAL`, `CAPTURE_BLOCKED`, `DNS_PRIMARY`), the active layers, and the concrete limitation. Example entries:

* **Instagram / TikTok / X / Reddit / Telegram / WhatsApp / Discord / YouTube** → `PARTIAL`: feeds and video are captured, but the app itself marks some surfaces (ephemeral/DRM/secret chats) as secure, so those frames never reach the engine.
* **Snapchat / Netflix** → `CAPTURE_BLOCKED`: FLAG_SECURE by design. FARES BLUR says so instead of pretending.
* **Chrome / Firefox / Edge / Opera / Brave / Samsung Internet** → `DNS_PRIMARY`: domain filtering is the reliable layer; captured page bitmaps are blurred but in-page video is not guaranteed.

The UI shows installed / not-installed, version, and per-app toggles; unlisted browsers are detected and reported too.

---

## 6. Privacy

* On-device inference only; frames are recycled after each classification.
* History stores **kinds, confidence, bounded reason codes** — never images, never page content, never message text.
* Sensitive configuration (custom domains, remote list URL) is encrypted with a hardware-backed AES-GCM key from the Android Keystore.
* FARES BLUR's own screens are `FLAG_SECURE`.
* One-tap erase in the Privacy Center. Details: [`docs/PRIVACY.md`](docs/PRIVACY.md).

---

## 7. Tests

**37 JVM unit tests** cover the pure logic: DNS wire codec, domain matcher (incl. IDN + lookalike rejection), Arabic/English text classifier (diacritics, tatweel, safety context, negation), adaptive sampling policy, decision thresholds, blur intensity mapping, SafeSearch policy, blocklist parsing.

```bash
./gradlew :app:testDebugUnitTest
```

Manual device matrix + what to test on a real phone: [`docs/TESTING.md`](docs/TESTING.md).

---

## 8. Known limitations (read this)

1. MediaProjection requires a visible user consent **every session**; after a reboot or a long idle period the capture layer stops and the app says so.
2. Apps using `FLAG_SECURE` (Snapchat surfaces, WhatsApp view-once, Telegram secret chats, DRM video) cannot be captured by *any* third-party app on a non-rooted device.
3. DNS filtering does not see inside HTTPS and is bypassed by browser DNS-over-HTTPS, private DNS, or a third-party VPN.
4. The built-in classifier trades precision for zero download: it over-flags large skin-toned areas (beaches, close-ups). Import a real TFLite model for model-grade accuracy.
5. Detection happens *after* a frame is composited, so a fraction of a second can be visible before the overlay appears. FARES BLUR never claims pre-exposure detection.
6. Android 15+ limits `dataSync` foreground services to ~6 h/day; the DNS tunnel and accessibility layers keep working, the screen-screening host may need a restart.

Full list with reasons: [`docs/LIMITATIONS.md`](docs/LIMITATIONS.md).

---

## 9. Repository layout

```
.                      Gradle project root (Kotlin DSL, version catalog)
app/                   single-module Android app (see §3)
docs/                  architecture, limitations, privacy, testing, release notes
.github/workflows/     Android CI: unit tests → debug APK → release APK/AAB → artifacts
```

## 10. License / usage

Personal, non-commercial protection tool. No Play Store policy evasion, no OS restriction bypassing: the app uses only public Android APIs and explicit user consent.

---

### العربية — باختصار

تطبيق أندرويد أصلي (Kotlin + Compose)، يعمل بالكامل على الجهاز:

* يُموّه المحتوى الصريح في التطبيقات المدعومة عبر التقاط الشاشة بموافقتك الصريحة.
* يحجب المواقع الإباحية على مستوى DNS عبر خدمة VPN محلية (لا تُوجَّه بياناتك إلى أي خدمة خارجية).
* يفحص النصوص العربية والإنجليزية محلياً، ويصنّف الاستعلامات.
* لا يرفع أي صورة، ولا يحفظ أي لقطة، والسجل يحتفظ بالأسباب والعدادات فقط.
* يعرض لكل تطبيق مستوى توافقه الحقيقي، ويذكر حدوده بوضوح بدل الادعاء بحماية كاملة.

للبناء: `./gradlew :app:assembleDebug` — وللاختبار: `./gradlew :app:testDebugUnitTest`.
