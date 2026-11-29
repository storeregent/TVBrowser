# W0 Harness M2.4 + M3a: Founder Device Test Checklist

| Field | Value |
|---|---|
| Owner | Lead Orchestrator (checklist). The founder runs the tests and owns the results |
| Build | `main` **after PR #19 (M2.4) is merged**: `versionName 0.3.1-m2.4`, versionCode 5 or higher. Artifacts `w0-harness-<sha>` (standard + alt debug) and `w0-harness-bench-<sha>` |
| Device | Haier MatrixTV CE (HRT56EU), Android 14, 32-bit, 1.4 GB, Bluetooth remote |
| Evidence folder | `reports/W0/logs/M3a/Haier_MatrixTV_CE_<shortSHA>/` (upload through GitHub web; see §5) |
| Statuses | PASS / FAIL / BLOCKED / NOT TESTED (AGENTS.md §6). Write "not measured" for anything not measured |
| Still open from M2 | `M2_DEVICE_TEST_CHECKLIST.md` §1 (bench cold start ×5), §2–§5 and §7 (P1). They can run on this same build |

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

1. GitHub → `reports/W0/logs/` → **Add file → Create new file** → name `M3a/Haier_MatrixTV_CE_<sha>/.gitkeep`. Choose **"Create a new branch … and start a pull request"**.
2. In that folder: **Add file → Upload files**. Upload:
   - both `m3-*` archives;
   - the Export-all zip;
   - screenshots of 1.4, 3.2 and 4.2;
   - this checklist filled in (or the results in chat).
3. Tell the Lead the branch name.
