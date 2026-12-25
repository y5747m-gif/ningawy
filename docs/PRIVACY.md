# FARES BLUR — Privacy design

## 1. Summary

| Question | Answer |
|---|---|
| Does FARES BLUR upload screenshots? | **No.** Inference is on-device; frames are recycled in memory. |
| Does it store images or screenshots? | **No.** No image is ever written to disk. |
| Does it read messages or passwords? | **No.** The text scan reads only visible, non-password accessibility nodes, on demand, and stores a score only. |
| Does it have accounts, analytics, ads? | **No.** |
| Does it share data with third parties? | **No.** The only network requests are blocklist downloads *you* configure. |
| Can I delete everything? | Yes — Privacy Center → *Erase all local data*, plus *Delete all history*. |

## 2. Data inventory

| Data | Where | Purpose | Retention |
|---|---|---|---|
| Settings | DataStore (app-private) | your configuration | until reset/uninstall |
| Protection events: kind, action, category, confidence, bounded reason code, optional package name | Room (`protection_events`) | history & statistics | your retention setting (0–120 days; 0 = keep none after prune), or manual delete |
| Domain rules + hit counters | Room (`blocked_domains`) | DNS filtering | until removed / uninstall |
| Custom domains, remote list URL | Keystore-encrypted prefs | filtering config | until removed |
| Imported TFLite model + label map | app-private files | AI engine | until removed |
| Engine log ring buffer (≤250 lines, in RAM) | memory only | diagnostics screen | lost on process death |

Never stored: frames, screenshots, page HTML, query strings from other apps, message bodies, contacts, location, identifiers.

## 3. In-memory processing

1. `MediaProjection` frame → copied, downscaled to ≤640 px long edge, classified, then **recycled** in the same call.
2. The overlay takes a short-lived copy of the frame, blurs it, recycles the copy, and keeps only the blurred result while the layer is visible.
3. Text scan concatenates visible labels, classifies, and discards the string when the coroutine scope ends.

## 4. Permissions and their exact purpose

| Permission | Purpose | If denied |
|---|---|---|
| `SYSTEM_ALERT_WINDOW` | draw the protective blur/block layer | detection works, nothing can be hidden |
| `BIND_ACCESSIBILITY_SERVICE` | foreground app name + explicit text in supported apps | per-app rules and text scan disabled; capture still runs |
| `VpnService` consent | intercept DNS queries locally | no domain filtering, no SafeSearch |
| `MediaProjection` consent | see the screen to classify it | no image/video blur; DNS + text layers remain |
| `POST_NOTIFICATIONS` | foreground-service status + failure alerts | protection still runs, you just do not see its status |
| `RECEIVE_BOOT_COMPLETED` | restore protection after reboot | you re-enable it manually |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | optional; prevents OEM killing | possible silent stops |
| `PACKAGE_USAGE_STATS` | optional foreground fallback | per-app attribution unavailable |

`QUERY_ALL_PACKAGES` is **not** requested; package visibility comes from a launcher-intent `<queries>` declaration.

## 5. Network behaviour

* Blocklist download (opt-in, Wi-Fi + battery-not-low) — `GET` on the URL you supply, `User-Agent: FaresBlur/…`.
* DNS relay — the queries your device already makes, now answered or forwarded locally.
* Nothing else. No crash reporting, no remote config, no time sync, no ad SDK.

## 6. Security measures

* AES-256-GCM with a non-exportable Android Keystore key for sensitive config.
* `android:allowBackup="false"`, cloud backup and device-transfer excluded for the DB and prefs.
* App windows use `FLAG_SECURE` (no screenshots, hidden from Recents previews where supported).
* No exported components except the two system-bound services (`BIND_VPN_SERVICE`, `BIND_ACCESSIBILITY_SERVICE`) and the launcher activity.
* Release builds are minified (R8) with a keep-list limited to Android components, Room and TFLite.

## 7. Your controls

* AI Detection Settings → sensitivity, thresholds, uncertainty behaviour, engine/model.
* Social Media Protection → per-app monitoring toggles.
* Website Protection → your own domains, your own list, SafeSearch on/off.
* History → retention window, delete all, export statistics (JSON, local clipboard/preview only).
* Privacy Center → erase all local data.
