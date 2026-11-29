# W0 Harness M2.5: Assignment (Lead → Android agent)

| Field | Value |
|---|---|
| Author | Lead Orchestrator, 2026-11-30 |
| Source | Founder manual remote test: `reports/W0/logs/M3/FOUNDER_MANUAL_2026-11-30.md` (F1, F2) |
| Type | Founder-reported device defects (the "priority interrupt" rule of `M3_ASSIGNMENT.md` §0). No new features |
| Start | Current `main` (`c341903` or later). New branch, one PR titled **"W0 harness M2.5: long-OK on hold + Home navigation root"** |
| Budget | 2 h, at most 6 CI runs. `BACKUP_AGENT_PROTOCOL.md` S1–S5 apply |
| Status | OPEN |

## Items

1. **F1, long-press OK acts while held.** In `LongOkPolicy`, toggle the HUD **once** as soon as a matching held press reaches ≥600 ms. That is the first repeat DOWN whose duration is ≥600 ms (or that carries `FLAG_LONG_PRESS`). Do not wait for UP. After a toggle, consume the remaining repeats and the UP, with no second toggle, no click and no replayed DOWN. Short presses are unchanged (buffered DOWN replayed on short UP). Keep 23/66/160, the cursor-mode and Menu behaviour, the `LONG_OK_DETECTED` log (add `"phase":"held"`), and JVM tests (toggle at the threshold, no double toggle on UP, 599/600 ms boundaries). Update the emulator M2.4 check so it asserts the toggle happens **before** the UP event.
2. **F2, a URL opened from Home starts a fresh navigation root.** When Home opens a URL (typed or from the test list) into the active tab, Back from that page must return to **Home**, not to pages opened in earlier Home sessions. Clear the tab's WebView history and the app-owned stack for that tab once the new page commits (e.g. at the first `doUpdateVisitedHistory` / `PAGE_FINISHED` for that load). Links followed **inside** the page still build history normally (Wikipedia → English → Back → portal → Back → Home). Session restore, tabs, popup-lab and SW-lab paths must keep their current behaviour. Log `HOME_NAV_ROOT {tabId,url}`. Add a blocking emulator check: open Example.com, Back to Home, open Wikipedia, follow one link, then Back, Back, Back. Expected: portal, then Home, then app exit (**no** Example.com step).
3. **Bump the version** to `0.4.0-m2.5` (M3b left it at `0.3.1-m2.4`, so builds cannot be told apart in Device Info).

## Rules

- Edit only `prototype/w0-harness/**` and `.github/workflows/w0-harness.yml`.
- A/B/C/M2.4 gates stay blocking and green. B8c/B8d stay advisory.
- No physical-device PASS claims; the founder re-tests with the remote.
- End with the AGENTS.md §9 report in the PR body. Do not merge.
