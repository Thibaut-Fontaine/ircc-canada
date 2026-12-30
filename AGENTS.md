# AGENTS.md — working rules for IRCC Monitor

Working mode: Full (2026-12-30)

Priority: this file > global machine rules. Unclear or conflicting: stop and ask
the owner.

## 0. Project parameters
- Target: single-purpose native Android app (Kotlin) monitoring the
  authenticated IRCC dashboard endpoint that renders the
  **“Votre état du profil d’EIC”** section.
- Package / applicationId: `ca.thibaut.irccmonitor`
- Install: `adb install -r app/build/outputs/apk/debug/app-debug.apk`
- Test: `./gradlew testDebugUnitTest --no-daemon --max-workers=1`
- Build: `./gradlew assembleDebug --no-daemon --max-workers=1`
- Lint/format: none configured; do not add a lint/format tool or gate.
- Full check (reviewer): `./gradlew testDebugUnitTest assembleDebug --no-daemon --max-workers=1`
  then `"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --verbose app/build/outputs/apk/debug/app-debug.apk`
- Integration / E2E: none configured; no emulator/device gate without explicit
  owner approval.
- Critical areas: verified API client, session/token persistence and rotation,
  keep-alive scheduling, expiry detection, status change/dedupe detector.
- Never touched: secrets, IRCC passwords, external-browser cookies/sessions,
  production config, vendored deps, generated build outputs, remote
  services/accounts.
- Status doc / changelog: `docs/STATUS.md`
- Worktrees: only under `/home/thibaut/ircc-canada/.worktrees/<slug>` (inside
  the project, gitignored). Never create, use, or ask for access to sibling or
  outside folders.
- Superseded scope: the earlier public-news feed and manual-only account
  hand-off are no longer the product. Existing code/docs from that version are
  legacy and must be removed or replaced when implementing this scope.

## 1. Product scope — what the app must do

1. **Connect**: a button opens an embedded WebView on the official IRCC
   account/secure-account page.
2. **Manual authentication**: the user signs in with GCKey or Sign-In Partner
   and completes 2FA. The app must never see, read, or store the password, and
   must never bypass 2FA, CAPTCHA, or any security control.
3. **Session storage**: after login, the app keeps the authenticated session
   tokens/cookies in app-private storage (`allowBackup=false`, no logs, no
   external transmission except to IRCC).
4. **Verified fixed source, fixed parser**: the verified source is
   `GET https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard`
   (authenticated, `text/html;charset=ISO-8859-1`). The section is
   server-rendered; no separate JSON/XHR API serves it. The app calls this fixed
   endpoint directly and parses only the known fixed structure
   (`<h2>Votre état du profil d’EIC</h2>` followed by the next
   `panel-body`; optional English heading fallback). The app must NOT do generic
   HTML scraping, extract arbitrary account data, guess/discover endpoints at
   runtime, or inspect markup beyond that fixed section.
5. **Check + keep-alive**: WorkManager periodically calls the verified API
   endpoint with the stored session and the same headers/User-Agent the website
   uses. Those authenticated calls both read the current status and emulate
   normal website activity so IRCC keeps the token active. Rotated
   cookies/tokens returned by responses must be persisted.
6. **Change detection**: read only the status field from the API response. Keep
   the minimal last status/hash locally for comparison and dedupe. When it
   changes — especially `Vous êtes un candidat` → invitation to apply (ITA) —
   send an Android notification and add one entry to notification history.
7. **Expiry**: if the API returns a login redirect, 401, or an auth error, mark
   the session expired and show **Reconnect**. Transient network/server errors
   are retried and do not mark the session expired.
8. **Minimal UI only**:
   - Monitoring ON/OFF switch,
   - IRCC session indicator with Connect / Reconnect,
   - Notification history.
9. **Out of scope**: public-news monitoring, external server, paid service,
   analytics, ads, extra features, extra permissions, password storage, reading
   another browser’s cookies, 2FA/CAPTCHA bypass, generic dashboard scraping or
   extracting data beyond the IEC status.

## 2. Read before acting
1. This file, fully. 2. `docs/STATUS.md` 3. The current plan/ticket. 4. The code
you are about to change. Never modify what you have not read.

## 3. TDD
Red (test fails for the right reason, proof kept) → green (minimum code) →
refactor (tests still green). No production code without a test, except pure
config. Docs-only work: no TDD; validate by diff check and a full read. Every
bug fix starts with a red regression test.

