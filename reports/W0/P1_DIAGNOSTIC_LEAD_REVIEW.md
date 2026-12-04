# Lead review: Codex Haier P1 session, build `356c527` (2026-12-04)

**Evidence reviewed:** `reports/W0/logs/M3/Haier_MatrixTV_CE_356c527/p1/` (uploaded to main in `b41691e`)
- `P1_PREPARATION.md`, `DIAGNOSTIC_REPORT.md`
- `logcat-W0H.txt` (18:02–18:05) and `logcat-W0H-continuation.txt` (18:49–19:25)
- 36 PNG files

**Reviewer:** Lead. Static review of the logs, plus a local run of `tools/w0-evidence-report.py` on the logcat JSON.

## Verdict

| Item | Status | Why |
|---|---|---|
| **A-01 (P1, BT remote sleep → fullscreen drop)** | **NOT TESTED** | 0 physical-remote trials. Every key was ADB-injected: `source=0`, `deviceId=-1`. |
| Codex diagnostic, 3 local-clip trials | Informational only (not P1 evidence) | idle 417 / 367 / 348 s. Fullscreen and playback held, no Activity recreation, and the first key gave `forward`. |
| Diagnostic trial 4 (drop) | **Invalid trial**, excluded | Fullscreen had been left on purpose (`FULLSCREEN_HIDE` at 19:08:57). The app was backgrounded at 19:16 (`ON_STOP`). An ADB DOWN on a YouTube page was then recorded as a drop (`fullscreenBefore=false`). |

Why the ADB trials cannot answer A-01:
- The A-01 hypothesis is that the **BT remote** goes to sleep and its first wake key triggers a reconnect, then a config change, then a fullscreen drop.
- ADB input bypasses the remote completely.
- There was no `ON_PAUSE`, `ON_STOP` or config change during trials 1–3. The TV and app stayed awake throughout, which is expected while video is playing.

The evidence is labelled honestly in `DIAGNOSTIC_REPORT.md` ("not P1 evidence and not an A-01 verdict"). **ACCEPT** as a diagnostic record.

## Findings

| ID | Finding | Severity | Action |
|---|---|---|---|
| F5 | **The recorder stays armed after a deliberate fullscreen exit or app background.** The next idle key is then logged as a drop (trial 4). In a real P1 run, a founder pressing Back would look like a drop. | Medium | Procedure now: never leave fullscreen during a series. Code later: mark trials with `fullscreenBefore=false` after a user-initiated `FULLSCREEN_HIDE` as `eligible:false`. |
| F6 | **`w0-evidence-report.py` does not exclude synthetic input.** On this corpus it outputs **A-01 FAIL** ("1/4 locked drops"), which is wrong because the input was ADB and trial 4 was invalid. | Medium | Lead grades A-01 manually from `P1_TRIAL` rows. Code later: count only trials with `deviceId>0`, and grade synthetic-only data as NOT TESTED. |
| F7 | **The logcat capture has a 43-minute gap** (18:05:43–18:49:10), and `P1_ARMED` falls inside it. The integrity check cannot run without `P1_ARMED`, and the report does not flag its absence. | Low | Next run: also export and pull the on-device session JSONL (`tools/pull-logs.sh`), not only logcat. Code later: missing `P1_ARMED` → UNVERIFIED. |
| F8 | **Recorder state persists across launches.** The prefs on the TV now hold trials 4 / drops 1, locked, armed. A new series would continue from trial 5 with a drop already counted, and any cold start adds a `process_restarted` drop. | **Blocks a real P1 run on the current install** | Before the real P1 run: back up `w0logs`, uninstall, reinstall the same `356c527` APK. Use a new evidence folder. |

Other notes:
- The typo URL `youtubyoutube.com` redirected to an ad/scam domain (HTTP 400). This has no harness impact. It is a W1 input for the safe-browsing and typo-domain UX.
- Several PNGs are byte-identical duplicates by size, e.g. `youtube-state.png`, `youtube-current.png` and `tvbrowse-foreground.png`. Also, `youtube-video-start.png` is referenced but not present.
- `tests-*.png` and `settings-*.png` match the logged settings: Locked, Cursor OFF, standby `prewarm`, WebView 158.0.8127.92.

## Path to A-01 (founder decision)

- **Option A: real P1 (recommended if 80 minutes are available).**
  - Build: the same `356c527`, freshly reinstalled (F8).
  - The founder uses only the physical BT remote: 10 Locked trials in one sitting, then 3 Unlocked. Idle ≥5 min before each wake key, and never leave fullscreen.
  - Codex only monitors. It runs `logcat` and pulls the session JSONL at the end.
  - Output folder: `reports/W0/logs/M3/Haier_MatrixTV_CE_356c527/p1-physical/`.
  - Lead grades the result manually: count only `deviceId>0` rows.
- **Option B: accept the risk.** A-01 stays **UNVERIFIED** in D-2. W1 keeps the Locked variant (handles config changes, no recreation) as the mitigation, and P1 is re-run before beta.
- F5–F7 code fixes are **not required** before Option A, because procedure and manual grading cover them. They can be bundled into W1 tooling.
