"""Original geometric icons for public assets. Supersampled Pillow vector primitives."""
from pathlib import Path
from PIL import Image,ImageDraw
import hashlib,shutil

def icon(name):
 im=Image.new('RGBA',(256,256));d=ImageDraw.Draw(im)
 n=name.removeprefix('hover_');h=hashlib.sha256(n.encode()).digest();c=(50+h[0]//2,75+h[1]//2,100+h[2]//2,255)
 d.rounded_rectangle((16,16,240,240),radius=52,fill=c)
 if any(x in n for x in ['message','max','chat']):
  d.rounded_rectangle((55,64,201,173),radius=25,fill='white');d.polygon([(72,164),(72,198),(108,165)],fill='white')
  for x in (92,128,164):d.ellipse((x-8,110,x+8,126),fill=c)
 elif any(x in n for x in ['photo','gallery','photos']):
  d.rounded_rectangle((52,57,204,197),radius=12,outline='white',width=10);d.polygon([(62,184),(111,117),(143,157),(165,134),(194,184)],fill='white');d.ellipse((151,81,176,106),fill='white')
 elif any(x in n for x in ['music','groove','discs']):
  d.ellipse((58,58,198,198),outline='white',width=13);d.ellipse((108,108,148,148),fill='white');d.line((175,65,148,97),fill='white',width=12)
 elif any(x in n for x in ['browser','edge','navigator']):
  d.ellipse((54,54,202,202),outline='white',width=10);d.ellipse((94,54,162,202),outline='white',width=8);d.line((58,128,198,128),fill='white',width=9)
 elif any(x in n for x in ['store','market','shop','explorer']):
  d.rounded_rectangle((59,86,197,200),radius=14,outline='white',width=12);d.arc((89,45,167,125),180,360,fill='white',width=12)
 elif 'settings' in n:
  for x,y,r in [(85,85,20),(171,171,20)]:d.ellipse((x-r,y-r,x+r,y+r),fill='white')
  d.line((63,85,194,85),fill='white',width=10);d.line((63,171,194,171),fill='white',width=10)
 else:
  d.rounded_rectangle((60,56,196,200),radius=15,outline='white',width=10)
  for y in (91,128,165):d.line((84,y,172,y),fill='white',width=9)
 return im
phone=Path('src/main/resources/assets/vaporworks/textures/gui/phone/packs')
for p in phone.rglob('*.png'):icon(p.stem).save(p)
for target in ['client12111','client263']:
 folder=Path(f'src/{target}/resources/assets/vaporworks/textures/gui/desktop')
 for p in folder.glob('*.png'):
  if p.stem not in {'aurora','close','close-white','maximize','minimize','restore','search','wifi','power','battery','pointer'}:icon(p.stem).save(p)
# Replace generated project logo with an original geometric device/particle mark.
for p in Path('src').rglob('resources/assets/vaporworks/icon.png'):icon('vaporworks').save(p)
oem=Path('src/main/resources/third_party/phone-icons/source/oem')
if oem.exists():shutil.rmtree(oem)
Path('src/main/resources/third_party/phone-icons/OEM-NOTICE.txt').write_text('Public icon packs use original procedural geometric artwork from tools/draw_public_icons.py. Prior OEM originals are not included. Other licensed glyph sources retain their license notices.\n')
