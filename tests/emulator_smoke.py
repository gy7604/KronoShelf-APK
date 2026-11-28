"""Smoke test on a fresh PC emulator with at least two app pages and Settings installed."""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

adb, serial = sys.argv[1:]
assert serial.startswith("emulator-")

def shell(*args):
    return subprocess.check_output([adb, "-s", serial, "shell", *args], encoding="utf-8")

def nodes():
    shell("uiautomator", "dump", "/data/local/tmp/krono-test.xml")
    return list(ET.fromstring(shell("cat", "/data/local/tmp/krono-test.xml")).iter("node"))

def tap(label=None, kind=None, view_id=None):
    items = nodes()
    match = next((n for n in items if (label is None or n.get("text") == label)
                  and (view_id is None or n.get("resource-id") == "kr.krono.shelf:id/" + view_id)
                  and (kind is None or n.get("class") == kind)), None)
    assert match is not None, [n.get("text") for n in items]
    x, y, r, b = map(int, re.findall(r"\d+", match.get("bounds")))
    shell("input", "tap", str((x+r)//2), str((y+b)//2))

def settings():
    for _ in range(12):
        texts = [n.get("text") for n in nodes()]
        for name in ("Android 시스템 설정","Settings", "설정"):
            if name in texts:
                tap(name)
                return name
        tap("다음")
    raise AssertionError("Settings missing")

tap(view_id="clock_menu")
tap("전체 앱")
tap("다음")
assert any(n.get("text", "").startswith("2 / ") for n in nodes())
tap("이전")
tap("돌아가기")
assert not any(n.get("text") == "편집" for n in nodes())
tap(view_id="fav_slot_0")
name = settings()
assert name in [n.get("text") for n in nodes() if n.get("resource-id", "").endswith("/fav_label_0")]
shell("am", "force-stop", "kr.krono.shelf")
shell("am", "start", "-n", "kr.krono.shelf/.ShelfActivity")
assert name in [n.get("text") for n in nodes()]
tap(view_id="fav_slot_0")
time.sleep(1)
assert "com.android.settings" in next(line for line in shell("dumpsys", "activity", "activities").splitlines() if "mResumedActivity" in line or "topResumedActivity=" in line)
print("PASS: pagination, recent-book home, favorite, persistence, external launch")

