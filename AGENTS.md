# AGENTS.md — working rules for IRCC Monitor

Working mode: Full (2026-12-30)

Priority: this file > global machine rules (`AGENTS-GLOBAL.md`). Unclear or
conflicting: stop and ask the owner.

## 0. Project parameters (fill once)
- Install: `adb install -r app/build/outputs/apk/debug/app-debug.apk`
- Test: `./gradlew testDebugUnitTest --no-daemon --max-workers=1`
- Build: `./gradlew assembleDebug --no-daemon --max-workers=1`
- Lint/format: none configured; do not add a lint/format tool or gate.
- Full check (reviewer): `./gradlew testDebugUnitTest assembleDebug --no-daemon --max-workers=1` then `"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --verbose app/build/outputs/apk/debug/app-debug.apk`
- Integration / E2E: none configured (no emulator/device gate; would need explicit owner approval because of machine resources).
- Critical areas: `AtomFeedParser`, `RelevanceFilter`, change/dedupe detector — targeted unit tests, no coverage gate.
- Never touched: secrets, IRCC credentials/passwords, browser cookies/sessions, production config, vendored deps, generated build outputs, remote services/accounts.
- Status doc / changelog: `docs/STATUS.md` (and `docs/FEASIBILITY.md` for the feasibility decision).

## 1. Read before acting
1. This file, fully. 2. `docs/FEASIBILITY.md` and `docs/STATUS.md`. 3. The
current plan or ticket. 4. The code you are about to change.
Never modify what you have not read.

## 2. Scope
The task is the boundary, not a starting point. No "while I'm here", no
unrequested feature, refactor, dependency, service or account. An adjacent fix
that seems necessary → stop and ask. "Go ahead" authorises only the steps
explicitly listed. At the end, list what changed and confirm it was in scope.

IRCC account automation is deliberately NOT implemented. Official IRCC
authentication requires manual GCKey/Sign-In Partner + 2FA and no public
account API exists. Do not add credential storage, HTML scraping, bank/GCKey
automation, or extra features.

## 3. TDD
Red (test fails for the right reason, proof kept) → green (minimum code) →
refactor (tests still green). No production code without a test, except pure
config. Infra: the test is a smoke test (starts, healthy, answers). Legacy code:
characterisation tests first. Every bug fix starts with a red regression test.
Docs-only work: no TDD; validate by diff check and a full read.

## 4. Work units (Minimum and Full)
- One task = one branch = one closed file scope. Branch `feat|fix|test|chore|docs/<slug>`.
- Full only: one worktree per task, from up-to-date main.
- Prompt contract: goal, acceptance criteria, allowed files, forbidden files,
  TDD proof required, test commands, resource limit, report format, prohibitions.
- Sub-agents never merge, never push main, never edit the rules or the secrets.
- One owner per shared file, no overlapping edits.
- Report: Context / Change / TDD (red proof + full-suite result) /
  Self-analysis (checked, edge cases, risks, not done and why) / Risks /
  Out-of-scope. No self-analysis = rejected.

## 5. Machine limits
Do not poll continuously. Measure at project start, before a heavy job, when a
command is unexpectedly slow, or when unsure.

```bash
free -h; nproc; uptime; df -h /
ps aux --sort=-%mem | head -15
docker stats --no-stream          # if containers are in use
```

- Budget = `available` − ~1.5 GiB (or ~20 % on a big machine). Never total RAM.
- Keep one vCPU free: load average below `nproc`. Active swap = over budget.
- `available` < ~700 MiB or disk < 10 % → pause heavy work.
- One heavy job machine-wide: compile/build, full suite, browser/E2E, image
  build, install, ML run, large git operation.
- With a container stack up: one heavy agent. Without: two. Read-only agents:
  3–4 in parallel.
- Sub-agents: check for another agent's compile/test before starting; wait,
  shrink the job (`-j`, `--maxWorkers`, targeted tests) or escalate for
  sequencing. Never parallelise compiles or full suites. Never kill/renice
  another agent's processes — report the contention.
- If the project does not fit the budget: stop and report.
- On a laptop: before an unattended job, check the power source; below 50 % on
  battery the machine may suspend.

## 6. Quality gates
Pyramid: unit → integration/contract → component → E2E (critical paths only).
No merge unless the full check is green. Coverage: targeted unit tests on the
critical areas (`AtomFeedParser`, `RelevanceFilter`, change/dedupe detector),
no coverage gate. No flaky test without a ticket. No secret, no debug output,
no dead code. Every schema change: versioned migration + documented rollback.

## 7. Branch, PR, review, merge
One PR = one vertical slice (behaviour + code + test + docs). PR contains:
ticket link, context, TDD red→green proof, commands and results, screenshots for
UI, migration + rollback, risks, out-of-scope. Review: full diff file by file,
scope, tests re-run locally, security, migrations, docs; out of scope → refuse
or revert. Squash merge; `main` stays releasable. Delete branch/worktree and
clean temporary processes/containers afterwards. `docs/STATUS.md` is updated.

## 8. Code conventions
Follow the existing style; never mix two styles; use the project formatter and
never reformat unrelated code. Business constants in config, never hardcoded.
No business logic in the UI layer. Errors: stable codes + human message, never
raw stack or DB errors to users. Document units at the boundary (money, time,
timezone). No new dependency without justification and approval.

## 9. UI rules (if the project has a UI)
Users manipulate objects, never internal IDs. Server re-validates everything.
Loading / empty / error states always handled. All text through i18n; no
hardcoded colours or sizes outside the design tokens. Responsive at the project
breakpoints; keyboard and focus usable. No native alert/confirm. Draft vs
definitive submit distinct, readable preview before commit. Before/after
screenshots for any visual change.

## 10. Security and data
No secret, token or key in the repo, logs, tests or prompts. Rotate anything
that leaked; SSH instead of embedded credentials. Validate every input
server-side (type, size, ownership, permission). Rate-limit auth, password and
upload endpoints. CORS allow-list in production. Least privilege; no
god-endpoints in production. No PII in logs. Tested backups; no destructive
script without backup + explicit confirmation. No paid service, external
account or new host without approval.

App-specific rules:
- The app must never store or transmit IRCC passwords.
- The app must not read browser cookies or sessions.
- The app must not bypass CAPTCHA or MFA, and must not scrape the
  authenticated IRCC dashboard.
- The app must not log PII.
- HTTPS only for the public feed.
- The app never claims automatic account monitoring; the browser hand-off must
  honestly state that the app cannot see the browser session.

## 11. Definition of Done
- [ ] Test written first, failed for the right reason.
- [ ] Build and app start work.
- [ ] New and existing tests pass.
- [ ] Migration + rollback if the schema changed.
- [ ] No secret, no PII, no debug code.
- [ ] Docs and status/changelog updated.
- [ ] Scope respected, nothing extra.
- [ ] Report lists files and behaviours changed, with self-analysis.

## 12. Stop and ask
Ambiguous, destructive or out-of-scope request; repo/dataset delete, rename,
transfer or visibility change; secrets, SSH, firewall, production, personal
data; paid service, new account, dependency or infrastructure; force-push or
history rewrite; insufficient resources; an unresolved open decision (do not
implement it); a flaky test without a ticket; any request to add IRCC account
automation or credential handling (no supported official mechanism exists).

## 13. Repo hygiene
Delete merged branches and worktrees. No generated files, logs or
`node_modules` in commits. One coherent change per commit, Conventional
Commits. One line in the changelog for every environment change. Leave the
machine as you found it: no stray service, foreground job or temp clone. The
final deliverable APK (`/ircc-monitor-debug.apk`) is an untracked artifact, not
committed.
