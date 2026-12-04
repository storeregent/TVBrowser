# Founder Manual Device Test: build `4789093` (M2.5)
> Translated to English on 2026-12-03. Original wording: commit `8b55834`. Line numbers cited by older reports refer to that commit.

| Field | Value |
|---|---|
| Tester | Founder, by hand with the Haier Bluetooth remote. Reported in chat; **no logs attached yet** |
| Device | Haier MatrixTV CE (HRT56EU), Android 14 |
| Build | `4789093` (`0.4.0-m2.5`, PR #24 merge) |
| Test list | Lead chat message: Tests 1–6 (long-OK, Back, P1, popup, cursor, misc) |
| Main CI for this SHA | Run 46326888365: build, JVM and M2.5 emulator checks PASS. **A3 FAIL** caused by blind D-pad counting in `emulator-m1.1-checks.sh`: focus landed on "Mark step". Script flake, not app (see M2.6) |

## Founder report (verbatim summary, translated from Roman Urdu)

```
1a ✅ 1b ✅ 1c ✅ 1d ✅ 1e ✅ 1f ✅
2 (standard) ✅  2 (alt) ✅
3 no video site is loading
4: same ✅ cross ✅
5: when the cursor is on, the page does not scroll; even with the pointer at the bottom and down held pressed, it still does not scroll
6: search std/alt | restore | turtlecute: not loading
New: site A → Back → Home → site B: first A shows for a short while, then B opens
New: some sites open; YouTube / Turtlecute / video sites do not open
General: the app does not feel like the work of a professional team, it feels like a "jugaad" (makeshift hack)
```

The founder answered two follow-up questions, which settle the two "New" lines: the old page **flashes** before B loads (B does load), and **some** sites load while others do not.

## Lead classification (physical-device evidence, founder, no logs)

| Row | Status | Note |
|---|---|---|
| F1 long-OK held toggle (1a–1f) | **PASS** | M2.5 fix confirmed on the real remote. Held repeats do arrive from the Haier remote |
| F2 Back sequence, standard + alt | **PASS** | M2.5 fix confirmed |
| P1 fullscreen video, Locked/Unlocked | **BLOCKED** | Google's `gtv-videos-bucket` now returns HTTP 403 for every object, so the harness video URL is dead. Other video sites also failed to load (see N2) |
| §3 popup lab: `same`, `cross` | **PASS** | Other cases (cross → Back/Allow, delayed, policy 3, popup Back) **NOT TESTED** |
| §7 cursor: movement | Observed working | `synthetic_touch` / `mouse_hover` click results **NOT TESTED** (not reported) |
| §7 cursor: edge auto-scroll | **Not in W0 scope** | M3b cursor is basic. Edge auto-scroll is a PRD v1 requirement (PRD line 47, Input W3–4). Recorded as a W1 input requirement, not a W0 defect |
| §8.6 Wikipedia search, standard/alt | **UNVERIFIED** | Report unclear ("it is not loading", translated from Roman Urdu) |
| Restore after force-stop | **NOT TESTED** | Not reported |
| P2 Turtlecute (runs 2 and 3) | **BLOCKED** | Page did not load. It loaded on `671c6b4` (8%), so this is a possible regression or a network/site issue (see N2) |

## New findings

| # | Finding | Lead analysis | Owner |
|---|---|---|---|
| N1 | Opening site B from Home briefly shows the **previous** page A first | **UX defect.** Home navigations reuse the same live WebView (`WebViewPool.loadUrl`). The Browser screen re-attaches it with A's last rendered frame still visible until B commits. Pre-existing (before M2.5 the stale page was Example.com). There is no loading state | M2.6 item 3 |
| N2 | YouTube, Turtlecute and video sites do not load; other sites do | **UNVERIFIED cause.** Static reading of the code finds nothing site-specific. Candidates: main-frame HTTP errors, which the harness does **not** log (`onReceivedHttpError` is missing) and does not show (the user sees the stale page from N1 or a blank page); slow loads hidden by N1; UA/site behaviour; device network. A session-log export from the device is needed | M2.6 item 4 + founder Export-all zip |
| N3 | "Feels like jugaad, not a professional team" | Partly by design: W0 is a throwaway test rig (F-03) with debug labels, test buttons and no design system or loading states. Partly real technical debt: patch-on-patch milestones, a 1,100-line `WebViewPool`, a global mutable `AppState`, 20 shell scripts with blind D-pad counting, CI flakes. Acceptable for a harness, **not** acceptable as a W1 base | Founder decision: independent expert review (`reports/W0/EXPERT_REVIEW_BRIEF.md`) |

## Still needed from the founder

1. Reproduce N2 once: open YouTube and Turtlecute and wait 30 s on each. Then go to Home → **Logs** → **Export all**. Codex runs `tools/pull-logs.sh` (or copies the zip with adb) into `reports/W0/logs/M3/Haier_MatrixTV_CE_4789093/`. This is needed to diagnose N2.
2. After M2.6: rerun P1, Turtlecute ×2, the remaining popup cases, restore and §8.6.
