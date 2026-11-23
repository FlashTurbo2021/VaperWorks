"""Generate the boombox on a shared half-unit / one-texel grid.

Run from the project root. Every face uses two texels per model unit;
texture density is independent of the size or orientation of a cuboid.
"""
from pathlib import Path
import json, math, struct, zlib

root = Path('src/main/resources/assets/vaporworks')
GRID = .5
DENSITY = 2
TILE = 32
SIZE = TILE * 4
colors = ['272c31','15191e','3a4047','0a0e13','6d747c','a4adb3',
          '182c3b','66b5d2','e1e6e9','a95050','454c54','232a33',
          '8d959e','10151c','7996a8','485b68']
# Restrained, deterministic pixel shading; no noise or smooth gradients.
def texel(x, y):
    color = (y // TILE) * 4 + x // TILE
    rgb = bytes.fromhex(colors[color])
    shade = 0
    return bytes(min(255, v + shade) for v in rgb) + b'\xff'
raw = b''.join(b'\0' + b''.join(texel(x, y) for x in range(SIZE))
               for y in range(SIZE))
def chunk(t, d):
    return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t+d)&0xffffffff)
(root/'textures/item/boombox.png').write_bytes(
    b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB',SIZE,SIZE,8,6,0,0,0))
    + chunk(b'IDAT',zlib.compress(raw)) + chunk(b'IEND',b''))
elements = []
voxels = {}
def snap(v):
    return round(v / GRID) * GRID

def box(a, b, color):
    a, b = [round(v / GRID) for v in a], [round(v / GRID) for v in b]
    assert all(b[i] > a[i] for i in range(3)), (a, b)
    for x in range(a[0], b[0]):
        for y in range(a[1], b[1]):
            for z in range(a[2], b[2]):
                voxels[x,y,z] = color

