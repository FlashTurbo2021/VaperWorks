"""Distinct, filtered GUI frames for each phone model, from editable SVG geometry."""
from pathlib import Path
import subprocess
root=Path(__file__).resolve().parents[1]
out=root/'src/main/resources/assets/vaporworks/textures/gui/phone'
sources=root/'model_sources/phone';sources.mkdir(parents=True,exist_ok=True)
for model,radius,color,buttons in [
 ('big_samsung_phone',20,'#9eb4c1',[(246,115,2,30),(246,166,2,44)]),
 ('xiaomi_17_ultra',31,'#b5bcc3',[(246,100,2,47),(246,166,2,26)]),
 ('oneplus_15',28,'#a18d8c',[(0,77,2,19),(246,110,2,44),(246,170,2,27)]),
 ('google_pixel_10',39,'#b9c9b7',[(246,99,2,26),(246,145,2,47)]),
 ('aphone_18_pro_max',37,'#b6a99b',[(0,78,2,18),(0,115,2,27),(0,153,2,27),(246,120,2,45)])]:
 svg=f'''<svg xmlns="http://www.w3.org/2000/svg" width="1488" height="2712" viewBox="0 0 248 452"><defs><mask id="ring"><rect x="2" y="2" width="244" height="448" rx="{radius}" fill="white"/><rect x="6" y="6" width="236" height="440" rx="{radius-4}" fill="black"/></mask></defs><rect width="248" height="452" fill="#080b10" mask="url(#ring)"/><rect x="2" y="2" width="244" height="448" rx="{radius}" fill="none" stroke="{color}" stroke-width="1.2"/><rect x="4" y="4" width="240" height="444" rx="{max(18,radius-2)}" fill="none" stroke="#3b4149" stroke-width=".6"/>'''
 for x,y,w,h in buttons:svg+=f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="1" fill="{color}"/>'
 svg+='</svg>'
 src=sources/f'{model}_shell.svg';src.write_text(svg)
 subprocess.run(['rsvg-convert',str(src),'-o',str(out/f'shell_{model}.png')],check=True)
 (out/f'shell_{model}.png.mcmeta').write_text('{"texture":{"blur":true,"clamp":true}}')
