from pathlib import Path
import hashlib, sys, json, xml.etree.ElementTree as ET
ROOT=Path(__file__).resolve().parents[1]
manifest=ROOT/'SHA256SUMS.txt'
for line in manifest.read_text().splitlines():
    sha,name=line.split('  ',1)
    path=ROOT/name
    assert path.is_file() and hashlib.sha256(path.read_bytes()).hexdigest()==sha, name
ns='{http://schemas.android.com/apk/res/android}'
tree=ET.parse(ROOT/'app/src/main/AndroidManifest.xml')
for item in tree.findall('uses-permission'):
    permission=item.attrib[ns+'name']
    assert permission not in {'android.permission.MANAGE_EXTERNAL_STORAGE','android.permission.WRITE_EXTERNAL_STORAGE'}
    if permission=='android.permission.INTERNET': assert item.attrib.get('{http://schemas.android.com/tools}node')=='remove'
assert tree.find('application').attrib[ns+'allowBackup']=='false'
print('PASS: manifest SHA-256, declared permissions, backup disabled')
if '--release' in sys.argv:
    data=json.loads((ROOT/'docs/release-evidence.json').read_text())
    blockers=[k for k,v in data.items() if v!='PASS']
    print('Release blockers:', ', '.join(blockers))
    sys.exit(bool(blockers))
