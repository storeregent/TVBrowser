# Independent Expert Review Brief (draft for founder approval)

| Field | Value |
|---|---|
| Requested by | Founder (device test of `4789093`): "the app feels like jugaad, not a professional team; we need an expert who reviews the code and says where the jugaad is and how to improve it" |
| Prepared by | Lead orchestrator. **Note:** the Lead wrote the briefs for this code, so the Lead is not an independent reviewer. That is why this brief asks for an outside reviewer |
| Status | **DRAFT. Needs founder decision** on whether to hire, who, and the budget |

## 1. Who

A senior Android engineer, ideally **5+ years**, with shipped **Android TV / Google TV** apps and deep **WebView** experience. They should know:
- the WebView lifecycle;
- renderer crashes;
- low-RAM devices;
- Compose for TV and focus handling.

Options:
- (a) a human freelancer, for example Upwork or Toptal. Ask for a portfolio with a TV app on Play;
- (b) a fresh AI coding agent that has no history in this repo, as a cheaper first pass;
- (c) both: (b) first, then (a) checks the conclusions.

Recommended: **(c)**, or at least (a) before W1 starts.

## 2. What to review

| Input | Path |
|---|---|
| W0 harness code (≈5.9k lines of Kotlin) | `prototype/w0-harness/harness/src/**` |
| CI and device scripts | `.github/workflows/w0-harness.yml`, `prototype/w0-harness/tools/**` |
| Product and architecture intent | `docs/product/PRD_v1.2.md`, `docs/technical/TECH_SPEC_v1.2.md` |
| Device evidence | `reports/W0/logs/**` |
| Audit | `reports/project-audit/` |

Context for the reviewer: W0 is a **throwaway test rig** (F-03: production code will be new code in `app/`). The review must separate:
- **acceptable for a harness**: debug labels, test buttons, no design system;
- **real engineering problems that must not carry into W1**.

## 3. Questions to answer

1. **Jugaad list.** Concrete places where the code is patched instead of designed, with file:line references, why each matters, and the proper fix. Areas already suspected:
   - `WebViewPool` (≈1.1k lines, many responsibilities);
   - the global mutable `AppState`;
   - navigation split between an app-owned stack and WebView history;
   - flag-based state such as `pendingHomeRoot`;
   - no loading/error states;
   - blind D-pad shell tests and CI flakes.
2. **Reuse vs rewrite.** Which W0 parts are safe to port to W1 (rules and policies with JVM tests, for example `LongOkPolicy` and `PopupRules`) and which must be redesigned.
3. **W1 architecture.** Module boundaries, state management (ViewModel/UDF), navigation model, WebView lifecycle and pooling for 1–2 GB devices, crash recovery, and the test strategy (unit / instrumented / device). Check this against TECH_SPEC v1.2 and flag disagreements; the reviewer does not edit the spec.
4. **TV UX quality.** What makes the harness feel unprofessional, and the minimum design system and interaction patterns W1 needs: focus visuals, loading/error states, HUD, cursor with edge auto-scroll, keyboard.
5. **Process.** What about how the agents build (brief → milestone patches → CI) produced the jugaad, and how to change it: definition of done, code review gate, UX acceptance by a human.

## 4. Deliverables

- `reports/expert-review/EXPERT_REVIEW.md`:
  - a severity-ranked findings table (Critical / Major / Minor) with file:line references;
  - a reuse-vs-rewrite table;
  - recommended W1 architecture (1–2 pages);
  - top 10 actions.
- A 30–45 min call or recorded walkthrough with the founder (for a human reviewer).
- Rules: read-only review. No code changes and no edits to the PRD/TECH_SPEC. Do not claim device results the reviewer did not observe.

## 5. Size and timing

- Human: about **1.5–3 days** of review. Budget: founder decision.
- Timing: **after** the W0 final report and **before** any W1 decision, so the result feeds the W1 plan.
- This review does **not** authorise W1 (F-01 stands).
