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
