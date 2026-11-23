"""Software preview of the actual generated model elements and UVs (not a game screenshot)."""
import json
import math
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

ASSETS = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/vaporworks'


def rotation(axis, degrees):
    t = math.radians(degrees)
    c, s = math.cos(t), math.sin(t)
    return np.array({'x': [[1, 0, 0], [0, c, -s], [0, s, c]],
                     'y': [[c, 0, s], [0, 1, 0], [-s, 0, c]],
                     'z': [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[axis])


def render(path, width=300, height=460):
    model = json.loads(path.read_text())
    if 'parent' in model:
        return render(ASSETS / 'models' / (model['parent'].split(':')[1] + '.json'), width, height)
    textures = {}
    for key, value in model['textures'].items():
        if not value.startswith('#'):
            textures[key] = np.array(Image.open(ASSETS / 'textures' / (value.split(':')[1] + '.png')).convert('RGBA'))
    canvas = np.full((height, width, 3), (24, 30, 40), dtype=np.uint8)
    depth = np.full((height, width), np.inf)
    camera = rotation('x', -17) @ rotation('y', -32)
    scale = (height-75) / 18
    for element in model['elements']:
        x0, y0, z0 = element['from']; x1, y1, z1 = element['to']
        faces = {'north': [[x0,y1,z0], [x1,y1,z0], [x1,y0,z0], [x0,y0,z0]],
                 'south': [[x1,y1,z1], [x0,y1,z1], [x0,y0,z1], [x1,y0,z1]],
                 'east': [[x1,y1,z0], [x1,y1,z1], [x1,y0,z1], [x1,y0,z0]],
                 'west': [[x0,y1,z1], [x0,y1,z0], [x0,y0,z0], [x0,y0,z1]],
                 'up': [[x0,y1,z1], [x1,y1,z1], [x1,y1,z0], [x0,y1,z0]],
                 'down': [[x0,y0,z0], [x1,y0,z0], [x1,y0,z1], [x0,y0,z1]]}
        for direction, face in element['faces'].items():
            key = face['texture'].lstrip('#')
            while key not in textures:
                key = model['textures'][key].lstrip('#')
            texture = textures[key]
            points = np.array(faces[direction], dtype=float)
            if 'rotation' in element:
                r = element['rotation']; origin = np.array(r['origin'])
                points = (points-origin) @ rotation(r['axis'], r['angle']).T + origin
            normal = np.cross(points[1]-points[0], points[2]-points[0])
            if np.linalg.norm(normal) == 0:
                continue
            normal /= np.linalg.norm(normal)
            lighting = .65 + .35 * abs(np.dot(normal, [-.4, .65, -.65]))
            points = (points - [8, 8, 8]) @ camera.T
            points[:,0] = points[:,0]*scale + width/2
            points[:,1] = -points[:,1]*scale + height/2
            u0, v0, u1, v1 = face['uv']
            uvs = np.array([[u0,v0], [u1,v0], [u1,v1], [u0,v1]]) / 16
            if face.get('rotation'):
                uvs = np.roll(uvs, face['rotation']//90, axis=0)
            for indices in ([0,1,2], [0,2,3]):
                a, b, c = points[indices]; uv = uvs[indices]
                xmin = max(0, int(min(a[0],b[0],c[0]))); xmax = min(width-1, int(max(a[0],b[0],c[0]))+1)
                ymin = max(0, int(min(a[1],b[1],c[1]))); ymax = min(height-1, int(max(a[1],b[1],c[1]))+1)
                if xmax < xmin or ymax < ymin:
                    continue
                yy, xx = np.mgrid[ymin:ymax+1, xmin:xmax+1]; xx=xx+.5; yy=yy+.5
                den = (b[1]-c[1])*(a[0]-c[0]) + (c[0]-b[0])*(a[1]-c[1])
                if abs(den) < 1e-8:
                    continue
                wa = ((b[1]-c[1])*(xx-c[0])+(c[0]-b[0])*(yy-c[1])) / den
                wb = ((c[1]-a[1])*(xx-c[0])+(a[0]-c[0])*(yy-c[1])) / den; wc = 1-wa-wb
                zz = wa*a[2]+wb*b[2]+wc*c[2]
                region = depth[ymin:ymax+1, xmin:xmax+1]
                mask = (wa>=0)&(wb>=0)&(wc>=0)&(zz<region)
                u = wa*uv[0,0]+wb*uv[1,0]+wc*uv[2,0]; v = wa*uv[0,1]+wb*uv[1,1]+wc*uv[2,1]
                tx = np.clip((u*texture.shape[1]).astype(int), 0, texture.shape[1]-1)
                ty = np.clip((v*texture.shape[0]).astype(int), 0, texture.shape[0]-1)
                mask &= texture[ty,tx,3] >= 128
                rgb = np.clip(texture[ty,tx,:3]*lighting, 0, 255).astype(np.uint8)
                canvas[ymin:ymax+1, xmin:xmax+1][mask] = rgb[mask]; region[mask] = zz[mask]
    return Image.fromarray(canvas)


if __name__ == '__main__':
    output = ASSETS.parents[4] / 'build/previews/kalik.png'
    output.parent.mkdir(parents=True, exist_ok=True)
    sheet = Image.new('RGB', (1200, 530), (24, 30, 40))
    draw = ImageDraw.Draw(sheet)
    font = ImageFont.truetype('/usr/share/fonts/TTF/DejaVuSans.ttf', 18)
    entries = [('block/classic_hookah_filled_lit', 'Classic'), ('block/modern_hookah_filled_lit', 'Modern'),
               ('block/royal_hookah_filled_lit', 'Royal'), ('item/hookah_hose', 'Mouthpiece')]
    for i, (model, title) in enumerate(entries):
        sheet.paste(render(ASSETS / 'models' / (model+'.json')), (i*300, 25))
        draw.text((i*300+150, 500), title, anchor='mm', font=font, fill='#d9e1eb')
    sheet.save(output)
    print(output)
