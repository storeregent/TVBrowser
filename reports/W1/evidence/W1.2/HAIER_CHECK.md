# W1.2 Haier check (founder, physical device)

| Field | Value |
|---|---|
| Device | Haier HRT56EU, Android TV 14 (API 34), WebView 158.0.8127.92 |
| Build | `0a4dc1b` (W1.2 merged, #62), installed by the founder on 2026-12-07 |
| Brief | `reports/W1/briefs/W1-2_ENGINE_BRIEF.md` §1 and §6 item 6 |
| Recorded by | Lead, from the founder's report on 2026-12-07 |

## Results

| Step (brief §1) | Result | Evidence class | Notes |
|---|---|---|---|
| 1. Install over W1.1; Home opens with one address field | PASS | physical device | The founder saw the wordmark, the "Web address" label and the field with the `example.com` hint, and the debug diagnostics strip at the bottom |
| 2. OK on the field opens the TV keyboard; typing an address and OK opens the page | **FAIL** | physical device | OK on the focused field does **not** open the keyboard. With a phone used as a Bluetooth remote keyboard, `youtube.com` could be typed into the field, but its Enter did not open the page |
| 3. Back walk | BLOCKED | — | Needs step 2 |
| 4. `chrome://crash` and a photo of the diagnostics strip | BLOCKED | — | Needs step 2 |
| 5. YouTube Back-exit, relaunch, play (L1) | BLOCKED | — | Needs step 2 |
| 6. TV Home button stops the video | BLOCKED | — | Needs step 2 |

## Lead analysis (from source reading, UNVERIFIED on the device)

- `HomeContent.kt` uses the state-based `BasicTextField` with `KeyboardOptions(showKeyboardOnFocus = false)`.
- In Compose Foundation (`TextFieldDecoratorModifier.startInputSession`, androidx main branch), focus starts **no input session** when `showKeyboardOnFocus` is false. Only a touch tap starts one.
- OK (DPAD_CENTER) maps to `KeyCommand.CENTER`, which calls `keyboardController.show()`. Without an input session there is nothing to show, so OK does nothing on a TV.
- Hardware Enter and NumPad Enter map to `KeyCommand.NEW_LINE`, which submits a single-line field. The emulator test proved that path with `adb input keyevent ENTER`.
- Why the phone's Enter did not submit is unknown. The phone app may send DPAD_CENTER or another key code instead of ENTER. The fix adds a debug "last key" readout so that the next Haier check shows which key arrives.

## Why CI did not catch it

`AddressKeyInputTest` types with `adb shell input text` and presses ENTER. Both bypass the on-screen keyboard. The Lead review of #62 recorded that OK and the on-screen keyboard were left to this Haier check, and this check found the defect. Lesson for W1.3: every text field needs a device-level check that OK opens the keyboard, and CI should assert that the keyboard is shown where the emulator allows it.

## Next

W1.2.1 fix by the W1.2 Builder (one small PR), then the founder repeats steps 2–6. W1.3 does not start until this check is PASS (W1.3 brief, start condition).

---

## Re-check after the W1.2.1 fix (#67, build `d5e20f5`, 2026-12-07)

Emulator run 2: [47904654317](https://github.com/storeregent/TVBrowser/actions/runs/47904654317), all PASS on API 36 and API 26. `AddressKeyboardTest` failed on the unfixed code in run 47873234326 and passes now.

| Step | Result | Evidence class | Founder's observation |
|---|---|---|---|
| 1. Home opens, no keyboard by itself | PASS | physical device | Home shown; keyboard closed |
| 2. OK opens the TV keyboard | PASS | physical device | Keyboard opened |
| 3. Type `youtube.com`, Go: the page opens | PASS | physical device | YouTube opened |
| 4. Phone keyboard, Enter submits | PASS | physical device | Worked |
| 5. Back walk | PASS | physical device | A video in the page played; Back returned to the previous page; Back again showed Home |
| 6. `chrome://crash` (debug) | PASS | physical device | YouTube loaded again by itself and the app stayed open. The photo of the diagnostics strip was not provided, so the recovery counter on the device is UNVERIFIED |
| 7. L1: Back-exit, relaunch, YouTube plays | PASS | physical device | The video played |
| 8. TV Home button stops the video | PASS | physical device | The app left the screen, the video stopped, and the remote worked on return |
| 9. `releaseLike` installs over debug | PASS | physical device | Installed over it; no second app |
| 10. `releaseLike` refuses `chrome://crash` | PASS | physical device | Only web addresses work |

**W1.2 Haier check: PASS.**

## Founder observations outside the W1.2 acceptance

| # | Observation | Lead classification | Where it goes |
|---|---|---|---|
| O-1 | No cursor on web pages | Planned feature, not a defect: the virtual cursor is FR-02 (W3–4) | W3–4 Input, first item |
| O-2 | On web pages the focused element cannot be seen, so the founder navigated by guessing | Known W0 lesson N6: many sites (YouTube among them) hide D-pad focus. The browser-drawn focus help is FR-03 (W3–4); the cursor (O-1) also solves it. App screens use the FD-14 style and are checked at each milestone | W3–4 Input, together with O-1 |
| O-3 | Once, pressing Back repeatedly did not leave YouTube | **Possible defect, cause unknown.** Candidates (all UNVERIFIED): the site adds history entries without the user (SPA `pushState`); a page that redirects again when the user goes back to it, so Back lands on the same page; a Back press that arrives while a navigation is still committing. It happened once, and the steps are not known | **W1.3 investigation I-1** (`W1-3_SHELL_BRIEF.md`), cause first, then a fix with a fail-first test, by the W1.3 agent |
