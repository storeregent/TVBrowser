# W1.3b Haier check

**Result: NOT TESTED.** This is a checklist for the founder after the Part B build is complete and the Lead's emulator milestone is green. Do not treat this document as evidence of a pass.

Record the date, device model, APK filename, version and commit, build flavor, Android and WebView versions, and the outcome of each item. Record any failures and attach the Welcome photograph. Use the TV remote only unless a step says otherwise.

## Fresh first run

- Clear TVBrowse's app data in TV Settings → Apps. Enable airplane mode and launch: Welcome appears without an error (if WebView is missing or too old, its message appears before Welcome). Turn airplane mode off for the online checks.
- With app data cleared, confirm no search engine is selected, Search suggestions is on, and the five engines are in alphabetical order: Bing, DuckDuckGo, Ecosia, Google, Startpage.
- Use the D-pad to select an engine, turn suggestions off and Continue. Home appears. Exit and relaunch: Home appears without Welcome.
- Clear app data and launch again. Press Back on Welcome: the app exits. Relaunch: Welcome returns. Continue without selecting an engine: Home appears; enter a bare-word search and check that the engine picker opens.
- Take a photograph of Welcome. At approximately 3 m, check that text, selected state, focused rows and overscan-safe edges are distinguishable (FD-14).

## Search and Settings

- For each engine, select it and search for `weather lahore`; record whether its actual results page opens. All five templates remain **UNVERIFIED** until individually checked on the Haier.
  - Bing: NOT TESTED
  - DuckDuckGo: NOT TESTED
  - Ecosia: NOT TESTED
  - Google: NOT TESTED
  - Startpage: NOT TESTED
- Enter `example.com` and check that it opens as an address. Press OK on the focused Home search field and check that the TV keyboard opens and its Go key submits.
- Open Settings from the Home dock and from the HUD. Check Back closes Settings and returns to the prior screen. Change the engine and suggestions preference and check they persist after relaunch.
- On a gms build, check that Safe Browsing is available and on by default, and that it can be turned off and back on. On a nogms build, check that Safe Browsing is described as unavailable. The emulator's WebView readback is separate evidence of the actual setting.
- Check Privacy notice and About, including app version, installed WebView version and the Figtree licence. Check that the flavor-specific crash disclosure matches the build.
- At approximately 3 m, check focus visibility, text and overscan on Settings (FD-14).

## Regression

- Repeat the applicable remote-only checks in `reports/W1/evidence/W1.3a/HAIER_CHECK.md`, including HUD focus, page navigation, Back, keyboard, loading/errors and video stopping on Home. Record outcomes separately; do not carry the Part A pass forward as Part B evidence.
