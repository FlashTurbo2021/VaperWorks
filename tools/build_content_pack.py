"""Zip a user-owned resource-pack folder. Never fetches or includes external content."""
import argparse,json,zipfile
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('folder',type=Path);p.add_argument('output',type=Path);args=p.parse_args()
root=args.folder.resolve();json.loads((root/'pack.mcmeta').read_text())
if args.output.resolve().is_relative_to(root):raise SystemExit('Output must be outside the pack folder')
args.output.parent.mkdir(parents=True,exist_ok=True)
with zipfile.ZipFile(args.output,'w',zipfile.ZIP_DEFLATED) as z:
 for path in sorted(root.rglob('*')):
  if not path.is_file():continue
  if path.is_symlink() or not path.resolve().is_relative_to(root):raise SystemExit('Symlinks are not allowed')
  if path.suffix.lower()=='.wad':raise SystemExit('WAD belongs in local game data, not a resource pack')
  if path.suffix=='.json':json.loads(path.read_text())
  z.write(path,path.relative_to(root))
print(args.output.resolve())
