# W0 Harness M2.4 + M3a + M3b: Founder Device Test Checklist (final W0 device run)

| Field | Value |
|---|---|
| Owner | Lead Orchestrator (checklist). The founder runs the tests and owns the results |
| Build | `main` **after PR #21 (M3b) is merged** (the M3b version or higher; check Device Info). Artifacts `w0-harness-<sha>` (standard + alt debug) and `w0-harness-bench-<sha>`. *(Updated 2026-11-30: the `254b46d` run repeated the M2 checklist and did not run this one.)* |
| Device | Haier MatrixTV CE (HRT56EU), Android 14, 32-bit, 1.4 GB, Bluetooth remote |
| Evidence folder | `reports/W0/logs/M3/Haier_MatrixTV_CE_<shortSHA>/`. **Replace `<shortSHA>` with the real 7-character SHA**, e.g. `Haier_MatrixTV_CE_1a2b3c4` (see §5) |
| Statuses | PASS / FAIL / BLOCKED / NOT TESTED (AGENTS.md §6). Write "not measured" for anything not measured |
| Still open from M2 | See §8 of this checklist (bench cold start, crash-loop guard, P1, P3). Run everything on this one build |
| Who does what | **Founder by hand with the remote:** §1, §3, §7, §8.3 (P1), §8.6. **Codex over adb:** §2, §4, §6, §8.1, §8.2, §8.4. Codex must use the scripts and hooks, never counted D-pad presses |

> **Warning:** `tools/run-m3.sh` **clears the app's data** at the start (fresh-install baseline). Do **Export all** and pull the logs first if you still need them.

---

## 0. Setup

| # | Step | Result |
|---|---|---|
| 0.1 | Uninstall the old builds: `adb uninstall dev.tvbrowse.w0harness`, `.alt`, `.bench` | |
| 0.2 | Install standard + alt debug (and bench, for M2 §1) | |
| 0.3 | Device Info shows `0.3.1-m2.4` and the new git SHA | |

## 1. M2.4: long-press OK, **physical remote only** (founder by hand)

Open a page (for example Example.com) from Home. Hold OK for about 1 second for a "long" press.

| # | Step | Expected | Result |
|---|---|---|---|
| 1.1 | HUD visible → long OK | HUD hides | |
| 1.2 | HUD hidden → long OK | HUD shows | |
| 1.3 | Repeat 1.1/1.2 **five times in a row** | Toggles every time, never "stuck" | |
| 1.4 | HUD visible with focus on a HUD button (e.g. Reload) → long OK | HUD hides; the button is **not** clicked (page does not reload) | |
| 1.5 | Short OK on a page link | The link opens (short click still works) | |
| 1.6 | Short OK on a HUD button | The button works | |
| 1.7 | Does the short click feel delayed? (it now fires on release) | Note: yes / no | |
| 1.8 | Menu key | Still toggles the HUD | |

## 2. M3a by adb (Codex can run this)

```bash
# After exporting old logs (see the warning above):
tools/run-m3.sh dev.tvbrowse.w0harness     ./evidence/m3-standard
tools/run-m3.sh dev.tvbrowse.w0harness.alt ./evidence/m3-alt
```

| # | Check | Result |
|---|---|---|
| 2.1 | Standard: `SUMMARY.md` shows all marker rows PASS (copy the PASS/FAIL count) | |
| 2.2 | Alt: same | |
| 2.3 | Both archives (`m3-standard.zip` / `m3-alt.zip`, or `.tar.gz`) exist and are uploaded | |

Use the scripts and hooks, **not** counted D-pad presses (lesson from the M2 run).

## 3. P8 / T-06 popup lab with the **remote** (founder, about 10 min)

Path: **Tests → Popup policy** (choose 1, 2 or 3) → choose a popup case → press **OK** on the button in the page.

| # | Policy | Case | Expected | Result |
|---|---|---|---|---|
| 3.1 | 1 | same (same-origin open) | Popup opens with no prompt | |
| 3.2 | 1 | cross (cross-origin open) | **Prompt appears**, focus on **Block**, focus clearly visible | |
| 3.3 | 1 | cross → Back on the prompt | Blocked, no popup | |
| 3.4 | 1 | cross → Allow | Popup opens | |
| 3.5 | 1 | delayed (1200 ms popunder) | **Blocked**, nothing opens | |
| 3.6 | 1 | c30 (popunder + cross-origin redirect) | Blocked | |
| 3.7 | 3 | same | Opens as a **new tab** (Tabs count +1) | |
| 3.8 | any | Back while the popup is open | The popup closes and the opener page is back | |
| 3.9 | — | Any freeze, crash or focus lost during 3.1–3.8? | Note it | |

