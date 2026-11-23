"""Vector launcher materials for the supplied sage Pixel reference."""
from pathlib import Path
import subprocess,json
R=Path(__file__).resolve().parents[1]
source=R/'model_sources/phone';out=R/'src/main/resources/assets/vaporworks/textures/gui/phone'
def export(name,svg,w,h):
 p=source/(name+'.svg');p.write_text(svg)
 subprocess.run(['rsvg-convert','-w',str(w),'-h',str(h),str(p),'-o',str(out/(name+'.png'))],check=True)
 (out/(name+'.png.mcmeta')).write_text(json.dumps({'texture':{'blur':True,'clamp':True}}))
export('wallpaper_pixel','''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 472 880">
<defs>
 <linearGradient id="bg" x2=".8" y2="1"><stop stop-color="#a8c6bf"/><stop offset=".55" stop-color="#9cae99"/><stop offset="1" stop-color="#3b524b"/></linearGradient>
 <linearGradient id="ribbon" x1="0" y1="0" x2="1" y2=".5"><stop stop-color="#bacfc0"/><stop offset=".43" stop-color="#dae0c6"/><stop offset=".7" stop-color="#78998d"/><stop offset="1" stop-color="#314e44"/></linearGradient>
 <linearGradient id="fold" x2="1" y2=".1"><stop stop-color="#2b443a"/><stop offset=".5" stop-color="#778b70"/><stop offset="1" stop-color="#c0d0b3"/></linearGradient>
 <filter id="soft"><feGaussianBlur stdDeviation="16"/></filter>
</defs>
<rect width="472" height="880" fill="url(#bg)"/>
<path d="M114-80C-129 209 140 293 321 426S250 705 39 960H552V-80Z" fill="url(#ribbon)"/>
<path d="M-78 425C48 383 268 473 256 648S133 852 219 960H-78Z" fill="url(#fold)"/>
<path d="M149-40C-69 228 129 286 318 427S304 690 228 796" fill="none" stroke="#dbe8d7" stroke-width="20" opacity=".28" filter="url(#soft)"/>
<path d="M-45 448C95 424 249 504 224 674S149 823 211 940" fill="none" stroke="#1e352c" stroke-width="26" opacity=".4" filter="url(#soft)"/>
</svg>''',944,1760)
