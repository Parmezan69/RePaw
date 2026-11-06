"""Reversible UI fixtures. Refuses every device except the isolated audit AVD.

Usage: python tools/repaw_ui_preview.py backup|restore|nutrition|over|single|many|empty|pulse|profile
No production entry point, dependency or schema change is involved.
"""
import json
import os
import pathlib
import shutil
import sqlite3
import subprocess
import sys

ADB = str(pathlib.Path(os.environ['LOCALAPPDATA']) / 'Android/Sdk/platform-tools/adb.exe')
SERIAL = 'emulator-5556'
ROOT = pathlib.Path(__file__).resolve().parents[1] / 'app/build/creative-ui/fixtures'
ROOT.mkdir(parents=True, exist_ok=True)

def adb(*args):
    return subprocess.check_output([ADB, '-s', SERIAL, *args], stderr=subprocess.PIPE, timeout=45)

assert adb('shell', 'getprop', 'ro.boot.qemu.avd_name').strip() == b'Repaw_API35_Audit', 'Not the disposable AVD'
mode = sys.argv[1]
backup = ROOT / 'original.db'
marker = ROOT / 'active.json'
adb('shell', 'am', 'force-stop', 'com.gymshark')

def pull_database(target):
    for suffix in ('', '-wal'):
        try:
            (ROOT / ('source.db' + suffix)).write_bytes(adb('exec-out', 'run-as', 'com.gymshark', 'cat', 'databases/GymDb.db' + suffix))
        except subprocess.CalledProcessError:
            if not suffix: raise
            (ROOT / ('source.db' + suffix)).unlink(missing_ok=True)
    with sqlite3.connect(ROOT / 'source.db') as source, sqlite3.connect(target) as dest:
        source.backup(dest)
    source.close()
    dest.close()

def deploy(path):
    adb('push', str(path), '/data/local/tmp/repaw-creative-fixture.db')
    adb('shell', 'run-as', 'com.gymshark', 'rm', '-f', 'databases/GymDb.db-wal', 'databases/GymDb.db-shm')
    adb('shell', 'run-as', 'com.gymshark', 'cp', '/data/local/tmp/repaw-creative-fixture.db', 'databases/GymDb.db')

if mode == 'backup':
    assert not marker.exists(), 'A fixture is active; restore it first'
    backup.unlink(missing_ok=True)
    pull_database(backup)
    marker.write_text(json.dumps({'device': SERIAL, 'avd': 'Repaw_API35_Audit'}))
    print('Isolated Room snapshot captured')
elif mode == 'restore':
    assert marker.exists() and backup.exists(), 'No active snapshot'
    deploy(backup)
    marker.unlink()
    print('Original isolated database restored; all synthetic records removed')
else:
    assert marker.exists(), 'Run backup before creating fixtures'
    working = ROOT / 'working.db'
    shutil.copyfile(backup, working)
    now = int(adb('shell', 'date', '+%s').strip()) * 1000
    with sqlite3.connect(working) as db:
        if mode in ('nutrition', 'over', 'single', 'many', 'empty'):
            db.execute('DELETE FROM meal_info')
            rows = [('Breakfast','DEMO Oatmeal with berries · 250 g',250,10,6,38),
                    ('Lunch','DEMO Rice, chicken and vegetables · 420 g',650,45,18,75),
                    ('Dinner','DEMO Fish and potatoes · 350 g',580,36,24,52),
                    ('Snack','DEMO Yogurt and banana · 200 g',220,15,4,30)]
            if mode == 'empty': rows = []
            if mode == 'single': rows = rows[:1]
            if mode == 'over': rows = rows * 2
            if mode == 'many': rows = rows * 15
            for i, (meal, name, kcal, p, f, c) in enumerate(rows):
                db.execute('INSERT INTO meal_info(date,mealType,productName,energyKcal100g,proteins100g,fat100g,carbohydrates100g) VALUES(?,?,?,?,?,?,?)',
                           (now-i*1000,meal,name,kcal,p,f,c))
            print('Synthetic meals:',len(rows))
        elif mode == 'pulse':
            exercise = db.execute('SELECT id FROM Exercises LIMIT 1').fetchone()
            assert exercise
            # These rows feed the actual historical BPM query through Trainings.
            for i in range(90):
                t = now - (89-i)*86400000
                bpm = [73,76,74,79,77,75,72,74][i % 8]
                db.execute('INSERT INTO Trainings(name,exerciseId,time,setsCount,startTime,finishTime,fullDuration,activeDuration,minBPM,maxBPM,avgBPM,calories,mood) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)',
                           ('DEMO synthetic BPM',exercise[0],t,0,t-1800000,t,1800,1800,bpm-5,bpm+8,bpm,200,'neutral'))
            print('Synthetic historical BPM: 90 points, no medical interpretation')
        elif mode in ('profile', 'rhythm'):
            assert db.execute('SELECT count(*) FROM User').fetchone()[0] > 0, 'Create a disposable local profile first'
            db.execute('UPDATE User SET weight=81.5')
            if mode == 'rhythm':
                slots = [{'id':1,'day':'MONDAY','types':['\u0413\u0440\u0443\u0434\u0438','\u0422\u0440\u0456\u0446\u0435\u043f\u0441']},
                         {'id':3,'day':'WEDNESDAY','types':['\u0421\u043f\u0438\u043d\u0430','\u0411\u0456\u0446\u0435\u043f\u0441']},
                         {'id':5,'day':'FRIDAY','types':['Quads','Calves']}]
                db.execute('UPDATE User SET trainingSlots=?',(json.dumps(slots),))
            print('Isolated profile weight set to 81.5 kg')
        else:
            raise ValueError(mode)
    db.close()
    deploy(working)
