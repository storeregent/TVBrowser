#!/usr/bin/env python3
"""A fake `adb` for the test of config/ci/emulator_smoke.sh. No device, no emulator.

State lives in $FAKE_ADB_DIR. Behaviour:
- FAKE_ADB_LOSE_AFTER=N: `adb get-state` fails from its N-th call on (the device is gone).
- FAKE_ADB_LOGCAT=PATH: the output of `adb logcat -d`.
- FAKE_ADB_BACK_EXITS=0: Back does not leave the app.
- FAKE_ADB_VERSION_NAME: the versionName that `dumpsys package` reports.
- FAKE_ADB_PACKAGE_UID_OUTPUT: `cmd package list packages -U` output; empty simulates no result.
- FAKE_ADB_PACKAGE_UID_FAIL=1: the package-list command fails.
- FAKE_ADB_DUMPSYS_UID_FIELD: userId, appId or none in `dumpsys package`.
- `am instrument` fetches <testPageBase>/a.html from the host (10.0.2.2 is the host's loopback here) and
  passes only if the test page server answered with test page A.
- FAKE_ADB_JSONL=0: `run-as ... cat` of the diagnostics JSONL prints nothing (the file is missing);
  FAKE_ADB_JSONL=PATH: it prints the file at PATH.
- FAKE_ADB_REFUSAL: the text that the window shows after `input text` + Enter (T-8); empty = no message.
- FAKE_ADB_FIELD_FOCUSED=0: the address field is not focused (T-8).
- FAKE_ADB_SHOW_IME_STICKS=0: `settings put secure show_ime_with_hard_keyboard` has no effect.
- FAKE_ADB_IMES: what `ime list -s` prints (default: the Leanback keyboard; empty = no input method).
- `uiautomator dump /dev/tty` writes no XML, as on CI (`adb shell` without a terminal has no tty);
  `uiautomator dump FILE` writes the window to FILE, and `adb exec-out "cat FILE ..."` reads it.
"""

from __future__ import annotations

import os
import sys
import urllib.request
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


def _instrument(args: list[str]) -> str:
    if "P5ProbeTest" in " ".join(args):
        welcome = int(os.environ.get("FAKE_ADB_UID_BYTES", "0"))
        home = welcome + int(os.environ.get("FAKE_ADB_HOME_UID_BYTES", "0"))
        control = home + int(os.environ.get("FAKE_ADB_CONTROL_UID_BYTES", "100"))
        for phase, timestamp, count in (("welcome", "161", welcome), ("home", "222", home),
                                        ("control", "223", control)):
            (STATE / f"p5-{phase}-time.txt").write_text(timestamp)
            (STATE / f"p5-{phase}-netstats.txt").write_text(
                f"UID stats:\n  Complete history:\n  ident=[wifi] uid=10123 set=DEFAULT tag=0x0\n"
                f"    NetworkStatsHistory: bucketDuration=7200\n      st=100 rb={count} tb=0\n",
            )
        (STATE / "p5-control-response.txt").write_text(
            os.environ.get("FAKE_ADB_CONTROL_RESPONSE", "HTTP/1.1 200 OK"),
        )
        return "INSTRUMENTATION_STATUS_CODE: 0\nOK (1 test)"
    base = args[args.index("testPageBase") + 1] if "testPageBase" in args else ""
    url = base.replace("10.0.2.2", "127.0.0.1") + "/a.html"
    try:
        with urllib.request.urlopen(url, timeout=5) as response:
            page = response.read().decode()
    except (OSError, ValueError) as error:
        return f"INSTRUMENTATION_STATUS: stack=could not load {url}: {error}\nFAILURES!!!\nTests run: 1,  Failures: 1"
    if "TVBrowse test page A" not in page:
        return "FAILURES!!!\nTests run: 1,  Failures: 1"
    if "WelcomeFirstRunTest" in " ".join(args) and os.environ.get("FAKE_ADB_FIRST_RUN_EMPTY") == "1":
        return "OK (0 tests)"
    if "WelcomeFirstRunTest" in " ".join(args) and os.environ.get("FAKE_ADB_FIRST_RUN_FAIL") == "1":
        return "FAILURES!!!\nTests run: 1,  Failures: 1"
    first_run_tests = ("WelcomeFirstRunTest", "WelcomeWithoutEngineTest", "PrivacyDisclosureTest")
    if any(name in " ".join(args) for name in first_run_tests):
        return "INSTRUMENTATION_STATUS_CODE: 0\nOK (1 test)"
    return "INSTRUMENTATION_STATUS_CODE: 0\nINSTRUMENTATION_STATUS_CODE: -4\nOK (2 tests)"


