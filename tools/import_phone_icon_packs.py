"""Export vendored upstream art and the explicitly requested fictional shop mark.
See model_sources/phone/vendor/sources.json and bundled third_party/phone-icons.
"""
from pathlib import Path
import subprocess,json,xml.etree.ElementTree as ET,shutil
R=Path(__file__).resolve().parents[1];vendor=R/'model_sources/phone/vendor';out=R/'src/main/resources/assets/vaporworks/textures/gui/phone';sources=R/'model_sources/phone/packs'
apps=sorted(p.stem for p in (vendor/'papirus').glob('*.svg'))
def export(svg,dst):
 dst.parent.mkdir(parents=True,exist_ok=True);src=sources/dst.parent.name/(dst.stem+'.svg');src.parent.mkdir(parents=True,exist_ok=True);src.write_text(svg)
 subprocess.run(['rsvg-convert','-w','256','-h','256',str(src),'-o',str(dst)],check=True)
 dst.with_suffix('.png.mcmeta').write_text(json.dumps({'texture':{'blur':True,'clamp':True}}))
for pack in ['pixel','ios','oneui','oxygen','hyper']:
 for app in apps:
  if pack=='pixel':
   light=app in ('contacts','gallery','market','durak','solitaire')
   bg,ink=('#b9d4b5','#314b3d') if light else ('#293e32','#b6d3b9')
   root=ET.fromstring((vendor/'lawnicons'/(app+'.svg')).read_text())
   for el in root.iter():
    for key in ('fill','stroke'):
     if key in el.attrib and el.attrib[key]!='none':el.set(key,ink)
   root.set('x','9');root.set('y','9');root.set('width','46');root.set('height','46');root.set('viewBox','0 0 192 192')
   svg=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect x="1" y="1" width="62" height="62" rx="18" fill="{bg}"/>'+ET.tostring(root,encoding='unicode')+'</svg>'
  else:
   root=ET.fromstring((vendor/'papirus'/(app+'.svg')).read_text());root.set('x','0');root.set('y','0');root.set('width','64');root.set('height','64')
   svg='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64">'+ET.tostring(root,encoding='unicode')+'</svg>'
  export(svg,out/'packs'/pack/(app+'.png'))
# Search and weather marks also use downloaded Lawnicons sources.
for name in [p.stem for p in (vendor/'lawnicons').glob('*.svg')]:
 root=ET.fromstring((vendor/'lawnicons'/(name+'.svg')).read_text())
 for el in root.iter():
  for key in ('fill','stroke'):
   if key in el.attrib and el.attrib[key]!='none':el.set(key,'#ffffff')
 root.set('viewBox','0 0 192 192');p=out/(name+'.png')
 tmp=vendor/(name+'-white.svg');tmp.write_text(ET.tostring(root,encoding='unicode'))
 subprocess.run(['rsvg-convert','-w','256','-h','256',str(tmp),'-o',str(p)],check=True)
 p.with_suffix('.png.mcmeta').write_text(json.dumps({'texture':{'blur':True,'clamp':True}}))
credits=R/'src/main/resources/third_party/phone-icons';credits.mkdir(parents=True,exist_ok=True)
for name in ['lawnicons','papirus']:
 shutil.copy2(vendor/name/'LICENSE',credits/(name+'-LICENSE'))
 for original in (vendor/name).glob('*.svg'):
  target=credits/'source'/name/original.name;target.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(original,target)
shutil.copy2(vendor/'sources.json',credits/'sources.json')
# Existing Lucide control drawings, with only the foreground color changed.
for src in (vendor/'lucide').glob('*.svg'):
 root=ET.fromstring(src.read_text());root.set('stroke','#ffffff')
 tmp=vendor/('lucide-'+src.name);tmp.write_text(ET.tostring(root,encoding='unicode'))
 dst=out/src.name.replace('.svg','.png')
 subprocess.run(['rsvg-convert','-w','256','-h','256',str(tmp),'-o',str(dst)],check=True)
 dst.with_suffix('.png.mcmeta').write_text(json.dumps({'texture':{'blur':True,'clamp':True}}))
