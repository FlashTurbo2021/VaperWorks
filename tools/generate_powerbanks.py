"""Original powerbanks: integer geometry, 2 texels/model unit, no stretched faces."""
from pathlib import Path
import json
from PIL import Image, ImageDraw
ROOT=Path(__file__).resolve().parents[1]
ASSETS=ROOT/'src/main/resources/assets/vaporworks'
FACES=('north','south','west','east','up','down')

def generate(pro=False):
    name='powerbank_pro' if pro else 'powerbank'
    w,d=(9,4) if pro else (8,2)
    x,z=(16-w)/2,(16-d)/2
    # One closed solid: flush ends, no overlapping panels or projecting caps.
    boxes=[([x,2,z],[x+w,14,z+d])]
    body=(43,49,58) if pro else (207,211,207)
    edge=(71,79,89) if pro else (173,180,177)
    light=(97,202,199) if pro else (75,147,121)
    im=Image.new('RGBA',(64,64),(0,0,0,0));draw=ImageDraw.Draw(im)
    elements=[];u=v=row=0
    for index,(a,b) in enumerate(boxes):
        dx,dy,dz=[b[i]-a[i] for i in range(3)]
        faces={}
        for face in FACES:
            fw,fh=(dx,dy) if face in ('north','south') else (dz,dy) if face in ('east','west') else (dx,dz)
            fw,fh=int(fw*2),int(fh*2)
            if u+fw>64:u=0;v+=row+1;row=0
            assert v+fh<=64
            base=body if index==0 else edge
            draw.rectangle((u,v,u+fw-1,v+fh-1),fill=base)
            # A flush matte shell: no raised-looking rims on any face.
            if face=='north':
                # Small status lights low on the face, with quiet embossing above.
                for led in range(4):draw.point((u+4+led*2,v+fh-5),fill=light)
                logo=tuple(int(body[i]*.8+edge[i]*.2) for i in range(3))
                for px,py in [(8,9),(7,10),(8,10),(7,11),(6,12)]:
                    draw.point((u+px,v+py),fill=logo)
            if face=='east':
                draw.line((u+1,v+4,u+1,v+6),fill=edge)
            if face=='up':
                # Flat dark sockets, without a contrasting raised bezel.
                draw.line((u+3,v+fh//2,u+6,v+fh//2),fill=(20,25,30))
                draw.line((u+fw-6,v+fh//2,u+fw-4,v+fh//2),fill=(20,25,30))
            faces[face]={'uv':[u/4,v/4,(u+fw)/4,(v+fh)/4],'texture':'#atlas'}
            u+=fw+1;row=max(row,fh)
        elements.append({'from':a,'to':b,'faces':faces})
    display={
        'gui':{'rotation':[20,145,0],'scale':[.85]*3},
        'ground':{'translation':[0,3,0],'scale':[.4]*3},
        'fixed':{'rotation':[0,180,0],'scale':[.8]*3},
        'firstperson_righthand':{'rotation':[0,-45,0],'translation':[0,1,0],'scale':[.65]*3},
        'firstperson_lefthand':{'rotation':[0,45,0],'translation':[0,1,0],'scale':[.65]*3},
        'thirdperson_righthand':{'rotation':[0,-90,0],'translation':[0,1,0],'scale':[.5]*3},
        'thirdperson_lefthand':{'rotation':[0,90,0],'translation':[0,1,0],'scale':[.5]*3}}
    model={'credit':'Vaporworks original pixel-consistent powerbank; 2 texels per model unit',
           'textures':{'atlas':f'vaporworks:item/{name}','particle':f'vaporworks:item/{name}'},
           'display':display,'elements':elements}
    (ASSETS/f'models/item/{name}.json').write_text(json.dumps(model,indent=2)+'\n')
    im.save(ASSETS/f'textures/item/{name}.png')
    # Assert density of every UV axis, not just atlas resolution.
    for e in elements:
        dx,dy,dz=[e['to'][i]-e['from'][i] for i in range(3)]
        for face,f in e['faces'].items():
            fw,fh=(dx,dy) if face in ('north','south') else (dz,dy) if face in ('east','west') else (dx,dz)
            uv=f['uv'];assert (uv[2]-uv[0])*4==fw*2 and (uv[3]-uv[1])*4==fh*2
    return model,im

def preview(models):
    # Orthographic asset preview, drawing actual atlas texels on visible faces.
    out=Image.new('RGB',(660,390),(24,29,37));draw=ImageDraw.Draw(out)
    def project(p,cx):
        x,y,z=p;return (cx+(x-8)*15+(z-8)*9,315-y*17-(z-8)*6+(x-8)*3)
    for n,(model,atlas) in enumerate(models):
        cx=170+n*320
        for e in model['elements']:
            x0,y0,z0=e['from'];x1,y1,z1=e['to']
            for face in ('east','north','up'):
                uv=[round(t*4) for t in e['faces'][face]['uv']]
                fw,fh=uv[2]-uv[0],uv[3]-uv[1]
                def point(u,v):
                    if face=='north':return (x1-u/2,y1-v/2,z0)
                    if face=='east':return (x1,y1-v/2,z1-u/2)
                    return (x0+u/2,y1,z0+v/2)
                # Sample each face through an inverse affine projection. Drawing
                # separate texel polygons used inclusive edges and painted over
                # adjacent faces, creating false overlapping wall seams.
                origin=project(point(0,0),cx)
                pu=project(point(1,0),cx);pv=project(point(0,1),cx)
                ax,ay=pu[0]-origin[0],pu[1]-origin[1]
                bx,by=pv[0]-origin[0],pv[1]-origin[1]
                determinant=ax*by-ay*bx
                corners=[project(point(a,b),cx) for a,b in [(0,0),(fw,0),(fw,fh),(0,fh)]]
                import math
                for sy in range(math.floor(min(p[1] for p in corners)),math.ceil(max(p[1] for p in corners))):
                    for sx in range(math.floor(min(p[0] for p in corners)),math.ceil(max(p[0] for p in corners))):
                        rx,ry=sx+.5-origin[0],sy+.5-origin[1]
                        tu=(rx*by-ry*bx)/determinant
                        tv=(ax*ry-ay*rx)/determinant
                        if not (0<=tu<fw and 0<=tv<fh):continue
                        color=atlas.getpixel((uv[0]+int(tu),uv[1]+int(tv)))
                        shade={'north':1,'east':.88,'up':1.04}[face]
                        color=tuple(min(255,int(c*shade)) for c in color[:3])
                        out.putpixel((sx,sy),color)
        draw.text((cx-60,350),'POWERBANK PRO' if n else 'POWERBANK',fill=(216,228,234))
    out.save(ROOT/'build/powerbanks-preview.png')

if __name__=='__main__':
    preview([generate(),generate(True)])
    print('Powerbank assets: 12 faces verified at 2 texels per model unit')