P8 pass criterion (protocols.md): **0 unwanted tabs/redirects; 0 false blocks on legitimate same-origin links.**

## 4. P5 (harness part) and T-15 Safe Browsing

| # | Step | Expected | Result |
|---|---|---|---|
| 4.1 | TV in **airplane mode / Wi-Fi off** → open the app → Home | Home works with no error | |
| 4.2 | Tests → **Airplane test (local)** | Screen/log shows `nonLocalRequests: 0` | |
| 4.3 | Wi-Fi on. Safe Browsing toggle ON then OFF, on **standard** | Log `SAFE_BROWSING_APPLIED`: note `afterReadback` | |
| 4.4 | Same on **alt** | Note `runtimeEnableEffective` | |

Limit: this is the **harness part only** (`shouldInterceptRequest` counter). Full P5 needs a mitmproxy/Charles capture, which is not part of this checklist.

## 5. Uploading evidence

1. GitHub → `reports/W0/logs/` → **Add file → Create new file** → name `M3/Haier_MatrixTV_CE_1a2b3c4/.gitkeep`, using **your real SHA** instead of `1a2b3c4` (do not type `<sha>` literally). Choose **"Create a new branch … and start a pull request"**.
2. In that folder: **Add file → Upload files**. Upload:
   - both `m3-*` archives;
   - the Export-all zip;
   - screenshots of 1.4, 3.2, 4.2, 7.2/7.3 and the final P2 score;
   - this checklist filled in (or the results in chat).
3. Tell the Lead the branch name.

---

## 6. M3b: P7 service-worker probe (Codex, covered by `run-m3.sh`)

`run-m3.sh` (§2) now includes the SW three-phase comparison. Copy these rows from `SUMMARY.md` / `service-worker.txt` (README §12):

| Phase | List | SW client | Expected worker blocked | Result |
|---|---|---|---|---|
| 6.1 | OFF | ON | 0 (fetch 503) | |
| 6.2 | ON | OFF | 0 (fetch -1) | |
| 6.3 | ON | ON | **2** (fetch 403) | |
| 6.4 | `SW_FEATURES` line: are all three SERVICE_WORKER features supported? | | | |

## 7. M3b: T-08 cursor with the **remote** (founder, about 5 min)

Path: **Tests → Cursor mode (basic)**. On the Haier remote, toggle cursor mode in **Settings** if the remote has no Blue button.

| # | Step | Expected | Result |
|---|---|---|---|
| 7.1 | D-pad moves the cursor; holding a direction accelerates | Smooth, stays on screen | |
| 7.2 | Mode `synthetic_touch` → OK on the centre target | Target registers a click | |
| 7.3 | Mode `mouse_hover` → OK on the target | Click, **or** the log shows `CURSOR_INJECTION_UNAVAILABLE` (record which) | |
| 7.4 | Which mode felt better/smoother? | Note it | |
| 7.5 | Long OK and Menu still toggle the HUD while in cursor mode | Yes | |

## 8. Open M2 items (same build)

| # | Item | How | Result |
|---|---|---|---|
| 8.1 | **T-18 on the bench APK** (`dev.tvbrowse.w0harness.bench`): 5 cold starts | `am start -W` on `.bench`, **not** the debug APK (debug gives about 6.9 s and is not the T-18 number) | |
| 8.2 | **Crash-loop guard** | Open a page, then **3× back-to-back** `adb shell am broadcast -a dev.tvbrowse.w0harness.ADB_HOOK -p dev.tvbrowse.w0harness -e w0h.action crash_active`. Expected: `CRASH_GUARD_TRIPPED` + guard screen | |
| 8.3 | **P1** with the remote: Locked ×10 + Unlocked ×3, sleep/wake + fullscreen video (`M2_DEVICE_TEST_CHECKLIST.md` §7) | Founder by hand | |
| 8.4 | **P3**: 10 tabs + `tools/meminfo.sh` over 30 min | Codex | |
| 8.5 | **P2 control**: `adblock.turtlecute.org` ×3. Wait until the score is **final** before the screenshot. Same Wi-Fi, Private DNS off. Do this **before** any SW probe, or after a fresh relaunch | Founder or Codex | |
| 8.6 | Wikipedia search with the **remote + on-screen keyboard**, both flavors | Results open? | |
