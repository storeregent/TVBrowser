# Handoff — W0 Harness M2 (PR #12) → Backup Android agent

> **STATUS 2026-11-29: EXECUTED.** The Backup delivered PR #14 (`69fe22e`), and the Lead ACCEPTed it. R1–R3, R5 and R6 are done. R4 was waived because the 2nd run failed on a pre-existing B8c/B8d video-fullscreen emulator flake that this PR did not touch. Follow-up M2.3 is in the Lead review on PR #14.
>
> *History:* takeover requested by the founder.
> - The Primary was stopped and posted its handoff comment on PR #12 at 23:32 UTC. Last commit: **`142a3d4`**.
> - CI run 46199465635 was green, but only once after 15 red runs, and run-m2's restore step passed only through the OK-key fallback.
> - Primary's hypothesis: a uiautomator tap on the "Restore" text node does not fire the TvButton's `onClick`, while OK on the focused button does. `am kill` leaves the task's baseIntent, so a plain cold start re-delivers the old extras (fixed with `force-stop`).
> - The Backup's job is to make this **deterministic and simple** (R1–R6 below), and to prove it with **2 consecutive green runs**.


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
| R2 | In `run-m2.sh`, change the restore step to: kill → cold start → wait for `RESTORE_OFFERED` → **broadcast `restore_session`** → assert `RESTORE_APPLIED`. **Delete** the tap-coordinate, focus-retry and repeated-OK workarounds added in `5d83a2e`…`142a3d4` (keep the real fixes: the `force-stop` after `am kill` that clears the stale task baseIntent, and the early logcat capture) | `run-m2-rc=0` in the CI emulator job |
| R3 | Keep B7 as it is: OK on the focused Restore button. It covers the real remote path | B7 still passes |
| R4 | CI fully green on the new PR (build + emulator job) **on 2 consecutive runs**. Push an empty commit (`git commit --allow-empty`) to trigger the 2nd run. If `run-m2` still fails **only** on emulator timing after R1/R2, stop and report to the Lead. **Do not loop** (timebox) | Two green run links in the §9 report |
| R5 | Write a full §9 report in the new PR: the file list (N3), the "Takeover of #12 at 142a3d4" line, and what was removed | §9 report present |
| R6 | **Install friction (founder could not install the M2 APK):** (a) name CI artifacts after the PR **head** SHA (`github.event.pull_request.head.sha`), not the merge commit. The PR run currently uploads `w0-harness-0a83d7b` for head `142a3d4`, which confuses testers. (b) README install section: a 3-line "uninstall old → install new" block at the very top, plus the meaning of `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. **Never commit a keystore** | Artifact names match the head SHA; README updated |

**Out of scope:** no new features, no M3, no refactors, no changes outside `prototype/w0-harness/**` and `.github/workflows/w0-harness.yml`. N4 (d3ward → `adblock.turtlecute.org` in `test-urls.json`) is done **only** if PR #11 has been merged by then.

## 3. Prompt for the Backup agent (founder copies this into a new session)

> **If PR #12 is already merged into `main`** (founder's choice, 2026-11-29), skip the `git fetch … && git merge` step because your `main`-based branch already contains `142a3d4`. Title the new PR **"W0 harness M2.2 (backup takeover of #12)"**. Everything else stays the same.

```
You are the BACKUP Android Engineer agent for storeregent/TVBrowser (W0 harness).
Read first, in order: AGENTS.md, prototype/BACKUP_AGENT_PROTOCOL.md, prototype/HARNESS_BRIEF.md,
prototype/HARNESS_M1_1_FIX_BRIEF.md, prototype/handoffs/M2_HANDOFF.md, and the Lead review on PR #12
(https://github.com/storeregent/TVBrowser/pull/12#issuecomment-7241320624).
You are taking over PR #12 from branch arena/01dbd9be-tvbrowser (the Primary has been stopped).
Steps: from your own session branch (based on main) run
  git fetch origin arena/01dbd9be-tvbrowser && git merge --no-ff FETCH_HEAD
then do ONLY items R1–R6 of prototype/handoffs/M2_HANDOFF.md (read the Primary handoff comment on PR #12 too).
Never push to arena/01dbd9be-tvbrowser; push your own branch and open a NEW PR titled
"W0 harness M2 (takeover of #12)".
Write scope: prototype/w0-harness/** and .github/workflows/w0-harness.yml only.
Timebox: 2 hours or 6 CI runs — if not 2x green by then, STOP and report what fails; do not loop on
sleeps/retries. Emulator evidence only, no T-xx/P-x PASS marks. No merge.
Finish with the AGENTS.md §9 completion report including "Takeover of #12 at <SHA>".
```
