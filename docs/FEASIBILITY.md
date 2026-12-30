# IRCC Monitor — Feasibility Note

Date: 2026-12-30
Status: Verified discovery and decision recorded

## Goal

A deliberately tiny native Android app (Kotlin, WorkManager, encrypted local
storage) that monitors the authenticated IRCC IEC profile status — the
**“Votre état du profil d’EIC”** section — and notifies the user when it
changes, especially on an invitation to apply. Authentication is always manual
in an embedded WebView; no password storage and no 2FA/CAPTCHA bypass.

## What was verified

Discovery was performed from the owner's real authenticated browser session on
2026-12-30; login was not repeated by the implementation agent.

### Target page and server-rendered response

- Authenticated target page:
  `https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard`
- The page is **server-rendered HTML**: HTTP 200,
  `Content-Type: text/html;charset=ISO-8859-1`, approximately 34,376 bytes.
- There is **no separate JSON/XHR API** serving the “Votre état du profil
  d’EIC” section. Re-fetching the dashboard document is the only response that
  contains the status phrase.
- Other observed XHRs were an unrelated `sitemenu` request and
  `/mycic/sessionAlive`. The latter returned HTTP 405 on GET and no page script
  referenced it, so it is ignored. The authenticated dashboard GET itself,
  repeated every 15 minutes, is used as keep-alive activity.
- The exact verified block (French, ISO-8859-1 decoded) is:

```html
<section class="panel panel-default dashboard-panel">
<div class="panel-heading">
<h2 class="panel-title display-inline-block">Votre état du profil d'EIC</h2>
<section class="visible-inline" role="complementary">
<a href="#" class="wb-lbx wb-lbx-inited wb-init" id="helpStatus-icon">
<span class="fa fa-lg fa-question-circle"></span><span class="wb-inv"> Aide</span>
</a>
<script nonce="">{const idIconBtn=document.getElementById('helpStatus-icon');if(idIconBtn){idIconBtn.addEventListener('click',(event)=>{event.preventDefault();helpModal('helpStatus');});}}</script>
<div id="helpStatus" class="mfp-hide modal-dialog modal-content overlay-def">
<header class="modal-header"><h2 class="modal-title">Aide</h2></header>
<div class="modal-body">
<p>L'état de la demande vous permettra de savoir&nbsp;:</p><ul>	<li>si nous avons reçu votre demande;</li>	<li>si nous traitons votre demande;</li>	<li>si nous avons retiré ou annulé votre demande;</li>	<li>si nous avons pris une décision finale.</li></ul>
</div>
</div>
</section>
</div>
<div class="panel-body"><p></p><p>Vous êtes un candidat. Vous recevrez un message si vous êtes invité à présenter une demande. </p></div>
</section>
```

- Current status text parsed from `.panel-body`:
  `Vous êtes un candidat. Vous recevrez un message si vous êtes invité à présenter une demande.`

### Sign-in flow and session constraints

- The flow starts at the official French account page
  `https://www.canada.ca/fr/immigration-refugies-citoyennete/services/demande/compte.html`,
  which links to GCKey or a Canadian Sign-In Partner. After manual sign-in and
  2FA, the browser reaches the dashboard above.
- The older owner-supplied URL
  `https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard#messageDashboardTable`
  redirects to `https://ircc.canada.ca/` when accessed unauthenticated (curl
  observation on 2026-12-30); an authenticated browser session reaches the
  dashboard page.
- After sign-in, IRCC may land on an authenticated MyCIC landing page such as
  `/mycic/start`, `/mycic/home`, or the `/mycic` root instead of
  `/mycic/dashboard`. v1.1 detects those fixed landing pages on the same HTTPS
  host and loads the verified `/mycic/dashboard` URL once; it does not redirect
  from login, terms, GCKey/SAML, error, expired, logout, or exit pages. The
  verified endpoint and parser below are unchanged.
- GCKey is reached through `clegc-gckey.gc.ca` and SAML/SSO redirects.
- IRCC requires GCKey two-factor authentication each time and closes inactive
  sessions after a number of minutes:
  https://www.canada.ca/en/immigration-refugees-citizenship/services/application/account.html
  and https://www.canada.ca/en/immigration-refugees-citizenship/services/application/two-factor-authentication.html
