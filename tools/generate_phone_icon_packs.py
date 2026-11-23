"""Editable SVG icon packs, rendered at 256px with texture filtering."""
from pathlib import Path
import subprocess, json, math, re
root=Path(__file__).resolve().parents[1]
apps=['phone','max','contacts','gallery','settings','shop','market','discs','casino','telegram','vpn','navigator','blockblast','tetris','snake','mines']
palettes={
'oneui':['#27bd65','#4c78ee','#ffad37','#f26091','#7f899e','#d957b9','#32b4a4'],
'hyper':['#27bf78','#4676ff','#ff9d32','#ac68fa','#8896ac','#ec5f97','#27b8ca'],
'oxygen':['#1bb873','#5074ef','#fd9637','#f14657','#536478','#df4f72','#327ce9'],
'pixel':['#d7e9e1','#dae3ff','#f5dfbb','#eff1eb','#d9e8d5','#f1d4e6','#e5e9e1'],
'ios':['#33d463','#3578ed','#b6a492','#f7f7fb','#a6b1c0','#d956a7','#2188ff']}
for pack,colors in palettes.items():
 for index,app in enumerate(apps):
  color=colors[index] if index<7 else ['#379aab','#a571e7','#2dace0','#38aa98','#4c8aee','#776cf5','#ba66e6','#31af87','#ef9a39'][index-7]
  glyph=(root/f'model_sources/phone/icons/{app}.svg').read_text();end=glyph.index('>');head=re.sub(r'\s(?:width|height|x|y)="[^"]*"','',glyph[:end]);glyph=head.replace('<svg ','<svg x="46" y="46" width="164" height="164" ',1)+glyph[end:]
  ink='#334c43' if pack=='pixel' else 'white'
  glyph=glyph.replace('fill="white"',f'fill="{ink}"')
  if pack in ['hyper','oxygen','pixel'] and app=='contacts':glyph=f'<g fill="{ink}"><circle cx="128" cy="101" r="27"/><path d="M76 190v-18c0-45 104-45 104 0v18Z"/></g>'
  if pack=='hyper' and app=='gallery':glyph='<g fill="white"><rect x="65" y="70" width="126" height="116" rx="21" fill="none" stroke="white" stroke-width="9"/><circle cx="152" cy="105" r="15"/><path d="m74 173 39-43 33 32 20-22 20 33Z"/></g>'
  if pack=='oxygen' and app=='gallery':glyph='<g fill="none" stroke="white" stroke-width="9"><rect x="67" y="68" width="123" height="121" rx="12"/><path d="m75 171 39-40 29 28 18-19 23 31"/><circle cx="153" cy="102" r="12"/></g>'
  if pack=='pixel' and app=='gallery':glyph=''.join(f'<path d="M128 128v-65a32.5 32.5 0 0 1 32.5 32.5V128Z" fill="{c}" transform="rotate({i*90} 128 128)"/>' for i,c in enumerate(['#ea4335','#4285f4','#34a853','#fbbc04']))
  if pack=='ios' and app=='gallery':glyph=''.join(f'<ellipse cx="128" cy="91" rx="22" ry="39" fill="{c}" fill-opacity=".85" transform="rotate({i*45} 128 128)"/>' for i,c in enumerate(['#faab3c','#f7d44b','#8acb62','#39b7ae','#4c9be9','#9973c4','#e378b0','#f36d64']))
  if app=='market' and pack!='ios':glyph='<path d="M88 64v128l85-64Z" fill="#50d991"/><path d="m88 64 58 43-24 21Z" fill="#69c7ff"/><path d="m122 128 24 21-58 43Z" fill="#ff7e89"/><path d="m146 107 27 21-27 21-24-21Z" fill="#ffda62"/>'
  if app=='market' and pack=='ios':glyph='<g fill="none" stroke="white" stroke-width="12" stroke-linecap="round"><path d="m100 183 58-110M98 73l59 110M77 147h102"/></g>'
  if pack=='ios' and app=='settings':glyph='<g fill="none" stroke="#edf0f5" stroke-width="10"><circle cx="128" cy="128" r="58"/><circle cx="128" cy="128" r="37"/></g>'+''.join(f'<path d="M128 64v22" stroke="#edf0f5" stroke-width="8" transform="rotate({i*30} 128 128)"/>' for i in range(12))
  if pack=='pixel' and app=='settings':glyph=glyph.replace('#7789a3',color).replace('#7b8496',color)
  if pack=='oxygen' and app=='settings':glyph='<g fill="none" stroke="white" stroke-width="8" stroke-linecap="round"><path d="M76 84h104M76 128h104M76 172h104"/><circle cx="107" cy="84" r="13" fill="'+color+'"/><circle cx="152" cy="128" r="13" fill="'+color+'"/><circle cx="111" cy="172" r="13" fill="'+color+'"/></g>'
  tile='<circle cx="128" cy="128" r="126" fill="url(#bg)"/>' if pack=='pixel' else f'<rect x="2" y="2" width="252" height="252" rx="{58 if pack=="ios" else 74 if pack=="oneui" else 64 if pack=="hyper" else 78}" fill="url(#bg)"/>'
  svg=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256"><defs><linearGradient id="bg" x2="0.4" y2="1"><stop stop-color="{color}"/><stop offset="1" stop-color="{color}" stop-opacity=".92"/></linearGradient></defs>{tile}{glyph}</svg>'
  source=root/f'model_sources/phone/packs/{pack}/{app}.svg';source.parent.mkdir(parents=True,exist_ok=True);source.write_text(svg)
  target=root/f'src/main/resources/assets/vaporworks/textures/gui/phone/packs/{pack}/{app}.png';target.parent.mkdir(parents=True,exist_ok=True)
  subprocess.run(['rsvg-convert','-w','256','-h','256',str(source),'-o',str(target)],check=True)
  target.with_suffix('.png.mcmeta').write_text(json.dumps({'texture':{'blur':True,'clamp':True}}))
