# W0 — DEMAND VALIDATION & COMPETITOR TEARDOWN
> Translated to English on 2026-12-04. Original wording: commit `8b55834`. Line numbers cited by older reports refer to that commit.

**Use with:** `validation-results.md` Section D · `../W0_Validation_Plan_v1.2.md` W0-3 · Gate **D-1**

> **The wedge has already been changed:** Google TV + AOSP boxes = **primary**, legacy Fire OS = **secondary**. This validation tests that assumption; it does not wait for D-1.

---

## 1. Landing page + waitlist (14-day clock from W0-1)

**Spec (privacy-friendly):**
- Static page (GitHub/Cloudflare Pages), no analytics cookie / third-party script.
- Only one optional email field + a **device type** dropdown: `Google TV / Android TV box` · `AOSP / generic box` · `Fire TV (Fire OS)` · `Other`.
- Honest limits in the copy from day one: *"Built-in ad blocking (YouTube ads excluded) · No account, no telemetry · Google sign-in not supported."*
- Counter shows only the total + channel split (server-side aggregate, no per-user tracking).

**Record:** start date ____ · end date ____ · signups ____ · split: Google TV ___ / AOSP ___ / Fire OS ___ / Other ___.

---

## 2. Interview guide (5–8 primary + 2–3 Fire OS)

Each interview ~20 min, notes in `W0/logs/interviews/`. Questions:
1. Which app do you use to browse the web on your TV now? (TV Bro / Silk / Downloader / Puffin / none)
2. What did you last try to do, and what stopped you? (exact task)
3. What is the biggest problem with typing on the remote? (forms vs URL)
4. What happens with ads / popups? Do you use any blocker?
5. How do videos/streams play? Any subtitle/resolution problems?
6. Would you leave TV Bro (or your current app) and try a new browser? **Why / why not?**
7. Which single feature would make you switch right away? (forced ranking)
8. How much do privacy / telemetry / permissions matter? (0–5)
9. *(Fire OS only)* Exact device model/OS? Do you sideload?

**Scoring:** switching intent = an explicit "yes, if X" (translated from Roman Urdu) (not vague interest). Repeated pain = the same theme in ≥3 interviews.

---

## 3. Review mining (top 10 "missing" themes)

Sources: TV Bro Play reviews (S29b), TV Bro GitHub issues/releases (S29/S29a), Amazon Silk reviews, r/FireTV, AFTVnews comments. Each theme needs ≥2 quotes + URL. Fill the table in `validation-results.md` Section D.

---

## 4. Competitor teardown (fill during W0-3)

| Capability | **TV Bro (current)** | TV Bro **v3.0.x** (Nov 2026, verify S29a) | TV Akhi | Puffin TV | Downloader | Silk | Us (v1 plan) |
|---|---|---|---|---|---|---|---|
| Price / OSS | | | | | | | free, closed |
| Remote cursor / spatial | | | | | | | FR-02/03 |
| URL bar on home | | | | | | | FR-07/08 |
| Tabs / bookmarks / history | | | | | | | FR-11/29/50 |
| Ad-block (network) | | | uBlock lists | none | none | DNS workaround | FR-17 |
| Cosmetic / scriptlets | | | | | | | P1 |
| Popup / new-window guard | | | | | | | FR-45 |
| Phone companion | | **arrived in v3 (verify)** | | | | | FR-39 P1 → **parity** |
| Download manager / resume | | v3 resumable | | none (files) | APK fetch | | FR-31 |
| Native video player / subtitles | | embedded optimized player | | | | | FR-23/24 |
| Voice / UA / per-site zoom | | | | | | | FR-36/33 |
| DoH / profiles / PIN | | **v3 (verify)** | | | | | P2 |
| `nogms` / Amazon store presence | | | | | | | `nogms` flavor |
| Privacy positioning (zero telemetry) | | | | | | | core USP |

**⚠️ Already-known W0 input:** the TV Bro v3.0.x release notes list a phone companion app, custom DNS/DoH, profiles with PIN, contextual menu, direct navigation mode, new TV-optimized ad blocker, resumable downloads, embedded optimized video player, export/import bookmarks [S29a]. So **do not call FR-39 a "killer feature"** — it is parity.

---

## 5. 6 differentiator hypotheses — verdict (≥3 needed)

| # | Hypothesis | What TV Bro actually has (W0-3) | Verdict ✅/❌ | Evidence |
|---|---|---|---|---|
| 1 | URL/search-first UI + 60fps cursor physics + spatial jump | | | |
| 2 | Renderer-kill + process-death resilience + explicit RAM budget | | | |
| 3 | TV-grade native HLS player (resolution/audio/subtitle UI) | | | |
| 4 | Zero-telemetry + minimal-permission promise in writing | | | |
| 5 | Per-site rendering profiles + honest ad-block reporting | | | |
| 6 | Maintained `nogms` build on both stores | | | |

**If there are not ≥3 ✅** → redefine the product (with a different wedge, not feature parity). This is **part of D-1**.

---

## 6. "Why switch?" — final one-liner (write it in W0-3)

> __________________________________________________________________
> (This line goes into Section 0 of PRD v1.3 — only when ≥3 differentiators are verified.)

---

### Sources
S29/S29a/S29b TV Bro official · S29c TV Akhi · S19 Downloader official history · S22 AdGuard · S10/S12 Amazon Vega/Fire OS. Full list in `procurement-and-sources.md`.