- GCKey uses session cookies active while signed in
  (https://clegc-gckey.gc.ca/j/eng/IN-01).

## Decision

1. Keep authentication manual and embedded: `IrccLoginActivity` opens an
   official IRCC account start page in an app-owned `WebView`. The user signs in
   with GCKey or a Sign-In Partner and completes 2FA. The app has no JavaScript
   interface, no password capture/storage, no autofill capture, no SSL bypass,
   and no login automation.
2. After the dashboard is reached, capture only the IRCC dashboard session
   cookie header and the exact WebView User-Agent. Encrypt the cookie header
   with an Android Keystore AES-256-GCM key in app-private storage
   (`allowBackup=false`); persist rotated cookies from `Set-Cookie` response
   headers. Never log cookies, URLs, HTML, tokens, or credentials.
3. Poll the **fixed verified endpoint**
   `GET https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard` from
   WorkManager every 15 minutes (5-minute flex, `CONNECTED`, exponential
   backoff 30 s), sending the stored `Cookie` and WebView `User-Agent` plus
   fixed `Accept`, `Accept-Language`, and `Cache-Control: no-cache` headers.
   Use `HttpURLConnection` with redirects disabled, HTTPS only, 15 s / 20 s
   timeouts, and a 2 MiB cap. This authenticated GET also serves as the session
   keep-alive; `/mycic/sessionAlive` is not called.
4. Decode the body using the `Content-Type` charset (`ISO-8859-1` for this
   endpoint), not UTF-8. Parse only the fixed verified server-rendered HTML
   structure — `<h2>Votre état du profil d'EIC</h2>` (English fallback
   `Your IEC profile status`, curly/straight apostrophe and NBSP tolerance)
   followed by the next `<div class="... panel-body ...">` — normalizing its
   inner HTML to plain text. HTML comments, `<script>` and `<style>` regions
   are masked before scanning so they cannot affect depth or status text. There
   is no runtime endpoint discovery, generic dashboard scraping, or DOM zone
   extraction. This is the scope correction
   approved by the owner in `AGENTS.md` after verifying that only dashboard
   HTML serves the status.
5. Treat HTTP 401, a 3xx `Location` to a login/SSO/GCKey/Canada.ca page, or a
   200 login page without the EIC block as **expired**: mark the session
   `EXPIRED`, clear the encrypted snapshot and app WebView cookies, and wait for
   manual **Reconnect**. Treat 5xx, 429, I/O/timeout, other non-200 statuses, or
   a 200 **non-login** page without the EIC block as **transient**: keep the
   session state, record failure, and retry (a 200 login page without the EIC
   block is expired, as above).
6. On a successful check, merge `Set-Cookie` rotation (add/replace/delete on
   `Max-Age=0`) into the stored encrypted header, apply the raw `Set-Cookie`
   values to the app WebView cookie jar, and compare the normalized status text
   hash with the stored baseline/state. The first status is a baseline with no
   notification; later changes insert one history row in the same SQLite
   transaction and post one notification (`ircc_iec_status`, high importance,
   stable ID `1001`). Invitation wording is distinguished from the candidate
   sentence “Vous êtes un candidat. Vous recevrez un message si vous êtes
   invité à présenter une demande.”, which must not trigger the invitation
   notification.
7. Minimal UI only: monitoring switch, IRCC session indicator with
   Connect/Reconnect and last-checked timestamp, and notification history.
   Schema `ircc_monitor.db` version 2 (`status_state`, `history`) with a
   destructive v1 → v2 migration dropping legacy news tables.

## Superseded

The earlier decision to monitor only the public IRCC Newsroom Atom feed and
offer a manual external-browser hand-off was superseded by the owner's scope
redefinition (2026-12-30). The public-news code, resources, strings, tests,
and schema v1 tables were removed/replaced by this implementation.

## Limitations

- IRCC 2FA and session expiry controls remain authoritative. The 15-minute
  dashboard GET acts only as normal website activity; absolute session expiry or
  server-side invalidation still requires manual Reconnect.
- Authentication can never be automatic; GCKey requires 2FA each sign-in.
- The parser and login-expiry classifier depend on the verified HTML/redirect
  behavior. If IRCC changes the EIC heading or `panel-body` structure, parsing
  returns null and checks retry as transient until the app is updated.
- Android framework paths (Keystore AES-GCM encryption, WebView login/cookie
  capture, WorkManager scheduling, UI refresh broadcast, SQLite migration,
  notifications) are not executable in pure JVM unit tests and require
  device/emulator validation.
