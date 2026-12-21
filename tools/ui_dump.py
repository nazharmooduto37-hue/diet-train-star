import re, subprocess, sys, os
adb = os.path.join(os.environ.get('LOCALAPPDATA', ''), 'Android', 'Sdk', 'platform-tools', 'adb.exe')
subprocess.run([adb, '-e', 'shell', 'uiautomator', 'dump', '/sdcard/ui.xml'], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
subprocess.run([adb, '-e', 'pull', '/sdcard/ui.xml', os.path.join(os.path.dirname(__file__), 'ui.xml')], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
path = os.path.join(os.path.dirname(__file__), 'ui.xml')
s = open(path, encoding='utf-8').read()
keys = sys.argv[1:]
for m in re.finditer(r'<node [^>]*>', s):
    n = m.group(0)
    cd = re.search(r'content-desc="([^"]*)"', n)
    tx = re.search(r'text="([^"]*)"', n)
    cls = re.search(r'class="([^"]*)"', n)
    bd = re.search(r'bounds="([^"]*)"', n)
    label = (cd.group(1) if cd else '') or (tx.group(1) if tx else '')
    blob = n + ' ' + label
    if keys and not any(k in blob for k in keys):
        continue
    if label or not keys:
        print(cls.group(1).split('.')[-1] if cls else '?', '|', label.replace('\n', ' ')[:80], '|', bd.group(1) if bd else '')
