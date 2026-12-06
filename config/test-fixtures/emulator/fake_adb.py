#!/usr/bin/env python3
"""A fake `adb` for the test of config/ci/emulator_smoke.sh. No device, no emulator.

State lives in $FAKE_ADB_DIR. Behaviour:
- FAKE_ADB_LOSE_AFTER=N: `adb get-state` fails from its N-th call on (the device is gone).
- FAKE_ADB_LOGCAT=PATH: the output of `adb logcat -d`.
- FAKE_ADB_BACK_EXITS=0: Back does not leave the app.
- FAKE_ADB_VERSION_NAME: the versionName that `dumpsys package` reports.
"""

from __future__ import annotations

import os
import sys
from pathlib import Path

STATE = Path(os.environ["FAKE_ADB_DIR"])
APP = "dev.tvbrowse.browser/.MainActivity"
LAUNCHER = "com.google.android.tvlauncher/.MainActivity"


def _counter(name: str) -> int:
    path = STATE / name
    value = int(path.read_text()) + 1 if path.exists() else 1
    path.write_text(str(value))
    return value


def _device_gone() -> bool:
    lose_after = int(os.environ.get("FAKE_ADB_LOSE_AFTER", "0"))
    gone = STATE / "gone"
    return lose_after > 0 and gone.exists()


def main(args: list[str]) -> int:
    (STATE / "calls.txt").open("a").write(" ".join(args) + "\n")
    if args[:1] == ["get-state"]:
        lose_after = int(os.environ.get("FAKE_ADB_LOSE_AFTER", "0"))
        if lose_after > 0 and _counter("get-state") >= lose_after:
            (STATE / "gone").touch()
        if _device_gone():
            print("error: no devices/emulators found", file=sys.stderr)
            return 1
        print("device")
        return 0
    if _device_gone():
        print("error: no devices/emulators found", file=sys.stderr)
        return 1
    joined = " ".join(args)
    resumed = STATE / "resumed"
    if args[:1] in (["install"], ["uninstall"]):
        print("Success")
    elif args[:2] == ["logcat", "-d"]:
        sys.stdout.write(Path(os.environ["FAKE_ADB_LOGCAT"]).read_text())
    elif "getprop ro.build.version.sdk" in joined:
        print("36")
    elif "am instrument" in joined:
        print("INSTRUMENTATION_STATUS_CODE: 0\nOK (1 test)")
    elif "dumpsys package" in joined:
        print(f"    versionCode=1 minSdk=26 targetSdk=36\n    versionName={os.environ['FAKE_ADB_VERSION_NAME']}")
    elif "am start -S -W" in joined:
        resumed.write_text(APP)
        print("Status: ok\nLaunchState: COLD\nActivity: " + APP + "\nTotalTime: 812\nWaitTime: 820\nComplete")
    elif "dumpsys activity activities" in joined:
        current = resumed.read_text() if resumed.exists() else LAUNCHER
        print(f"  mResumedActivity: ActivityRecord{{1a2b u0 {current} t5}}")
    elif "KEYCODE_BACK" in joined:
        if os.environ.get("FAKE_ADB_BACK_EXITS", "1") == "1":
            resumed.write_text(LAUNCHER)
    elif args[:1] == ["exec-out"]:
        sys.stdout.write("PNG")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
