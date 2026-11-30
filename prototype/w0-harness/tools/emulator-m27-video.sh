#!/usr/bin/env bash
# Advisory only. No startup autoplay and no test-only JS/adb click bypass.
set -euo pipefail
echo "Advisory UI probe package=$1"
OUT="$2"
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=m27-remote.sh
source "$SCRIPT_DIR/m27-remote.sh"
local_video_from_home
key 82 # Menu -> focus page
key 20 # native WebView D-pad entry; verify the actual target before activation
expect_focus 'Go fullscreen'
key 22
ok 'Play local clip'
python3 - "$OUT/navigation.txt" <<'PY'
import json
from pathlib import Path
import sys
import time
end=time.monotonic()+15
while time.monotonic()<end:
    media=[]
    for line in Path(sys.argv[1]).read_text(errors='replace').splitlines():
        try:
            row=json.loads(line[line.index('{'):])
            msg=row.get('data',{}).get('message','')
            if msg.startswith('M27_VIDEO '): media.append(json.loads(msg[len('M27_VIDEO '):]))
        except ValueError: pass
    if any(m['source']=='local' and m['event']=='playing' for m in media) and any(m['source']=='local' and m['currentTime']>2 for m in media):
        print('local clip advisory playback PASS',media);sys.exit(0)
    time.sleep(.2)
print('local clip advisory NOT VERIFIED',media);sys.exit(1)
PY
