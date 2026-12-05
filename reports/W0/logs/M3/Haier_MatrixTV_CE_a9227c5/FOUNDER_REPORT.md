# Founder + Codex Device Test: build `a9227c5` (M2.6.2)

| Field | Value |
|---|---|
| Device | Haier MatrixTV CE (HRT56EU), Android 14 |
| Build | `a9227c5` (`0.4.2-m2.6.2`, PR #27 merge). Main CI 46403977464: **success** |
| Founder, first report | "It is perfect now, I did the testing, the previous issues are fixed." (translated from Roman Urdu) |
| Founder, correction | "I made a mistake. I installed the app again and now I found issues." (translated from Roman Urdu) **The first report is withdrawn** |
| Codex quick run | `codex-quick/CODEX_QUICK_REPORT.md` (adb-driven on the physical TV) |

## Status (physical device)

| Row | Status | Note |
|---|---|---|
| F1 long-OK held toggle | **PASS** | From `4789093`; `LONG_OK_DETECTED phase:held` also appears in this log |
| F2 Back sequence | **PASS** | From `4789093` |
| N1 stale page between sites | **PASS** | Codex C, screenshots |
| P1 video playback / fullscreen | **FAIL** | "Unable to play media". Root cause R1 (paused timers), H2 codec possible |
| P1 idle ×10 / ×3 | **BLOCKED** | Needs playback |
| N2 YouTube | **FAIL** | Skeleton only (R1) |
| P2 Turtlecute ×2 | **FAIL / no score** | Timer-driven test never finished (R1). Earlier P2 numbers discarded (see `LEAD_ANALYSIS.md`) |
| Error panel on device | **NOT TESTED** | No trigger occurred |

Analysis: `LEAD_ANALYSIS.md`. Fix: `prototype/handoffs/M2_7_ASSIGNMENT.md`.
