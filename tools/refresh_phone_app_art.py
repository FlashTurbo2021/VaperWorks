"""Compose existing DOOM / NeftGames marks into the phone's icon system."""
from pathlib import Path
from PIL import Image
import subprocess,xml.etree.ElementTree as ET,json
root=Path(__file__).resolve().parents[1];out=root/'src/main/resources/assets/vaporworks/textures/gui/phone';src=root/'model_sources/phone/app_art';src.mkdir(parents=True,exist_ok=True)
meta='{"texture":{"blur":true,"clamp":true}}'
def save(im,p):im.save(p);p.with_suffix('.png.mcmeta').write_text(meta)
# Retain the actual DOOM wordmark from the vendored Papirus source, without its desktop tile.
r=ET.parse(root/'model_sources/phone/vendor/papirus/doom.svg').getroot()
logo=next(el for el in r if '#ffffff' in el.attrib.get('style','') and el.tag.endswith('path'))
svg=ET.Element('{http://www.w3.org/2000/svg}svg',{'viewBox':'0 0 64 64'});svg.append(logo)
p=src/'doom-wordmark.svg';p.write_text(ET.tostring(svg,encoding='unicode'))
subprocess.run(['rsvg-convert','-w','512','-h','512',str(p),'-o',str(src/'doom-wordmark.png')],check=True)
im=Image.open(src/'doom-wordmark.png').convert('RGBA');im=im.crop(im.getchannel('A').getbbox());im.thumbnail((210,160),Image.Resampling.LANCZOS)
glyph=Image.new('RGBA',(256,256));glyph.alpha_composite(im,((256-im.width)//2,(256-im.height)//2));save(glyph,out/'doom_pixel.png')
for pack,radius in [('ios',57),('oneui',64),('hyper',53),('oxygen',61)]:
 svg=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256"><defs><linearGradient id="g" x2="0.8" y2="1"><stop stop-color="#a64025"/><stop offset="1" stop-color="#261c29"/></linearGradient></defs><rect width="256" height="256" rx="{radius}" fill="url(#g)"/></svg>'
 p=src/(pack+'-doom.svg');p.write_text(svg);dst=out/'packs'/pack/'doom.png';subprocess.run(['rsvg-convert','-w','256','-h','256',str(p),'-o',str(dst)],check=True)
 tile=Image.open(dst).convert('RGBA');tile.alpha_composite(glyph);save(tile,dst)
 hover=Image.new('RGBA',(256,256),'white');hover.putalpha(tile.getchannel('A'));save(hover,dst.with_name('hover_doom.png'))
# The monochrome NG mark keeps the real silhouette, removing only the black tile.
p=out/'packs/pixel/neftgames.png';original=Image.open(p).convert('RGBA');mask=original.getchannel('A')
mask.putdata([a if max(r,g,b)>80 else 0 for r,g,b,a in original.getdata()]);ink=Image.new('RGBA',original.size,'white');ink.putalpha(mask);ink=ink.crop(mask.getbbox());ink.thumbnail((200,180),Image.Resampling.LANCZOS)
glyph=Image.new('RGBA',(256,256));glyph.alpha_composite(ink,((256-ink.width)//2,(256-ink.height)//2));save(glyph,out/'neftgames_pixel.png')
