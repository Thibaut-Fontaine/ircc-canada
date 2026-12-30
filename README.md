# IRCC Monitor

A deliberately small native Android app (Kotlin) that watches the official IRCC
Newsroom Atom feed for relevant announcements and provides a manual browser
hand-off to the IRCC secure account. It does not automate the account.

## What is automatic vs manual

**Automatic (only when the monitoring switch is ON):**

- WorkManager runs a unique periodic check (`ircc-news-monitor`) every 6 hours
  (1 hour flex, `CONNECTED` network constraint, exponential backoff 30 s).
- The first successful check records a **baseline** of all current feed entries
  without notifying. Later checks notify only new or changed entries that pass
  the relevance filter.
- Change detection is content-based on normalized title + summary (SHA-256), so
  an unchanged article whose `updated` timestamp changes does not notify. A
  changed title/summary produces an "Updated IRCC announcement" notification.
- Seen state and notification history are stored locally; history rows are
  deduplicated by a deterministic `dedupe_key` (`CONFLICT_IGNORE` final guard).
- A relevant item shows an Android notification on channel
  `ircc_announcements` (if notifications are permitted) and is added to
  Notification history. Tapping opens the article only for `https` URLs.

**Manual:**

- "Open IRCC account" opens the official IRCC secure account page
  <https://www.canada.ca/en/immigration-refugees-citizenship/services/application/account.html>
  in the user's browser and records a local "last opened" timestamp. The user
  signs in manually with GCKey or a Sign-In Partner, including two-factor
  authentication. The app cannot see the browser session.

### Limitation

New IRCC messages, letters, documents and work-permit/IEC status changes in the
authenticated IRCC account are **not** detected automatically. Only public
Newsroom announcements are monitored. The app never claims automatic account
monitoring.

## Privacy and security

- The app never stores or transmits IRCC passwords, never reads browser
  cookies/sessions, never automates GCKey/Sign-In Partner login, never scrapes
  the authenticated dashboard, and never bypasses 2FA or CAPTCHA.
- The app manifest declares only `INTERNET` and `POST_NOTIFICATIONS`;
  `usesCleartextTraffic="false"`, `allowBackup="false"`. `POST_NOTIFICATIONS` is
  requested only when the user turns monitoring on (Android 13+).
- The public feed is fetched over HTTPS only (`HttpURLConnection`, 15 s connect
  / 20 s read timeouts, HTTP 2xx only, HTTPS final URL enforced, 2 MiB response
  cap, UTF-8). Feed XML parsing rejects `<!DOCTYPE` and disables external
  entities; response bodies and raw errors are not logged.
- No analytics, telemetry, ads, external server or paid service is used. All
  state is local: SharedPreferences `monitor_prefs` (non-sensitive flags and
  timestamps) and SQLite `ircc_monitor.db` (no credentials, cookies or PII).
- WorkManager (the only direct runtime dependency besides Kotlin stdlib)
  contributes normal permissions in the merged manifest: `WAKE_LOCK`,
  `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED` and `FOREGROUND_SERVICE`
  (scheduler/worker machinery; this app does not run a foreground service),
  plus AndroidX's internal signature-level
  `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. No dangerous permissions are
  requested.

## Feed source

Official IRCC Newsroom Atom feed (HTTPS):

```text
https://api.io.canada.ca/io-server/gc/news/en/v2?dept=departmentofcitizenshipandimmigration&sort=publishedDate&orderBy=desc&publishedDate%3E=2021-07-23&pick=50&format=atom&atomtitle=Immigration,%20Refugees%20and%20Citizenship%20Canada
```

Relevant topics include International Experience Canada / Working Holiday /
Young Professionals / PGWP / LMIA, work permits, temporary and economic
immigration, Express Entry, employer compliance and immigration policy/rules.
Generic eligibility or application wording counts only with an immigration
context term.

## Project structure

```text
app/src/main/java/ca/thibaut/irccmonitor/
  core/       Pure Kotlin: TextNormalizer, AtomFeedParser, RelevanceFilter,
              ChangeDetector, Hashing, FeedFetcher, Urls
  data/       MonitorPreferences, MonitorDatabase (SQLiteOpenHelper)
  work/       MonitorScheduler, NewsMonitorWorker (WorkManager Worker)
  notify/     NotificationHelper (platform Notification.Builder)
  ui/         MainActivity, HistoryAdapter (platform Activity + XML)
  IrccMonitorApp.kt (Application: channel creation, ensure schedule)
app/src/main/res/  layouts, strings, colors, dimens, styles, icons
app/src/test/java/ca/thibaut/irccmonitor/core/  JUnit 4 pure-JVM tests
docs/STATUS.md, docs/FEASIBILITY.md
```

## Build, test and install

Requirements: JDK 17, Android SDK platform 36 and build-tools 36.0.0
(`ANDROID_HOME` set or `local.properties` with `sdk.dir`). Use the Gradle
wrapper (`./gradlew`), not a system Gradle.

```bash
./gradlew testDebugUnitTest --no-daemon --max-workers=1
./gradlew assembleDebug --no-daemon --max-workers=1
# Full check:
./gradlew testDebugUnitTest assembleDebug --no-daemon --max-workers=1
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --verbose app/build/outputs/apk/debug/app-debug.apk
# Install on a device/emulator (not run as part of this project's checks):
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. It is
debug-signed with the local Android debug keystore and is **not** for
production distribution. The final deliverable APK (`ircc-monitor-debug.apk`)
is an untracked artifact, not committed.

## Local storage schema v1 and rollback

Database: `ircc_monitor.db`, version 1.

```sql
CREATE TABLE seen_entries (
  entry_key TEXT PRIMARY KEY NOT NULL,
  content_hash TEXT NOT NULL,
  last_seen_at INTEGER NOT NULL
);
CREATE TABLE history (
  dedupe_key TEXT PRIMARY KEY NOT NULL,
  entry_key TEXT NOT NULL,
  title TEXT NOT NULL,
  url TEXT NOT NULL,
  published_at INTEGER NOT NULL,
  detected_at INTEGER NOT NULL
);
CREATE INDEX idx_history_detected_at ON history (detected_at DESC);
```

Timestamps are epoch milliseconds (UTC instants); history is shown newest
detected first. `monitor_prefs` keys: `monitoring_enabled` (default false),
`baseline_done` (false), `last_success_at` (0), `last_check_failed` (false),
`last_account_opened_at` (0).

**Rollback / reset (schema v1):** no migrations exist at version 1. Clear app
data (Settings → Apps → IRCC Monitor → Storage → Clear storage) or uninstall
the app to remove the database and preferences; they are recreated on the next
launch. Existing seen rows are kept when entries roll out of the feed window.
