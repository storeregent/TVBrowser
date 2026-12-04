# Backup Agent Protocol (stuck-agent takeover)

| Field | Value |
|---|---|
| Owner | Lead Orchestrator |
| Approved by | Founder, 2026-11-28 (F-H6): "Keep 1 Backup Agent; when the Android Engineer gets stuck somewhere, stop it so the Backup Agent can complete the work" (translated from Roman Urdu) |
| Applies to | The Android Engineer role (harness `prototype/w0-harness/**` + `.github/workflows/w0-harness.yml`). The same rules can be reused for any other role |
| Relation to AGENTS.md | Implements §8 "no two agents edit the same file concurrently". Ownership **moves** from the Primary to the Backup; the two never work at the same time |

## 1. Roles

| Role | What it does |
|---|---|
| **Primary** (Android Engineer) | Normal owner of the harness scope |
| **Backup** (Android Engineer, backup) | Same skills and the same write scope. **Idle by default.** It works only after a takeover is declared, and only on the open task it inherits |
| **Lead** | Detects "stuck", writes the handoff note, reviews the Backup's PR |
| **Founder** | Stops the Primary, starts the Backup, and closes the superseded PR |

## 2. When is an agent "stuck"? (any one is enough)

| # | Trigger |
|---|---|
| S1 | The **same CI job keeps failing**: ≥ 5 consecutive pushes, **or** ≥ 3 hours without a green run |
| S2 | ≥ 5 commits in a row are about the **same failing check** (test-script tweaks, diagnostics, retries) without the failure changing |
| S3 | No commit and no report for ≥ 2 hours while the task is open |
| S4 | The agent starts changing scope or acceptance criteria to make a check pass, without Lead/founder approval |
| S5 | The founder or the Lead judges that it is stuck |

The founder tells the Lead "the agent is stuck" (translated from Roman Urdu). The Lead checks S1–S5 from GitHub (commits, CI runs) and confirms.

## 3. Takeover steps

1. **Founder stops the Primary.** Send it this:
   > STOP. Do not push anything more. Post a handoff comment on your PR with: last commit SHA, what passes, what fails (exact check + error), what you tried, and your best hypothesis. Then end.

   If it does not answer, end its session anyway.
2. **Quiet period:** no new commits on the Primary's branch for **10 minutes**. This prevents two agents editing at once.
3. **Lead writes the handoff note:** `prototype/handoffs/<TASK>_HANDOFF.md`. It covers the state from GitHub/CI, the diagnosis, the **exact remaining work**, and a **timebox**.
4. **Founder starts the Backup** in a new session, using the prompt from the handoff note. Every Arena session has its own branch, so the Backup:
   - branches from `main`, then merges the Primary's branch into its own branch (`git fetch origin <primary-branch>` → `git merge --no-ff FETCH_HEAD`);
   - continues there and opens a **new PR** titled "… (takeover of #N)";
   - **never pushes to the Primary's branch**.
5. **Founder closes the old PR** (superseded) only after the Backup's PR is open and CI is green.
6. **The Lead reviews the Backup's PR** exactly as any other PR (AGENTS.md §9 report required).

## 4. Rules for the Backup

- Read AGENTS.md, the original brief, the Lead review comments and the handoff note **before** touching code.
- **Fix the remaining items only.** No refactors or "improvements" outside the handoff list.
- Respect the **timebox** (default 2 hours, or 6 CI runs). If it runs out, stop and report. **Do not loop.** The Lead then proposes a descoping or a design change to the founder.
- Make the **smallest change that removes the blocker**. Prefer making a test deterministic (e.g. an adb hook instead of injected key presses) over adding retries and sleeps.
- No PASS marks for device tests. Emulator evidence stays emulator evidence.
- Finish with the AGENTS.md §9 completion report, including the line "Takeover of #N from <Primary branch> at <SHA>".

## 5. After the takeover

- The Backup becomes the **owner of the harness scope until its PR is merged**. After the merge, ownership returns to "Android Engineer". The founder may keep using whichever agent worked better.
- The Lead records the takeover in `reports/project-audit/FOUNDER_DECISIONS.md` (one line).