def surface_mesh():
    # Union overlapping parts before exporting: internal and coplanar faces
    # cannot flicker, including where the lid and silver panel meet the case.
    directions = [('north',2,-1,(0,1)),('south',2,1,(0,1)),
                  ('east',0,1,(2,1)),('west',0,-1,(2,1)),
                  ('up',1,1,(0,2)),('down',1,-1,(0,2))]
    planes = {}
    for pos, color in voxels.items():
        for face, axis, sign, axes in directions:
            neighbor = list(pos); neighbor[axis] += sign
            if tuple(neighbor) in voxels:
                continue
            plane = pos[axis] + (sign > 0)
            key = (face,axis,sign,axes,plane,color)
            planes.setdefault(key,set()).add((pos[axes[0]],pos[axes[1]]))
    emitted = set()
    for (face,axis,sign,axes,plane,color), cells in sorted(planes.items()):
        while cells:
            u,v = min(cells)
            width = 1
            while (u+width,v) in cells: width += 1
            height = 1
            while all((q,v+height) in cells for q in range(u,u+width)): height += 1
            for q in range(u,u+width):
                for r in range(v,v+height):
                    cells.remove((q,r))
                    key = (axis,plane,q,r)
                    assert key not in emitted, 'Overlapping surface'
                    emitted.add(key)
            low = [0,0,0]; high = [0,0,0]
            low[axis] = plane-1 if sign>0 else plane
            high[axis] = low[axis]+1
            low[axes[0]],high[axes[0]] = u,u+width
            low[axes[1]],high[axes[1]] = v,v+height
            a,b = [n*GRID for n in low],[n*GRID for n in high]
            x,y = (color%4)*4,(color//4)*4
            uv = [x+u/8,y+v/8,x+(u+width)/8,y+(v+height)/8]
            elements.append({'from':a,'to':b,'faces':{face:{'texture':'#body','uv':uv}}})
    print(len(emitted),'unique exposed pixel faces; no overlapping surfaces')

def circle(cx, cy, radius, z, color):
    # Pixel rows share the same grid as the case and controls.
    for row in range(round(2*radius/GRID)):
        y = cy-radius+row*GRID
        half = math.floor(math.sqrt(max(0,radius*radius-(y+GRID/2-cy)**2))/GRID)*GRID
        if half:
            box([cx-half,y,z],[cx+half,y+GRID,z+GRID],color)

# Low, wide body: stepped corners in one shared grid, no stacked speaker pods.
for row in range(16):
    y = 1.5 + row*GRID
    inset = [2,1,.5,0,0,0,0,0,0,0,0,0,0,.5,1,2][row]
    box([.5+inset,y,4.5],[15.5-inset,y+GRID,10],0)
# A darker lower bumper follows the silhouette without floating feet.
box([2.5,1.5,5],[13.5,2,9.5],1)

# Speaker openings are cut INTO the shell. The fine grille is a flat pixel
# pattern at the rear of the opening, not protruding horizontal geometry.
for cx in [4,12]:
    cy = 5.5
    for ix in range(round((cx-3)*2),round((cx+3)*2)):
        for iy in range(5,17):
            dx,dy = (ix+.5)*GRID-cx,(iy+.5)*GRID-cy
            distance = math.hypot(dx,dy)
            if distance > 3: continue
            box([ix*GRID,iy*GRID,4.5],[(ix+1)*GRID,(iy+1)*GRID,5],2)
            if distance < 2.5:
                for iz in [9,10]: voxels.pop((ix,iy,iz),None)
                # Subdued mesh dots; same texel density as case and buttons.
                col = 1 if (ix+iy)%2 else 3
                if distance < 1: col = 11
                elif distance > 2: col = 1
                box([ix*GRID,iy*GRID,5.5],[(ix+1)*GRID,(iy+1)*GRID,6],col)

# Compact silver island; all margins and bezel edges are a full pixel wide.
box([6.5,5,4],[9.5,8.5,5],5)
box([6.5,7,4],[9.5,8.5,4.5],6)
box([7,7.5,4],[9,8,4.5],7)
# Transport keys are flush coloured inlays in a shared dark surround.
box([6.5,5.5,4],[9.5,6.5,4.5],1)
for x in [6.5,7.5,8.5]:
    box([x,6,4],[x+GRID,6.5,4.5],12)
# A modest CD door replaces the hanging cassette-like box.
box([6.5,2.5,4.5],[9.5,5,5],11)
box([7,3,4.5],[9,4.5,5],2)
box([7.5,4,4.5],[8.5,4.5,5],4)

# Recessed top CD lid, low handle and small controls.
box([5,9,6],[11,9.5,9.5],1)
box([5.5,9,6.5],[10.5,9.5,9],11)
for x in [3.5,12]:
    box([x,9,8],[x+GRID,10.5,9],1)
box([3.5,10.5,8],[12.5,11,9],2)
box([2.5,9,6.5],[3.5,9.5,7.5],1)
box([2.5,9.5,6.5],[3.5,10,7],9)
box([12.5,9,6.5],[13.5,10,7.5],4)
surface_mesh()
model={'textures':{'body':'vaporworks:item/boombox','particle':'vaporworks:item/boombox'},'elements':elements,'display':{
 'gui':{'rotation':[20,205,0],'translation':[0,0,0],'scale':[.9,.9,.9]},
 'ground':{'translation':[0,2,0],'scale':[.6,.6,.6]},
 'fixed':{'rotation':[0,0,0],'scale':[1,1,1]},
 'thirdperson_righthand':{'rotation':[0,0,0],'translation':[0,-3,1],'scale':[.75,.75,.75]},
 'thirdperson_lefthand':{'rotation':[0,0,0],'translation':[0,-3,1],'scale':[.75,.75,.75]},
 'firstperson_righthand':{'rotation':[0,175,0],'translation':[0,-1,0],'scale':[.8,.8,.8]},
 'firstperson_lefthand':{'rotation':[0,185,0],'translation':[0,-1,0],'scale':[.8,.8,.8]}}}
(root/'models/item/boombox.json').write_text(json.dumps(model,separators=(',',':')))
(root/'items/boombox.json').write_text(json.dumps({'model':{'type':'minecraft:model','model':'vaporworks:item/boombox'}}))
for lang,name in [('ru_ru','Бумбокс'),('en_us','Boombox')]:
 p=root/f'lang/{lang}.json';j=json.loads(p.read_text());j['item.vaporworks.boombox']=name;p.write_text(json.dumps(j,ensure_ascii=False,indent=2)+'\n')
print(len(elements),'model elements')
