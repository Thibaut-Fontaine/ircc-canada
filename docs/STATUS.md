# IRCC Monitor — Status

Last updated: 2026-12-30

## Current state

**v1.2 — merged on `main`, released, repository public.** Merged in commit
`dc2561c` (squashed from `fix/logo`; implementation `47a934b`, docs `0eca7b0`).
Independent review returned **PASS** (55 tests, 0 failures). Worktrees and
branches cleaned up. Pushed to `Thibaut-Fontaine/ircc-canada`, published as
GitHub release **v1.2**, and repository visibility set to public. Security scan
before publication found no secrets, credentials, `.env`, or signing keystore
in the repo, history, or APK.

**Deliverable APK (v1.2):** `/home/thibaut/ircc-canada/ircc-monitor-debug.apk`
(2,567,189 bytes / ~2.45 MiB, debug-signed, SHA-256
`61bad22ab93e72eb317e5017685fc0401243a6264c221579f04f15400c98d8bd`),
versionCode 3 / versionName 1.2. Verified with `apksigner` (v2 scheme true) and
`aapt2 dump badging`; not installed on a device/emulator.

v1.2 is an icon-only release plus version bump:

- **Launcher icon:** replaced the v1.1 custom vector flag with the
  owner-provided `logo.png` (250x250 RGBA PNG: red maple leaf with red side
  bars) copied byte-for-byte to
  `app/src/main/res/drawable-nodpi/ic_launcher_logo.png`. Adaptive foreground
  `drawable/ic_launcher_foreground.xml` is now a 108dp `<layer-list>` with
  20dp insets on all sides and a fill-gravity bitmap, rendering the logo at
  68dp centered on the white `@color/ic_launcher_background`; this fills the
  visible 72dp adaptive area with only ~2dp margin and removes the large blank
  top/bottom bands of the old 54x27 vector flag. Old vector path data and the
  now-unused `flag_red`/`flag_white` color tokens were removed.
  `mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml` still
  reference `@drawable/ic_launcher_foreground` + `@color/ic_launcher_background`.
  White notification icon `ic_stat_ircc.xml` is unchanged; no wordmark/text.
- **Version:** `versionCode = 3`, `versionName = "1.2"`.
- **Scope:** resources, version, and docs only; no dependencies, permissions,
  manifest, Java/Kotlin behavior, UI, parser, or session changes.

### Previously merged (v1.1)

**v1.1 — merged on `main`.** Merged in commit `e1ecada` (squashed from
`fix/login-flow`, implementation `4df2c45`, docs `650b7b2`). Independent review
returned **PASS** (55 tests, 0 failures; minor doc wording fixed post-merge).
Worktrees and branches cleaned up. Pushed to `origin`
(`Thibaut-Fontaine/ircc-canada`) and published as GitHub release **v1.1**.

**Deliverable APK (v1.1):** `/home/thibaut/ircc-canada/ircc-monitor-debug.apk`
(2,563,149 bytes / ~2.44 MiB, debug-signed, SHA-256
`d2d89f04094cfc9e305bdb96e224f56a0b097f615414251176cc26b24108962d`),
versionCode 2 / versionName 1.1. Verified with `apksigner` (v2 scheme true) and
`aapt2 dump badging`; not installed on a device/emulator.

v1.1 was a small hardening pass plus launcher icon update:

- **URL rules (`IrccUrls.isPostLoginLandingUrl`):** pure Kotlin helper matching
  only HTTPS on exact host `onlineservices-servicesenligne.cic.gc.ca` with path
  `/mycic`, `/mycic/`, `/mycic/start`, `/mycic/start/`, `/mycic/home`, or
  `/mycic/home/`. Returns false for `/mycic/dashboard...` (handled separately),
  terms/GCKey/SAML/login/signin/error/expired/logout/exit paths, prefix
  look-alikes, other hosts, http, null, and blank.
- **Login WebView hardening (`IrccLoginActivity`):** disables multiple
  windows/pop-ups (`setSupportMultipleWindows(false)`), sets a default
  `WebChromeClient()`, and adds a one-shot `redirectedToDashboard` guard so
  `onPageFinished` on a post-login landing page loads the fixed
  `/mycic/dashboard` URL once. Dashboard detection/`finalizeSession()` and all
  existing security/session behavior are unchanged: HTTPS/about:blank only,
  JavaScript/DOM storage/cookies, third-party cookies for Sign-In Partner,
  file/content access off, mixed content never, `saveFormData=false`, no SSL
  bypass, no JS interface, no autofill/password storage, no logs.