## 4. Work units
- One task = one branch = one closed file scope. Branch `feat|fix|test|chore|docs/<slug>`.
- Worktree: `/home/thibaut/ircc-canada/.worktrees/<slug>` from up-to-date `main`.
- Prompt contract: goal, acceptance criteria, allowed files, forbidden files,
  TDD proof required, test commands, resource limit, report format, prohibitions.
- Sub-agents never merge, never push main, never edit this file or secrets.
- One owner per shared file; no overlapping edits.
- Report: Context / Change / TDD (red proof + full-suite result) / Self-analysis
  (checked, edge cases, risks, not done and why) / Risks / Out-of-scope. No
  self-analysis = rejected.

## 5. Machine limits
- Do not poll continuously. Check memory/CPU/disk before heavy jobs, when a
  command is unexpectedly slow, or when unsure.
- Budget = available − ~1.5 GiB. One heavy job at a time (compile, full test,
  build, emulator/E2E). Never parallelise builds. Never kill/renice another
  agent’s processes.
- Run Gradle with `--no-daemon --max-workers=1`; no lint or emulator without
  explicit owner approval.
- If the job cannot fit the budget, stop and report.

## 6. Quality gates
- Unit tests on critical areas: API client/parsing of the verified response,
  token/session persistence and rotation, expiry detection, keep-alive
  scheduling logic, status change/dedupe detection.
- No merge unless the full check is green.
- No secret, no token/cookie in logs or tests, no debug output, no dead code.
- Schema changes: versioned migration + documented rollback.

## 7. Branch, review, merge
- One vertical slice per task (behaviour + code + tests + docs).
- Review full diff file by file: scope, tests re-run, security, migrations, docs;
  out-of-scope changes are refused or reverted.
- Squash merge to `main`; delete merged branches/worktrees; clean temporary
  processes. `docs/STATUS.md` is updated.

## 8. Code conventions
- Follow existing style; never reformat unrelated code.
- Business constants in config, not hardcoded in UI. No business logic in UI.
- Errors: stable codes + human message; never raw exceptions/tokens to users or
  logs.
- Document units/timezone at boundaries. No new dependency without approval.

## 9. UI rules (if the project has a UI)
- Only the three required areas: monitoring switch, IRCC session indicator with
  Connect/Reconnect, notification history.
- Loading / empty / error / expired states always handled.
- All text through string resources; colors/sizes through design tokens.
- No extra screens, settings, onboarding, or features.

## 10. Security and data
- No secret, token, cookie, header, or password in the repo, logs, tests, or
  prompts. Never log API responses or account data.
- App-private storage only; `allowBackup=false`; HTTPS only; no cleartext.
- Session tokens may only be sent to the verified IRCC API host over HTTPS.
- Do not read cookies/sessions from the user’s external browser.
- Do not bypass CAPTCHA, MFA, or any IRCC security mechanism.
- Only parse the verified fixed dashboard section structure; no generic HTML
  scraping, no arbitrary account data extraction.
- The app never claims automatic login; authentication is always manual.

## 11. Definition of Done
- [ ] Endpoint and fixed response structure verified and documented before app implementation.
- [ ] Test written first, failed for the right reason.
- [ ] Build and tests pass; APK verified and installable.
- [ ] Session storage/restore and keep-alive behavior work as specified.
- [ ] Change detection + dedupe + expiry/reconnect work as specified.
- [ ] No secrets/PII in logs or repo; no password storage or 2FA bypass.
- [ ] Docs and status/changelog updated.
- [ ] Scope respected, nothing extra.
- [ ] Report lists files and behaviours changed, with self-analysis.

## 12. Stop and ask
- Ambiguous, destructive, or out-of-scope request.
- Unverified API endpoint/response shape, or inability to verify the token/expiry
  behavior.
- Any request to add generic HTML scraping, extract arbitrary account data,
  bypass 2FA/CAPTCHA, read external-browser sessions, or store IRCC passwords.
- Insufficient resources, unresolved open decision, or a flaky test without a
  ticket.

## 13. Repo hygiene
- Delete merged branches and worktrees. No generated files, logs, or build
  output in commits. One coherent change per commit, Conventional Commits.
- Leave the machine as found: no stray services, foreground jobs, or temp
  processes. The final deliverable APK is an untracked artifact, not committed.
