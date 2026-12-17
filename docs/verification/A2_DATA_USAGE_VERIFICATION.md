# A2 — Data Usage Verification

Status: Verification complete
Device: OnePlus NE2213 / OP516FL1, Android 16 (API 36)
Application: NetGate 3.11.0 (versionCode 26)
Package: com.aistudio.netgate.xkqmpt
Verification date: 2026-12-17
Scope: Device verification and temporary test-setting round trips. No production source changes.

## Outcome

A2 passed all 11 verification steps. Usage Access was enabled, Android per-app usage statistics synchronized successfully, UI/database totals and per-app rows were reconciled, DataStore persistence was verified across a force-stop/relaunch, and usage-limit notification delivery plus duplicate suppression were exercised.

The final data-preservation review found no unexpected deletion, corruption, or residual test configuration.

## Verified results

### Permission and synchronization

* Android Usage Access: GET_USAGE_STATS: allow.
* With Usage Access initially denied, the permission-gated sync path returned before repository snapshot replacement; no evidence that the denied-state check deleted Room data was found.
* After Usage Access was granted, one automatic sync ran when the app resumed. No manual Sync action was pressed.
* The sync populated app_traffic_usage and app_traffic_history; database integrity was OK.
* Seven-day summary and persisted history totals matched their respective database aggregates and UI labels. Their totals differ because the main usage table is a rolling seven-day window while history uses seven aligned local-day windows.
* UI app count matched the database row count; top-app RX/TX/combined values matched after unit conversion and display rounding. No duplicate package rows were found.
* Live interface counters/preferences are a separate measurement path from per-app Room statistics and were not treated as directly comparable.

### Final database snapshot

| Table | Rows | Distinct days/packages | Total |
|---|---:|---:|---:|
| app_traffic_usage | 624 | 624 packages | 26,438,038,097 bytes |
| app_traffic_history | 1,024 | 7 days | 25,354,200,531 bytes |

All usage in the final app_traffic_usage snapshot was Wi-Fi; mobile usage was 0. Database integrity check: OK.

### Limits, spike alerts, and persistence

* Original configuration: usage limit disabled, 0 MB, Daily; no last-notified period; spike alerts disabled; default threshold 100 MB/minute.
* A temporary 1,000,000 MB Monthly limit setting survived force-stop/relaunch, confirming DataStore persistence. The exact original settings were restored afterward.
* A temporary 1 MB daily usage limit produced an Android notification on channel netgate_usage_alert_channel, title “Data usage limit reached”. The period key 2026-12-17 persisted, and a follow-up wait confirmed duplicate suppression (one notification record).
* Android notification permission was granted and the notification channel was created/delivered.
* The spike-alert notification was not physically triggered: generating the required traffic burst (approximately 100 MB within one minute at the default threshold) was not practical. Detector threshold/window/cooldown behavior has unit-test coverage.
* Daily/monthly period-key transitions and once-per-period re-arming were reviewed in source and covered by focused unit tests. A real device midnight/month boundary and DST transition were not exercised.

### Final restored state

* Usage Access remains enabled.
* Usage limit disabled; 0 MB; Daily.
* Last-notified period: none.
* Spike alerts disabled; default 100 MB/minute.
* Status-bar speed setting restored to its original disabled state.
* Live usage preferences remained valid, with current day/month keys and nonzero Wi-Fi totals.
* No unintended test configuration remained in DataStore.

## Git and data-preservation safeguards

The A2 verification work introduced no source changes. The final local Git review reported only the five pre-existing protected modifications, untouched:

1. app/src/main/java/com/aistudio/netgate/service/backup/SettingsTransferCodec.kt
2. docs/screenshots/dns.png
3. docs/screenshots/firewall.png
4. docs/screenshots/usage.png
5. docs/screenshots/websites.png

The existing stash stash@{0}: On main: phase2.2 local WIP before sync remained present and untouched. The verification did not stage, commit, or push any of those local changes. No settings, permissions, Room records, or source files were changed during the final review.

## Limitations and disposition

* Spike-alert dispatch was not device-triggered; detector behavior is covered by unit tests.
* Real midnight/month-boundary and DST behavior were not device-tested; local calendar period-key logic and daily/monthly re-arming have source/unit-test coverage.
* No production code change was indicated by the findings.

A2 technical verification is complete. This record documents evidence and limitations; it does not itself authorize starting the next project phase.
