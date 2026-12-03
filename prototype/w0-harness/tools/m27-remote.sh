#!/usr/bin/env bash
# Source with OUT set. UI actions use fresh verified D-pad focus, never taps/hooks.
dump_ui() {
  local attempt dump_out
  for attempt in 1 2 3; do
    rm -f "$OUT/ui.xml"
    timeout 20 adb shell rm -f /sdcard/m27.xml >> "$OUT/remote.txt" 2>&1 || true
    dump_out=''
    if dump_out="$(timeout 35 adb shell uiautomator dump /sdcard/m27.xml 2>&1)"; then
      printf '%s\n' "$dump_out" >> "$OUT/remote.txt"
      if [[ "$dump_out" == *'dumped to:'* && "$dump_out" != *ERROR:* ]] &&
          timeout 20 adb pull /sdcard/m27.xml "$OUT/ui.xml" >> "$OUT/remote.txt" 2>&1 &&
          python3 -c 'import sys,xml.etree.ElementTree as ET; r=ET.parse(sys.argv[1]).getroot(); assert r.tag=="hierarchy" and list(r.iter("node"))' "$OUT/ui.xml" >> "$OUT/remote.txt" 2>&1; then
        return 0
      fi
    else
      printf '%s\n' "$dump_out" >> "$OUT/remote.txt"
    fi
    sleep .2
  done
  rm -f "$OUT/ui.xml"
  echo '::error::M27 no fresh UI dump'; return 1
}
focused() {
  python3 - "$OUT/ui.xml" <<'PY'
import sys
import xml.etree.ElementTree as ET
nodes=[n for n in ET.parse(sys.argv[1]).iter('node') if n.get('focused')=='true']
if not nodes: print('<none>|<none>')
else:
    node=nodes[-1]
    labels=[(n.get('text') or n.get('content-desc') or '').strip() for n in node.iter('node')]
    print(next((s for s in labels if s),'<unlabelled>')+'|'+node.get('class',''))
PY
}
expect_focus() {
  local expected="$1" actual attempt
  for attempt in 1 2 3; do
    dump_ui || return 1
    actual="$(focused)"; actual="${actual%%|*}"
    echo "attempt=$attempt expect=$expected actual=$actual" >> "$OUT/remote.txt"
    if [ "$actual" = "$expected" ]; then return 0; fi
  done
  echo "::error::M27 focus expected '$expected', got '$actual'; refusing OK"; return 1
}
expect_edit() {
  dump_ui || return 1
  local actual; actual="$(focused)"
  [[ "$actual" == *'|android.widget.EditText' ]] || { echo "::error::M27 no focused EditText: $actual"; return 1; }
}
key() { timeout 20 adb shell input keyevent "$1"; }
ok() { expect_focus "$1" || return 1; key 23; }
url_from_home() {
  expect_focus Example.com || return 1
  local label step code
  for step in $(seq 1 12); do
    dump_ui || return 1
    label="$(focused)"; label="${label%%|*}"
    case "$label" in
      URL) break ;;
      Example.com|Device\ Info|Logs|Settings|Tests|Mark\ step) code=19 ;;
      Go) code=21 ;;
      *) echo "::error::M27 URL navigation unknown focus '$label'"; return 1 ;;
    esac
    key "$code"
  done
  ok URL || return 1
  expect_edit || return 1
  timeout 20 adb shell input text "$1"
  expect_edit || return 1
  key 66 # verified focused edit field -> IME Done (the normal URL commit path)
}
local_video_from_home() {
  expect_focus Example.com || return 1
  local label step code
  for step in $(seq 1 12); do
    dump_ui || return 1
    label="$(focused)"; label="${label%%|*}"
    case "$label" in
      Tests) break ;;
      Example.com|Go) code=19; [ "$label" != Go ] || code=20 ;;
      URL) code=20 ;;
      Device\ Info|Logs|Settings) code=22 ;;
      Mark\ step) code=21 ;;
      *) echo "::error::M27 Tests navigation unknown '$label'"; return 1 ;;
    esac
    key "$code"
  done
  ok Tests || return 1
  expect_focus 'Device info dump' || return 1
  local target_entry="${W0H_P1_ENTRY:-P1 fullscreen video (local clip)}"
  for step in $(seq 1 25); do
    dump_ui || return 1
    label="$(focused)"; label="${label%%|*}"
    echo "Tests step=$step focus=$label" >> "$OUT/remote.txt"
    [ "$label" != "$target_entry" ] || break
    [ "$label" != '<none>' ] || return 1
    key 20
  done
  ok "$target_entry"
}
