# Expert Agent Brief — English-only repo, deep code review, export-ready hygiene

| Field | Value |
|---|---|
| Issued by | Lead Orchestrator, on the founder's instruction (2026-12-04) |
| Assignee | Expert Agent (senior Android/Kotlin engineer and technical editor) |
| Authority | Founder directive: every file must be in English, the code must meet a senior-reviewer standard, and the repo must stay clean and export-ready. See `AGENTS.md` §7 "Language rule" |
| Deliverables | 3 pull requests (A, B, C below), done in order by one Expert Agent in one session. Do not merge any of them |
| Statuses | `AGENTS.md` §6 only: PASS · FAIL · BLOCKED · NOT TESTED · UNVERIFIED |

---

## 0. Ground rules (read first)

1. **Start** from the latest `main` in a fresh session. Read `AGENTS.md`, `README.md`, `reports/W1/W1_START_PLAN.md` and `reports/W1/V1_3_CHANGE_LIST.md`.
2. **Branch:** work only on your own task branch. Open PRs. Never push to `main`. Never merge.
3. **Do not touch these files:**
   - (a) **Files in any open PR.** Run `gh pr list --state open`, then `gh pr view <n> --json files` for each. On 2026-12-04 these were:
     - #46: `docs/validation/protocols.md`, `docs/validation/validation-results.md`
     - #47: `docs/product/PRD_v1.3.md`, `docs/product/TV_UI_BASELINE.md`
     - #49: `docs/technical/TECH_SPEC_v1.3.md`

     Their owners are making these files English themselves. List them under "Deferred" in your report and re-check them after they merge.
   - (b) **Lead-owned files:** `AGENTS.md` and everything under `reports/W1/`.
   - (c) **Code under `prototype/w0-harness/`.** It is frozen at commit `356c527` because it was the device-tested build. You review it (Task B). You do not change it. `.md` files in that folder may be translated if needed (Task A).
   - (d) **Raw machine evidence, which stays byte-exact:**
     - logcat / `.txt` logs, `.jsonl`, `.csv`;
     - UI dumps (`*.xml` under `reports/W0/logs/`; their Arabic-script text is Wikipedia's language menu, not project text);
     - screenshots, video and test assets.
4. **Never fabricate:**
   - Only report a test or command as run if you actually ran it.
   - If the sandbox has no Android SDK/JDK, Gradle checks are **NOT TESTED**. Say so.
5. **No content changes during translation.** If you find a factual error, a broken link or a contradiction, do not fix it silently. Record it in the findings list of the relevant PR.
6. **Do not delete or move any existing file.** Propose it in Task C. Only the founder approves.
7. End with the `AGENTS.md` §9 completion report. Then stop and wait for the Lead.

---

## Task A — Every file in English (PR A)

**Goal:** an outside expert can read every document without knowing Roman Urdu.

**Steps**
1. **Inventory.** Scan every tracked text file (`git ls-files`) for Roman Urdu, Urdu script or any other non-English language.
   - Lead pre-scan (keyword heuristic; it may miss lines, so do your own full pass). Files with the most hits:
     - `reference/browsehere/Better_Android_TV_Browser.md`
     - `reference/browsehere/Users_Complaints_Regarding_BrowserHere_and_there_Solution.md`
     - `reference/browsehere/BrowseHere_Reverse_Engineering.md`
     - `docs/technical/TECH_SPEC_v1.2.md`
     - `docs/product/PRD_v1.2.md`
     - `docs/history/CHANGELOG_v1.2.md`
     - `docs/validation/W0_Validation_Plan_v1.2.md`
     - `docs/research/demand-and-competitor.md`
     - `docs/research/procurement-and-sources.md`
     - `reports/project-audit/PRODUCT_AUDIT.md`
     - `reports/W0/W0_TECHNICAL_FINAL_REPORT.md`
     - `reports/W0/logs/M1/Haier_MatrixTV_CE_cb73e80/LEAD_ANALYSIS.md`
     - the `FOUNDER_REPORT.md` files under `reports/W0/logs/M3/`
     - `prototype/BACKUP_AGENT_PROTOCOL.md`
   - Write the full inventory to `reports/repo-hygiene/LANGUAGE_INVENTORY.md`, one row per file: file · approximate lines affected · action (translate / exception + reason) · done.
2. **Translate in place.** The English must be plain and clear, with short sentences.
   - Keep every ID exactly as it is: FR-xx, NFR-xx, A-xx, D-x, FD-x, AU-Cxx, P-Cx, W-x, X-x, L-x and the S/T/F codes.
   - Keep numbers, dates, units, links, anchors, tables, code blocks and status words unchanged.
   - Keep each file's structure and heading order, so section references (§) still work.
3. **Quotes.** Founder quotes and user quotes in Roman Urdu are replaced by an English translation marked `(translated from Roman Urdu)`. The original wording stays in git history.
4. **Header note.** Add one line under the title of each translated file:
   > Translated to English on <date>. Original wording: commit `<sha of the last pre-translation version>`. Line numbers cited by older reports refer to that commit.
5. **v1.2 documents** (`PRD_v1.2.md`, `TECH_SPEC_v1.2.md`, `CHANGELOG_v1.2.md`, `W0_Validation_Plan_v1.2.md`). The founder's English-only directive allows a **translation-only** edit here. Do not change any requirement, number or decision. Audits cite these files by line number, so the header note in step 4 is mandatory.
6. **PR size.** If PR A gets larger than about 1,500 changed lines, use one commit per area, so the Lead can review it commit by commit:
   - `docs/` + root + `prototype/*.md`;
   - `reference/`;
   - `reports/`.

**Acceptance (Lead checks)**
- A re-scan with your script shows 0 non-English lines outside the documented exceptions. Commit the script as `tools/repo/check_language.py` with a short usage note.
- Every relative Markdown link in the changed files still resolves. Run a link check and paste its output in the PR.
- In the diff, only wording changes. No requirement, number, ID or status changes. Each PR description lists any spot where the meaning was unclear, quoting the original line.

---

## Task B — Deep code review (PR B: report + standards, no code changes)

**Context:** no production code exists yet. `app/` is empty, and W1.1 creates it per `docs/technical/TECH_SPEC_v1.3.md` §3 (PR #49). The code that exists today is the throwaway W0 harness.
- Its purpose was to learn. It is not the product.
- So this review has two outputs:
  - an honest assessment of today's code;
  - **the engineering bar that every W1+ PR must meet**, so the product code is solid from its first commit.

**Scope** (about 17k lines):
- `prototype/w0-harness/harness/` (Kotlin, Android, Gradle, tests, manifest, assets);
- `prototype/w0-harness/tools/` (Python and shell, plus `tools/tests`);
- `.github/workflows/w0-harness.yml`.

**Steps**
1. **Read all of it.** Run what you can:
   - `python3 -m unittest discover -s prototype/w0-harness/tools/tests -p 'test_*.py'`;
   - shellcheck, if available;
   - Gradle `lint` / `test` / `detekt`, only if an SDK/JDK is present.

   Report every run with its real result, or NOT TESTED with the reason.
2. **Write `reports/expert-review/CODE_REVIEW_2026-12.md`:**
   - **Summary:** overall verdict and the 5 most important points.
   - **Findings table.** Columns: ID · severity (Critical / High / Medium / Low) · file:line · what is wrong, with evidence · why it matters · recommendation · carry to W1? (yes/no).
   - **Categories to cover:**
     - correctness;
     - Android lifecycle and threading (WebView on the UI thread, process-global `pauseTimers`, configuration changes);
     - memory and leaks (WebView/Activity references, teardown order);
     - security (WebView settings, JS bridges, file/content access, SSL handling, exported components, intents, manifest permissions);
     - error handling;
     - testability and test quality (tests that only check plumbing, flaky timing, ADB key counting);
     - build (Gradle, version catalog, R8/minify, lint config);
     - CI (flakiness, caching, timeouts, BLOCKED vs FAIL classification);
     - Python/shell quality;
     - dead code, duplication, naming, comments.
   - **What is good:** patterns worth keeping in W1, with file references.
   - **Known W0 lessons** (`reports/W0/W0_TECHNICAL_FINAL_REPORT.md` L1–L10): confirm or challenge each one from the code.
3. **Write `docs/technical/ENGINEERING_STANDARDS.md`** as a DRAFT for Lead review and founder approval. This is the concrete, checkable bar for every W1+ PR. It covers:
   - **Kotlin style and static analysis:** ktlint/detekt with the config committed; Android Lint warnings as errors; Kotlin `allWarningsAsErrors`; no `!!` in production code without a comment.
   - **Architecture:** module boundaries and dependency rules. Reference TECH_SPEC v1.3 §3; do not restate or change it.
   - **Coroutines and threading:** structured concurrency, injected dispatchers, no `GlobalScope`.
   - **WebView rules:** single owners, teardown order, security defaults. Reference TECH_SPEC v1.3 §5.
   - **Error handling and logging:** no PII or URLs in release logs; Result/sealed types for expected failures.
   - **Testing:** a fail-first test for every fix; unit-test coverage targets for `:core:*` modules; instrumented acceptance per milestone; no sleeps-as-sync.
   - **Dependencies:** version catalog only; licence check (permissive only); no new library without a reason in the PR.
   - **PR rules:** small PRs; a description template with evidence class; conventional commit messages in English.
   - **Definition of Done checklist:** one checklist the Lead uses on every PR.

   Where a standard would change TECH_SPEC, do not edit TECH_SPEC (Tech agent's file). List it as a proposal in a "Proposals for TECH_SPEC" section.

---

## Task C — Clean, export-ready repository (PR C: proposals + harmless config)

**Goal:** when the project is finished, the founder can export only the files needed to build and run the app, with no clutter, and then remove the GitHub repo.

**Steps**
1. **Write `reports/repo-hygiene/REPO_HYGIENE_PLAN.md`.** Classify every top-level path:
   - **Product:** needed to build and run. Today only the root build files and `app/`.
   - **Product docs:** keep and export.
   - **History/evidence:** keep in the repo, do not export.
   - **Prototype:** do not export.
   - **Reference:** do not export.
2. **List hygiene issues with evidence:**
   - the largest tracked files (e.g. `reports/W0/logs/M3/Haier_MatrixTV_CE_356c527/p1/logcat-W0H-continuation.txt`, 2.4 MB);
   - byte-identical duplicates (the Lead found 5 identical PNGs in `.../356c527/p1/`; check with `md5sum`);
   - stray or empty files and `.gitkeep` placeholders;
   - `.gitignore` gaps;
   - files with no owner or purpose.

   For each one, propose: keep / move / delete (founder decision).
3. **Export mechanism (harmless; only affects `git archive`):**
   - Add a root `.gitattributes` with `export-ignore` for the non-export paths.
   - Add `tools/repo/export.sh`. It runs `git archive --format=zip HEAD` into a path outside the repo and prints the file list.
   - Paste that list in the PR, so the founder can see exactly what an export contains today.
4. **Keep it clean automatically:** add `.github/workflows/repo-hygiene.yml` as a new file. On every PR it runs:
   - `tools/repo/check_language.py` (non-English text outside the documented exceptions);
   - a check that blocks build outputs, keystores and new binaries over 1 MB unless a path is listed in an allow-list file.

   Do not edit the existing `w0-harness.yml`.

---

## Order and hand-off

1. **One Expert Agent does A, then B, then C, in the same session** (founder decision, 2026-12-04). Each task gets its own PR:
   - **Task A:** do it on the current branch and open PR A. Then **stop** and wait for the Lead review and the founder's merge. If PR A is larger than about 1,500 lines, use one commit per area.
   - When PR A is merged, the founder presses **Continue** in the same session. The session then gets a **new branch** from the updated `main`.
   - **Task B:** do it on that new branch and open PR B. Stop, wait for review and merge, then Continue.
   - **Task C:** do it on the next new branch and open PR C. C comes last because its CI uses A's `tools/repo/check_language.py`.
   - Never start the next task before the previous PR is merged and you are on the new branch.
2. After each PR: post its number, a 5-line summary and the `AGENTS.md` §9 completion report for that task.
3. When #46, #47 and #49 have merged, run `check_language.py` on their files. Report what is left as a finding; their owners fix it. Do not edit those files yourself.
4. After Task C, stop. Do not start other work.
