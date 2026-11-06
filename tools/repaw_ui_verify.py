"""Run destructive UI previews separately, with a fresh fixture for every class.

Install debug + androidTest APKs on Repaw_API35_Audit (port 5556) first.
Never use connectedAndroidTest with these fixture-dependent tests on a real account.
"""
import os
from pathlib import Path
import subprocess
import sys

root = Path(__file__).resolve().parents[1]
fixture = root / 'tools/repaw_ui_preview.py'
out = root / 'app/build/creative-ui/fixtures'
adb = str(Path(os.environ['LOCALAPPDATA']) / 'Android/Sdk/platform-tools/adb.exe')
cases = [
    ('nutrition', 'meal.NutritionChartTest'),
    ('nutrition', 'meal.NutritionViewLifecycleTest'),
    ('profile', 'profile.WeightScaleInteractionTest'),
    ('rhythm', 'profile.TrainingRhythmTest'),
    ('rhythm', 'profile.WorkoutStudioTest'),
    ('pulse', 'pulse.heartrate.PulseVisualPreviewTest'),
]

def prepare(mode):
    subprocess.run([sys.executable, str(fixture), mode], cwd=root, check=True)

if not (out / 'active.json').exists():
    prepare('backup')
try:
    for mode, name in cases:
        prepare(mode)  # fixture script checks the AVD before any adb mutation
        subprocess.run([adb, '-s', 'emulator-5556', 'shell', 'pm', 'grant',
                        'com.gymshark', 'android.permission.CAMERA'], check=True)
        result = subprocess.run([adb, '-s', 'emulator-5556', 'shell', 'am', 'instrument',
            '-w', '-r', '-e', 'class', 'com.gymshark.ui.home.' + name,
            'com.gymshark.test/androidx.test.runner.AndroidJUnitRunner'],
            stdout=subprocess.PIPE, stderr=subprocess.STDOUT, timeout=240)
        log = result.stdout.decode(errors='replace')
        (out / (name + '.log')).write_text(log, encoding='utf-8')
        if result.returncode or 'OK (' not in log:
            print(log)
            raise RuntimeError('Failed: ' + name)
        print(name + ': ' + next(line for line in log.splitlines() if line.startswith('OK (')), flush=True)
finally:
    prepare('restore')
