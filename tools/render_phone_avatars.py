"""Compose centered Lucide avatar glyphs and circular gradient backgrounds."""
from pathlib import Path
import subprocess,xml.etree.ElementTree as ET,json
from PIL import Image
root=Path(__file__).resolve().parents[1]
vendor=root/'model_sources/phone/vendor/lucide'
source=root/'model_sources/phone/avatars';source.mkdir(parents=True,exist_ok=True)
out=root/'src/main/resources/assets/vaporworks/textures/gui/phone'
meta=json.dumps({'texture':{'blur':True,'clamp':True}})
for i,(start,end) in enumerate([('#72a5e5','#4060a2'),('#aa93e6','#68539f'),('#72c3b0','#387c70'),('#e8ad83','#a56448'),('#dc93b4','#945172')]):
 svg=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256"><defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop stop-color="{start}"/><stop offset="1" stop-color="{end}"/></linearGradient></defs><circle cx="128" cy="128" r="127" fill="url(#g)"/></svg>'
 p=source/f'avatar_gradient_{i}.svg';p.write_text(svg)
 dst=out/(p.stem+'.png');subprocess.run(['rsvg-convert','-w','512','-h','512',str(p),'-o',str(dst)],check=True)
 # PhoneIcons uses a 256x256 logical source for every glyph.
 with Image.open(dst) as im: im.resize((256,256),Image.Resampling.LANCZOS).save(dst)
 dst.with_suffix('.png.mcmeta').write_text(meta)
for kind in ['channel','group','support']:
 svg=ET.fromstring((vendor/f'avatar_{kind}.svg').read_text());svg.set('stroke','#ffffff');svg.set('stroke-width','1.8')
 if kind=='support':
  for node in list(svg):
   if node.attrib.get('d','').startswith('M21 16'):svg.remove(node)
 p=source/f'avatar_centered_{kind}.svg';p.write_text(ET.tostring(svg,encoding='unicode'))
 tmp=source/(kind+'.png');subprocess.run(['rsvg-convert','-w','512','-h','512',str(p),'-o',str(tmp)],check=True)
 with Image.open(tmp) as original:
  glyph=original.convert('RGBA');glyph=glyph.crop(glyph.getchannel('A').getbbox());glyph.thumbnail((150,150),Image.Resampling.LANCZOS)
  canvas=Image.new('RGBA',(256,256));canvas.alpha_composite(glyph,((256-glyph.width)//2,(256-glyph.height)//2))
  bbox=canvas.getchannel('A').getbbox();assert abs((bbox[0]+bbox[2])/2-128)<=.5 and abs((bbox[1]+bbox[3])/2-128)<=.5
  dst=out/f'avatar_centered_{kind}.png';canvas.save(dst);dst.with_suffix('.png.mcmeta').write_text(meta)
 tmp.unlink()
print('Avatar glyphs verified: visible bounds centered within 0.5 texture pixels; 150/256 maximum ink size.')
