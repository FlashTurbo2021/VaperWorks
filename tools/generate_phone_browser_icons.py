from pathlib import Path
import subprocess,json
base=Path(__file__).resolve().parents[1]
glyphs={
'browser': '<circle cx="128" cy="128" r="88" fill="#fff"/><path d="M128 40a88 88 0 0 1 76 44h-76l-38 66-38-66a88 88 0 0 1 76-44" fill="#ea4335"/><path d="M204 84a88 88 0 0 1-76 132l38-66-38-66" fill="#fbbc05"/><path d="M128 216a88 88 0 0 1-76-132l38 66h76" fill="#34a853"/><circle cx="128" cy="128" r="42" fill="white"/><circle cx="128" cy="128" r="34" fill="#4285f4"/>',
'youtube':'<rect x="45" y="72" width="166" height="112" rx="32" fill="#ff0033"/><path d="m111 102 47 26-47 26Z" fill="white"/>',
'tiktok':'<path d="M144 60v96a34 34 0 1 1-28-34" fill="none" stroke="#25f4ee" stroke-width="22" transform="translate(-5 3)"/><path d="M145 61c0 27 18 43 46 44" fill="none" stroke="#fe2c55" stroke-width="22" transform="translate(4 0)"/><path d="M144 60v96a34 34 0 1 1-28-34M145 61c0 27 18 43 46 44" fill="none" stroke="white" stroke-width="16"/>',
'neftgames': (base/'model_sources/phone/icons/neftgames-official.svg').read_text()}
for app,glyph in glyphs.items():
 for pack in ['oneui','hyper','oxygen','pixel','ios']:
  tile='<circle cx="128" cy="128" r="126" fill="BG"/>' if pack=='pixel' else '<rect x="2" y="2" width="252" height="252" rx="64" fill="BG"/>'
  bg={'browser':'#f5f6fa','youtube':'#fff','tiktok':'#111116','neftgames':'#22252d'}[app]
  glyph=glyphs[app]
  if app=='neftgames': glyph='<g transform="translate(28 28) scale(.2)">'+glyph+'</g>'
  svg='<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256">'+tile.replace('BG',bg)+glyph+'</svg>'
  src=base/f'model_sources/phone/packs/{pack}/{app}.svg';src.write_text(svg)
  dest=base/f'src/main/resources/assets/vaporworks/textures/gui/phone/packs/{pack}/{app}.png'
  subprocess.run(['rsvg-convert','-w','256','-h','256',str(src),'-o',str(dest)],check=True)
  dest.with_suffix('.png.mcmeta').write_text(json.dumps({'texture':{'blur':True,'clamp':True}}))

# Splash screens contain the brand mark alone, without a launcher tile.
for app in ('youtube','tiktok','neftgames'):
 glyph=glyphs[app]
 if app=='neftgames': glyph='<g transform="translate(28 28) scale(.2)">'+glyph+'</g>'
 src=base/f'model_sources/phone/icons/{app}_splash.svg'
 src.write_text('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 256 256">'+glyph+'</svg>')
 dest=base/f'src/main/resources/assets/vaporworks/textures/gui/phone/{app}_splash.png'
 subprocess.run(['rsvg-convert','-w','256','-h','256',str(src),'-o',str(dest)],check=True)
 dest.with_suffix('.png.mcmeta').write_text(json.dumps({'texture':{'blur':True,'clamp':True}}))
