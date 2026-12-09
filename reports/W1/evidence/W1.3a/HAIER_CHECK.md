# W1.3a Haier check (milestone build)

**Result: PASS — founder, 2026-12-09, `49e10d1`**, on the Haier HRT56EU, as reported in the [Lead ACCEPT](https://github.com/storeregent/TVBrowser/pull/69#issuecomment-7549538026). The founder reported that all checklist items passed. No photos were attached; the HUD-over-white photo remains a low-priority, non-blocking follow-up. This is physical-device evidence, separate from the emulator run.

**Tested APK:** `tvbrowse-49e10d1-gms-releaseLike.apk`
**Version:** `0.1.0-w1.2+49e10d1`

## Remote-only checklist

- **H-1 — menu toggle and long-press safety:** open a page, wait for the passive HUD to hide, then hold OK.
  Hold OK again on the focused Home row: the menu must close, the page must retain focus, and Home must not open.
  Check the Menu key toggles the menu the same way if the remote has one. A short OK on the Home row opens Home;
  a short OK on a page link activates it. Long OK must not activate a focused HUD button or page link.
- Open a typed site from Home; check the requested URL and loading panel, then that the new page appears.
- Open the HUD URL field with the remote, press OK, and check that the TV keyboard appears and Go submits.
- **Back case 1 — page history:** navigate from A to B, then press Back once: A and its URL appear, with the loading state as needed. A passive HUD must not consume the press.
- **Back case 2 — first page:** press Back on the first page to reach Home; Back on Home exits, and relaunch shows Home.
- **Back case 3 — new root:** browse A → B, open Home, open C, then press Back: Home appears, never A or B.
- **Back case 4 — renderer crash:** after a renderer crash on B, B reloads and the app stays open; Back reaches Home (the W1–2 restore limit).
- Open YouTube, play two videos one after another, then press Back repeatedly: Home must be reached in a bounded number of presses. The founder observed no trap; linkage to the earlier O-3 observation remains observational, not proven.
- Check Google sign-in displays the informational message with OK focused and does not leave the previous page.
- Check network/SSL errors and non-web-scheme confirmation when representative sites are available; network error Retry starts focused.
- Check location requests are denied with an understandable message and no permission is granted.
- While a video is playing, open Home through the menu: the video and audio stop.
- **FD-14 sofa check:** at about 3 m, identify the focused HUD button, search box and dialog buttons within one second, including over a white web page. Check focus is visible without a ring, along with text and overscan-safe edges.
- **Photo follow-up:** take a photo of the HUD over a white page. No photo was attached to the founder report; this is not a merge blocker.
