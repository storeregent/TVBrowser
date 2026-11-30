#!/usr/bin/env python3
"""Generate original synthetic test media, not third-party movie content.
Reproduce: python -m pip install imageio-ffmpeg==0.8.2
           python tools/generate-m27-clip.py
Requires the indicated DejaVu font (rendered glyphs only, no font bundled).
The exact ffmpeg command is printed; no network or downloaded media inputs.
"""
from pathlib import Path
import shlex
import subprocess
import imageio_ffmpeg

out=Path(__file__).resolve().parents[1]/'harness/src/main/assets/m27/test-pattern.mp4'
cmd=[imageio_ffmpeg.get_ffmpeg_exe(),'-hide_banner','-y',
     '-f','lavfi','-i','testsrc2=size=480x270:rate=24',
     '-f','lavfi','-i','sine=frequency=440:sample_rate=44100',
     '-t','25','-vf',r"drawtext=fontfile=/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf:text='%{pts\:hms}':fontsize=30:fontcolor=white:box=1:boxcolor=black@0.8:x=15:y=15",
     '-c:v','libx264','-profile:v','baseline','-level','3.0','-pix_fmt','yuv420p',
     '-preset','medium','-crf','29','-maxrate','600k','-bufsize','1200k',
     '-c:a','aac','-profile:a','aac_low','-b:a','64k','-ac','2','-ar','44100',
     '-af','volume=0.15','-movflags','+faststart',str(out)]
print(shlex.join(cmd),flush=True)
subprocess.run(cmd,check=True)
assert out.stat().st_size<=3_000_000
print('bytes:',out.stat().st_size)
