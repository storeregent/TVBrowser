# Handoff — W0 Harness M2 (PR #12) → Backup Android agent

> **STATUS 2026-11-29: NOT EXECUTED.** The Primary kept working and reached a green PR run at `142a3d4` (run 46199465635: build + emulator, `run-m2-rc=0`), so no takeover happened. That green run is **one success after 15 consecutive failures**, and the restore step only passed through its fallback ("tap did not restore; trying OK key"). **R1/R2 (deterministic `restore_session` hook) are still open** as a small follow-up (M2.2), owned by whichever Android agent the founder assigns. The rest of this note is kept for reference.

| Field | Value |
|---|---|
| Written by | Lead Orchestrator, 2026-11-28, under `prototype/BACKUP_AGENT_PROTOCOL.md` |
| Primary branch / PR | `arena/01dbd9be-tvbrowser` / **#12**, head at writing time **`142a3d4`** (33 commits). Merge whatever head exists after the quiet period, and record its SHA |
| Stuck trigger | **S1 + S2:** 17 commits between 15:59 and 23:00 UTC (about 7 h), all on one CI assertion. Every emulator run since then failed on the same step |
| Timebox for the Backup | **2 hours or 6 CI runs**, whichever comes first. Then stop and report |

## 1. State at `142a3d4` (from CI run 46197256302, head `188b181`, plus later commit messages)

| Area | Status |
|---|---|
| Build job (unit tests, standard/alt debug APKs, `.bench` APKs) | **Green** |
| Lead review F1 (`run-m2.sh` uses `am broadcast -p`) | Done |
| F2 (`meminfo.sh` `$COUNT`) | Done |
| F3 (receiver needs `android.permission.DUMP`) | Done (README L128, `BrowserActivityBase.kt` L280/296) |
| F4 (CI runs tools + bench cold-start ×3) | Done: bench cold-start 1/2/3 OK |
| F5 (HTML5 video for P1) | Done: `assets/m2-video.html` + Big Buck Bunny (CC BY 3.0, `commondatastorage.googleapis.com`) |
| N1/N2 | Reported done in commit `608ca2e`. **Backup must verify** |
| Emulator M1.1 A1–A8 | **All pass** (18/18) |
| Emulator M2 B1–B8 (incl. **B7 restore**) | **All pass** (20/20) |
| **`run-m2.sh` end-to-end in CI** | **FAILS on one assertion only:** `[m2-restore-early] RESTORE_APPLIED missing`. The dialog *is* shown (`RESTORE_OFFERED`, "Restore" button focused), but the injected OK/tap does not apply the restore inside the run-m2 sequence |
| Alt APK install on emulator | Fails. **Best-effort by design**, not blocking |

**Diagnosis (Lead).**
- The app's restore works: B7 proves `RESTORE_APPLIED` plus the reload with the same kill → cold start → OK sequence.
- The run-m2 failure is a **test-driver race**. It runs after many earlier steps, the logcat is flooded, and the session marker and state are already stale (`PREVIOUS_SESSION_DIED`×2, `RESTORE_OFFERED`×2).
- The Primary kept adding sleeps, retries, taps and diagnostics instead of removing the race.

## 2. Remaining work (only this)

| # | Task | Done when |
|---|---|---|
| R1 | **Make restore deterministic.** Add an in-process adb hook `w0h.action restore_session` (and `start_fresh`). It acts on the visible `AppState.restoreOffer` exactly like the dialog buttons (same code path, same `RESTORE_APPLIED` log), via `am broadcast -p <appId>`. If no offer is visible, log `ADB_HOOKS_IGNORED reason=no_restore_offer` | Unit test in `AdbExtrasTest` for the new action; README §2.4.1 row |
| R2 | In `run-m2.sh`, change the restore step to: kill → cold start → wait for `RESTORE_OFFERED` → **broadcast `restore_session`** → assert `RESTORE_APPLIED`. **Delete** the tap-coordinate, focus-retry and repeated-OK workarounds added in `5d83a2e`…`142a3d4` | `run-m2-rc=0` in the CI emulator job |
| R3 | Keep B7 as it is: OK on the focused Restore button. It covers the real remote path | B7 still passes |
| R4 | CI fully green on the new PR (build + emulator job). If `run-m2` still fails **only** on emulator timing after R1/R2, stop and report to the Lead. **Do not loop** (timebox) | Green run link in the §9 report |
| R5 | Update the PR #12 §9 report content in the new PR: correct the file list (N3) and add the "Takeover of #12" line | §9 report present |

**Out of scope:** no new features, no M3, no refactors, no changes outside `prototype/w0-harness/**` and `.github/workflows/w0-harness.yml`. N4 (d3ward → `adblock.turtlecute.org` in `test-urls.json`) is done **only** if PR #11 has been merged by then.

## 3. Prompt for the Backup agent (founder copies this into a new session)

```
You are the BACKUP Android Engineer agent for storeregent/TVBrowser (W0 harness).
Read first, in order: AGENTS.md, prototype/BACKUP_AGENT_PROTOCOL.md, prototype/HARNESS_BRIEF.md,
prototype/HARNESS_M1_1_FIX_BRIEF.md, prototype/handoffs/M2_HANDOFF.md, and the Lead review on PR #12
(https://github.com/storeregent/TVBrowser/pull/12#issuecomment-7241320624).
You are taking over PR #12 from branch arena/01dbd9be-tvbrowser (the Primary has been stopped).
Steps: from your own session branch (based on main) run
  git fetch origin arena/01dbd9be-tvbrowser && git merge --no-ff FETCH_HEAD
then do ONLY items R1–R5 of prototype/handoffs/M2_HANDOFF.md.
Never push to arena/01dbd9be-tvbrowser; push your own branch and open a NEW PR titled
"W0 harness M2 (takeover of #12)".
Write scope: prototype/w0-harness/** and .github/workflows/w0-harness.yml only.
Timebox: 2 hours or 6 CI runs — if not green by then, STOP and report what fails; do not loop on
sleeps/retries. Emulator evidence only, no T-xx/P-x PASS marks. No merge.
Finish with the AGENTS.md §9 completion report including "Takeover of #12 at <SHA>".
```