- **Configuration changes:** `IrccLoginActivity` in the manifest declares
  `configChanges` for `orientation`, `screenSize`, `screenLayout`,
  `smallestScreenSize`, `keyboardHidden`, `keyboard`, and `uiMode` so rotation,
  keyboard, and dark-mode changes do not recreate the WebView and reset
  sign-in. Still `exported=false`; no new permissions or components.
- **Launcher icon:** adaptive vector Canadian flag replacing the bell
  foreground — red side bars, white centre, red maple leaf on a white
  background, centered inside the adaptive-icon safe zone (108x108 foreground).
  `flag_red` `#FF0000` and `flag_white` `#FFFFFF` tokens added; adaptive
  `mipmap-anydpi-v26/ic_launcher.xml` / `ic_launcher_round.xml` unchanged. No
  raster assets; white notification icon `ic_stat_ircc.xml` untouched.
- **Version:** `versionCode = 2`, `versionName = "1.1"`.

### Previously merged (v1.0)

Merged on `main` in commit `0fddc7c`
(`feat: monitor IEC status via stored IRCC session`), squashed from
`fix/iec-review-findings` (`76b34b6`, including review fixes `7c6b15a`).
Independent Wave 2 review and re-review both returned **PASS**. Worktrees and
branches were cleaned up. Pushed to `origin` after publication (v1.0 release).

**v1.0 deliverable APK:** `/home/thibaut/ircc-canada/ircc-monitor-debug.apk`
(2,562,457 bytes / ~2.44 MiB, debug-signed, SHA-256
`5d403793fde781d9e7b452b0ee365209b9129ff30195758467cd228526e41da9`).
Verified with `apksigner` (v2 scheme true) and `aapt2 dump badging`; not
installed on a device/emulator.

This replaces the superseded public-news scaffold with the **IRCC IEC profile
status** monitor: embedded WebView manual GCKey / Sign-In Partner sign-in plus
2FA, encrypted app-private session storage, periodic authenticated GET of the
fixed server-rendered dashboard, fixed HTML status parser, change
detection/dedupe/history, notifications, and minimal three-area UI.

## Planned waves

| Wave | Scope | State |
|---|---|---|
| Wave 0 | Bootstrap: rules, `.gitignore`, feasibility note, status doc | Done |
| Wave 1 (old) | Initial public-news scaffold | Superseded |
| Wave 1 (IEC) | Replace scaffold with IEC status monitor in `feat/iec-api-monitor` | Done, merged via squash |
| Wave 2 | Independent review in a separate worktree | Done (`PASS`; findings 1–3 fixed, 4–6 accepted residual) |
| Wave 2 fixes | Fix review findings in `fix/iec-review-findings` | Done (`7c6b15a`), re-reviewed `PASS`, merged |
| Merge | Squash merge to `main`, APK delivered, cleanup | Done (`0fddc7c`) |
| v1.1 hardening | Login WebView post-login redirect hardening, config changes, Canadian flag icon, version 1.1 in `fix/login-flow` | Reviewed `PASS`, merged (`e1ecada`), released v1.1 |
| v1.2 logo | Owner `logo.png` adaptive launcher icon, version 1.2 in `fix/logo` | Reviewed `PASS`, merged (`dc2561c`), released v1.2 |

## Implementation results

- **Verified source:** `GET https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard`
  is server-rendered HTML (`200`, `text/html;charset=ISO-8859-1`, ~34,376
  bytes); no separate JSON/XHR API serves the EIC section. `/mycic/sessionAlive`
  (observed 405, unreferenced by page scripts) is ignored; the 15-minute
  authenticated dashboard GET is the keep-alive.
- **Connect/session:** `IrccLoginActivity` (`exported=false`, no URL bar, no JS
  interface, no SSL bypass, HTTPS/about:blank only, file/content access off,
  mixed content `NEVER_ALLOW`) opens the official French account start page.
  On reaching the dashboard host/path, it flushes and reads `CookieManager`,
  saves the cookie header encrypted with Android Keystore AES-256-GCM
  (`SessionVault`, prefs `ircc_session`, Base64 `NO_WRAP` iv(12)+ciphertext,
  fixed alias `ircc_session_key`, no plaintext fallback, decrypt failure clears
  snapshot) plus the exact WebView User-Agent, marks session `ACTIVE`, and
  schedules/requests immediate checks when monitoring is ON. Blank cookies
  show a toast and stay on the page. Stored cookies are restored before loading
  the start page.
