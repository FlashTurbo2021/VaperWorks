from pathlib import Path
import json,copy,math,subprocess
r=Path(__file__).resolve().parents[1]/'src/main/resources';a=r/'assets/vaporworks'
base=json.loads((a/'models/item/big_samsung_phone.json').read_text());definition=json.loads((a/'items/big_samsung_phone.json').read_text())
phones=[('xiaomi_17_ultra','Xiaomi 17 Ultra','#446c93'),('oneplus_15','OnePlus 15','#b83c45'),('google_pixel_10','Google Pixel 10','#9bb9a5'),('iphone_18_pro_max','iPhone 18 Pro Max','#e4a66e')]
def cube(name,f,t,template):
 e=copy.deepcopy(template);e.update(name=name,**{'from':f,'to':t});return e
for id,name,color in phones:
 m=copy.deepcopy(base);e=m['elements'];island=e[4];lens=e[5];e=e[:4]
 if id.startswith('xiaomi'):
  for i in range(20):
   ang=i*math.tau/20;x=8+2.7*math.cos(ang);y=12+2.7*math.sin(ang);e.append(cube('round camera island',[x-.55,y-.55,9.05],[x+.55,y+.55,9.5],island))
  e.append(cube('camera center',[5.7,9.7,9.05],[10.3,14.3,9.5],island))
  positions=[(6.8,13),(8.5,13),(6.8,11),(8.5,11)]
 elif id.startswith('google'):
  e.append(cube('Pixel camera bar',[3.7,11.8,9.05],[12.3,14.3,9.65],island));positions=[(5,12.6),(7,12.6),(9,12.6)]
 elif id.startswith('iphone') or id.startswith('aphone'):
  e.append(cube('Pro camera island',[3.9,10.1,9.05],[9.1,15,9.6],island));positions=[(4.6,13.5),(4.6,10.8),(7,12.2)]
 else:
  e.append(cube('OnePlus camera island',[4,11,9.05],[8.9,15,9.6],island));positions=[(4.6,13.3),(6.8,13.3),(4.6,11.4)]
 for i,(x,y) in enumerate(positions):e.append(cube('lens '+str(i),[x,y,9.6],[x+1.2,y+1.2,9.85],lens))
 m['elements']=e
 (a/f'models/item/{id}.json').write_text(json.dumps(m,indent=2)+'\n')
 d=copy.deepcopy(definition);d['model']['cases'][0]['model']['model']='vaporworks:item/'+id+'_icon';d['model']['fallback']['model']='vaporworks:item/'+id
 d['model']['fallback']['tints'][0]['default']=int(color[1:],16)
 (a/f'items/{id}.json').write_text(json.dumps(d,indent=2)+'\n')
 (a/f'models/item/{id}_icon.json').write_text(json.dumps({'parent':'minecraft:item/generated','textures':{'layer0':'vaporworks:item/'+id+'_icon'}},indent=2))
 svg=f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect x="17" y="2" width="30" height="60" rx="6" fill="{color}"/><rect x="19" y="4" width="26" height="56" rx="4" fill="#111521"/><rect x="20" y="5" width="24" height="54" rx="4" fill="{color}"/><circle cx="32" cy="8" r="1.4" fill="#101521"/><text x="23" y="25" font-family="sans-serif" font-size="9" fill="white">12:45</text><path d="M23 38h18M23 43h18M23 48h18" stroke="white" stroke-opacity=".5" stroke-width="3" stroke-linecap="round"/><path d="M28 56h8" stroke="white" stroke-linecap="round"/></svg>'''
 if id.startswith('iphone') or id.startswith('aphone'):svg=svg.replace('<circle cx="32" cy="8" r="1.4" fill="#101521"/>','<rect x="27" y="6" width="10" height="3" rx="1.5" fill="#101521"/>')
 Path('/tmp/phone-brand.svg').write_text(svg);subprocess.run(['rsvg-convert','-w','256','-h','256','/tmp/phone-brand.svg','-o',str(a/f'textures/item/{id}_icon.png')],check=True)
for name,color in [('blue','#3979df'),('red','#d74559'),('green','#38a88b'),('purple','#9366d6'),('gold','#d5ab50'),('black','#242936')]:
 id='phone_case_'+name
 (a/f'items/{id}.json').write_text(json.dumps({'model':{'type':'minecraft:model','model':'vaporworks:item/'+id}}))
 (a/f'models/item/{id}.json').write_text(json.dumps({'parent':'minecraft:item/generated','textures':{'layer0':'vaporworks:item/'+id}}))
 Path('/tmp/phone-case.svg').write_text(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect x="17" y="2" width="30" height="60" rx="7" fill="{color}"/><rect x="20" y="5" width="24" height="54" rx="5" fill="none" stroke="white" stroke-opacity=".35"/><rect x="21" y="7" width="10" height="14" rx="4" fill="#131927"/></svg>')
 subprocess.run(['rsvg-convert','-w','256','-h','256','/tmp/phone-case.svg','-o',str(a/f'textures/item/{id}.png')],check=True)
for lang in ['ru_ru','en_us']:
 p=a/f'lang/{lang}.json';d=json.loads(p.read_text())
 for id,name,col in phones:d['item.vaporworks.'+id]=name
 d['item.vaporworks.iphone']='iPhone 18 Pro Max'
 d['item.vaporworks.aphone_18_pro_max']='iPhone 18 Pro Max'
 for name,label in [('blue','Синий'),('red','Красный'),('green','Зелёный'),('purple','Фиолетовый'),('gold','Золотой'),('black','Чёрный')]:d['item.vaporworks.phone_case_'+name]=label+' чехол для телефона'
 p.write_text(json.dumps(d,ensure_ascii=False,indent=2)+'\n')
