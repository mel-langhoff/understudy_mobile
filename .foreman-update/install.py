from pathlib import Path
import shutil, datetime
root=Path.cwd()
assert (root/'app/build.gradle.kts').is_file(), 'Run from understudy_mobile'
source=Path(__file__).resolve().parent
backup=root/('foreman-backup-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'))
for p in (source/'app').rglob('*'):
 if p.is_file():
  rel=p.relative_to(source); target=root/rel
  if target.exists():
   b=backup/rel; b.parent.mkdir(parents=True,exist_ok=True); shutil.copy2(target,b)
  target.parent.mkdir(parents=True,exist_ok=True); shutil.copy2(p,target)
print('George Foreman installed. Backups:',backup)
