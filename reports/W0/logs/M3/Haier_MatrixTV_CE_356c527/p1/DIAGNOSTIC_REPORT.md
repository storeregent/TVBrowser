# Haier TV Sleep/Wake Diagnostic

Status: in progress. This is the founder-requested ADB-input diagnostic, not P1 evidence and not an A-01 verdict.

## Build and setup

- Device: Haier MatrixTV CE (`HRT56EU`, Android 14).
- Package/build: `dev.tvbrowse.w0harness`, standard flavor, SHA `356c527`.
- APK version: `0.4.9-m2.11.1`, versionCode `17`.
- App settings observed: Activity variant `locked`; Cursor `off`.
- Local test clip was playing fullscreen; HUD showed `P1 trial 0 · drops 0` before trial 1.
- Logcat showed `FULLSCREEN_READY` for SHA `356c527`; no `P1_ARMED` event was found.
- Input method: ADB `KEYCODE_DPAD_RIGHT`; log records `deviceId=-1`, `source=0` (synthetic input, not physical Bluetooth remote).

## Local clip diagnostic trials

| Trial | idleS | Fullscreen before/after | Playing before/after | Activity recreated | First key result | Drop | Reasons | Note |
|---:|---:|---|---|---|---|---|---|---|
| 1 | 417 | true / true | true / true | false | forward | no | none | Synthetic ADB RIGHT; P1_TRIAL event recorded. |
| 2 | 367 | true / true | true / true | false | forward | no | none | Synthetic ADB RIGHT; P1_TRIAL event recorded. |
| 3 | 348 | true / true | true / true | false | forward | no | none | Synthetic ADB RIGHT; P1_TRIAL event recorded. |
| 4 | 237 | false / false | false / false | false | none | yes | fullscreen_lost; playback_stopped; first_key_dropped | 19:19:36 device-log time; synthetic DPAD_DOWN during YouTube navigation; SHORT (<300s), not one of the three planned local trials. |

## Screenshots and logs

- `local-fullscreen.png`: local clip fullscreen before trial 1.
- `trial-01-after.png`: local clip after trial 1.
- `trial-02-after.png`: local clip after trial 2.
- `trial-03-after.png`: local clip after trial 3.
- `youtube-video-start.png`: screenshot from an earlier accidental YouTube-app foregrounding; excluded from the TVBrowse diagnostic results.
- `tvbrowse-foreground.png`: TVBrowse restored with `m.youtube.com` loaded; no video playback was started in TVBrowse.
- `logcat-W0H.txt` and `logcat-W0H-continuation.txt`: passive captures.

## Limitations

- Three planned local clip diagnostic trials are complete. During YouTube navigation inside TVBrowse, the harness recorded an additional dropped event (trial 4) before YouTube playback began. A YouTube fullscreen observation in TVBrowse is still pending.
- The separate YouTube app was briefly foregrounded before the founder clarified the one-app constraint. It was not used for results; TVBrowse was restored afterward.
- The final `adb devices -l` check showed no connected device after the TVBrowse YouTube page had loaded. No YouTube fullscreen diagnostic trial was performed.
- Exact trial 4 event: `idleS=237`, `keyCode=20`, `source=0`, `deviceId=-1`, variant `locked`, cursor `off`, fullscreenBefore/After `false/false`, playingBefore/After `false/false`, activityRecreated `false`, firstKeyResult `none`, drop `true`, drops `1`, reasons `fullscreen_lost`, `playback_stopped`, `first_key_dropped`.
- A first browser URL attempt appended to retained text and opened `youtubyoutube.com`, which redirected. I backed out immediately and did not interact further with that page; the subsequent exact `youtube.com` navigation was successful.
- ADB-injected input cannot establish that the physical BT remote wakes the TV. Do not count these observations as P1/A-01.
