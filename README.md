# IRCC Monitor

A deliberately small native Android app (Kotlin) that monitors the
**“Votre état du profil d'EIC”** (IEC profile status) section of the
authenticated IRCC secure account and notifies when that status changes —
especially when it becomes an invitation to apply.

Sign-in is always manual: the app opens an embedded WebView on the official
IRCC account page, the user signs in with GCKey or a Sign-In Partner and
completes 2FA, and the app then keeps the authenticated session in
app-private encrypted storage. It never sees or stores the password and never
bypasses 2FA, CAPTCHA, or any security control.

## What is automatic vs manual

**Manual (Connect / Reconnect):**

- “Connect” (or “Reconnect”) opens `IrccLoginActivity`, an embedded WebView on
  the official French account start page:
  <https://www.canada.ca/fr/immigration-refugies-citoyennete/services/demande/compte.html>
- The user signs in manually with GCKey or a Sign-In Partner and completes 2FA.
  There is no JavaScript interface, autofill capture, password storage,
  custom SSL handling, or login automation.
- v1.1 login hardening: after manual sign-in, if the WebView lands on an
  authenticated MyCIC landing page (`/mycic/start`, `/mycic/home`, or `/mycic`
  root, with optional trailing slash; same fixed HTTPS host only), the app
  loads the fixed `/mycic/dashboard` URL once. It never redirects from
  terms, GCKey, SAML, login, error, expired, logout, or exit pages, and a
  one-shot guard prevents a redirect loop if the dashboard bounces back to a
  landing page. WebView multiple-window/pop-up support is disabled with a
  default `WebChromeClient`, and `IrccLoginActivity` handles rotation, keyboard,
  and dark-mode configuration changes itself so the WebView and in-progress
  sign-in are not recreated/reset.
- When the WebView reaches the dashboard (`onlineservices-servicesenligne.cic.gc.ca`,
  path starting `/mycic/dashboard`), the app flushes the WebView cookie jar,
  reads the dashboard cookie header, encrypts and saves it with an Android
  Keystore AES-256-GCM key, saves the exact WebView User-Agent, marks the
  session `ACTIVE`, and closes. If cookies are blank, it stays on the page and
  shows a short toast instead of falsely reporting connected.
- Closing or going back cancels the sign-in without changing an existing
  session. Stored encrypted cookies are restored into the WebView cookie jar
  before loading the start page so an active session can be reused.

**Automatic (only when monitoring is ON and the session is `ACTIVE`):**

- WorkManager runs a unique periodic check (`ircc-account-monitor`) every
  **15 minutes** with a 5-minute flex window, `CONNECTED` network constraint,
  exponential backoff starting at 30 s, and `ExistingPeriodicWorkPolicy.UPDATE`.
- An immediate unique one-time check (`ircc-account-check-now`,
  `ExistingWorkPolicy.KEEP`, same network constraint) is requested when the app
  opens/resumes with monitoring ON and an active session, after sign-in, and
  when monitoring is turned ON with an active session.
- Turning monitoring OFF cancels both unique works. The worker returns success
  without any network call if monitoring is OFF or the session is not `ACTIVE`.
- Each check makes one authenticated request:

  ```http
  GET https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard
  Cookie: <stored cookie header>
  User-Agent: <stored WebView User-Agent>
  Accept: text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8
  Accept-Language: fr-CA,fr;q=0.9,en;q=0.8
  Cache-Control: no-cache
  ```

  with `HttpURLConnection`, redirects disabled, 15 s connect / 20 s read
  timeouts, HTTPS only, and a 2 MiB response cap. The body is decoded with the
  charset from `Content-Type` (this endpoint returns `text/html;charset=ISO-8859-1`).
- This periodic authenticated dashboard GET is also the keep-alive: it emulates
  normal website activity. `/mycic/sessionAlive` is intentionally **not** called
  (it returned HTTP 405 and no page script referenced it).
- **Success:** HTTP 200 containing the verified EIC status block. Any
  `Set-Cookie` response headers are merged into the stored cookie header
  (add/replace/delete on `Max-Age=0`), the encrypted snapshot is saved, the raw
  `Set-Cookie` values are applied to the app WebView's `CookieManager` and
  flushed, `last_success_at` is recorded, the failed flag is cleared, and the
  session stays `ACTIVE`.
- **Expired:** HTTP 401, a 3xx `Location` pointing to a login/SSO/GCKey/Canada.ca
  page, or a 200 login page without the EIC status block. Login HTML requires
  login-specific structure: a password input or password-named field, a
  session-expired wording, or an explicit GCKey/CléGC login form or title
  marker. Bare mentions of GCKey or “Mot de passe” in menus or footers do not
  mark a page as login. The app marks the session `EXPIRED`, clears the
  encrypted snapshot and the app WebView's cookies, and does not retry; the UI
  shows **Reconnect**.
- **Transient:** 5xx, 429, I/O error/timeout, other non-200/non-auth status, or
  a 200 non-login response without the EIC status block (a 200 login page is
  expired, above). The session state is kept, `last_check_failed` is set, and
  the worker returns `Result.retry()`.