def _window() -> str:
    """The uiautomator XML of the app window: the address field, and the refusal once keys + Enter arrived."""
    if (STATE / "welcome-pending").exists():
        return ('<?xml version="1.0"?><hierarchy rotation="0">'
                '<node text="Welcome to TVBrowse" class="android.widget.TextView" />'
                '<node text="Continue" class="android.widget.Button" /></hierarchy>')
    focused = "true" if os.environ.get("FAKE_ADB_FIELD_FOCUSED", "1") == "1" else "false"
    typed = (STATE / "typed").read_text() if (STATE / "typed").exists() else ""
    refusal = os.environ.get("FAKE_ADB_REFUSAL", "") if focused == "true" and (STATE / "entered").exists() else ""
    field_text = typed if focused == "true" else ""
    return (
        '<?xml version="1.0" encoding="UTF-8"?><hierarchy rotation="0">'
        f'<node index="0" text="{field_text}" resource-id="" class="android.widget.EditText" '
        f'package="dev.tvbrowse.browser" focusable="true" focused="{focused}" />'
        f'<node index="1" text="{refusal}" class="android.widget.TextView" package="dev.tvbrowse.browser" />'
        "</hierarchy>"
    )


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
    if args[:1] == ["reverse"] and os.environ.get("FAKE_ADB_REVERSE_FAIL", "0") == "1":
        print("reverse forwarding unavailable", file=sys.stderr)
        return 1
    if args[:1] == ["install"] and "56e7b7f-baseline.apk" in joined:
        if os.environ.get("FAKE_ADB_BASELINE_INSTALL_FAIL", "0") == "1":
            print("Failure [INSTALL_FAILED]", file=sys.stderr)
            return 1
        print("Success")
    elif args[:1] in (["install"], ["uninstall"]):
        print("Success")
    elif args[:2] == ["logcat", "-d"]:
        if "-s" in args and (STATE / "last-fully-drawn").exists():
            sys.stdout.write((STATE / "last-fully-drawn").read_text())
        else:
            sys.stdout.write(Path(os.environ["FAKE_ADB_LOGCAT"]).read_text())
    elif "getprop ro.build.version.sdk" in joined:
        print(os.environ.get("FAKE_ADB_SDK", "36"))
    elif "am instrument" in joined:
        print(_instrument(args[1:] if args[:1] == ["shell"] else args))
    elif args[:3] == ["shell", "nc", "-w"]:
        print("HTTP/1.1 200 OK\r\n\r\n")
    elif args[:4] == ["shell", "dumpsys", "netstats", "--poll"]:
        print("Forced poll")
    elif args[:4] == ["shell", "dumpsys", "netstats", "--full"]:
        print("UID stats:\n  Complete history:\n  ident=[wifi] uid=10123 set=DEFAULT tag=0x0\n"
              "    NetworkStatsHistory: bucketDuration=7200\n      st=100 rb=0 tb=0")
    elif args[:5] == ["shell", "ip", "-o", "addr", "show"]:
        print("2: eth0    inet 10.0.2.15/24 scope global eth0")
    elif "pm clear dev.tvbrowse.browser" in joined:
        (STATE / "welcome-pending").touch()
        (STATE / "welcome-down").unlink(missing_ok=True)
        print("Failed" if os.environ.get("FAKE_ADB_CLEAR_FAIL") == "1" else "Success")
    elif "settings put secure show_ime_with_hard_keyboard" in joined:
        if os.environ.get("FAKE_ADB_SHOW_IME_STICKS", "1") == "1":
            (STATE / "show_ime_with_hard_keyboard").write_text(args[-1])
    elif "settings get secure show_ime_with_hard_keyboard" in joined:
        setting = STATE / "show_ime_with_hard_keyboard"
        print(setting.read_text() if setting.exists() else "null")
    elif "ime list -s" in joined:
        imes = os.environ.get("FAKE_ADB_IMES", "com.google.android.leanback.ime/.LeanbackImeService")
        if imes:
            print(imes)
    elif "dumpsys webviewupdate" in joined:
        print("Current WebView package (name, version): (com.google.android.webview, 138.0.7204.63)")
    elif args[:1] == ["exec-out"] and "run-as" in joined and "files/p5-" in joined:
        name = args[-1].rsplit("/", 1)[-1]
        sys.stdout.write((STATE / name).read_text())
    elif args[:1] == ["exec-out"] and "run-as" in joined:
        jsonl = os.environ.get("FAKE_ADB_JSONL", "1")
        if jsonl == "1":
            print('{"event":"AppStart"}\n{"event":"PageFinished"}')
        elif jsonl != "0":
            print(Path(jsonl).read_text(), end="")
    elif "input keyevent DPAD_DOWN" in joined and (STATE / "welcome-pending").exists():
        _counter("welcome-down")
    elif "input keyevent DPAD_CENTER" in joined and (STATE / "welcome-pending").exists():
        presses = STATE / "welcome-down"
        if presses.exists() and int(presses.read_text()) >= 6:
            (STATE / "welcome-pending").unlink()
    elif "input text" in joined:
        (STATE / "typed").write_text(args[-1])
    elif "KEYCODE_ENTER" in joined:
        (STATE / "entered").touch()
    elif "uiautomator dump" in joined:
        target = args[-1]
        if target != "/dev/tty":
            (STATE / "device-dump.xml").write_text(_window())
        print(f"UI hierchary dumped to: {target}")
    elif args[:2] == ["shell", "rm"]:
        (STATE / "device-dump.xml").unlink(missing_ok=True)
    elif args[:1] == ["exec-out"] and joined.startswith("exec-out cat "):
        dump = STATE / "device-dump.xml"
        if dump.exists():
            sys.stdout.write(dump.read_text())
    elif args[:6] == ["shell", "cmd", "package", "list", "packages", "-U"]:
        if os.environ.get("FAKE_ADB_PACKAGE_UID_FAIL") == "1":
            print("Unknown option: -U", file=sys.stderr)
            return 1
        print(os.environ.get("FAKE_ADB_PACKAGE_UID_OUTPUT", f"package:{args[-1]} uid:10123"))
    elif "dumpsys package" in joined:
        version_code = os.environ.get("FAKE_ADB_VERSION_CODE", "1")
        version = os.environ['FAKE_ADB_VERSION_NAME']
        if "dev.tvbrowse.browser.baseline" in joined:
            version = os.environ.get("FAKE_ADB_BASELINE_VERSION_NAME", version.rsplit("+", 1)[0] + "+56e7b7f")
        field = os.environ.get("FAKE_ADB_DUMPSYS_UID_FIELD", "appId")
        uid = f"    {field}=10123\n" if field in ("userId", "appId") else ""
        print(f"{uid}    versionCode={version_code} minSdk=26 targetSdk=36\n    versionName={version}")
    elif "am start -S -W" in joined:
        baseline = "dev.tvbrowse.browser.baseline/" in joined
        component = "dev.tvbrowse.browser.baseline/dev.tvbrowse.browser.MainActivity" if baseline else APP
        resumed.write_text(component)
        env_name = "FAKE_ADB_BASELINE_COLD_START_MS" if baseline else "FAKE_ADB_COLD_START_MS"
        duration = os.environ.get(env_name, "500")
        series = os.environ.get(env_name + "_SERIES", "")
        if series:
            values = series.split(",")
            duration = values[(_counter("cold-main" if baseline else "cold-head") - 1) % len(values)]
        (STATE / "last-fully-drawn").write_text(f"I ActivityTaskManager: Fully drawn {component}: +{duration}ms\n")
        print(f"Status: ok\nLaunchState: COLD\nActivity: {component}\nTotalTime: {duration}\nWaitTime: 820\nComplete")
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
