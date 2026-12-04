# P1 Preparation Notes

Status: awaiting founder setup in the app.

## Build inspected

- ZIP provided locally: `APKs/w0-harness-356c527.zip`.
- Extracted standard APK: `APKs/unpacked-356c527/standard/debug/harness-standard-debug.apk`.
- Package: `dev.tvbrowse.w0harness`.
- APK metadata: versionName `0.4.9-m2.11.1`, versionCode `17`.
- APK SHA-256: `98FF7E488C69AFE3AE4BEA6E007D35656453E7AC93E7C07FB93A058D489E30BF`.
- This is the ZIP build selected by the founder's latest instruction. It differs from the older version previously installed on the TV.

## Device preparation

- Initial `adb devices -l` showed one device: model `Haier_MatrixTV_CE`, product `HRT56EU`.
- Read-only package check showed standard harness versionName `0.4.8-m2.11`, versionCode `16`.
- Read-only check showed `dev.tvbrowse.w0harness.alt` is not installed.
- Standard and alt external `w0logs` paths were absent when checked; no log backup was needed or made.
- Read-only settings observed: `screensaver_enabled=1`; `screen_off_timeout=600000`.
- The TV later reconnected and `adb devices -l` showed exactly one online Haier device.
- The previous standard app was uninstalled and the ZIP's standard debug APK installed successfully.
- Post-install package metadata: versionName `0.4.9-m2.11.1`, versionCode `17`; `pm path` resolved the standard package.
- The alt package remains uninstalled.
- Passive `adb logcat -v time -s W0H:I` capture is running at `logcat-W0H.txt` (local PID 14552).
- Read-only settings observed again: `screensaver_enabled=1`; `screen_off_timeout=600000`.
- No device input, broadcasts, or setting changes were sent.

## P1 trials

- Locked: 0 recorded.
- Unlocked: 0 recorded.
- No P1_ARMED or P1_TRIAL events have been collected yet.
- During founder setup, `activity_variant` changed to `unlocked` at 18:02:35 and back to `locked` at 18:02:41 (device log time).
- At 18:04:10, `URL_ENTRY_ACCEPTED` recorded `youtube.com`; subsequent log events show YouTube navigation. P1 local clip setup has not been confirmed.
- A-01 verdict: for Lead.

## Resume condition

Reconnect the physical Haier TV so `adb devices -l` shows exactly one online device. Then repeat the required log backup check before uninstalling and installing the local standard APK. Keep all founder interaction on the physical BT remote.