- **Worker/network:** unique periodic work `ircc-account-monitor` every 15 min
  (flex 5 min, `CONNECTED`, exponential backoff 30 s, `UPDATE`); unique one-time
  work `ircc-account-check-now` (`KEEP`, `CONNECTED`). OFF cancels both. Worker
  returns success without network if monitoring OFF or session not `ACTIVE`.
  Fixed dashboard GET uses stored `Cookie` + WebView `User-Agent`, fixed
  `Accept` / `Accept-Language` / `Cache-Control: no-cache`, redirects disabled,
  15 s/20 s timeouts, HTTPS only, 2 MiB cap, charset from `Content-Type`.
- **Outcomes:** success masks HTML comments, `<script>` and `<style>` regions
  with spaces (offset-preserving) before scanning, then parses fixed heading
  `Votre état du profil d'EIC` (curly/straight apostrophe, NBSP/entities,
  English fallback) followed by the next `panel-body`, merges `Set-Cookie`
  rotation (`CookieJar`, add/replace/delete `Max-Age=0`), persists encrypted
  snapshot, applies raw `Set-Cookie` to `CookieManager`, records
  `last_success_at`. Expired = 401, 3xx login/SSO/GCKey/Canada.ca redirect, or
  200 login page without EIC block; login HTML requires a password input or
  password-named field, session-expired wording, or an explicit GCKey/CléGC
  login form/title marker (bare GCKey or “Mot de passe” mentions do not count)
  -> session `EXPIRED`, clear snapshot/WebView cookies, no retry. Transient =
  5xx, 429, I/O/timeout, other non-200, or 200 non-login page without EIC block
  -> `last_check_failed`, `Result.retry()`.
- **Detection/notifications:** pure `StatusChangeDetector` (baseline no
  notification, same normalized SHA-256 hash unchanged, changed with
  previous/new hash and `isInvitation`); `EicStatusParser.isInvitation` rejects
  candidate wording before invitation phrases. SQLite transaction covers state
  read + history insert + state upsert; only actual changes return a row.
  Notification channel `ircc_iec_status` (HIGH), stable ID `1001`, title
  invitation/changed, capped status text, timestamp `detectedAt`, opens
  `MainActivity`; Android 13+ permission checked; history stored if blocked.
- **UI:** monitoring switch/summary (15-minute message, last checked, failure,
  notifications blocked), IRCC account state (`Not connected` / `Connected —
  session active` / `Session expired — reconnect`, last checked, Connect /
  Reconnect, manual sign-in note), notification history newest first with
  `No status changes yet.` empty state. Old browser hand-off and clickable
  news history removed. `MainActivity` registers a dynamic non-exported
  receiver in `onStart` and unregisters in `onStop`
  (`RECEIVER_NOT_EXPORTED` on API 33+), refreshing UI and history when
  `AccountCheckWorker` sends a package-scoped `ACTION_STATE_CHANGED` broadcast
  (no payload, no manifest receiver) at the end of every check path.
- **Security/scope:** only `androidx.work:work-runtime:2.10.5` + Kotlin stdlib
  runtime; JUnit 4.13.2 tests. Manifest declares `INTERNET` and
  `POST_NOTIFICATIONS`, `allowBackup=false`, `usesCleartextTraffic=false`;
  `IrccLoginActivity` `exported=false`, only `MainActivity` launcher
  `exported=true`; merged manifest also carries WorkManager's normal
  permissions and AndroidX's internal signature permission. No logs of URLs,
  cookies, HTML, tokens, credentials, or raw errors. No external-browser
  cookies, password storage, or 2FA/CAPTCHA bypass. Legacy news classes,
  tests, strings, resources, and schema removed.

### TDD and checks

- **v1.2 scope:** resource, version, and docs-only change; existing pure tests
  still apply and no new TDD logic was expected (no red proof).
- **v1.2 full check:** `./gradlew testDebugUnitTest assembleDebug --no-daemon --max-workers=1`
  -> `BUILD SUCCESSFUL in 1m 27s` (41 tasks executed); **55 tests, 0 failures,
  0 errors, 0 skipped** across 7 test classes (`CookieJarTest` 8,
  `DashboardClassifierTest` 10, `EicStatusParserTest` 12, `HashingTest` 2,
  `IrccUrlsTest` 5, `StatusChangeDetectorTest` 8, `TextNormalizerTest` 10).
