"""Native SVG app glyphs for the Samsung-style phone; exports smooth 96px textures."""
from pathlib import Path
import subprocess, math
root=Path(__file__).resolve().parents[1]
shapes={
'discs':'<circle cx="32" cy="32" r="24"/><circle cx="32" cy="32" r="8" fill="#409cae"/><circle cx="32" cy="32" r="3" fill="white"/><path d="M16 32a16 16 0 0 1 16-16M32 48a16 16 0 0 0 16-16" fill="none" stroke="#409cae" stroke-width="2"/>',
'phone':'<path d="M17 8c-2 0-5 4-5 8 0 15 21 36 36 36 4 0 8-3 8-5l-1-9-12-3-5 6C30 37 25 32 22 25l6-5-3-12z"/>',
'contacts':'<circle cx="32" cy="22" r="10"/><path d="M13 53v-7c0-10 38-10 38 0v7z"/>',
'shop':'<path d="M13 23h38l3 31H10z"/><path d="M23 25V16a9 9 0 0 1 18 0v9" fill="none" stroke="white" stroke-width="4"/><path d="M27 33c-7 8 10 7 4 14" fill="none" stroke="#db64b8" stroke-width="3" stroke-linecap="round"/>',
'max':'<path d="M32 9C18 9 9 17 9 30c0 7 3 12 8 16l-2 10 12-5c21 3 30-6 29-22C55 17 46 9 32 9z"/><path d="M21 25v15h6V27c7-8 14-2 10 5-2 3-6 3-8 1v7c13 5 23-9 15-19-6-7-15-5-23 4z" fill="#5578ec"/>',
'casino':'<rect x="11" y="11" width="42" height="42" rx="9"/><g fill="#a26be6">'+''.join(f'<circle cx="{x}" cy="{y}" r="3"/>' for x,y in [(21,21),(43,21),(32,32),(21,43),(43,43)])+'</g>',
}
# Samsung gallery's eight petals and a genuine toothed settings silhouette.
shapes['gallery']=''.join(f'<ellipse cx="32" cy="21" rx="5" ry="12" transform="rotate({i*45} 32 32)"/>' for i in range(8))+'<circle cx="32" cy="32" r="6"/>'
points=[]
for i in range(64):
    radius=23 if i%8 in [1,2,3,4] else 19
    a=i*math.tau/64;points.append(f'{32+radius*math.cos(a):.3f},{32+radius*math.sin(a):.3f}')
shapes['settings']='<polygon points="'+' '.join(points)+'"/><circle cx="32" cy="32" r="9" fill="#7b8496"/>'
for name,shape in shapes.items():
    svg=root/'model_sources/phone/icons'/f'{name}.svg'
    svg.write_text('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><g fill="white">'+shape+'</g></svg>')
    subprocess.run(['rsvg-convert','-w','96','-h','96',str(svg),'-o',str(root/'src/main/resources/assets/vaporworks/textures/gui/phone'/f'{name}.png')],check=True)
svg=root/'model_sources/phone/phone_item.svg'
svg.write_text('''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><defs><linearGradient id="s" x2=".8" y2="1"><stop stop-color="#acd2f2"/><stop offset="1" stop-color="#304a9a"/></linearGradient></defs><rect x="17" y="2" width="30" height="60" rx="6" fill="#a5b9c9"/><rect x="19" y="4" width="26" height="56" rx="4" fill="#14171f"/><rect x="20" y="5" width="24" height="54" rx="3" fill="url(#s)"/><circle cx="32" cy="8" r="1.2" fill="#171b22"/><text x="24" y="22" font-family="sans-serif" font-size="8" fill="white">12:45</text><rect x="23" y="38" width="7" height="7" rx="2" fill="#4ac065"/><rect x="34" y="38" width="7" height="7" rx="2" fill="#5879ef"/><rect x="23" y="48" width="7" height="7" rx="2" fill="#f088a4"/><rect x="34" y="48" width="7" height="7" rx="2" fill="#8b94a3"/><path d="M28 57h8" stroke="white" stroke-width=".7" stroke-linecap="round"/></svg>''')
subprocess.run(['rsvg-convert','-w','128','-h','128',str(svg),'-o',str(root/'src/main/resources/assets/vaporworks/textures/item/phone_icon.png')],check=True)
