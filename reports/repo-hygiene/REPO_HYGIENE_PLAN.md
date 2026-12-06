# Repository hygiene and export plan

| | |
|---|---|
| Brief | `reports/W1/briefs/EXPERT_AGENT_BRIEF.md`, Task C |
| Author | Expert Agent |
| Base | `main` at `2fcc715` (602 tracked files, 38,150,945 bytes; packed history 17.49 MiB) |
| Status | **Proposal.** Nothing is deleted or moved by this PR. Every keep / move / delete line below is a founder decision. |
| Evidence class | static (git and file-system scans of the checkout; commands in §7) |

**Goal (brief):** when the project is finished, the founder exports only the files needed to build and run the app, and can then remove the GitHub repository.

**What this PR adds (harmless config only):**
- `.gitattributes`: `export-ignore` lines. They only change what `git archive` puts in a zip.
- `tools/repo/export.sh`: writes the export zip outside the repository and prints its file list.
- `tools/repo/check_files.py` + `tools/repo/file_allowlist.txt` + `tools/repo/test_check_files.py`: the guard against build outputs, keystores and binaries over 1 MiB.
- `tools/repo/ruff.toml` + `tools/repo/lint-requirements.txt`: the P-8 lint config and the pinned, hash-checked lint tools.
- `.github/workflows/repo-hygiene.yml` (new): runs the language check, the file guard and P-8 (ruff for `tools/repo/`; shellcheck for `tools/repo/` and, when it exists, `config/ci/`) on every PR and on pushes to `main`.

This PR does not touch the Android Builder's W1.1 files (root `README.md`, `.gitignore`, Gradle files, `app/`, `core/`, `engine/`, `feature/`, `config/`, `build-logic/`, `.github/workflows/android.yml`). Changes they might need are proposals in §4 and §5.

---

## 1. Classification of every top-level path

Categories from the brief:
- **Product:** needed to build and run.
- **Product docs:** keep and export.
- **History/evidence:** keep in the repo, do not export.
- **Prototype:** do not export.
- **Reference:** do not export.

One more label is used for files that only serve the GitHub workflow of this project (agent rules, CI, repo tooling):
- **Repo process:** keep while the repo exists, do not export. These files have no use without GitHub and the agent process.

### 1.1 Paths on `main` today

| Path | Files | Bytes | Category | Export | Notes |
|---|---:|---:|---|---|---|
| `.gitignore` | 1 | 288 | Product | yes | Builder-owned. Gaps: §4, H-08 |
| `.gitattributes` | new | — | Product (repo config) | yes | Added by this PR; only `export-ignore` lines |
| `README.md` | 1 | 1 | Product docs | yes | Empty today (1 byte, a newline). W1.1 writes it (W1.1 brief §4.9) |
| `app/` | 1 | 1 | Product | yes | Only `app/.gitkeep` today; W1.1 deletes it once real files exist |
| `docs/product/PRD_v1.3.md` | 1 | | Product docs | yes | Current PRD |
| `docs/product/TV_UI_BASELINE.md` | 1 | | Product docs | yes | Current UI baseline |
| `docs/technical/TECH_SPEC_v1.3.md` | 1 | | Product docs | yes | Current TECH_SPEC (v1.3.1) |
| `docs/technical/ENGINEERING_STANDARDS.md` | 1 | | Product docs | yes | Binding from W1.1 |
| `docs/product/PRD_v1.2.md` | 1 | | History/evidence | no | Superseded by v1.3 |
| `docs/technical/TECH_SPEC_v1.2.md` | 1 | | History/evidence | no | Superseded by v1.3 |
| `docs/history/` | 1 | | History/evidence | no | `CHANGELOG_v1.2.md` |
| `docs/validation/` | 3 | | History/evidence | no | W0 plan, protocols and results; W0 is closed |
| `docs/research/` | 4 | | Reference | no | A30 teardown, demand/competitor, policy D-3, procurement/sources. See decision HD-2 |
| `prototype/` | 212 | 2,100,778 | Prototype | no | Frozen W0 harness (`356c527`), briefs, handoffs |
| `reference/` | 4 | 52,084 | Reference | no | BrowseHere research notes (3 CRLF files + an empty README) |
| `reports/` | 364 | 35,609,603 | History/evidence | no | W0 evidence (346 files), W1 plans/briefs, audits, expert reviews, this plan |
| `tests/` | 1 | 1 | none (empty placeholder) | no | Only `tests/.gitkeep`. Tests live in module source sets (TECH_SPEC §7). H-06 |
| `tools/` | 2 (+6 new) | 9,851 | Repo process | no | `tools/repo/` only; runs in CI and before commits |
| `AGENTS.md` | 1 | 6,185 | Repo process | no | Agent rules; Lead-owned |
| `.github/` | 1 (+1 new) | 21,777 | Repo process | no | `w0-harness.yml` (frozen), `repo-hygiene.yml` (new). `android.yml` arrives with W1.1 |