- **v1.2 APK verification:** `app/build/outputs/apk/debug/app-debug.apk`
  (2,567,189 bytes / ~2.45 MiB, SHA-256
  `61bad22ab93e72eb317e5017685fc0401243a6264c221579f04f15400c98d8bd`).
  `apksigner verify --verbose` -> `Verifies` (v2 scheme true).
  `aapt2 dump badging`: package `ca.thibaut.irccmonitor`, versionCode 3,
  versionName 1.2, minSdk 26, targetSdk 36, launcher `MainActivity`, icon
  `res/mipmap-anydpi-v26/ic_launcher.xml`; permissions remain `INTERNET` +
  `POST_NOTIFICATIONS` (plus WorkManager's merged permissions and AndroidX's
  internal signature permission). `aapt2 dump resources` lists
  `mipmap/ic_launcher`, `mipmap/ic_launcher_round`,
  `drawable/ic_launcher_foreground`, `drawable/ic_launcher_logo` (nodpi),
  `drawable/ic_stat_ircc`, and `color/ic_launcher_background`; `flag_red` and
  `flag_white` are absent. `unzip -l` confirms
  `res/drawable-nodpi-v4/ic_launcher_logo.png` (3901 bytes) and
  `res/drawable/ic_launcher_foreground.xml` are packaged.
- **v1.2 visual preview:** local simulated adaptive icon under
  `/tmp/opencode/launcher_preview.png` (not committed): 108dp white layer,
  68dp logo (20dp inset) under a 72dp circular mask shows the red maple leaf
  and red side bars filling the icon with only a small margin and no blank
  top/bottom bands; 18dp inset clips the side bars more, 21dp inset is slightly
  smaller.
- **v1.1 red:** added `IrccUrlsTest` cases for `isPostLoginLandingUrl` first;
  `./gradlew testDebugUnitTest --tests ca.thibaut.irccmonitor.core.IrccUrlsTest --no-daemon --max-workers=1`
  -> `BUILD FAILED in 1m 12s`, `:app:compileDebugUnitTestKotlin FAILED`,
  27 unresolved-reference errors for `isPostLoginLandingUrl` (expected red).
- **v1.1 green / full check:** after implementing the URL helper, Activity
  hardening, manifest `configChanges`, flag icon, and version bump ->
  `./gradlew testDebugUnitTest assembleDebug --no-daemon --max-workers=1`
  -> `BUILD SUCCESSFUL in 1m 26s`; **55 tests, 0 failures, 0 errors** across
  7 test classes (`CookieJarTest` 8, `DashboardClassifierTest` 10,
  `EicStatusParserTest` 12, `HashingTest` 2, `IrccUrlsTest` 5,
  `StatusChangeDetectorTest` 8, `TextNormalizerTest` 10).
