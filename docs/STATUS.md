# IRCC Monitor — Status

Last updated: 2026-12-30

## Current state

Wave 0 bootstrapped on `main`: working mode Full, project rules in
`AGENTS.md`, `.gitignore`, feasibility decision in `docs/FEASIBILITY.md`, and
this status doc. No app code or APK yet.

## Planned waves

| Wave | Scope | State |
|---|---|---|
| Wave 0 | Bootstrap: rules, `.gitignore`, feasibility note, status doc | Done |
| Wave 1 | Implementation in worktree branch `feat/android-monitor` | Planned |
| Wave 2 | Independent review in a separate worktree | Planned |
| Merge | Squash merge to `main`, cleanup branch/worktree | Planned |

## Resource note

At bootstrap time the machine was memory-constrained: available ~1.5–1.8 GiB
with Firefox using several GiB and active swap. Heavy Gradle builds must be
sequenced one at a time and only when within budget (`available` − ~1.5 GiB).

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

Wave 1: implement the Android app in a worktree on branch
`feat/android-monitor` (Kotlin, WorkManager, local storage, Atom feed
monitoring, relevance filter, dedupe/change detection, browser hand-off), with
TDD red→green proof and unit tests on the critical areas.
