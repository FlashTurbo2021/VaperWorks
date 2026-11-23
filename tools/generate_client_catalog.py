"""Extract model catalogue and original smoke tuning without loading any registries."""
import json, re, hashlib
from pathlib import Path
root=Path(__file__).resolve().parents[1]
java=root/'src/main/java/com/createfly/vaporworks'
lang=json.loads((root/'src/main/resources/assets/vaporworks/lang/ru_ru.json').read_text())
original=(java/'Vaporworks.java').read_text()
device=(java/'VaporDeviceItem.java').read_text()
flavors=re.findall(r'"([a-z_]+)"',original.split('BASE_FLAVORS = List.of(')[1].split(');')[0])+re.findall(r'"([a-z_]+)"',original.split('PAFOS_FLAVORS = List.of(')[1].split(');')[0])
colors=dict(re.findall(r'case "([a-z_]+)" -> (0x[\dA-Fa-f]+);',device.split('private int flavorColor')[1]))
base={'aura_disposable':(12,12),'nova_disposable':(18,18),'breeze_disposable':(9,9),'pulse_disposable':(22,22),'neon_disposable':(25,25),'orbit_pod':(6,20),'xros_5_mini':(5,18),'xros_4':(5,25),'caliburn_g3':(5,25),'argus_g2':(5,30),'forge_box':(10,80),'aegis_legend':(10,160),'drag_s':(5,60)}
phones={"xiaomi_17_ultra","oneplus_15","google_pixel_10","iphone_18_pro_max","iphone","aphone_18_pro_max","big_samsung_phone"}
obsolete_phone_parts={"phone_battery","phone_housing","phone_processor","phone_screen","powerbank","powerbank_pro"}
models=[]
for f in sorted((root/'src/main/resources/assets/vaporworks/items').glob('*.json')):
 id=f.stem
 if "juice" in id or "tobacco" in id:continue
 if id in obsolete_phone_parts or id.startswith(("phone_case_","incomplete_phone_")):continue
 label=lang.get('item.vaporworks.'+id,lang.get('block.vaporworks.'+id,id.replace('_',' ')))
 if id.startswith('boombox_') and id.removeprefix('boombox_') in {'black','silver','stickers','worn'}:
  label={'black':'Бумбокс · чёрный','silver':'Бумбокс · серебристый','stickers':'Бумбокс · наклейки','worn':'Бумбокс · потёртый'}[id.removeprefix('boombox_')]
 # Stable short code is always <= 12 chars, leaving room for flavor and watts in vanilla's 50-char name.
 alias={'xros_4':'XROS 4','xros_5_mini':'XROS 5 Mini','caliburn_g3':'Caliburn G3','argus_g2':'Argus G2','orbit_pod':'Orbit','forge_box':'Forge','aegis_legend':'Aegis Legend','drag_s':'Drag S','hookah_hose':'Трубка','big_samsung_phone':'Samsung','xiaomi_17_ultra':'Xiaomi','oneplus_15':'OnePlus','google_pixel_10':'Pixel','iphone_18_pro_max':'iPhone 18 Pro'}.get(id)
 if alias is None: alias=id if len(id)<=22 else 'VW-'+hashlib.sha256(id.encode()).hexdigest()[:8]
 kind='model'; low=high=0
 if id in base: low,high=base[id];kind='vape'
 elif id.startswith('centaurus_m200_') and not id.endswith('frame'):low,high=5,200;kind='vape'
 elif id.startswith('pafos_') and not ('juice' in id):low=high=18 if not any(x in id for x in ['smart_','8000_','turbo_s_']) else 24;kind='vape'
 elif id=='hookah_hose':low,high=5,80;kind='hose'
 elif id in ['classic_hookah','modern_hookah','royal_hookah']:kind='hookah';low,high=5,80
 elif 'cigarette' in id and id!='cigarette_butt':kind='cigarette';low=high=8
 elif id.endswith('_snus'):kind='snus'
 elif id in phones:kind='phone'
 elif id=='boombox' or re.fullmatch('boombox_(black|silver|stickers|worn)',id):kind='boombox'
 if id=='shashlik':kind='food'
 if kind=='model' and id not in {'outlets','thelyphon','word_blyat','word_nakhuy','word_pokhuy','word_suka'}:continue
 models.append(dict(id=id,label=label,alias=alias,kind=kind,min=low,max=high,watts=high if high==low else min(20,high)))
data={'models':models,'flavors':[dict(id=f,label={'fog':'Туман','cloud':'Облако','berry':'Ягоды','mint':'Мята','citrus':'Цитрус','none':'Без вкуса'}.get(f,f.replace('_',' ')),color=int(colors.get(f,'0xE6BCCF'),16)) for f in ['none']+flavors]}
(root/'src/clientOnly/resources/assets/vaporworks/client_catalog.json').write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n')
print(f'{len(models)} models, {len(data["flavors"])} flavors')
