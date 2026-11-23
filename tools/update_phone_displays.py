"""Keep physical phone screens off, including the display edge faces."""
from pathlib import Path
import json
from PIL import Image
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/vaporworks'
for device in ('big_samsung_phone','xiaomi_17_ultra','oneplus_15','google_pixel_10','aphone_18_pro_max','iphone_18_pro_max'):
 p=root/f'models/item/{device}.json'
 model=json.loads(p.read_text())
 for element in model['elements']:
  if element.get('name') in ('front black glass','large lit display'):
   element.pop('light_emission',None)
   element['shade']=True
   for face in element['faces'].values():face.update(texture='#display',uv=[0,0,16,16])
 p.write_text(json.dumps(model,indent=2)+'\n')
 Image.new('RGBA',(944,1760),(6,8,11,255)).save(root/f'textures/item/{device}_display.png')
