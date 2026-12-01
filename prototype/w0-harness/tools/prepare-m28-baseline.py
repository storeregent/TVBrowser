#!/usr/bin/env python3
"""Prepare immutable-main APK with ONLY local slow fixture + passive focus log.
No navigation/focus/key fix is backported. Optional one-time reproduction only.
"""
from pathlib import Path
import subprocess
import sys

BASE='28848eb7b4aa8bc0c4e2ebe974e6ff18e49822aa'
root=Path(__file__).resolve().parents[1]
dest=Path(sys.argv[1]).resolve()
dest.mkdir(parents=True,exist_ok=True)
archive=subprocess.check_output(['git','archive',BASE,'prototype/w0-harness'],cwd=root.parents[1])
subprocess.run(['tar','-x','--strip-components=2','-C',str(dest)],input=archive,check=True)
r=Path('harness/src/main/java/dev/tvbrowse/w0harness')
p=dest/r/'web/WebViewPool.kt'
s=p.read_text()
fixed=(root/r/'web/WebViewPool.kt').read_text()
fixture='            // M28_SLOW_FIXTURE_BEGIN'+fixed.split('            // M28_SLOW_FIXTURE_BEGIN',1)[1].split('            // M28_SLOW_FIXTURE_END',1)[0]+'            // M28_SLOW_FIXTURE_END\n'
needle='            val url = request.url.toString()\n'
assert s.count(needle)==1
s=s.replace(needle,needle+fixture)
p.write_text(s)
asset=Path('harness/src/main/assets/m28/slow.html')
(dest/asset).parent.mkdir(parents=True,exist_ok=True)
(dest/asset).write_bytes((root/asset).read_bytes())
# Passive DOM focus logging is identical on control/fixed; no focus mutation.
video=Path('harness/src/main/assets/m27/video-local.html')
source=(root/video).read_text()
listener=source.split('// Passive focus evidence only:',1)[1].split("document.getElementById('play').addEventListener",1)[0]
p=dest/video
s=p.read_text().replace("document.getElementById('play').addEventListener",'// Passive focus evidence only:'+listener+"document.getElementById('play').addEventListener",1)
p.write_text(s)
p=dest/r/'BrowserActivityBase.kt';s=p.read_text()
needle='                fullscreenOverlay.requestFocus()'
assert s.count(needle)==1
s=s.replace(needle,needle+'''
                SessionLog.log("FULLSCREEN_FOCUS", jsonObject("target" to fullscreenOverlay.findFocus()?.javaClass?.name,
                    "hasFocus" to (fullscreenOverlay.findFocus()?.hasFocus() == true), "inCustom" to view.hasFocus()))''')
p.write_text(s)
print('M28 immutable baseline',BASE,'with ONLY exact local delayed response + passive container focus log')
