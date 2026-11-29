# Founder Manual Device Test (physical remote), 2026-11-30

| Field | Value |
|---|---|
| Tester | Founder, by hand with the Haier Bluetooth remote. Reported in chat; no logs attached |
| Device | Haier MatrixTV CE (HRT56EU), Android 14 |
| Build | Latest `main` at the time: **`671c6b4`** (PR #21 M3b merge), assumed. **Founder to confirm the SHA shown in Device Info.** Note: M3b did not bump `versionName`, which still reads `0.3.1-m2.4` |
| Founder summary | "If these three are fixed, I think everything else is fine." Recorded as the founder's overall impression. Individual checklist rows were **not** reported one by one, so they stay **NOT TESTED** in the formal record unless the founder confirms them |

## Findings

| # | Founder report | Lead classification | Owner / next |
|---|---|---|---|
| F1 | Holding OK does **not** hide the HUD until OK is released | **UX defect (M2.4 design).** `LongOkPolicy` toggles only on the long **UP**. On a real remote, a long press should act once the 600 ms threshold is reached, while still held (standard Android long-press behaviour) | M2.5 item 1 |
| F2 | After Example.com has been opened once, every later site opened from Home goes Back → **Example.com** → Home | **Defect (navigation model).** Home loads every URL into the **same active tab** (`AppState.pendingUrl` → `WebViewPool.loadUrl`). The tab's history and app-owned stack keep the earlier page as root. Back from it goes Home without removing it, so it stays as the first entry. This also explains the "T-07 PARTIAL" in the `254b46d` run | M2.5 item 2 |
| F3 | `adblock.turtlecute.org` shows **8%** | **Not a defect: P2 plain-WebView control (baseline).** The harness has no ad-blocker by design (test blocklist OFF). Earlier adb runs: 26% / 3% (probably incomplete). This is **one** valid founder run; P2 needs 3 complete runs. The PRD target (≥70%, d3ward, W8–9) applies to the future app with ad-block. Re-baselining to Turtlecute is the pending v1.3 change request | Founder: 2 more full runs (read the final score). QA: record in `validation-results.md` later |
| — | On launch, focus is on the Example.com list item | Expected (A1: initial focus on a non-text element) | — |
