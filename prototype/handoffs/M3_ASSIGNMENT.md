# W0 Harness M3: Assignment (Lead → Android agent)

| Field | Value |
|---|---|
| Author | Lead Orchestrator, 2026-11-29 |
| Spec | `prototype/HARNESS_BRIEF.md` §5.6–§5.9 and §9 (M3 row). This note only **orders and scopes** that work; it adds no new features |
| Authority | F-01 (W0 authorised) plus the founder's choice of a "Full W0 harness". M3 is part of that harness, not W1 |
| Assignee | The Android agent chosen by the founder (recommended: the **Backup**, which delivered M2.2 and M2.3). Per `BACKUP_AGENT_PROTOCOL.md` §5, ownership has returned to "Android Engineer". Only one agent works on the harness at a time |
| Start condition | PR #16 (M2.3) is **merged**. Branch from the current `main` |
| Status | OPEN |

## 0. Hard rules (unchanged)

- Edit only `prototype/w0-harness/**` and `.github/workflows/w0-harness.yml`. Do not touch `app/`, the PRD/TECH_SPEC, `docs/validation/**` or `reports/**`.
- The harness itself makes **no network requests**. Use local pages through `WebViewAssetLoader` only. **No real filter lists** (licence risk, see the audit). There is no signing keystore in the repo.
- No physical-device PASS claims. Emulator results are **emulator** evidence. Use the statuses PASS / FAIL / BLOCKED / NOT TESTED / UNVERIFIED.
- Existing A (M1.1) and B (M2) emulator suites stay green. A regression there blocks the PR.
- **Priority interrupt:** if the founder's device run of M2 finds a harness bug, pause M3, fix it as a small separate M2.x PR, then resume.
- `BACKUP_AGENT_PROTOCOL.md` stuck triggers S1–S5 apply. Finish with the AGENTS.md §9 report.

## 1. M3a: first PR (title "W0 harness M3a")

| # | Item | Brief § | Done when |
|---|---|---|---|
| 1 | **N4:** replace the d3ward entry in `assets/test-urls.json` and README §1 with `https://adblock.turtlecute.org`, labelled "P2 adblock reference (Turtlecute)". d3ward is archived (F-H7, PR #11) | — | Grep for `d3ward` in `prototype/w0-harness` returns only historical notes |
| 2 | **Evidence bundle:** `run-m2.sh` (and the new `run-m3.sh`) end by writing a `SUMMARY.md` (marker PASS/FAIL table + build SHA + device props) and a **single archive** of the out folder (`tar.gz`; `zip` if available). The founder uploads one file instead of dozens of PNG/log files | §6 | Both scripts produce the archive. CI runs the script on the emulator and uploads the archive as an artifact |
| 3 | **Alt flavor on the emulator:** the alt APK install in the emulator job is still "best-effort failed". Find the cause, fix it, and run at least the A smoke tests on alt. Timebox 1 h / 2 CI runs; if it is not fixed, mark it **UNVERIFIED**, explain why and continue | §3.1 | Alt installs and its smoke test passes, or there is a documented UNVERIFIED |
| 4 | **Popup / new-window lab** (P8, T-06): `setSupportMultipleWindows(true)`, `onCreateWindow`, the 3 popup policies, own last-OK-press timestamp with the 800 ms gesture rule (FR-45), and the **7 local pages on two distinct local origins** including C-30 (popunder + cross-origin redirect) and the `window.opener` round-trip. Log per event: live-instance count, first URL of the transient WebView, gesture age, decision | §5.6 | Every page × policy runs on the emulator via adb hooks. Log markers are asserted, and live WebViews never exceed the cap |
| 5 | **Network + Safe Browsing** (P5 harness part, T-15), both flavors: zero harness-initiated requests on first run, the "Airplane test" button with a `shouldInterceptRequest` non-local counter equal to 0, a Safe Browsing toggle logging state before/after (do **not** call `getSafeBrowsingPrivacyPolicyUrl`), and the alt runtime-enable result | §5.8 | Emulator checks pass on standard. Alt passes if item 3 succeeded, otherwise it is marked |
| 6 | **Hooks, Tests screen, checks:** adb hooks for 4 and 5, Tests-screen entries reachable by D-pad, a new emulator **C-suite** (`tools/emulator-m3-checks.sh`) and `tools/run-m3.sh` for the device | §7 | The C-suite is blocking in CI. The README has an M3 section (controls, hooks, expected markers) |

**M3a done:** CI green on the final head (build + A + B + C). Artifacts `w0-harness-<sha>`, `w0-harness-bench-<sha>` and the emulator evidence including the archive exist. §9 report.
**Budget:** about 1 working day, at most 12 CI runs. If it is exceeded, stop and report (S1/S2).

## 2. M3b: second PR, only after M3a is merged

| # | Item | Brief § |
|---|---|---|
| 1 | **Service-worker probe + test blocklist** (P7, P2 reference): at most 20 fake test hostnames in `assets/test-blocklist.txt`, **off by default** (so with it off the harness is the plain-WebView control for P2 on Turtlecute). Blocked counts with and without `ServiceWorkerControllerCompat` interception, behind the feature checks. On unsupported devices it must skip, log and not crash | §5.7 |
| 2 | **Cursor mode (basic)** (T-08, R-11): an overlay `View` cursor, (a) synthetic touch vs (b) hover/mouse injection, frame-time distribution via Choreographer, and a toggle key | §5.9 |
| 3 | C-suite and `run-m3.sh` extended, README updated | §7 |

Budget: about 1 working day, at most 10 CI runs.

## 3. What the founder can run after each part

| After | Device tests |
|---|---|
| M3a | P8, T-06, P5 (harness part), T-15, plus Turtlecute P2 control from the test list |
| M3b | P7, T-08 |
