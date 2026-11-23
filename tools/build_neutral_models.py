"""Keep preserved geometry, replace its artwork with unbranded procedural panels.
Source art is never copied. Run with a locally preserved resource-pack directory.
Geometry permissions still require an independent audit before distribution.
"""
from pathlib import Path
import json,sys,colorsys
from PIL import Image,ImageDraw
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets'
source=Path(sys.argv[1])/'assets'
count=0
for path in list(root.rglob('models/**/*.json')):
    current=json.loads(path.read_text())
    if not current.get('parent','').startswith('minecraft:'):continue
    original=source/path.relative_to(root)
    if not original.exists():continue
    data=json.loads(original.read_text())
    if not data.get('elements') and data.get('parent','').startswith('minecraft:'):continue
    # Only retain model structure; editor/source metadata is not public UI content.
    for key in ('credit','name','groups'):data.pop(key,None)
    ns=path.relative_to(root).parts[0]
    seed=sum((i+1)*ord(c) for i,c in enumerate(path.stem))
    rgb=tuple(int(c*255) for c in colorsys.hsv_to_rgb((seed%360)/360,.38,.48))
    for slot,value in list(data.get('textures',{}).items()):
        if value.startswith('#'):continue
        role='screen' if 'display' in slot else 'body'
        asset=f'item/neutral/{path.stem}_{role}'
        data['textures'][slot]=f'{ns}:{asset}'
        dest=root/ns/'textures'/f'{asset}.png';dest.parent.mkdir(parents=True,exist_ok=True)
        image=Image.new('RGB',(64,64),(18,28,40) if role=='screen' else rgb)
        draw=ImageDraw.Draw(image)
        if role=='screen':
            for y in range(64):draw.line((0,y,63,y),fill=(18+y//4,30+y//2,55+y))
            draw.rounded_rectangle((12,10,52,23),radius=3,fill=(102,178,208))
        else:
            for y in range(64):
                shade=1.0+(.12 if y%16<2 else -.08 if y%16>13 else 0)
                draw.line((0,y,63,y),fill=tuple(min(255,int(c*shade)) for c in rgb))
        image.save(dest)
    path.write_text(json.dumps(data,ensure_ascii=False,separators=(',',':'))+'\n');count+=1
print(f'Restored {count} model geometries with procedural neutral artwork')
