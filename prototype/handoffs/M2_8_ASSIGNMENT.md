# W0 Harness M2.8 Assignment (Lead → Backup Android agent)

| Field | Value |
|---|---|
| Base | `main` @ `28848eb` (M2.7) |
| Source | `reports/W0/logs/M3/Haier_MatrixTV_CE_28848eb/FOUNDER_REPORT.md`, finding N4 |
| Scope | `prototype/w0-harness/**` and `.github/workflows/w0-harness.yml` only |
| Budget | 45 min / 3 CI runs. S1–S5 apply |
| PR title | `W0 harness M2.8: HUD shows the requested URL immediately` |
| Version | `0.4.4-m2.8` (code 10) |

## Defect N4 (root cause confirmed)

`AppState.currentUrl` is set only in `HarnessWebViewClient.onPageStarted`. After a Home navigation, the HUD URL line shows the **previous** page's URL until `onPageStarted` arrives. On the founder's TV that takes 0.5–5 s.

## Required

1. **Pending URL in the HUD.**
   - When a navigation is requested (`loadUrl`, both `fromHome` and normal; `retryPageError`; `openP1Video`; the Tests-screen page loads), set the HUD to the **requested** URL immediately.
   - While the page has not committed, show it as pending (for example "Loading · <url>" in the muted colour).
   - On `onPageStarted` / commit, show the real URL (redirects included) as today.
   - Back / forward / tab switch: show the target stack URL immediately.
   - Never show the previous page's URL for a new navigation.
2. **Keep it simple.** Prefer one small pure function, for example `HudUrlRules.display(requested, started, committed)`, with JVM tests. Do not add new ad-hoc flags to `AppState` beyond a single `requestedUrl` (or equivalent) state.
3. **Emulator gate (blocking), remote path only:**
   - Open local page A from Home, then Back to Home, then open local page B via verified D-pad + OK.
   - The **first** UI dump after OK must not contain A's URL in the HUD; it must contain B's (pending or final).
   - Use a local asset with an artificial delay (for example `shouldInterceptRequest` on a test-only `m28/slow.html` path that sleeps ~2 s on a background thread) so the race is reliably exercised.
   - The gate must FAIL on current main (show the evidence) and PASS after the fix.
4. Version `0.4.4-m2.8` (code 10).

## Rules

- All existing gates stay green on **both** push and PR at the final head. The M2.7 local-clip advisory stays advisory and last.
- No physical-device claims.
- AGENTS.md §9 report in the PR body. Do not merge. The founder merges after Lead ACCEPT.
