from pathlib import Path
import shutil, datetime
root=Path.cwd(); src=Path(__file__).resolve().parent
files=[p for p in (src/'app').rglob('*') if p.is_file()]
main=next(p for p in files if p.name=='MainActivity.kt'); target=root/main.relative_to(src)
if not target.exists() or not (root/'gradlew.bat').exists(): raise SystemExit('Run from understudy_mobile project root.')
if 'BETA 0.1' not in target.read_text(encoding='utf-8') and 'BETA 0.2a' not in target.read_text(encoding='utf-8'): raise SystemExit('Unexpected version; no files changed.')
backup=root/'.foreman-backups'/datetime.datetime.now().strftime('%Y%m%d-%H%M%S-%f')
for p in files:
    rel=p.relative_to(src); dst=root/rel
    if dst.exists():
        b=backup/rel; b.parent.mkdir(parents=True,exist_ok=True); shutil.copy2(dst,b)
for p in files:
    dst=root/p.relative_to(src); dst.parent.mkdir(parents=True,exist_ok=True); shutil.copy2(p,dst)
print('Iced Out installed. Backups:',backup)
