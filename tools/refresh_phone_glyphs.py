from pathlib import Path
import subprocess,json
root=Path(__file__).resolve().parents[1];source=root/'model_sources/phone/icons';dest=root/'src/main/resources/assets/vaporworks/textures/gui/phone'
shapes={
 'more':'<circle cx="32" cy="14" r="3.2"/><circle cx="32" cy="32" r="3.2"/><circle cx="32" cy="50" r="3.2"/>',
 'avatar_bg':'<circle cx="32" cy="32" r="31"/>',
 'avatar_group':'<circle cx="25" cy="23" r="7"/><path d="M11 48v-5c0-14 28-14 28 0v5z"/><circle cx="43" cy="25" r="5"/><path d="M41 36c9-1 13 4 13 10v2H43v-5c0-3-1-5-2-7z"/>',
 'avatar_channel':'<path d="M12 25h12l27-12v36L24 37H12z"/><path d="m19 38 5 16h9l-5-14z"/>',
 'avatar_support':'<path d="M32 8 51 16v16c0 14-19 24-19 24S13 46 13 32V16z"/><path d="m23 32 6 6 13-14" fill="none" stroke="#5468b0" stroke-width="5" stroke-linecap="round" stroke-linejoin="round"/>',
 'tetris':''.join(f'<rect x="{x}" y="{y}" width="11" height="11" rx="2" fill="{c}"/>' for x,y,c in [(13,13,'#ffda68'),(26,13,'#ffda68'),(13,26,'#ffda68'),(26,26,'#ffda68'),(39,26,'#6de4f5'),(39,39,'#6de4f5'),(26,39,'#6de4f5'),(13,39,'#c4a7ff')]),
 'blockblast':''.join(f'<rect x="{x}" y="{y}" width="12" height="12" rx="3" fill="{c}"/>' for x,y,c in [(11,11,'#8eeaff'),(25,11,'#8eeaff'),(39,11,'#ffe39a'),(11,25,'#8eeaff'),(25,25,'#b9a4ff'),(39,25,'#ffe39a'),(11,39,'#ffb4d1'),(25,39,'#b9a4ff'),(39,39,'#b9a4ff')]),
 'snake':'<path d="M14 45h27c14 0 14-18 0-18H24c-13 0-13-16 0-16h23" fill="none" stroke="white" stroke-width="10" stroke-linecap="round"/><circle cx="47" cy="11" r="7"/><circle cx="49" cy="9" r="1.7" fill="#245744"/><circle cx="14" cy="29" r="4" fill="#ffb4a9"/>',
 'mines':'<g fill="none" stroke="white" stroke-width="4" stroke-linecap="round"><path d="M32 8v7m0 34v7M8 32h7m34 0h7M15 15l5 5m24 24 5 5m0-34-5 5M20 44l-5 5"/></g><circle cx="32" cy="32" r="16"/><circle cx="27" cy="27" r="4" fill="#ef9a39"/>'}
shapes.update({
 'contacts':'<circle cx="32" cy="22" r="10"/><path d="M13 52v-6c0-15 38-15 38 0v6z"/>',
 'max':'<path d="M10 14h33a10 10 0 0 1 10 10v16a10 10 0 0 1-10 10H24l-12 7V45a10 10 0 0 1-5-9V24a10 10 0 0 1 3-10z"/><path d="M19 25h23M19 33h17" fill="none" stroke="#5074ef" stroke-width="4" stroke-linecap="round"/>',
 'shop':'<rect x="12" y="22" width="40" height="34" rx="6"/><path d="M23 23v-7a9 9 0 0 1 18 0v7" fill="none" stroke="white" stroke-width="4"/><path d="m23 36 7 7 12-12" fill="none" stroke="#d957b9" stroke-width="4" stroke-linecap="round" stroke-linejoin="round"/>',
 'discs':'<circle cx="32" cy="32" r="24"/><circle cx="32" cy="32" r="8" fill="#379aab"/><path d="M15 30a17 17 0 0 1 15-15M34 49a17 17 0 0 0 15-15" fill="none" stroke="#379aab" stroke-width="3" stroke-linecap="round"/>',
 'telegram':'<path d="M7 29 54 11c3-1 4 0 3 4L48 53c-1 3-3 3-5 1L30 44l-7 8 1-15 23-18-28 14z"/>',
 'vpn':'<path d="M32 7 52 15v17c0 14-20 25-20 25S12 46 12 32V15z"/><rect x="24" y="29" width="16" height="15" rx="3" fill="#38aa98"/><path d="M27 29v-5a5 5 0 0 1 10 0v5" fill="none" stroke="#38aa98" stroke-width="3"/>',
 'navigator':'<path d="M32 7a19 19 0 0 0-19 19c0 14 19 32 19 32s19-18 19-32A19 19 0 0 0 32 7z"/><circle cx="32" cy="26" r="8" fill="#4c8aee"/>',
 'casino':'<rect x="10" y="10" width="44" height="44" rx="11"/><g fill="#a571e7"><circle cx="22" cy="22" r="4"/><circle cx="42" cy="22" r="4"/><circle cx="32" cy="32" r="4"/><circle cx="22" cy="42" r="4"/><circle cx="42" cy="42" r="4"/></g>'
})
for name,shape in shapes.items():
 svg='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><g fill="white">'+shape+'</g></svg>';p=source/(name+'.svg');p.write_text(svg)
 target=dest/(name+'.png');subprocess.run(['rsvg-convert','-w','256','-h','256',str(p),'-o',str(target)],check=True);target.with_suffix('.png.mcmeta').write_text(json.dumps({'texture':{'blur':True,'clamp':True}}))
