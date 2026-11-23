"""Original procedural artwork: gradients and sinusoidal aurora ribbons. No source images."""
from pathlib import Path
from PIL import Image
import math

def draw(w,h,variant):
    image=Image.new('RGB',(w,h));pixels=image.load()
    palettes=[((8,19,40),(25,141,175),(142,89,225)),((28,12,48),(177,78,142),(245,156,93)),((7,34,36),(36,167,143),(121,186,229))]
    bg,a,b=palettes[variant%len(palettes)]
    for y in range(h):
        v=y/(h-1)
        for x in range(w):
            u=x/(w-1);t=(variant%4)*.18
            center=.56+.14*math.sin(u*5+t)+.07*math.cos(u*9-t)
            ribbon=math.exp(-((v-center)/.095)**2)
            glow=math.exp(-((v-center)/.32)**2)*.19
            band=(.5+.5*math.cos((v-center)*55+u*4))*.35+.65
            mix=.5+.5*math.sin(u*3+variant)
            rgb=[min(255,int(bg[i]*(1-v*.3)+(a[i]*(1-mix)+b[i]*mix)*(ribbon*band*.78+glow))) for i in range(3)]
            pixels[x,y]=tuple(rgb)
    return image
for target in ['client12111','client263']:
    p=Path(f'src/{target}/resources/assets/vaporworks/textures/gui/desktop/aurora.png');draw(1280,720,0).save(p)
folder=Path('src/main/resources/assets/vaporworks/textures/gui/phone')
for i in range(12):draw(944,1760,i).save(folder/f'wallpaper{i}.png')
draw(944,1760,2).save(folder/'wallpaper_pixel.png')
for p in folder.glob('wallpaper*.png.mcmeta'):p.unlink()
