# W0 Harness M2.6 Assignment (Lead → Backup Android agent)

| Field | Value |
|---|---|
| Base | `main` @ `4789093` (M2.5) |
| Source | Founder device report `reports/W0/logs/M3/Haier_MatrixTV_CE_4789093/FOUNDER_REPORT.md`, main CI run 46326888365 |
| Scope | Edit only `prototype/w0-harness/**` and `.github/workflows/w0-harness.yml`. No `app/`, no PRD/TECH_SPEC |
| Budget | 2 h / 5 CI runs. Stuck triggers S1–S5 from `prototype/BACKUP_AGENT_PROTOCOL.md` apply |
| PR title | `W0 harness M2.6: working P1 video, loading state, main-frame errors, deterministic A3` |
| Version | `0.4.1-m2.6` |

## Items

1. **P1 video source (BLOCKED on the device).**
   - Google's `gtv-videos-bucket` returns HTTP 403 for every object (public reports, Nov 2026).
   - Replace the Big Buck Bunny URL in `assets/test-urls.json` and the `<video src>` in `assets/m2-video.html` with a working CC BY 3.0 copy. Candidate, reported working 6 Nov 2026: `https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4`.
   - Verify it from the CI runner (HEAD or range GET → 200/206, `video/mp4`) and record the result in the PR.
   - Keep the attribution, `preload="none"` and `loop`.
   - Add a Tests-screen entry **"P1 fullscreen video (bundled page)"** that opens `assets/m2-video.html`, so the founder can reach it with the remote.
   - Add a **non-blocking** CI notice that HEAD-checks the URL.

2. **A3 emulator flake.**
   - `navigate_to_url_entry()` in `tools/emulator-m1.1-checks.sh` uses blind counted presses (UP, LEFT ×4, UP). On run 46326888365 it landed on "Mark step", and OK then opened `MarkStepDialog`.
   - Replace it with verified stepping: wait for the expected initial focus, then press one key at a time and check the focused node with a UI dump after each press, until the URL entry is focused (bounded attempts).
   - If the URL entry is not reached, fail with a clear message. **Never press OK on an unverified focus.**
   - Reuse the same helper wherever an A-suite check navigates to the URL entry.
   - Do not weaken any assertion.

3. **N1: stale page flash.**
   - Opening a site from Home briefly shows the previous page, because the live WebView is re-attached with its old frame.
   - For a Home-initiated load (`fromHome=true`), cover the WebView with a loading overlay ("Loading <host>…", harness theme) until `onPageCommitVisible`, a main-frame error, or a 20 s timeout.
   - The previous page must never be visible.
   - Log `HOME_LOAD_OVERLAY {shown|hidden, reason, ms}`.
   - Back, forward, reload and tab switches are unchanged.

4. **N2: sites that "do not load" (diagnostics, not a fix).**
   - Add `onReceivedHttpError` (log main-frame only: `MAIN_FRAME_HTTP_ERROR {url, status}`).
   - Add `onReceivedSslError` (log, then `cancel()`, no bypass).
   - Make main-frame `RECEIVED_ERROR` and HTTP ≥400 visible: a small harness error panel with the URL, the code, and Retry / Home buttons.
   - Add `LOAD_TIMING {url, startedMs, commitMs, finishedMs}` per main-frame load.
   - **Do not** change the UA, the blocklist or site-specific behaviour.
   - Emulator check: a local asset that returns 404 (or an unresolvable host) shows the panel and logs the event.

## Rules

- All existing blocking gates must stay green on **both** the push run and the PR run.
- Emulator-only evidence is labelled emulator. No physical-device PASS claims.
- Add JVM tests for any new pure rules (overlay/timeout state, error classification).
- End with the AGENTS.md §9 report in the PR body. **Do not merge.** The founder merges after the Lead review.
