#!/usr/bin/env python3
"""Build a private Author edition by embedding a separately supplied content pack."""
import argparse,json,zipfile
from pathlib import Path
def merge_client_catalog(bundled, overlay):
    current = json.loads(bundled)
    themed = json.loads(overlay)
    for key in ("models", "flavors"):
        known_ids = {item["id"] for item in themed[key]}
        themed[key].extend(item for item in current[key] if item["id"] not in known_ids)
    return json.dumps(themed, ensure_ascii=False).encode()

p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('pack',type=Path);p.add_argument('output',type=Path);a=p.parse_args()
with zipfile.ZipFile(a.jar) as z:entries={n:z.read(n) for n in z.namelist() if not n.endswith('/')}
meta=json.loads(entries['fabric.mod.json'])
handset_definitions=('assets/vaporworks/models/item/handset_','assets/vaporworks/items/handset_')
for f in a.pack.rglob('*'):
 if not f.is_file():continue
 if f.is_symlink():raise ValueError('Symlinks are not allowed')
 rel=f.relative_to(a.pack).as_posix()
 if f.suffix.lower()=='.wad':raise ValueError('WAD must be imported by its owner, never bundled')
 # Older packs contain stock handset meshes that predate the current 26.3 hardware.
 if '+mc26.3' in meta['version'] and rel.startswith(handset_definitions) and rel in entries:continue
 if '+mc26.3' in meta['version'] and rel=='assets/vaporworks/client_catalog.json' and rel in entries:
  entries[rel]=merge_client_catalog(entries[rel],f.read_bytes())
  continue
 if rel.startswith('assets/') or rel.lower().startswith(('license','credits')):entries[rel]=f.read_bytes()
meta['name']='VaperWorks — Авторская';meta['version']+='-author';entries['fabric.mod.json']=json.dumps(meta,ensure_ascii=False).encode()
entries['AUTHOR-EDITION.txt']='Авторская версия: персональные ресурсы встроены. Отдельный RP не требуется. Устанавливать вместо обычного JAR, не вместе. WAD не включён.\n'.encode()
a.output.parent.mkdir(parents=True,exist_ok=True)
with zipfile.ZipFile(a.output,'w',zipfile.ZIP_DEFLATED) as z:
 for name,data in sorted(entries.items()):z.writestr(name,data)
print(a.output)
