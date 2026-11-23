"""Compose vendored full-color app art on Pixel's circular launcher tiles.
Licenses and original sources remain in third_party/phone-icons.
"""
from pathlib import Path
import subprocess,xml.etree.ElementTree as ET,json,base64
root=Path(__file__).resolve().parents[1]
out=root/'src/main/resources/assets/vaporworks/textures/gui/phone/packs/pixel_color';out.mkdir(exist_ok=True)
for name in list((root/'model_sources/phone/vendor/papirus').glob('*.svg'))+[Path('neftgames.svg')]:
    app=name.stem
    if app=='settings':
        # System-neutral settings cog, not the Android device configuration mark.
        import math
        points=[]
        for i in range(48):
            a=math.tau*i/48-math.pi/2;r=24 if i%4 in (1,2) else 20
            points.append(f'{32+r*math.cos(a):.3f},{32+r*math.sin(a):.3f}')
        cog='M'+' L'.join(points)+' Z M42 32 A10 10 0 1 0 22 32 A10 10 0 1 0 42 32 Z'
        art=f'<path d="{cog}" fill="#64768a" fill-rule="evenodd"/>'
        glyph=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><path d="{cog}" fill="white" fill-rule="evenodd"/></svg>'
        glyph_src=root/'model_sources/phone/icons/settings_pixel.svg';glyph_src.write_text(glyph)
        subprocess.run(['rsvg-convert','-w','256','-h','256',str(glyph_src),'-o',str(out.parent.parent/'settings_pixel.png')],check=True)
    elif app=='shop':
        art=ET.parse(root/'model_sources/phone/packs/oneui/shop.svg').getroot()
        art.set('x','9');art.set('y','9');art.set('width','46');art.set('height','46');art=ET.tostring(art,encoding='unicode')
        glyph='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><text x="32" y="44" text-anchor="middle" font-family="DejaVu Sans" font-size="36" font-weight="bold" letter-spacing="-2" fill="white">ДБ</text></svg>'
        glyph_src=root/'model_sources/phone/icons/shop_pixel.svg';glyph_src.write_text(glyph)
        subprocess.run(['rsvg-convert','-w','256','-h','256',str(glyph_src),'-o',str(out.parent.parent/'shop_pixel.png')],check=True)
    elif app=='gallery':
        art='<rect x="12" y="16" width="40" height="32" rx="6" fill="#9368c9"/><circle cx="40" cy="25" r="4" fill="#ffe49b"/><path d="M15 43 27 28 36 38 42 32 50 43Z" fill="#e7dcf7"/>'
    elif app=='neftgames':
        data=base64.b64encode((out.parent/'oneui/neftgames.png').read_bytes()).decode()
        art=f'<image x="11" y="11" width="42" height="42" href="data:image/png;base64,{data}"/>'
    else:
        art=ET.parse(name).getroot()
        # Preserve the source coordinate system before resizing its viewport.
        if 'viewBox' not in art.attrib:
            art.set('viewBox',f"0 0 {art.get('width','64')} {art.get('height','64')}")
        art.set('x','9');art.set('y','9');art.set('width','46');art.set('height','46');art=ET.tostring(art,encoding='unicode')
    svg=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><circle cx="32" cy="32" r="31" fill="#f5f7fa"/>{art}</svg>'
    src=root/'model_sources/phone/packs/pixel_color'/name.name;src.parent.mkdir(exist_ok=True);src.write_text(svg)
    subprocess.run(['rsvg-convert','-w','256','-h','256',str(src),'-o',str(out/(app+'.png'))],check=True)
    hover=src.with_name('hover_'+app+'.svg');hover.write_text('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><circle cx="32" cy="32" r="31" fill="white"/></svg>')
    subprocess.run(['rsvg-convert','-w','256','-h','256',str(hover),'-o',str(out/('hover_'+app+'.png'))],check=True)
for p in out.glob('*.png'):p.with_suffix('.png.mcmeta').write_text(json.dumps({'texture':{'blur':True,'clamp':True}}))
