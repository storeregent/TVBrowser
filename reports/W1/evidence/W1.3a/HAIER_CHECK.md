# W1.3a Haier check (milestone build)

Status: **NOT TESTED**. This is a checklist for the founder's milestone build, not a record of a passed check.
The informal H-1 observation on an earlier build is recorded in the Lead's PR comment; it is not acceptance.

- **H-1 — menu toggle and long-press safety:** open a page, wait for the passive HUD to hide, then hold OK.
  Hold OK again on the focused Home row: the menu must close, the page must retain focus, and Home must not open.
  Check the Menu key toggles the menu the same way if the remote has one. A short OK on the Home row opens Home;
  a short OK on a page link activates it. Long OK must not activate a focused HUD button or page link.
- Open a typed site from Home; check the requested URL and loading panel, then that the new page appears.
- Open the HUD URL field with the remote, press OK, and check that the TV keyboard appears and Go submits.
- Walk Back through site history and Home; also test Home → a new site → Back does not revive the old site.
- Retry the observed YouTube Back sequence if it can be reproduced. The physical O-3 linkage remains UNVERIFIED.
- Check Google sign-in displays the informational message with OK focused and does not leave the previous page.
- Check network/SSL errors and non-web-scheme confirmation when representative sites are available.
- Check location requests are denied with an understandable message and no permission is granted.
- Check the HUD, text and focus treatment at normal viewing distance and overscan-safe edges.

Record the tested APK commit/version, exact steps, result (PASS, FAIL, BLOCKED, NOT TESTED or UNVERIFIED),
and any photos separately after the founder performs the check. Do not infer a physical result from an emulator.
