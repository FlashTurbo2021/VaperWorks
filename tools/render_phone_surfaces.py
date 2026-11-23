"""Generate scalable phone surfaces from geometry; no screenshot assets."""
from PIL import Image,ImageDraw,ImageFilter
from pathlib import Path
import math,json
out=Path(__file__).resolve().parents[1]/'src/main/resources/assets/vaporworks/textures/gui/phone'
out.mkdir(parents=True,exist_ok=True)
s=4
im=Image.new('RGBA',(192*s,192*s));d=ImageDraw.Draw(im);d.rounded_rectangle((0,0,192*s-1,192*s-1),48*s,fill='white');im.save(out/'surface.png')
for n,colors in enumerate([((36,70,108),(9,21,52)),((94,72,121),(28,23,63)),((39,98,105),(9,29,52))]):
 w,h=944,1760;im=Image.new('RGB',(w,h));px=im.load()
 for y in range(h):
  t=y/(h-1)
  for x in range(w):
   glow=math.exp(-((x/w-.82)**2/.19+(y/h-.3)**2/.11))
   px[x,y]=tuple(min(255,int(a*(1-t)+b*t+glow*32)) for a,b in zip(*colors))
 layer=Image.new('RGBA',(w,h));d=ImageDraw.Draw(layer)
 for i in range(3):
  box=(-w*.5+i*90,h*.24+i*200,w*1.55-i*60,h*1.05+i*150)
  d.arc(box,200,325,fill=(184,201,255,25-i*5),width=90)
 layer=layer.filter(ImageFilter.GaussianBlur(35));im=Image.alpha_composite(im.convert('RGBA'),layer)
 mask=Image.new('L',(w,h));ImageDraw.Draw(mask).rounded_rectangle((0,0,w-1,h-1),radius=72,fill=255);im.putalpha(mask);im.save(out/f'wallpaper{n}.png')
for name in ['surface','wallpaper0','wallpaper1','wallpaper2']:(out/(name+'.png.mcmeta')).write_text(json.dumps({'texture':{'blur':True,'clamp':True}}))
