"""Run authorized destructive emulator fixtures and restore display settings.

python tools/run_repaw_flow_audit.py emulator-5554 --disposable --profile compact320-large
Requires installed app + test APKs. Physical devices are refused.
"""
import argparse
import os
from pathlib import Path
import re
import subprocess
import time

p = argparse.ArgumentParser(description=__doc__)
p.add_argument('serial')
p.add_argument('--disposable', action='store_true', required=True)
p.add_argument('--profile', choices=['compact360', 'compact320', 'compact360-large', 'compact320-large', 'native'], required=True)
p.add_argument('--method')
p.add_argument('--theme', choices=['Light', 'Dark'])
a = p.parse_args()
if not re.fullmatch(r'emulator-\d+', a.serial):
    raise SystemExit('Only disposable Android emulators are supported')
root = Path(__file__).resolve().parents[1]
out = root / 'app/build/flow-audit' / ('verified-' + a.profile + ('-' + a.theme.lower() if a.theme else ''))
out.mkdir(parents=True, exist_ok=True)
adb_path = str(Path(os.environ['LOCALAPPDATA']) / 'Android/Sdk/platform-tools/adb.exe')

def adb(*args, timeout=60):
    return subprocess.check_output([adb_path, '-s', a.serial, *args], stderr=subprocess.STDOUT, timeout=timeout)

assert adb('shell', 'getprop', 'ro.kernel.qemu').strip() == b'1'
original = {}
for setting in ['size', 'density']:
    raw = adb('shell', 'wm', setting).decode()
    values = re.findall(r'(?:Physical|Override) (?:size|density): (\S+)', raw)
    original[setting] = values[-1] if 'Override' in raw else 'reset'
original['font'] = adb('shell', 'settings', 'get', 'system', 'font_scale').decode().strip()
original['hardware_ime'] = adb('shell', 'settings', 'get', 'secure', 'show_ime_with_hard_keyboard').decode().strip()
(out / 'original-settings.txt').write_text(str(original), encoding='utf-8')
try:
    profiles = {'native': ('reset', 'reset', '1.0'),
                'compact360': ('720x1280', '320', '1.0'),
                'compact320': ('640x1136', '320', '1.0'),
                'compact360-large': ('720x1280', '320', '1.3'),
                'compact320-large': ('640x1136', '320', '1.5')}
    size, density, font = profiles[a.profile]
    adb('shell', 'wm', 'size', size)
    adb('shell', 'wm', 'density', density)
    adb('shell', 'settings', 'put', 'system', 'font_scale', font)
    adb('shell', 'settings', 'put', 'secure', 'show_ime_with_hard_keyboard', '1')
    cls = 'com.gymshark.ui.home.FirstUserTourFlowTest' + ('#' + a.method if a.method else '')
    print('Running', a.profile, cls, flush=True)
    theme_args = ['-e', 'auditTheme', a.theme] if a.theme else []
    result = adb('shell', 'am', 'instrument', '-w', '-r', '-e', 'disposable', 'true', *theme_args,
                 '-e', 'class', cls, 'com.gymshark.test/androidx.test.runner.AndroidJUnitRunner', timeout=900)
    log = result.decode(errors='replace')
    (out / ('instrumentation-' + (a.method or 'all') + '.log')).write_text(log, encoding='utf-8')
    # adb nests the source folder when a destination already exists. Use a unique
    # destination so repeated runs never make stale screenshots look current.
    screenshot_dir = out / ('screenshots-' + (a.method or 'all') + '-' + str(time.time_ns()))
    adb('pull', '/sdcard/Android/data/com.gymshark/files/flow-audit', str(screenshot_dir))
    (out / 'latest-screenshots.txt').write_text(str(screenshot_dir), encoding='utf-8')
    if not re.search(r'OK \(\d+ tests?\)', log):
        print(log, flush=True)
        raise RuntimeError('Instrumentation failed; see saved log')
    print(re.search(r'OK \(\d+ tests?\)', log).group(), flush=True)
finally:
    for setting in ['size', 'density']:
        adb('shell', 'wm', setting, original[setting])
    if original['font'] == 'null':
        adb('shell', 'settings', 'delete', 'system', 'font_scale')
    else:
        adb('shell', 'settings', 'put', 'system', 'font_scale', original['font'])
    if original['hardware_ime'] == 'null':
        adb('shell', 'settings', 'delete', 'secure', 'show_ime_with_hard_keyboard')
    else:
        adb('shell', 'settings', 'put', 'secure', 'show_ime_with_hard_keyboard', original['hardware_ime'])
    print('Display settings restored', flush=True)
