"""Quick helper: tap the first UI node whose text/content-desc equals (or contains) the given label."""
import os, re, subprocess, sys, time
adb = os.path.join(os.environ.get('LOCALAPPDATA', ''), 'Android', 'Sdk', 'platform-tools', 'adb.exe')
label = sys.argv[1]
mode = sys.argv[2] if len(sys.argv) > 2 else 'exact'
base = os.path.dirname(os.path.abspath(__file__))
subprocess.run([adb, '-e', 'shell', 'uiautomator', 'dump', '/sdcard/ui.xml'], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
xml_path = os.path.join(base, 'ui.xml')
subprocess.run([adb, '-e', 'pull', '/sdcard/ui.xml', xml_path], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
s = open(xml_path, encoding='utf-8').read()
best = None
for m in re.finditer(r'<node [^>]*>', s):
    n = m.group(0)
    cd = re.search(r'content-desc="([^"]*)"', n)
    tx = re.search(r'text="([^"]*)"', n)
    bd = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not bd:
        continue
    for v in ((cd.group(1) if cd else ''), (tx.group(1) if tx else '')):
        ok = (v == label) if mode == 'exact' else (label in v)
        if ok and v:
            x1, y1, x2, y2 = map(int, bd.groups())
            best = ((x1 + x2) // 2, (y1 + y2) // 2, v)
            break
    if best:
        break
if not best:
    print('NOT_FOUND', label.encode('unicode_escape').decode())
    sys.exit(2)
subprocess.run([adb, '-e', 'shell', 'input', 'tap', str(best[0]), str(best[1])])
print('TAPPED', best[0], best[1])
