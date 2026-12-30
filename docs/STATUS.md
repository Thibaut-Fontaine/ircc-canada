# IRCC Monitor — Status

Last updated: 2026-12-30

## Current state

Wave 1 implemented in worktree branch `feat/android-monitor` (worktree
`/home/thibaut/ircc-canada-wt-impl`) in commit `8a2db71`
(`feat: add IRCC announcement monitor`), on top of `main` `1c0310c`. Not
merged, not pushed; awaiting Wave 2 independent review.

Implemented: native Kotlin Android app (package `ca.thibaut.irccmonitor`,
minSdk 26, compile/targetSdk 36, JDK 17) with WorkManager feed monitoring,
pure-Kotlin Atom parser/normalizer/relevance filter/change detector, SQLite
seen state + history, Android notifications, manual browser hand-off, minimal
platform Activity UI, README, and 45 JUnit 4 unit tests.

## Planned waves

| Wave | Scope | State |
|---|---|---|
| Wave 0 | Bootstrap: rules, `.gitignore`, feasibility note, status doc | Done |
| Wave 1 | Implementation in worktree branch `feat/android-monitor` | Done in worktree (`8a2db71`), not merged |
| Wave 2 | Independent review in a separate worktree | Next |
| Merge | Squash merge to `main`, cleanup branch/worktree | Planned |

## Wave 1 implementation results

- Feed monitoring: HTTPS-only `HttpURLConnection` fetch of the official IRCC
  Newsroom Atom feed (15 s/20 s timeouts, HTTP 2xx only, final HTTPS URL
  enforced, 2 MiB cap, UTF-8); DOM parser rejecting `<!DOCTYPE` and disabling
  external entities; HTML/entity text normalization; calibrated relevance
  filter; content-hash change detection with first-run baseline (no
  notifications) and no re-notify on unchanged content or timestamp-only
  changes.
- Scheduling: `NewsMonitorWorker` (WorkManager `Worker`), unique periodic work
  `ircc-news-monitor`, 6 h interval, 1 h flex, `CONNECTED` constraint,
  exponential 30 s backoff, `ExistingPeriodicWorkPolicy.UPDATE`. Monitoring
  defaults OFF; ON schedules and requests `POST_NOTIFICATIONS` on Android 13+;
  OFF cancels. Failures set `last_check_failed` and return `Result.retry()`.
- Storage: SQLite `ircc_monitor.db` v1 (`seen_entries`, `history`,
  `idx_history_detected_at`); history insert uses `CONFLICT_IGNORE` as the
  final dedupe guard inside the worker transaction, and only actually inserted
  rows notify. SharedPreferences `monitor_prefs` (`monitoring_enabled`,
  `baseline_done`, `last_success_at`, `last_check_failed`,
  `last_account_opened_at`).
- Notifications: platform `Notification.Builder`; channel
  `ircc_announcements` ("IRCC announcements"); auto-cancel, event category,
  BigText summary capped at 800 chars; HTTPS-only article intent with
  MainActivity fallback; history stored even when notifications are blocked.
- UI: single platform `MainActivity` (no AppCompat/Material/Compose) with
  monitoring switch/summary, honest manual "IRCC account" browser hand-off and
  last-opened timestamp, and notification history ListView with empty state.
- Security/scope: no IRCC credentials/passwords, cookies, login automation,
  dashboard scraping, or 2FA/CAPTCHA bypass; no logs of feed bodies/errors; no
  analytics/external server/ads. App manifest declares only `INTERNET` and
  `POST_NOTIFICATIONS`, with `allowBackup=false` and
  `usesCleartextTraffic=false`. Merged manifest also carries WorkManager's
  normal permissions (`WAKE_LOCK`, `ACCESS_NETWORK_STATE`,
  `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`) and AndroidX's internal
  signature permission `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.

### TDD and checks

- Red: `./gradlew testDebugUnitTest --no-daemon --max-workers=1` before
  production classes existed -> `:app:compileDebugUnitTestKotlin FAILED` with
  238 unresolved-reference errors across the 5 core test files
  (`AtomFeedParser`, `FeedEntry`, `FeedParseException`, `TextNormalizer`,
  `RelevanceFilter`, `Hashing`, `ChangeDetector`).
- Green: implemented core; first run had 3 failing assertions (2 test-data
  typos and entity-decoded angle brackets `< >` being treated as a tag), fixed;
  42 tests passed. Added `FeedFetcherAndUrlsTest`; final suite: 45 tests,
  0 failures, 0 errors.
- Full check: `./gradlew testDebugUnitTest assembleDebug --no-daemon --max-workers=1`
  -> `BUILD SUCCESSFUL` in 46 s, no compiler warnings; 45 tests pass.
- APK: `app/build/outputs/apk/debug/app-debug.apk` (2,611,634 bytes / ~2.5
  MiB), debug-signed; `apksigner verify --verbose` -> `Verifies` (v2 scheme
  true). `aapt2 dump badging`: package `ca.thibaut.irccmonitor`, versionCode 1,
  versionName 1.0, minSdk 26, targetSdk 36, launcher `MainActivity`.
- Real-feed smoke (read-only JVM harness, not a committed test): fetched feed
  parsed 50 entries; relevance matched 5; baseline emitted 0 notifications;
  repeat emitted 0; a synthetic new relevant entry emitted 1.

### Schema v1 and rollback

`ircc_monitor.db` version 1: `seen_entries(entry_key PK, content_hash,
last_seen_at)`, `history(dedupe_key PK, entry_key, title, url, published_at,
detected_at)`, index on `history(detected_at DESC)`; timestamps are epoch ms.
No migrations exist at v1. Rollback: clear app data or uninstall (removes DB
and prefs; recreated on next launch).

## Resource note

Gradle wrapper is Gradle 8.14.3 (generated from the cached distribution); the
system Gradle 4.4.1 was not used. Builds ran one at a time with the wrapper and
constrained settings (`-Xmx1024m`, no daemon, 1 worker, no parallel, no cache,
in-process Kotlin). The owner explicitly authorized the build run despite
earlier memory pressure; at build time available RAM was ~5 GiB and no other
Gradle/Java compile was running. No lint, emulator/device install, or
instrumentation tests were run.

## Decisions

- Working mode: Full (2026-12-30), main agent orchestrator only.
- Background monitoring covers the official IRCC Newsroom Atom feed only.
- No IRCC login automation, credential storage, dashboard scraping, cookie
  reading, or 2FA/CAPTCHA bypass. Account access is a manual browser hand-off
  to the official secure-account page.

## Risks

- New IRCC messages/letters/documents and status changes are not detected
  automatically (manual check via browser hand-off).
- Feed format, filter matching or change detection could drift; unit tests on
  `AtomFeedParser`, `RelevanceFilter` and dedupe detector are critical.
- Build/test runs may be blocked by memory pressure on the shared workstation.

## Next step

Wave 2: independent review in a separate worktree (full diff file by file,
scope, TDD/build re-run, security, schema, docs), then squash merge to `main`
and cleanup of branch/worktree.
