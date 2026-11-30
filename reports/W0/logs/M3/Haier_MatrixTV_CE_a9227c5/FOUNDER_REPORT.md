# Founder Manual Device Test: build `a9227c5` (M2.6.2)

| Field | Value |
|---|---|
| Tester | Founder, by hand with the Haier Bluetooth remote. Reported in chat; no logs attached |
| Device | Haier MatrixTV CE (HRT56EU), Android 14 |
| Build | `a9227c5` (`0.4.2-m2.6.2`, PR #27 merge). Main CI 46403977464: **success** |
| Founder report | "Perfect hai ab, mene testing ki, previous issues fix hain." |

## Lead classification (physical-device evidence, founder, no logs)

| Row | Status | Note |
|---|---|---|
| F1 long-OK held toggle | **PASS** | PASS on `4789093`; the founder reports no regression |
| F2 Back sequence | **PASS** | Same as F1 |
| N1 stale page flash on Home navigation | **PASS** (founder impression) | "Previous issues fixed" |
| N2 sites not loading, P1 video source | **Fixed per founder** | Which sites now load, and any error codes, were **not reported** |
| P1 sleep/wake + fullscreen video, Locked ×10 / Unlocked ×3 | **UNVERIFIED** | Counts not reported. Needed for A-01/A-02 |
| P2 Turtlecute runs 2 and 3 | **UNVERIFIED** | Scores not reported (run 1 = 8%) |
| §3 popup (remaining cases), §7 cursor clicks, §8.6 search, restore | **UNVERIFIED** | Not itemised |

The founder's summary is recorded as his overall verdict. Rows that need a number stay UNVERIFIED until the numbers are sent (see `reports/W0/W0_NEXT_STEPS.md`, step A1).
