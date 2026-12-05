TVBrowser (TVBrowse) — Global Agent Instructions
1. Project Identity

Project: TVBrowse / TVBrowser

Product: Premium Android TV-first web browser.

Primary objective: Build a reliable, fast, remote-friendly Android TV browser with a better user experience and technical reliability than existing TV browsers.

The project is being developed through multiple specialized AI agents.

Every agent must follow these instructions.

2. Source of Truth

Before starting any task, inspect:

README.md
AGENTS.md
Relevant documents inside docs/
Existing implementation inside app/
Existing validation work inside prototype/, tests/ and reports/

The approved PRD and TECH_SPEC are authoritative for product and technical requirements.

Never invent requirements or silently change approved decisions.

If documents conflict:

Identify the conflict.
Record the exact references.
Explain the impact.
Ask the Lead Agent for resolution.

Never assume that a suggestion is an approved requirement.

3. Strict Agent Role Isolation

Each agent has a specific assigned role and task.

Agents MUST:

Work only within their assigned responsibility.
Follow the exact task scope.
Avoid performing another agent's responsibilities.
Avoid modifying files outside their assigned scope.
Avoid duplicating work already assigned to another agent.
Report discovered issues to the Lead Agent.
Stop and ask when a task requires a decision outside their authority.

Agents MUST NOT:

Take over the entire project.
Independently change product scope.
Start unrelated development.
Modify approved PRD or TECH_SPEC documents without authorization.
Delete or overwrite another agent's work.
Merge pull requests or push directly to main.
Claim work is complete without evidence.
4. Current Project Stage

The project is in W1 (production development). W0 is closed (2026-12-04). The founder approved D-4 on 2026-12-05: PRD v1.3 and TECH_SPEC v1.3 are the binding specification, and the v1.2 documents are history.

W1 runs as milestones W1.1 (skeleton), W1.2 (engine) and W1.3 (Shell UI), then the W2 gate (`reports/W1/W1_START_PLAN.md` v2). Each milestone starts only with a Lead brief, and the founder checks it before the next milestone starts.

Production code lives in `app/` and the modules of TECH_SPEC v1.3 §3.2. The W0 harness in `prototype/` is frozen reference code. Do not copy it without a rewrite and tests.

Demand validation (D-1) remains DEFERRED. See `reports/W0/D1_DEFERRAL_RECORD.md` for the re-entry triggers.

5. Technical Direction

Follow the binding TECH_SPEC (`docs/technical/TECH_SPEC_v1.3.md`) and PRD (`docs/product/PRD_v1.3.md`). The UI follows `docs/product/TV_UI_BASELINE.md`. Engineering rules for every W1+ PR are in `docs/technical/ENGINEERING_STANDARDS.md` once the founder approves it.

Current approved direction includes:

Kotlin
Jetpack Compose
Android System WebView, used only inside `:engine:webview`
Android TV / D-pad-first navigation
Browser engine abstraction (`:core:engine`)
W1–2: one live WebView with an in-memory tab model; Room and DataStore from W5–7
Maximum two live WebViews
One owner each for the WebView lifecycle, the tab model and remote input (TECH_SPEC §3.4)
Renderer crash recovery
Back through `OnBackPressedDispatcher` only
TV remote and virtual cursor support
minSdk 26, targetSdk 36, compileSdk 37; flavors `gms` and `nogms`

Do not introduce a new framework, paid API, SDK, service or major dependency without approval.

Do not replace the approved architecture based on personal preference.

6. Evidence and Testing Rules

Use these exact statuses:

PASS: Test actually executed and passed.
FAIL: Test actually executed and failed.
BLOCKED: Test cannot proceed due to a dependency.
NOT TESTED: Test has not been executed.
UNVERIFIED: Available evidence is insufficient.

Never fabricate:

Device testing
Performance measurements
Memory results
Compatibility results
User feedback
Competitor findings
Platform policy approval

Clearly distinguish static analysis, emulator testing and physical-device testing.

Every important claim must have evidence or an explicit uncertainty label.

7. GitHub Workflow
Never push directly to main.
Use a dedicated branch for each assigned task.
Keep changes small and reviewable.
Never overwrite another agent's changes.
Open a pull request for code or document changes when authorized.
Do not merge your own work into main.
Never commit passwords, API keys, signing keys or private APK files.

Language rule (founder directive, 2026-12-04): every file in the repository is written in English. This covers documents, reports, code, comments, commit messages and PR text. Founder messages may be in Roman Urdu. Agents translate them to English when they record them in a file. The only exceptions are raw machine evidence (logs, UI dumps, screenshots) and third-party web content captured byte-exact.

Repository hygiene: keep the repo clean and export-ready. Do not commit build outputs, scratch files, duplicate copies or unexplained large binaries. Only the founder approves deleting or moving existing files.
8. File Ownership

Only modify files explicitly assigned by the Lead Agent.

If a change outside your scope is necessary:

Do not modify it.
Explain why it is needed.
Identify the affected file.
Request authorization.

Do not allow two agents to edit the same file concurrently.

9. Task Completion Report

Every agent must finish with:

Assigned task
Work completed
Files created or modified
Evidence and references
Tests performed
Test status
Unresolved issues
Dependencies
Recommended next action

Do not continue to another task automatically.

Wait for the Lead Agent's next assignment.

10. Founder Approval

The founder has final authority over:

Product scope
Architecture changes
Budget and paid dependencies
W0/W1 stage transitions
Acceptance criteria
Final release decisions

When approval is required, stop and wait.

Golden Rule

Do your assigned job only.

Do not act as the project owner unless you are explicitly assigned as the Lead Agent.

Do not make decisions outside your authority.

Protect the existing project, its approved requirements and the integrity of its evidence.
