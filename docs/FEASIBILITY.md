# IRCC Monitor — Feasibility Note

Date: 2026-12-30
Status: Decision recorded (verified)

## Goal

A deliberately tiny native Android app (Kotlin, WorkManager, local storage)
that monitors official IRCC announcements and gives a secure manual browser
hand-off for the user's IRCC account.

## What was checked

### Account access (MyCIC dashboard)

- The owner-supplied URL
  `https://onlineservices-servicesenligne.cic.gc.ca/mycic/dashboard#messageDashboardTable`
  currently redirects to the IRCC homepage `https://ircc.canada.ca/`
  (observed with curl on 2026-12-30).
- The current official account entry point for work permits including IEC is
  the IRCC secure account page:
  https://www.canada.ca/en/immigration-refugees-citizenship/services/application/account.html
- That page offers GCKey or Canadian Interac Sign-In Partner. The GCKey route
  goes through `clegc-gckey.gc.ca` and SAML SSO.
- IRCC says GCKey two-factor authentication is mandatory **each time** for the
  IRCC secure account:
  https://www.canada.ca/en/immigration-refugees-citizenship/services/application/two-factor-authentication.html
- IRCC says sessions are closed after inactivity for security
  (https://www.canada.ca/en/immigration-refugees-citizenship/services/application/account.html):
  "For security, your session will be closed if it's inactive for a certain
  number of minutes. Sign in again."
- The GCKey privacy notice says GCKey uses only session cookies active while
  signed in (https://clegc-gckey.gc.ca/j/eng/IN-01, Terms and Conditions page).
- IRCC account terms require the user to keep identification number(s)
  confidential and not share them, and say access can be revoked for failure to
  abide by the terms (https://ircc-services.canada.ca/cxp/s/terms, new IRCC
  portal terms; legacy secure-account terms are likewise account-specific).
  These terms do not explicitly say "no scripts"; the accurate finding is that
  no public IRCC API or sanctioned machine-readable feed for MyCIC
  messages/documents/status was found, automation would require handling
  credentials/2FA or reverse-engineered HTML/session handling, and that is
  incompatible with the owner's no-password/no-bypass/no-fragile-workaround
  constraints.

### Public announcements

- No public IRCC API for MyCIC messages, letters, documents or
  work-permit/IEC status was found.
- The only official public machine-readable source identified is IRCC's own
  Newsroom RSS/Atom feed.
- Official IRCC RSS page:
  https://www.canada.ca/en/immigration-refugees-citizenship/news/rss.html
- Feed URL:
  `https://api.io.canada.ca/io-server/gc/news/en/v2?dept=departmentofcitizenshipandimmigration&sort=publishedDate&orderBy=desc&publishedDate%3E=2021-07-23&pick=50&format=atom&atomtitle=Immigration,%20Refugees%20and%20Citizenship%20Canada`
  (Atom, IRCC department filter). Observed HTTP 200 on 2026-12-30 with entries.

## Decision

1. Automatically monitor the official IRCC Newsroom Atom feed in the background
   with WorkManager, filter for IEC / Working Holiday / Young Professionals /
   work permits / eligibility & application procedures / immigration policy
   changes, store seen state and notification history locally, notify only
   new/changed relevant items, dedupe, baseline first run without flooding.
2. Do NOT automate login, scrape the authenticated dashboard, store passwords,
   read browser cookies, or bypass 2FA/CAPTCHA. Provide a minimal secure
   alternative: an "Open IRCC account" hand-off to the official secure-account
   page in the user's browser (manual login + 2FA, browser preserves its own
   session), with an honest indicator that the app cannot see the browser
   session. The app never claims automatic account monitoring.

## Limitation

New IRCC messages, letters, documents and work-permit/IEC status changes are
**not** detected automatically; the user must check them manually via the
browser hand-off. Only official announcements are monitored in the background.

Any future attempt to add account automation would need explicit owner approval
and a supported official mechanism; none exists today.
