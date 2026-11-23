"""Generate a centered tank/RDA pair and readable, watt-responsive OLED assets.
The optional private pack directory is updated in place, never bundled into core.
"""
import copy,json,sys
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
ROOT=Path(__file__).resolve().parents[1]
PRIVATE=Path(sys.argv[1]) if len(sys.argv)>1 else None
ASSETS=ROOT/'src/main/resources/assets/vaporworks'
CATALOG=ROOT/'src/clientOnly/resources/assets/vaporworks/client_catalog.json'
def read(p):return json.loads(p.read_text())
def write(p,d):p.parent.mkdir(parents=True,exist_ok=True);p.write_text(json.dumps(d,ensure_ascii=False,separators=(',',':'))+'\n')
# Preserved family IDs, kept stable for existing renamed items and resource packs.
ids=[f'emitter_{i:03}' for i in range(14,44)]
# The source catalog is authoritative: this family occupies 014..043 only where
# the preserved model has the same chassis and display placement.
ids=[p.stem for p in (ASSETS/'models/item').glob('emitter_*.json') if any(e.get('name')=='jog dial ring / fire button' for e in read(p).get('elements',[]))]
newid='emitter_204'
def center(d):
 if d.get('vaperworks_centered'):return d
 d['vaperworks_centered']=True
 for e in d['elements']:
  n=e.get('name','')
  if n=='solid RDA barrel':e['name']='tank glass with liquid';e['to'][1]=15.7
  elif n=='RDA top cap':e['name']='tank top cap';e['from'][1]+=1.3;e['to'][1]+=1.3
  elif n=='black drip tip' and e['from'][1]<16:e['from'][1]+=1.3;e['to'][1]+=1.3
  if e['from'][1]>=12.4:
   e['from'][0]-=1.2;e['to'][0]-=1.2
 return d
# Shared screen overlays inherit the chassis transforms, so every display context aligns.
base=read(ASSETS/'models/item/emitter_027.json')
(ASSETS/'textures/item/oled').mkdir(parents=True,exist_ok=True)
font='/usr/share/fonts/TTF/DejaVuSans.ttf'
for watts in range(5,201):
 im=Image.new('RGB',(96,192),(5,10,15));g=ImageDraw.Draw(im)
 def text(x,y,t,size,color):g.text((x,y),t,font=ImageFont.truetype(font,size),fill=color)
 text(9,9,'POWER',12,'#7bc9e8');g.line((8,29,87,29),fill='#30434e',width=1)
 for x in (14,56):
  g.rounded_rectangle((x,37,x+25,49),radius=2,outline='#86ddbb',width=2);g.rectangle((x+26,41,x+28,45),fill='#86ddbb');g.rectangle((x+3,40,x+21,46),fill='#86ddbb')
 label=str(watts);f=ImageFont.truetype('/usr/share/fonts/TTF/DejaVuSans-Bold.ttf',38 if watts<100 else 32)
 box=g.textbbox((0,0),label,font=f);g.text(((96-(box[2]-box[0]))/2,64),label,font=f,fill='#edfaff')
 text(33,111,'W',22,'#69dcf4');g.line((8,145,87,145),fill='#30434e');text(9,154,'VW  /  PWR',11,'#8b9da8')
 g.rounded_rectangle((9,176,87,180),radius=2,fill='#1c303b');g.rounded_rectangle((9,176,9+max(2,int(78*watts/200)),180),radius=2,fill='#62c9e8')
 im.save(ASSETS/f'textures/item/oled/power_{watts}.png')
 model={'textures':{'screen':f'vaporworks:item/oled/power_{watts}'},'display':base['display'],'elements':[{'name':'OLED power display','from':[3.935,4.06,7.04],'to':[3.94,8.04,8.96],'shade':False,'light_emission':8,'faces':{'west':{'texture':'#screen','uv':[0,0,16,16]}}}]}
 write(ASSETS/f'models/item/oled/power_{watts}.json',model)
entries=[{'threshold':w,'model':{'type':'minecraft:model','model':f'vaporworks:item/oled/power_{w}'}} for w in range(5,201)]
def definition(id):return {'model':{'type':'minecraft:composite','models':[{'type':'minecraft:model','model':f'vaporworks:item/{id}'},{'type':'minecraft:range_dispatch','property':'minecraft:custom_model_data','index':0,'entries':entries,'fallback':{'type':'minecraft:model','model':'vaporworks:item/oled/power_20'}}]}}
for root in [ASSETS]+([PRIVATE/'assets/vaporworks'] if PRIVATE else []):
 for id in ids:
  p=root/f'models/item/{id}.json'
  d=center(read(p));write(p,d);write(root/f'items/{id}.json',definition(id))
 p=root/'models/item/emitter_027.json'
 d=read(p)
 glass=next(e for e in read(root/'models/item/emitter_026.json')['elements'] if e.get('name')=='tank glass with liquid')
 next(e for e in d['elements'] if e.get('name')=='tank glass with liquid')['faces']=copy.deepcopy(glass['faces'])
 write(p,d)
 metal=next(e for e in d['elements'] if e.get('name')=='tank top cap')['faces']
 d['elements']=[e for e in d['elements'] if e.get('name')!='tank glass highlight']
 for e in d['elements']:
  n=e.get('name')
  if n=='tank glass with liquid':e['name']='RDA barrel';e['to'][1]=14.4;e['faces']=copy.deepcopy(metal)
  elif n=='tank top cap':e['name']='RDA cap';e['from'][1]-=1.3;e['to'][1]-=1.3
  elif n=='black drip tip':e['from'][1]-=1.3;e['to'][1]-=1.3
 write(root/f'models/item/{newid}.json',d);write(root/f'items/{newid}.json',definition(newid))
catpaths=[CATALOG,ROOT/'content-pack-template/assets/vaporworks/client_catalog.json']
if PRIVATE:catpaths.append(PRIVATE/'assets/vaporworks/client_catalog.json')
for p in catpaths:
 d=read(p);d['models']=[m for m in d['models'] if m['id']!=newid]
 m=copy.deepcopy(next(m for m in d['models'] if m['id']=='emitter_027'));m.update(id=newid,label='Эмиттер 204 — RDA',alias=newid)
 if PRIVATE and p.is_relative_to(PRIVATE):m.update(label='Lost Vape Centaurus M200 — Raven Black · Дрипка',alias='M200 RDA',aliases=['Centaurus M200 RDA','Centaurus M200 Дрипка'])
 d['models'].append(m);write(p,d)
for root in [ASSETS]+([PRIVATE/'assets/vaporworks'] if PRIVATE else []):
 for lang in ('ru_ru','en_us'):
  p=root/f'lang/{lang}.json';d=read(p);d['item.vaporworks.emitter_204']='Эмиттер 204 — RDA' if lang=='ru_ru' else 'Emitter 204 — RDA'
  if PRIVATE and root.is_relative_to(PRIVATE):d['item.vaporworks.emitter_204']='Lost Vape Centaurus M200 — Raven Black · Дрипка' if lang=='ru_ru' else 'Lost Vape Centaurus M200 — Raven Black · RDA'
  write(p,d)
print('Centered family:',len(ids),'OLED values: 196; added',newid)