`docs/` holds 14 files, 350,376 bytes in total.

### 1.2 Paths that W1.1 adds (W1.1 brief §2)

| Path | Category | Export |
|---|---|---|
| `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties` | Product | yes |
| `gradle/` (version catalog, wrapper), `gradlew`, `gradlew.bat` | Product | yes |
| `build-logic/` | Product | yes |
| `app/`, `core/`, `engine/`, `feature/` | Product | yes |
| `config/` (detekt, lint, `permissions/allowlist.txt`) | Product | yes. The build reads these files |
| `.editorconfig` | Product | yes |
| `app/signing/debug.keystore` (FD-10, non-secret) | Product | yes. Allowed by the file guard (allow-list line 1) |
| `.github/workflows/android.yml` | Repo process | no. The whole `/.github` folder is export-ignored |
| `reports/W1/evidence/W1.1/` | History/evidence | no. The whole `/reports` folder is export-ignored |

**Rule of thumb for later milestones:** any new top-level path is exported **by default**, because `.gitattributes` lists only what to leave out. A new non-product folder therefore needs a new `export-ignore` line in the same PR. The Lead checks this in review, using the export list that `tools/repo/export.sh` prints.

---

## 2. Export mechanism

### 2.1 `.gitattributes`

Root-anchored patterns (`/path`), so a module folder that happens to be called `tools` or `reports` deeper in the tree is not hit by accident:

```
/AGENTS.md  /.github  /tools  /tests                                   (repo process / placeholder)
/reports  /docs/history  /docs/research  /docs/validation
/docs/product/PRD_v1.2.md  /docs/technical/TECH_SPEC_v1.2.md           (history / evidence / reference)
/prototype  /reference                                                 (prototype / reference)
```

The file sets **no** `text`, `eol`, `diff` or `merge` attributes. Checkouts and diffs stay exactly as they are today, and the CRLF raw evidence (H-09) stays byte-exact.

### 2.2 `tools/repo/export.sh`

```
tools/repo/export.sh [--ref <commit-ish>] [--out <file.zip>]
```

How it works:
- It runs `git archive --format=zip --prefix=tvbrowse-<sha7>/ <ref>`. The default ref is `HEAD`.
- The default output is `${TMPDIR:-/tmp}/tvbrowse-export-<sha7>.zip`.
- It **refuses** an output path inside the repository (exit 2), so an export can never be committed by mistake.
- It then prints every file in the zip, the file count, the uncompressed size, the zip size and its SHA-256.

`git archive` exports only committed content and reads `export-ignore` from the committed `.gitattributes` at `<ref>`. File modes are kept, so `gradlew` stays executable in the zip.

### 2.3 Export list today

The export list at the PR head is in the PR description. At this base it has **8 files**:
- `.gitattributes`
- `.gitignore`
- `README.md`
- `app/.gitkeep`
- the 4 current product docs from §1.1

That is everything the build needs today, because there is no app code yet. After W1.1 the list grows by the paths in §1.2.

### 2.4 Before deleting the GitHub repository (proposal HD-1)

The export zip is **not a backup**. It leaves out all W0 evidence, the reports and the history. Proposed order:
1. `git clone --mirror` the repository, then `git bundle create tvbrowse-full-<date>.bundle --all`. Store the bundle offline, in two places. It is about 18 MB today.
2. Check the bundle with `git bundle verify`.
3. Run `tools/repo/export.sh --out <outside path>` and keep the zip together with its SHA-256.
4. Only then delete the GitHub repository.