- **Change detection:** the normalized status text is SHA-256 hashed. The first
  successful check stores a baseline with no notification. The same hash is
  unchanged. A different hash inserts one history row and sends one
  notification. State read, history insert, and state upsert happen in one
  SQLite transaction, and the notification uses a stable ID (`1001`), so
  retries/concurrent runs cannot duplicate an entry; history retains all
  changes.
- An invitation-to-apply change uses the title
  “IRCC IEC status: Invitation to apply”; other changes use
  “IRCC IEC status changed”. Notifications are on the high-importance channel
  `ircc_iec_status` (capped at 800 characters, auto-cancel, event category,
  timestamp `detectedAt`, opens `MainActivity`). On Android 13+ notifications
  are only posted if `POST_NOTIFICATIONS` is granted; history is stored even
  when notifications are blocked.

## Verified fixed endpoint and HTML reality

The target section is **server-rendered HTML**, not a separate JSON/XHR API:

- Endpoint: `GET https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard`
- Observed authenticated response: HTTP 200, `Content-Type: text/html;charset=ISO-8859-1`,
  about 34,376 bytes. No separate JSON/XHR response contains the status phrase;
  re-fetching the dashboard document is the only way to read it.
- Other observed XHRs were unrelated (`sitemenu` and `/mycic/sessionAlive`,
  which returned 405 and is not referenced by page scripts).

Per the owner-approved scope correction recorded in `AGENTS.md`, the app calls
this fixed endpoint and parses only the known fixed HTML structure:

1. find the `<h2>` heading `Votre état du profil d'EIC` (straight/curly
   apostrophe, NBSP/whitespace and HTML entities tolerated; English fallback
   `Your IEC profile status`);
2. take the next `<div ... class="... panel-body ...">...</div>` after that
   heading within the same panel section;
3. normalize the inner HTML to plain text (existing `TextNormalizer`) and return
   the trimmed non-blank text.

HTML comments, `<script>` and `<style>` regions are masked with spaces while
preserving offsets before scanning, so comment/script contents cannot change
section/div depth or leak into the parsed status text.

There is no runtime endpoint discovery, generic scraping, or DOM zone guessing.
`EicStatusParser.isInvitation` rejects candidate wording first, so
“Vous êtes un candidat. Vous recevrez un message si vous êtes invité à
présenter une demande.” is **not** treated as an invitation; actual wording
such as “invitation à présenter une demande” / “invité à présenter une
demande” / “invited to apply” / “invitation to apply” is.

## Minimal UI

Only three areas exist in `MainActivity`:

1. **Monitoring**: `Monitor my IEC status` switch, summary `Off` or
   `On — checks IRCC every 15 minutes and keeps the session active.`, plus last
   checked, retry failure, and notifications-blocked lines when on.
2. **IRCC account**: honest session state (`Not connected`, `Connected — session
   active`, `Session expired — reconnect`), last checked timestamp, `Connect` /
   `Reconnect` button, and a short note that sign-in + 2FA are manual in the
   embedded browser and the app never stores the password.
3. **Notification history**: `No status changes yet.` empty state and newest
   first rows showing the status text and `Detected <date/time>`; no click
   action.

`MainActivity` refreshes the visible state and history when a background check
finishes, using a package-scoped app-local broadcast from `AccountCheckWorker`
and a package-scoped dynamic receiver registered only between `onStart` and
`onStop`.

`IrccLoginActivity` has a simple top bar (`IRCC sign-in`, `Close`) and a
`WebView` with no URL bar. It is `exported="false"` and declares `configChanges`
for orientation, screen size/layout, keyboard, and UI mode; only `MainActivity`
is the launcher (`exported="true"`).

The launcher icon uses the owner-provided maple-leaf flag logo `logo.png`
(250x250 RGBA: red maple leaf with red side bars), stored as
`drawable-nodpi/ic_launcher_logo.png` and rendered as the adaptive-icon
foreground on a white background. The logo is centered at 68dp inside the
108dp foreground layer (20dp inset on all sides), so it fills the visible 72dp
adaptive area with only a small margin and no blank top/bottom bands. The
white status-bar notification icon `ic_stat_ircc.xml` is unchanged.

## Privacy and security

- No password, credential, or 2FA/CAPTCHA bypass; no JavaScript interface, no
  autofill capture, no reading of external-browser cookies/sessions.
- Session cookie header is stored only in app-private SharedPreferences
  `ircc_session` as AES-256-GCM ciphertext (`Base64.NO_WRAP` of 12-byte IV +
  ciphertext) using a fixed Android Keystore key alias (`ircc_session_key`).
  There is no plaintext fallback; newlines are rejected; decryption failure
  clears the snapshot and returns null. The WebView User-Agent is stored
  separately as non-secret metadata.
- Session cookies are sent only to the fixed IRCC dashboard host over HTTPS in
  the worker, or inside the app-owned WebView during sign-in. No logs of URLs,
  cookies, HTML, tokens, credentials, or raw errors exist.
