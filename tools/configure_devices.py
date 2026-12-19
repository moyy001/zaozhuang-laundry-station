"""Generate private local Android assets; no network calls. Requires qrcode[pil]."""
from pathlib import Path
import re, sys,uuid,tempfile,os
import qrcode
root=Path(__file__).resolve().parents[1]
conf=root/'local-devices.properties'
out=root/'app/src/main/assets/local-wash'
entries={}
for line in conf.read_text(encoding='utf-8-sig').splitlines():
    line=line.strip()
    if not line or line.startswith('#'): continue
    key, _, raw=line.partition('=')
    key=key.strip(); value=str(uuid.UUID(raw.strip()))
    if not re.fullmatch('0[1-5]',key) or key in entries or value in entries.values():
        sys.exit('Invalid or duplicate machine label / UUID')
    entries[key]=value
out.mkdir(parents=True,exist_ok=True)
for key,u in entries.items():
    qrcode.make('https://h5.haier-ioc.com/scan?N='+u).save(out/(u+'.png'))
with tempfile.NamedTemporaryFile(mode='w', encoding='utf-8',dir=out,delete=False) as f:
    for key,u in sorted(entries.items()):
        print('2号楼'+key+'='+u,file=f)
os.replace(f.name,out/'entries.properties')
for f in out.glob('*.png'):
    if re.fullmatch('[0-9a-f-]{36}',f.stem) and f.stem not in entries.values():
        f.unlink()
print('Configured verified device links:',len(entries))