---

## 3. Hygiene issues (evidence + proposal)

The founder decides every line. "Keep" is the default whenever evidence could lose meaning: `AGENTS.md` §7 says raw evidence stays byte-exact.

| ID | Issue | Evidence | Proposal | Owner |
|---|---|---|---|---|
| H-01 | Largest tracked file | `reports/W0/logs/M3/Haier_MatrixTV_CE_356c527/p1/logcat-W0H-continuation.txt`, 2,472,282 bytes, text, CRLF. Raw P1 logcat cited by the W0 final report | **Keep** (raw evidence, not exported). The file guard reports it as a notice, not an error (text, already on `main`) | Founder |
| H-02 | Only binary over 1 MiB | `prototype/w0-harness/harness/src/main/assets/m27/test-pattern.mp4`, 1,058,068 bytes. A harness fixture of the frozen build `356c527` | **Keep**, and put it in the allow-list (`tools/repo/file_allowlist.txt`, done in this PR). Not exported | Founder |
| H-03 | Other large files | Next largest: p1 PNGs of 867,026 bytes (5 files, of which 4 are identical, see H-04), 744,934, 742,153 (×3) and 585,405 bytes. The 141 W0 PNGs total 23,825,432 bytes, 62 % of the repo | **Keep** (evidence). No action needed: the PNGs are under 1 MiB and are not exported | Founder |
| H-04 | Byte-identical duplicates | 41 md5 groups, 138 redundant copies, **10,400,082 redundant bytes**, all under `reports/W0/logs/` (except the 1-byte files, H-05). Full list in §3.1 | **Keep, do not deduplicate.** (a) An identical screenshot is often the evidence itself: `youtube-after-downs.png` = `youtube-current.png` shows that D-pad presses did not change the screen. (b) `P1_DIAGNOSTIC_LEAD_REVIEW.md` cites `youtube-current.png` and `youtube-state.png` by name. (c) The repeated `w0logs-*/` jsonl files are the harness's own log-export snapshots, taken at different steps. Deleting them saves about 10 MB in the tree only; the history keeps them anyway. Alternative if the founder wants it: a `DUPLICATES.md` manifest in `reports/W0/logs/` (Lead-owned) that lists the groups, without deleting anything | Founder; Lead for the manifest |
| H-05 | Empty / 1-byte files | 5 identical files of 1 byte (a newline; md5 `68b329da…`): `README.md`, `app/.gitkeep`, `reference/browsehere/README.md`, `reports/W0/.gitkeep`, `tests/.gitkeep` | `README.md`: W1.1 writes it (§4.9). `app/.gitkeep`: W1.1 deletes it. The other three: H-06, H-07 | — |
| H-06 | Placeholders with no purpose | `reports/W0/.gitkeep`: the folder holds 345 other files, so the placeholder does nothing. `tests/.gitkeep`: no plan uses a root `tests/` folder (TECH_SPEC v1.3 §3.2 and §7.1 put tests and fixtures in each module's test source sets). `AGENTS.md` L22 still names `tests/` as a W0 location | **Delete** both (founder). `tests/` is export-ignored meanwhile. If the founder deletes `tests/`, the Lead updates `AGENTS.md` L22 and removes the `/tests` line from `.gitattributes` | Founder; Lead |
| H-07 | Empty README with no owner | `reference/browsehere/README.md` is 1 byte. Nothing explains where the 3 BrowseHere notes come from or who owns them | **Keep, and fill**: two lines saying what the notes are (third-party product research from 2026, not product docs) and who owns them (Research). Or **delete** it (founder) | Founder; Research |
| H-08 | `.gitignore` gaps | Present: `*.jks`, `*.keystore`, `*.apk`, `*.aab`, `local.properties`, `.gradle/`, `build/`, `.idea/`, `*.iml`, `.DS_Store`, `__pycache__/`, `*.pyc`. Missing, with the W1.1 stack (Kotlin 2.x, AGP, Python tooling): `.kotlin/`, `captures/`, `.cxx/`, `.externalNativeBuild/`, `*.hprof`, `*.p12`, `*.pfx`, `keystore.properties`, `.ruff_cache/`, `.venv/`, `.pytest_cache/` | Proposal in §4 for a later PR. `.gitignore` is Builder-owned in W1.1, and W1.1 adds exactly one line (FD-10). The CI guard in this PR already blocks all of these paths, so the gap cannot leak into `main` meanwhile | Lead → Builder |
| H-09 | Mixed line endings in raw evidence and reference notes | CRLF in the 3 `reference/browsehere/*.md`, in M2 `cold-start-runs.txt`, `device-facts.txt` and `processes-webpage-active.txt`, and in M3 p1 `logcat-W0H.txt` and `logcat-W0H-continuation.txt` | **Keep as is.** Do **not** add `text=auto` or `eol` rules: they would rewrite raw evidence on the next commit. `.gitattributes` in this PR deliberately sets no line-ending attributes | Founder |
| H-10 | Exported docs refer to files that are not exported | `PRD_v1.3.md` cites `docs/research/*` (14 references), `docs/validation/*` (8) and `reports/W0/*` and `reports/W1/*`. `TECH_SPEC_v1.3.md` cites `docs/research/A30-teardown.md` (5), `policy-D3.md` (3), `prototype/w0-harness/README.md` (4) and `reports/*`. `ENGINEERING_STANDARDS.md` cites `AGENTS.md` (7) | Expected: the export is a build package, not an archive. The full bundle (§2.4) keeps every reference resolvable. Founder option HD-2 below | Founder |
| H-11 | Prototype folder with process files | `prototype/` holds 4 top-level briefs/protocols and 9 `handoffs/*.md` next to the harness. They are W0 history, not prototype code | **Keep** where they are. Moving them would break links from `reports/W0/*` and from `TECH_SPEC_v1.3.md`. Not exported | Founder |
| H-12 | No `.gitattributes` until now | No `export-ignore`, so `git archive` exported all 602 files (38 MB) | **Fixed by this PR** (export-ignore only) | — |
| H-13 | No CI guard for outputs, keystores or binaries | ES-9.6 was "Review (CI planned in Task C)" | **Fixed by this PR** (`repo-hygiene.yml`, `files` job). The ES-9.6 "Enforced by" column can say CI once this merges (Tech-owned doc; proposal only) | Tech |
| H-14 | History weight | `.git` holds 18 MB packed (17.49 MiB). No blob over 300 KB exists only in history: every large blob is still in the tree at `HEAD` | No history rewrite. Nothing to gain | — |

Also checked, with no issue found:
- no tracked file is ignored by `.gitignore` (`git ls-files -ci --exclude-standard` is empty);
- no file names with spaces or non-ASCII characters;
- no case-only name collisions;
- no APK, AAB, keystore or `local.properties` is tracked;
- executable bits only on `prototype/w0-harness/gradlew` and on scripts under `tools/` and `prototype/w0-harness/tools/`.

### 3.1 Duplicate groups (md5, at `2fcc715`)

Columns: copies · size of one copy · redundant bytes · common folder · file names.

| # | Copies | Size | Redundant | Folder | Files |
|---:|---:|---:|---:|---|---|
| 1 | 4 | 867,026 | 2,601,078 | `M3/…356c527/p1` | youtube-after-downs, youtube-current, youtube-playback-state, youtube-state `.png` |
| 2 | 3 | 742,153 | 1,484,306 | `M3/…356c527/p1` | tvbrowse-only, youtube-card-focus, youtube-focus-after `.png` |
| 3 | 3 | 506,196 | 1,012,392 | `M2/…254b46d` | `w0h_…20261130-002344.jsonl` in w0logs-final, w0logs-standard-final-resumed, w0logs-url-entry |
| 4 | 7 | 138,521 | 831,126 | `M2` | 254b46d: alt-back-seq-1, alt-back-to-wikipedia, alt-wikipedia-current, alt-wikipedia, standard-back-1, standard-wikipedia; d9f9ae6: wikipedia-retest `.png` |
| 5 | 2 | 583,219 | 583,219 | `M3/…356c527/p1` | youtube-video-focus, youtube-video-focus2 `.png` |
| 6 | 7 | 84,798 | 508,788 | `M2/…254b46d` | alt-back2-clean, current, home-after-back, home-after-bbc, home-after-local, standard-back-3, standard-resumed `.png` |
| 7 | 5 | 101,593 | 406,372 | `M2` | 254b46d: alt-home-fresh, device-info-screen, home-url-entry-final, standard-example; d9f9ae6: example-loaded `.png` |
| 8 | 11 | 34,627 | 346,270 | `M2/…254b46d` | `w0h_…002336.jsonl` in 11 `w0logs-*` folders |
| 9 | 4 | 107,682 | 323,046 | `M2/…254b46d` | alt-back-seq-2, alt-back-to-home, home-after-mdn-back, standard-back-2 `.png` |
| 10 | 5 | 78,701 | 314,804 | `M3/…356c527/p1` | harness-launch, harness-main, youtube-feed, youtube-recovery, youtube-setup-02 `.png` (the Lead's "5 identical PNGs") |
| 11 | 2 | 230,555 | 230,555 | `M2/…254b46d` | alt-wikipedia-english, standard-wikipedia-english `.png` |
| 12 | 11 | 22,251 | 222,510 | `M2/…254b46d` | `w0h_…002329.jsonl` in 11 `w0logs-*` folders |
| 13 | 11 | 14,886 | 148,860 | `M2/…254b46d` | `w0h_…002321.jsonl` in 11 `w0logs-*` folders |
| 14 | 2 | 139,646 | 139,646 | `M2/…254b46d` | standard-wiki-dpad-focus, wiki-dpad-focus `.png` |
| 15 | 2 | 112,169 | 112,169 | `M2/…254b46d` | crash-loop-final, restore-accepted `.png` |
| 16 | 11 | 9,959 | 99,590 | `M2/…254b46d` | `w0h_…002313.jsonl` in 11 `w0logs-*` folders |
| 17 | 3 | 48,587 | 97,174 | `M2/…254b46d` | `w0h_…003452.jsonl` in w0logs-alt-final (×2), w0logs-resumed-alt |
| 18 | 6 | 19,247 | 96,235 | `M2/…254b46d` | before-guard3-state, home-after-menu, home-after-tabs, home-from-p2, home-lower, window-afterback `.xml` |
| 19 | 2 | 83,942 | 83,942 | `M2/…254b46d` | alt-back-third, alt-home `.png` |
| 20 | 2 | 68,113 | 68,113 | `M2/…254b46d` | alt-back1-clean, device-info-exported `.png` |
| 21 | 3 | 33,755 | 67,510 | `M2/…254b46d` | `w0h_…014532.jsonl` in w0logs-final, w0logs-standard-final-resumed, w0logs-url-entry |
| 22 | 12 | 6,109 | 67,199 | `M2/…254b46d` | `w0h_…001530.jsonl` in 12 `w0logs-*` folders |
| 23 | 2 | 65,619 | 65,619 | `M2/…254b46d` | p2-run3-late, p2-run3 `.png` |
| 24 | 2 | 65,581 | 65,581 | `M2/…254b46d` | p2-run1-later, p2-run1 `.png` |
| 25 | 2 | 63,394 | 63,394 | `M1/Haier_MatrixTV_CE` | example-load, focus `.png` |
| 26 | 4 | 18,814 | 56,442 | `M3/…a9227c5/codex-quick` | D-home, after-p1-back, quick-home-for-d, quick-screen-start `.xml` |
| 27 | 3 | 24,100 | 48,200 | `M2/…254b46d` | `w0h_…004959.jsonl` in w0logs-alt-final (×2), w0logs-resumed-alt |
| 28 | 4 | 13,107 | 39,321 | `M2/…254b46d` | tests-2, tests-resumed, tests3, tests4 `.xml` |
| 29 | 12 | 2,458 | 27,038 | `M2/…254b46d` | device_info_standard.json + `device_info_20261130-003409.json` in 11 `w0logs-*` folders |
| 30 | 3 | 13,171 | 26,342 | `M2/…254b46d` | focus-crash2, focus-prev-crash, focus-terminate `.xml` |
| 31 | 3 | 12,620 | 25,240 | `M2/…254b46d` | `w0h_…001640.jsonl` in w0logs-alt-final (×2), w0logs-resumed-alt |
| 32 | 3 | 10,621 | 21,242 | `M2/…254b46d` | after-renderer-crash, current-after-terminate, tabs-after-new `.xml` |
| 33 | 2 | 19,561 | 19,561 | `M2/…254b46d` | url-entry-focus, url-entry2 `.xml` |
| 34 | 2 | 19,035 | 19,035 | `M2/…254b46d` | alt-current, home-attempt `.xml` |
| 35 | 2 | 18,811 | 18,811 | `M2/…254b46d` | current-fresh, home-fresh `.xml` |
| 36 | 2 | 15,021 | 15,021 | `M2/…254b46d` | alt-home-final, alt-home-postwiki `.xml` |
| 37 | 2 | 13,179 | 13,179 | `M2/…254b46d` | focus-guard, tests-lower-focus `.xml` |
| 38 | 2 | 13,168 | 13,168 | `M2/…254b46d` | focus-crash, focus-trigger-crash `.xml` |
| 39 | 2 | 10,621 | 10,621 | `M2/…254b46d` | focus-new-tab, window-resume `.xml` |
| 40 | 4 | 2,453 | 7,359 | `M2/…254b46d` | device_info_alt.json + `device_info_20261130-003911.json` in 3 folders |
| 41 | 5 | 1 | 4 | (root) | the 1-byte files of H-05 |

Folder prefixes: `M1`, `M2` and `M3` mean `reports/W0/logs/M1/`, `…/M2/` and `…/M3/`. `…254b46d` means `Haier_MatrixTV_CE_254b46d`, and so on.

---

## 4. Proposals for files this PR must not touch

| ID | File (owner) | Proposal | When |
|---|---|---|---|
| P-C1 | `.gitignore` (Builder in W1.1, then Lead) | Add: `.kotlin/`, `captures/`, `.cxx/`, `.externalNativeBuild/`, `*.hprof`, `*.p12`, `*.pfx`, `keystore.properties`, `.ruff_cache/`, `.venv/`, `.pytest_cache/`. Keep the FD-10 negation `!app/signing/debug.keystore` (W1.1 adds it). Do not ignore `*.zip`: exports are written outside the repo | After W1.1 merges, in a small `chore` PR |
| P-C2 | `README.md` (Builder, W1.1 §4.9) | Add one line: "Export the product files with `tools/repo/export.sh` (see `reports/repo-hygiene/REPO_HYGIENE_PLAN.md`)". Optional | W1.1 or later |
| P-C3 | `AGENTS.md` (Lead) | §7 hygiene: mention that `repo-hygiene.yml` enforces the no-output / no-keystore / 1 MiB rule, and that `file_allowlist.txt` entries need Lead approval. L22: drop `tests/` if H-06 is accepted. (`AGENTS.md` §4 "currently in W0" is stale, as reported in Task B) | Lead's next pass |
| P-C4 | `docs/technical/ENGINEERING_STANDARDS.md` (Tech) | ES-9.6 "Enforced by": "CI (`repo-hygiene.yml`)" instead of "Review (CI planned in Task C)". ES-8.7 / P-8: point to `tools/repo/ruff.toml` as the committed config. TECH_SPEC §3.6/§7.1 place P-8 in the "fast job"; this PR runs it in the separate fast workflow `repo-hygiene.yml` (as instructed for Task C), so the Tech owner may want to name that workflow there | After this PR merges |
| P-C5 | `.github/workflows/android.yml` and `config/ci/*.sh` (Builder) | Nothing needed in `android.yml`. The hygiene checks run in their own workflow, so W1.1 does not have to duplicate them. **P-8 for the W1 shell scripts:** #59 adds `config/ci/*.sh` and does not run shellcheck in CI (Builder decision 9). The `tooling` job of `repo-hygiene.yml` now shellchecks `config/ci/*.sh` whenever that folder exists (Lead review of #58). Checked locally: the 4 scripts at #59 head `3e1fed3` (`annotate_check_results.sh`, `annotate_gradle_log.sh`, `emulator_smoke.sh`, `fail_first_probes.sh`) pass ShellCheck 0.11.0 at default severity, so #59 stays green once this merges. New Builder scripts in `config/ci/` must keep passing it | Done in this PR |

---

## 5. Carry-over from Task A (F-2, F-3, F-4) and brief order §3

Re-checked at `2fcc715`. The files are owned by others, so this PR does not edit them.

| ID | Still open? | Evidence now | Proposal | Owner |
|---|---|---|---|---|
| F-1 | **Closed** | The relative-link check over 79 Markdown files finds 0 broken links. `FOUNDER_REPORT.md` L119 now links `./` | — | — |
| F-2 | **Open** | `docs/validation/W0_Validation_Plan_v1.2.md` L122: `[S29b]` = the TV Bro GitHub README. `docs/research/procurement-and-sources.md` L81: S29b = the TV Bro Google Play listing | History file, not exported. Either add a one-line erratum note at the top of the plan, or accept it as a historical record. Do not rewrite the citation | QA (validation docs) |
| F-3 | **Open** | `CHANGELOG_v1.2.md` (L30–90) and `W0_Validation_Plan_v1.2.md` (L5–18) cite `W0/protocols.md`, `W0/validation-results.md`, etc. Those files now live in `docs/validation/` and `docs/research/`. `docs/research/demand-and-competitor.md` L4 and `procurement-and-sources.md` L4 cite `../W0_Validation_Plan_v1.2.md`, which does not resolve; the real path is `../validation/W0_Validation_Plan_v1.2.md` (audit C-20) | Fix the 2 `docs/research` L4 paths (live reference docs). Leave the v1.2 history files as written, with one note that `W0/` = `docs/validation/` + `docs/research/` | Research (L4 paths); Lead (note) |
| F-4 | **Open** | `reference/browsehere/Users_Complaints_Regarding_BrowserHere_and_there_Solution.md`: the file name and title say "there" (should be "their") and "BrowserHere" (should be "BrowseHere"). L164 writes `REQUEST_install_PACKAGES` (the real name is `REQUEST_INSTALL_PACKAGES`). `BrowseHere_Reverse_Engineering.md` L145 `favoriateWebService` and L162 `golbal.css` are probably real APK strings | Reference, not exported. Fix the permission name in the text (CRLF kept). A rename of the file is a "move" and needs the founder. It would also break 5 references found by `git grep`: `PRD_v1.3.md` L49, `PRD_v1.2.md` L39, `PRODUCT_AUDIT.md` L52, `EXPERT_AGENT_BRIEF.md` L47 and `LANGUAGE_INVENTORY.md` L37. Recommendation: keep the name. Leave the APK strings as they are | Founder (rename); Research (text) |
| Order §3 | Done | `check_language.py --no-exceptions` on the #46/#47/#49 files gives **0 flagged lines**: `docs/validation/protocols.md`, `docs/validation/validation-results.md`, `docs/product/PRD_v1.3.md`, `docs/product/TV_UI_BASELINE.md`, `docs/technical/TECH_SPEC_v1.3.md`. **F-7 is still open**: the manual pass still finds single Roman Urdu words in `protocols.md` L19 (`ek hi benchmark`, a quote of the old v1.2 wording), L74 (`alag`) and L80 (`kam is baseline se`). The tool does not flag single words by design | F-7 stays with the Lead's hygiene pass, as agreed in PR #52 | Lead / QA |

---

## 6. Founder decisions (summary)

| ID | Decision | Default if no answer |
|---|---|---|
| HD-1 | Back up before deleting the repo: full `git bundle` stored offline (§2.4) | Strongly recommended; nothing changes until the founder acts |
| HD-2 | Export `docs/research/policy-D3.md` and `docs/research/A30-teardown.md` with the product docs? TECH_SPEC v1.3 cites them, and the Play policy notes matter for store submission | Not exported (they stay in the bundle). To export them, delete the `/docs/research` line in `.gitattributes` and add lines for the other two files |
| HD-3 | Deduplicate W0 evidence (H-04) | Keep everything; optional manifest |
| HD-4 | Delete `tests/.gitkeep` and `reports/W0/.gitkeep` (H-06) | Keep until decided (harmless) |
| HD-5 | Fill or delete `reference/browsehere/README.md` (H-07) | Keep |
| HD-6 | Rename the F-4 file (would break 5 references) | Keep the name |
| HD-7 | Keep `.github/` out of the export | Out. CI is GitHub-only; it can be brought back by deleting one line |

---

## 7. How the evidence was produced (reproducible)

All runs on `main` `2fcc715` in the Agent sandbox (evidence class: static).

```
git ls-files | wc -l                                          # 602
git ls-files -z | xargs -0 stat -c '%s %n' | sort -rn | head  # largest files
git ls-files -z | xargs -0 md5sum                             # duplicate groups (grouped by hash)
git ls-files -z | xargs -0 stat -c '%s %n' | awk '$1<=1'      # empty / 1-byte files
git ls-files -ci --exclude-standard                           # tracked but ignored: none
git rev-list --objects --all | git cat-file --batch-check     # history-only large blobs: none > 300 KB
git count-objects -vH                                         # size-pack 17.49 MiB
python3 tools/repo/check_files.py --all                       # 0 violations, 1 notice (H-01)
python3 tools/repo/check_language.py                          # 0 flagged lines
tools/repo/export.sh --out /tmp/tvbrowse-export.zip           # export list (PR description)
```

## 8. CI added by this PR (`.github/workflows/repo-hygiene.yml`)

| Job | What | Blocks the PR when |
|---|---|---|
| `language` | `python3 tools/repo/check_language.py` | non-English text outside `language_exceptions.txt` |
| `files` | `python3 tools/repo/check_files.py --base <PR base>`. On a push to `main` it checks the pushed range; on `workflow_dispatch` it checks all files | a changed or added file is a build output (`*.apk`, `*.aab`, `*.apks`, `*.dex`, `*.class`, `*.pyc`, `*.hprof`, `*.iml`, `local.properties`, anything under `build/`, `.gradle/`, `.kotlin/`, `.cxx/`, `captures/`, `__pycache__/`, `.venv/` …), a keystore (`*.jks`, `*.keystore`, `*.p12`, `*.pfx`, `*.pepk`, `keystore.properties`), or a binary over 1 MiB (1,048,576 bytes; NUL byte in the first 8,000 bytes). Allow-listed paths are exempt |
| `tooling` (P-8) | `ruff check tools/repo/` (config `tools/repo/ruff.toml`); `shellcheck` at default severity on `tools/repo/*.sh` and on `config/ci/*.sh` (the W1 CI scripts from W1.1, only when `config/ci/` exists); and the 15 unit tests of `check_files.py` | a lint error or a test failure |

Design notes:
- **Only new or changed files are checked in a PR**, so files already on `main` (H-01, H-02) never block unrelated PRs. Large **text** files only produce a notice: raw logs are text and must stay byte-exact.
- **Allow-list** (`tools/repo/file_allowlist.txt`): today it holds `app/signing/debug.keystore` (FD-10, W1.1 brief §4.6) and the harness `test-pattern.mp4`. A new line needs the Lead's approval in the PR (ES-9.6).
- **Hardening (ES-8.4 / P-5):**
  - `permissions: contents: read` and `persist-credentials: false`;
  - a concurrency group that cancels older runs of the same PR;
  - `timeout-minutes` on every job;
  - `actions/checkout` pinned to the full SHA of v7.0.1 (`3d3c42e…`).
- **P-8 tools:** ruff 0.17.6 (MIT) and shellcheck-py 0.11.0.1 (MIT wrapper around ShellCheck 0.11.0, GPL-3.0, used as a CI tool only). Both are installed in a venv with `pip --require-hashes` from `tools/repo/lint-requirements.txt`. They are approved as CI-only tools in TECH_SPEC v1.3 §3.3 rule 7 and do not ship in the APK.
- **Scope of P-8:** the remaining Python and shell tooling, as the TECH_SPEC says ("remaining scripts only"): ruff for `tools/repo/`, and shellcheck for `tools/repo/` plus `config/ci/` (W1 CI scripts, added by the Lead review of #58). The `config/ci/` step is skipped while the folder does not exist, so the job works both before and after W1.1 merges. The frozen W0 harness scripts under `prototype/w0-harness/tools/` are not linted.
- `w0-harness.yml` is unchanged.
