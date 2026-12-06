"""Capture and exercise Repaw on the explicitly selected disposable emulator.

Usage: python tools/repaw_flow_audit.py SERIAL capture NAME|tap TEXT|tour
Artifacts stay under app/build/flow-audit. Does not clear user data.
"""
import os
from pathlib import Path
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

serial, command, *args = sys.argv[1:]
if not re.fullmatch(r'emulator-\d+', serial):
    raise SystemExit('Only an explicitly selected emulator is allowed')
adb_path = str(Path(os.environ['LOCALAPPDATA']) / 'Android/Sdk/platform-tools/adb.exe')
out = Path(__file__).resolve().parents[1] / 'app/build/flow-audit'
out.mkdir(parents=True, exist_ok=True)

def adb(*parts):
    return subprocess.check_output([adb_path, '-s', serial, *parts], timeout=45)

def capture(name):
    dump = adb('shell', 'uiautomator', 'dump', '/sdcard/repaw-audit.xml')
    if b'dumped to:' not in dump:
        raise RuntimeError('No fresh UI hierarchy; refusing to read or tap stale coordinates')
    raw = adb('exec-out', 'cat', '/sdcard/repaw-audit.xml')
    (out / (name + '.xml')).write_bytes(raw)
    (out / (name + '.png')).write_bytes(adb('exec-out', 'screencap', '-p'))
    root = ET.fromstring(raw)
    labels = [(n.get('text') or n.get('content-desc'), n.get('bounds'))
              for n in root.iter('node') if n.get('text') or n.get('content-desc')]
    print(name, labels, flush=True)
    return root

def tap(root, label):
    matches = [n for n in root.iter('node')
               if (n.get('text') == label or n.get('resource-id', '').endswith(':id/' + label))
               and n.get('enabled') == 'true']
    if not matches:
        raise RuntimeError('No enabled target: ' + label)
    x1, y1, x2, y2 = map(int, re.findall(r'\d+', matches[-1].get('bounds')))
    adb('shell', 'input', 'tap', str((x1+x2)//2), str((y1+y2)//2))
    time.sleep(.8)

if command == 'capture':
    capture(args[0])
elif command == 'tap':
    tap(capture('before-tap'), args[0])
    capture('after-tap')
elif command == 'tour':
    for i in range(16):
        root = capture('tour-' + str(i + 1).zfill(2))
        texts = [n.get('text', '') for n in root.iter('node')]
        if any('13 / 13' == s for s in texts):
            tap(root, 'Finish')
            capture('tour-completed')
            break
        tap(root, 'Next')
    else:
        raise RuntimeError('Tour did not complete')
else:
    raise SystemExit('Unknown command')
