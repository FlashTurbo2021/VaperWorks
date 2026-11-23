from pathlib import Path
import subprocess,json
root=Path(__file__).resolve().parents[1]
rotate='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><g fill="none" stroke="white" stroke-width="4" stroke-linecap="round" stroke-linejoin="round"><rect x="21" y="14" width="22" height="36" rx="4" transform="rotate(35 32 32)"/><path d="M10 27A24 24 0 0 1 43 10m-2-7 4 9-10 2M54 37A24 24 0 0 1 21 54m2 7-4-9 10-2"/></g></svg>'
source=root/'model_sources/phone/icons/rotate.svg';source.write_text(rotate)
dest=root/'src/main/resources/assets/vaporworks/textures/gui/phone/rotate.png'
subprocess.run(['rsvg-convert','-w','256','-h','256',str(source),'-o',str(dest)],check=True)
dest.with_suffix('.png.mcmeta').write_text(json.dumps({'texture':{'blur':True,'clamp':True}}))
for pack in ['oneui','hyper','oxygen','pixel','ios']:
    tile='<circle cx="128" cy="128" r="126" fill="#edc53f"/>' if pack=='pixel' else '<rect x="2" y="2" width="252" height="252" rx="64" fill="#edc53f"/>'
    svg='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256">'+tile+'<text x="128" y="148" text-anchor="middle" font-family="DejaVu Sans" font-size="65" font-weight="bold" fill="#fff9eb">2048</text></svg>'
    source=root/f'model_sources/phone/packs/{pack}/2048.svg';source.write_text(svg)
    dest=root/f'src/main/resources/assets/vaporworks/textures/gui/phone/packs/{pack}/2048.png'
    subprocess.run(['rsvg-convert','-w','256','-h','256',str(source),'-o',str(dest)],check=True)
    dest.with_suffix('.png.mcmeta').write_text(json.dumps({'texture':{'blur':True,'clamp':True}}))
