# Language Inventory (Task A: English-only repository)

| Field | Value |
|---|---|
| Owner | Expert Agent (brief: `reports/W1/briefs/EXPERT_AGENT_BRIEF.md`, Task A) |
| Base | `main` at `517b887`; rebased on `main` `3a74756` (after #46, #51, #53) |
| Rule | AGENTS.md §7 Language rule: every tracked text file is English. Translation only, no content changes |
| Tool | `python3 tools/repo/check_language.py` (exceptions: `tools/repo/language_exceptions.txt`) |
| Scope | 593 tracked files, of which 446 are text files the tool scans. Images, video and other binaries are out of scope |
| Status | Re-scan: **0 flagged lines outside the documented exceptions** (also 0 with `--include-fences`) |

## 1. How the inventory was built

1. Full scan without exceptions: `check_language.py --summary --no-exceptions`. First result: **485 flagged lines in 31 files**.
2. Manual pass on top of the tool, because the heuristic does not flag a single Roman Urdu word inside an English sentence:
   - every double-quoted string in every Markdown file, checked against a Roman Urdu word list built from the original v1.2 docs;
   - every line of every remaining text file checked against the same word list (hits reviewed by hand; English words such as "repeat" or "cover" and shell `-ne` were false positives);
   - fenced blocks read by hand (one founder chat block in `reports/W0/logs/M3/Haier_MatrixTV_CE_4789093/FOUNDER_REPORT.md` was Roman Urdu).
3. Each translated file was checked with a token diff against `517b887`: IDs, numbers, URLs, inline code, status words, table row count and heading count must be unchanged. Exceptions to that check are listed in the PR under "Unclear spots".

## 2. Files translated

"Lines" = file length after translation. "Changed" = lines that changed in the diff (includes the 1–2 lines of the translation header).

### 2.1 Full-body translations (header line added)

| File | Lines | Changed | Action | Done |
|---|---|---|---|---|
| `docs/product/PRD_v1.2.md` | 240 | 92 | translate | ✅ |
| `docs/technical/TECH_SPEC_v1.2.md` | 236 | 98 | translate | ✅ |
| `docs/history/CHANGELOG_v1.2.md` | 91 | 41 | translate | ✅ |
| `docs/validation/W0_Validation_Plan_v1.2.md` | 122 | 61 | translate | ✅ |
| `docs/research/demand-and-competitor.md` | 91 | 28 | translate | ✅ |
| `docs/research/procurement-and-sources.md` | 103 | 21 | translate | ✅ |
| `reference/browsehere/Better_Android_TV_Browser.md` | 275 | 150 | translate (CRLF line endings kept) | ✅ |
| `reference/browsehere/BrowseHere_Reverse_Engineering.md` | 348 | 76 | translate (CRLF line endings kept) | ✅ |
| `reference/browsehere/Users_Complaints_Regarding_BrowserHere_and_there_Solution.md` | 186 | 100 | translate (CRLF line endings kept) | ✅ |
| `reports/W0/logs/M3/Haier_MatrixTV_CE_4789093/FOUNDER_REPORT.md` | 53 | 8 | translate the founder chat block (inside a code fence) | ✅ |

### 2.2 Quote-only fixes (English files with Roman Urdu quotes)

Each quote is now English and marked `(translated from Roman Urdu)`. Line numbers do not move, so no header line was added.

| File | Lines | Changed | Action | Done |
|---|---|---|---|---|
| `docs/research/A30-teardown.md` | 168 | 2 | translate 2 quotes of PRD v1.2 | ✅ |
| `prototype/BACKUP_AGENT_PROTOCOL.md` | 58 | 2 | translate 2 founder quotes | ✅ |
| `reports/W0/D3_LEAD_MEMO.md` | 73 | 2 | translate 2 founder quotes | ✅ |
| `reports/W0/W0_TECHNICAL_FINAL_REPORT.md` | 64 | 1 | translate 1 founder quote | ✅ |
| `reports/W0/logs/M1/Haier_MatrixTV_CE_cb73e80/LEAD_ANALYSIS.md` | 62 | 1 | translate 1 founder quote | ✅ |
| `reports/W0/logs/M3/Haier_MatrixTV_CE_28848eb/FOUNDER_REPORT.md` | 27 | 2 | translate 2 founder quotes | ✅ |
| `reports/W0/logs/M3/Haier_MatrixTV_CE_41f35e1/FOUNDER_REPORT.md` | 30 | 2 | translate 2 founder quotes | ✅ |
| `reports/W0/logs/M3/Haier_MatrixTV_CE_a9227c5/FOUNDER_REPORT.md` | 24 | 2 | translate 2 founder quotes | ✅ |
| `reports/project-audit/ANDROID_ARCHITECTURE_AUDIT.md` | 412 | 4 | translate 4 quotes of TECH_SPEC v1.2 | ✅ |
| `reports/project-audit/FOUNDER_DECISIONS.md` | 43 | 6 | translate 6 founder quotes | ✅ |
| `reports/project-audit/PRODUCT_AUDIT.md` | 270 | 20 | translate 20 quotes of PRD/TECH_SPEC/Plan/CHANGELOG v1.2 | ✅ |
| `reports/project-audit/PROJECT_AUDIT.md` | 446 | 4 | translate 4 quotes of v1.2 docs | ✅ |
| `reports/project-audit/QA_VALIDATION_AUDIT.md` | 373 | 3 | translate 3 quotes of v1.2 docs | ✅ |

`reference/browsehere/README.md` is empty (one blank line). Nothing to do.

## 3. Exceptions (not translated)

Source of truth: `tools/repo/language_exceptions.txt`. Hits below are from `check_language.py --summary --no-exceptions` after this PR.

| Glob / file | Hits | Reason | Done |
|---|---|---|---|
| `reports/W0/logs/*.xml` | 7 lines in 7 files (`M2/Haier_MatrixTV_CE_254b46d/*.xml`) | Raw uiautomator dumps; must stay byte-exact. The Arabic-script text is Wikipedia's own language menu | exception |
| `reports/W0/logs/*.txt`, `*.jsonl`, `*.json`, `*.csv` | 0 | Raw device/tool evidence; must stay byte-exact | exception |
| `AGENTS.md` | 0 | Lead-owned | exception |
| `reports/W1/*` | 1 (`reports/W1/W1_START_PLAN.md` L6) | Lead-owned; includes `reports/W1/briefs/EXPERT_AGENT_BRIEF.md` (merged via PR #51). The W1_START_PLAN quote is reported as a finding for the Lead | exception |
| `tools/repo/check_language.py` | 28 | The checker's own Roman Urdu word lists | exception |

## 4. Formerly deferred files (re-checked after their PRs merged)

These were in open PRs during Task A and were not edited by this PR. After PR #46, #51 and #53 merged, the branch was rebased on `main` `3a74756`, their lines were removed from `language_exceptions.txt`, and they were re-checked.

| File | Merged via | Tool (`--no-exceptions`) | Manual word-list pass | Done |
|---|---|---|---|---|
| `docs/validation/protocols.md` | #46 | 0 | **3 lines** (L19, L74, L80), reported as finding F-7, not edited | re-checked |
| `docs/validation/validation-results.md` | #46 | 0 | 0 | re-checked |
| `docs/product/PRD_v1.3.md` | #53 (replaces #47) | 0 | 0 | re-checked |
| `docs/product/TV_UI_BASELINE.md` | #53 (replaces #47) | 0 | 0 | re-checked |
| `docs/technical/TECH_SPEC_v1.3.md` | #49 | 0 | 0 | re-checked |
| `reports/W1/briefs/EXPERT_AGENT_BRIEF.md` | #51 | 0 | not run (Lead-owned, `reports/W1/*` exception) | re-checked |

F-7 leftovers in `docs/validation/protocols.md` (single Roman Urdu words inside English sentences; the tool does not flag these by design):
- L19: quotes FR-21 v1.2 as *"ek hi benchmark = d3ward AdBlock Test (%), KPI ≥70%"* (the translated v1.2 wording is "A single benchmark = d3ward AdBlock Test (%)").
- L74: "OS/WebView calls alag note." ("alag" = separate).
- L80: "median ≥30% kam is baseline se." (= "median ≥30% lower than this baseline").

## 5. All other tracked text files

The remaining text files (harness code under `prototype/w0-harness/`, workflows, the other docs and reports) had **0 flagged lines** in the first scan and no hits in the manual pass. Harness code was not touched (frozen at `356c527`).