- **v1.1 APK verification:** `app/build/outputs/apk/debug/app-debug.apk`
  (2,563,149 bytes). `apksigner verify --verbose` -> `Verifies` (v2 scheme
  true). `aapt2 dump badging`: package `ca.thibaut.irccmonitor`, versionCode 2,
  versionName 1.1, targetSdk 36, launcher `MainActivity`, icons
  `res/mipmap-anydpi-v26/ic_launcher.xml`; app-declared permissions remain
  `INTERNET` + `POST_NOTIFICATIONS` (plus WorkManager's merged permissions and
  AndroidX's internal signature permission). `aapt2 dump resources` lists
  `mipmap/ic_launcher`, `mipmap/ic_launcher_round`, `drawable/ic_launcher_foreground`,
  `color/flag_red`, `color/flag_white`, and `color/ic_launcher_background`.
  Merged manifest confirms `IrccLoginActivity` has the seven `configChanges`
  flags and `exported="false"`, with no new permissions or components.
- **Wave 1 red:** `./gradlew testDebugUnitTest --no-daemon --max-workers=1`
  after writing the new pure-core tests and before production types existed ->
  `:app:compileDebugUnitTestKotlin FAILED`, 105 unresolved-reference errors
  across `CookieJarTest.kt`, `DashboardClassifierTest.kt`,
  `EicStatusParserTest.kt`, and `StatusChangeDetectorTest.kt`.
- **Wave 1 green:** implemented core/Android replacements; first run had 1
  failing test assertion (a `CookieJarTest` expected string omitted the second
  added cookie); fixed the test expectation. Suite: **48 tests, 0 failures, 0
  errors** across 7 test classes.
- **Wave 2 fixes red:** added regression tests for login classification and
  parser masking first; `./gradlew testDebugUnitTest --no-daemon --max-workers=1`
  -> `BUILD FAILED in 1m 12s`, **53 tests completed, 5 failed**:
  `DashboardClassifierTest` (`detectsLoginHtmlButNotDashboardHtml`,
  `dashboardWithoutEicBlockAndGckeyPasswordFooterIsNotLoginHtml`,
  `detectsSessionExpiredWording`) and `EicStatusParserTest`
  (`ignoresCommentContainingSectionCloseBeforePanelBody`,
  `ignoresScriptContainingDivCloseInsidePanelBody`).
- **Wave 2 fixes green:** after classifier/parser changes ->
  `BUILD SUCCESSFUL in 41s`, 53 tests, 0 failures, 0 errors.
- **Full check:** `./gradlew testDebugUnitTest assembleDebug --no-daemon --max-workers=1`
  -> `BUILD SUCCESSFUL in 1m 17s`; **53 tests, 0 failures, 0 errors** across 7
  test classes (`CookieJarTest` 8, `DashboardClassifierTest` 10,
  `EicStatusParserTest` 12, `HashingTest` 2, `IrccUrlsTest` 3,
  `StatusChangeDetectorTest` 8, `TextNormalizerTest` 10).
- **APK:** `app/build/outputs/apk/debug/app-debug.apk` (2,562,457 bytes),
  debug-signed. `apksigner verify --verbose` -> `Verifies` (v2 scheme true).
  `aapt2 dump badging`: package `ca.thibaut.irccmonitor`, versionCode 1,
  versionName 1.0, targetSdk 36, launcher `MainActivity`; app-declared
  permissions remain `INTERNET` + `POST_NOTIFICATIONS` (plus WorkManager's
  merged permissions). No manifest or build-config changes in this fix pass.

### Schema v2, migration and rollback

`ircc_monitor.db` version **2**:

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

Timestamps are epoch ms. **Migration v1 → v2:** `onUpgrade` for `oldVersion < 2`
drops old index `idx_history_detected_at`, legacy `seen_entries`, legacy
`history` (and `status_state` if present), then creates the v2 schema; legacy
feed data is intentionally discarded. **Rollback:** no downgrade; clear app
data or uninstall (removes DB/prefs; Keystore key removed on uninstall).
Unreadable cookie snapshots are cleared and require Reconnect. Preferences:
`monitor_prefs` (`monitoring_enabled`, `session_state`, `last_success_at`,
`last_check_failed`) and `ircc_session` (`cookie_blob` encrypted,
`user_agent`).

## Resource note

Builds used only the Gradle wrapper (8.14.3) one at a time with
`--no-daemon --max-workers=1` and the existing constrained settings
(`-Xmx1024m`, no parallel, no cache, in-process Kotlin). Available RAM ranged
roughly 1.5–2.6 GiB during Wave 1 runs and 1.1–1.9 GiB during Wave 2 fix runs
(red, green, full check); no other Gradle/Java compile was started and no
heavy job was parallelised. No lint, emulator/device install, or
instrumentation tests were run.

## Decisions

- Working mode: Full (2026-12-30), main agent orchestrator only.
- The target is the fixed server-rendered dashboard document for the
  “Votre état du profil d’EIC” section; scope correction recorded in
  `AGENTS.md`. No runtime endpoint discovery or generic scraping.
- Authentication is always manual in the app-owned WebView; the app stores
  only the encrypted session cookie snapshot and User-Agent in app-private
  storage.

## Risks / limitations

- IRCC 2FA and session expiry controls remain authoritative; absolute expiry or
  server invalidation requires manual Reconnect. The 15-minute GET is only
  normal keep-alive activity.
- Dashboard HTML structure or login redirect/HTML behavior could drift; parser
  returns null and checks retry as transient until updated. Login HTML
  detection now requires login-specific structure (password input/field,
  session-expired wording, or explicit GCKey/CléGC form/title marker), avoiding
  false expiry from footer/menu mentions, but it remains heuristic.
- Residual accepted minor review findings, intentionally not fixed in this
  pass: #4 CookieManager background callbacks, #5 unused `isInvitation` on
  `StatusDecision.Changed`, #6 main-thread commit/rotation.
- Android framework paths (Keystore AES-GCM, WebView login/cookie flow,
  WorkManager scheduling, package-scoped broadcast UI refresh/receiver
  registration, SQLite migration, notification posting) cannot be exercised by
  JVM unit tests and still need device/emulator verification.

## Next step

Install the v1.2 APK on an Android device and verify the
owner maple-leaf launcher icon renders cleanly under circle/squircle masks with
no blank top/bottom bands, and that the existing sign-in/keep-alive/expiry/
notification behavior still works on-device. Any device issue becomes a new
task with a red regression test.
