from pathlib import Path
import json,copy,runpy
from PIL import Image,ImageDraw
runpy.run_path('tools/generate_boombox_model.py')
r=Path('src/main/resources/assets/vaporworks')
base=json.loads((r/'models/item/boombox.json').read_text())
palette=Image.open(r/'textures/item/boombox.png').convert('RGBA')
for skin in ['black','silver','stickers','worn']:
 image=palette.copy();d=ImageDraw.Draw(image)
 if skin=='silver':
  for idx,col in {0:'#a4adb3',2:'#7c868e',4:'#c5cdd2',11:'#646d75',12:'#d5dadd'}.items():d.rectangle(((idx%4)*32,(idx//4)*32,(idx%4+1)*32-1,(idx//4+1)*32-1),fill=col)
 if skin=='worn':
  for y in range(0,128,4):
   for x in range(0,128,4):
    if (x*13+y*7)%23<3:d.rectangle((x,y,x+1,y),fill='#77735c')
 if skin=='stickers':
  # Pixel-sized coloured stickers confined to the shell's palette tile.
  for x,y,col in [(3,4,'#d8b44f'),(20,14,'#ad6d95'),(7,23,'#64a498')]:d.rectangle((x,y,x+4,y+3),fill=col)
 image.save(r/f'textures/item/boombox_{skin}.png')
 for key in ['', 'power','pause','eject']:
  name=f'boombox_{skin}'+(f'_pressed_{key}' if key else '')
  m=copy.deepcopy(base);m['textures']={k:f'vaporworks:item/boombox_{skin}' for k in m['textures']}
  if key:
   a={'power':6.5,'pause':7.5,'eject':8.5}[key]
   # Push only the selected physical key into its recess, keeping the pixel grid.
   for e in m['elements']:
    if a<=e['from'][0] and e['to'][0]<=a+.5 and 6<=e['from'][1] and e['to'][1]<=6.5 and e['from'][2]<=4.5:
     e['from'][2]+=.125;e['to'][2]+=.125
  (r/f'models/item/{name}.json').write_text(json.dumps(m,separators=(',',':')))
  (r/f'items/{name}.json').write_text(json.dumps({'model':{'type':'minecraft:model','model':f'vaporworks:item/{name}'}}))
(r/'textures/misc').mkdir(exist_ok=True);Image.new('RGBA',(1,1),'white').save(r/'textures/misc/boombox_white.png')
(r/'blockstates/boombox.json').write_text(json.dumps({'variants':{'':{'model':'vaporworks:block/boombox'}}}))
(r/'models/block/boombox.json').write_text(json.dumps({'textures':{'particle':'vaporworks:item/boombox'},'elements':[]}))
# Music is a player, with a distinct musical-note glyph rather than the disc writer icon.
import subprocess
note='<path d="M110 161V72l77-15v88M110 91l77-15" fill="none" stroke="white" stroke-width="15" stroke-linejoin="round"/><ellipse cx="91" cy="166" rx="26" ry="19" fill="white"/><ellipse cx="168" cy="150" rx="26" ry="19" fill="white"/>'
for pack in ['hyper','oxygen','pixel','ios','oneui']:
 p=r/f'textures/gui/phone/packs/{pack}'
 bg='<circle cx="128" cy="128" r="124" fill="#d7e9e1"/>' if pack=='pixel' else '<rect x="4" y="4" width="248" height="248" rx="62" fill="#dc477e"/>'
 glyph=note.replace('white','#334c43') if pack=='pixel' else note
 source=Path('model_sources/phone/packs')/pack/'music.svg';source.parent.mkdir(parents=True,exist_ok=True)
 source.write_text('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256">'+bg+glyph+'</svg>')
 subprocess.run(['rsvg-convert','-w','256','-h','256',str(source),'-o',str(p/'music.png')],check=True)
Path('model_sources/phone/icons/music.svg').write_text('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256">'+note+'</svg>')
subprocess.run(['rsvg-convert','-w','256','-h','256','model_sources/phone/icons/music.svg','-o',str(r/'textures/gui/phone/music.png')],check=True)
for lang,name in [('ru_ru','Бумбокс'),('en_us','Boombox')]:
 p=r/f'lang/{lang}.json';j=json.loads(p.read_text());j['block.vaporworks.boombox']=name;p.write_text(json.dumps(j,ensure_ascii=False,indent=2)+'\n')