if (vendor/'lucide/LICENSE').exists():
 shutil.copy2(vendor/'lucide/LICENSE',credits/'lucide-LICENSE')
 shutil.copy2(vendor/'lucide/sources.json',credits/'lucide-sources.json')
print('Imported' ,len(apps),'upstream icons into five packs; existing Neft Games logo retained.')

# OEM mobile artwork overrides. Keep the downloaded original untouched in vendor/oem.
from PIL import Image,ImageDraw
native=vendor/'oem'
for pack in ['ios','oneui','hyper','oxygen']:
 for folder in ['common',pack]:
  if not (native/folder).exists():continue
  for original in (native/folder).glob('*.png'):
   im=Image.open(original).convert('RGBA');im=im.resize((256,256),Image.Resampling.LANCZOS)
   im.save(out/'packs'/pack/original.name)
# Dolberis is a fictional shop: WB-inspired magenta/purple tile and its own ДБ mark.
shop='''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256"><defs><linearGradient id="wb" x2="1" y2="1"><stop stop-color="#ed16ba"/><stop offset="1" stop-color="#7809c6"/></linearGradient></defs><rect width="256" height="256" rx="57" fill="url(#wb)"/><text x="128" y="166" text-anchor="middle" fill="white" font-family="DejaVu Sans" font-size="104" font-weight="bold" letter-spacing="-7">ДБ</text></svg>'''
for pack in ['ios','oneui','hyper','oxygen']:export(shop,out/'packs'/pack/'shop.png')
# Preserve mobile source provenance independently from the legacy fallback pack.
if native.exists():
 for original in native.rglob('*'):
  if original.is_file():
   target=credits/'source'/'oem'/original.relative_to(native);target.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(original,target)
export('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256"><text x="128" y="165" text-anchor="middle" fill="white" font-family="DejaVu Sans" font-size="114" font-weight="bold" letter-spacing="-8">ДБ</text></svg>',out/'shop.png')

# Mobile containers for the disc library and distinct card games; reuse upstream art.
for pack in ['ios','oneui','hyper','oxygen']:
 for app,bg in [('discs','#364a77'),('solitaire','#187953'),('durak','#883b51')]:
  root=ET.fromstring((vendor/('lawnicons' if app=='durak' else 'papirus')/(app+'.svg')).read_text())
  root.set('viewBox','0 0 192 192' if app=='durak' else '0 0 64 64')
  if app=='durak':
   for el in root.iter():
    for key in ('fill','stroke'):
     if key in el.attrib and el.attrib[key]!='none':el.set(key,'#fff0db')
  root.set('x','35');root.set('y','35');root.set('width','186');root.set('height','186')
  radius={'ios':57,'oneui':64,'hyper':53,'oxygen':61}[pack]
  svg=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256"><rect width="256" height="256" rx="{radius}" fill="{bg}"/>'+ET.tostring(root,encoding='unicode')+'</svg>'
  export(svg,out/'packs'/pack/(app+'.png'))
# Hover follows the exact asset alpha rather than an unrelated rounded rectangle.
for pack in ['ios','oneui','hyper','oxygen']:
 for p in (out/'packs'/pack).glob('*.png'):
  if p.stem.startswith('hover_'):continue
  im=Image.open(p).convert('RGBA');overlay=Image.new('RGBA',im.size,'white');overlay.putalpha(im.getchannel('A'))
  target=p.with_name('hover_'+p.name);overlay.save(target)
  target.with_suffix('.png.mcmeta').write_text(json.dumps({'texture':{'blur':True,'clamp':True}}))

# Restore shared app-specific artwork after importing upstream packs.
import runpy
runpy.run_path(str(R/"tools/refresh_phone_app_art.py"),run_name="__main__")