- `allowBackup="false"`, `usesCleartextTraffic="false"`. The manifest declares
  only `INTERNET` and `POST_NOTIFICATIONS`; WorkManager contributes its normal
  merged permissions (`WAKE_LOCK`, `ACCESS_NETWORK_STATE`,
  `RECEIVE_BOOT_COMPLETED`, `FOREGROUND_SERVICE`) and AndroidX's internal
  signature permission `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
- WebView: JavaScript and DOM storage enabled for the official login flow;
  cookies and third-party cookies accepted for Sign-In Partner redirects; file
  and content access disabled; mixed content `NEVER_ALLOW`; form-data saving
  disabled; multiple-window/pop-up support disabled; non-`https` schemes (and
  anything except `about:blank`) blocked; no SSL error handling.
- No analytics, telemetry, ads, external server, paid service, or extra
  dependency. Only `androidx.work:work-runtime:2.10.5` and Kotlin stdlib are
  runtime dependencies; tests use JUnit 4.13.2.

## Project structure

```text
app/src/main/java/ca/thibaut/irccmonitor/
  core/    Pure Kotlin: TextNormalizer, Hashing, EicStatusParser,
           DashboardClassifier, CookieJar, StatusChangeDetector, IrccUrls,
           IrccDashboardClient (fixed dashboard GET/classification inputs)
  data/    SessionVault (Keystore AES-GCM cookie snapshot), MonitorPreferences,
           MonitorDatabase (SQLiteOpenHelper schema v2)
  work/    MonitorScheduler, AccountCheckWorker (WorkManager Worker)
  notify/  NotificationHelper (platform Notification.Builder)
  ui/      MainActivity, IrccLoginActivity, HistoryAdapter
  IrccMonitorApp.kt (Application: channel creation, schedule ensure)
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

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
Version 1.2 (`versionCode` 3) is approximately 2.45 MiB (2,567,189 bytes on the
last build). It is debug-signed with the local Android debug keystore and is
**not** for production distribution. The final deliverable APK is an
untracked artifact, not committed. No lint, emulator/device install, or instrumentation tests are
configured or run.

## Local storage schema v2, migration and rollback

Database: `ircc_monitor.db`, version **2**.

```sql
CREATE TABLE status_state (
  id INTEGER PRIMARY KEY CHECK(id = 1),
  status_text TEXT NOT NULL,
  status_hash TEXT NOT NULL,
  updated_at INTEGER NOT NULL
);
CREATE TABLE history (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  previous_hash TEXT,
  new_hash TEXT NOT NULL,
  status_text TEXT NOT NULL,
  detected_at INTEGER NOT NULL
);
CREATE INDEX idx_history_detected_at ON history (detected_at DESC);
```

Timestamps are epoch milliseconds (UTC instants); history is shown newest
detected first. `monitor_prefs` keys: `monitoring_enabled` (default false),
`session_state` (`NOT_CONNECTED` default, `ACTIVE`, `EXPIRED`),
`last_success_at` (0), `last_check_failed` (false). `ircc_session` keys:
`cookie_blob` (encrypted cookie snapshot, no plaintext) and `user_agent`
(non-secret).

**Migration v1 → v2:** schema v1 was the superseded public-news scaffold
(`seen_entries` plus the old `history`). `MonitorDatabase.onUpgrade` for
`oldVersion < 2` drops the old `idx_history_detected_at` index and the legacy
`seen_entries` / `history` tables (and `status_state` if present), then creates
the v2 schema above. Legacy feed seen/history data is intentionally discarded.

**Rollback:** there is no downgrade path to schema v1. Clear app data
(Settings → Apps → IRCC Monitor → Storage → Clear storage) or uninstall the
app to remove the database, preferences, and (on uninstall) the Keystore key;
they are recreated on the next launch. An unreadable/undecryptable cookie
snapshot is cleared on load and returns null, requiring a fresh Reconnect.

## Known limitations

- IRCC's 2FA and server-side session controls remain authoritative. Making the
  authenticated dashboard GET every 15 minutes only acts as normal keep-alive
  activity; absolute session expiry, server-side invalidation, or additional
  verification will still require the user to **Reconnect** manually.
- Sign-in and 2FA are always manual; the app never claims automatic login.
- The parser targets the verified fixed dashboard HTML. If IRCC changes the EIC
  heading or `panel-body` structure, parsing returns null and the check is
  treated as transient (retry, no false notification or false change) until the
  parser is updated. Login redirect/HTML detection is also heuristic by nature.
- The Keystore encryption, WebView login/cookie flow, WorkManager scheduling,
  UI refresh broadcast, SQLite migration, and notification posting are Android
  framework code paths that JVM unit tests cannot exercise; they still require
  verification on a real device/emulator (not run as part of this task).
- Periodic WorkManager execution is approximate (15-minute interval with
  5-minute flex, subject to OS scheduling/Doze).
- The debug APK is for local testing, not production distribution.
