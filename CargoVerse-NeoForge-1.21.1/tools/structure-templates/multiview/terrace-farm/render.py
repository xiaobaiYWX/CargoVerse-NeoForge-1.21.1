"""Presentation only: VBS integrated terrace farm; never changes NBT."""
import argparse, importlib, io, json, math, sys
from functools import lru_cache
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageEnhance

sys.path.insert(0,str(Path(__file__).resolve().parents[2]))
base=importlib.import_module('render-reference-models')
reader=importlib.import_module('analyze-reference-nbt')
FONT='C:/Windows/Fonts/msyh.ttc'

class Textures(base.Models):
    @lru_cache(None)
    def bitmap(self,ref):
        if ':' not in ref:ref='minecraft:'+ref
        ns,key=ref.split(':',1)
        im=Image.open(io.BytesIO(self.jar.read(f'assets/{ns}/textures/{key}.png'))).convert('RGBA')
        return im.crop((0,0,im.width,im.width))
    def resolve(self,ref,textures):
        while ref.startswith('#'):ref=textures[ref[1:]]
        return ref
    @lru_cache(None)
    def mesh(self,name,properties):
        if name == 'minecraft:water':
            return self.mesh('minecraft:blue_stained_glass', tuple())
        props=dict(properties)
        if name == 'minecraft:lantern' and not props:
            props = {'hanging':'false', 'waterlogged':'false'}
        if name == 'minecraft:chain' and not props:
            props = {'axis':'y', 'waterlogged':'false'}
        data=self.resource('assets/minecraft/blockstates/'+name.split(':')[1]+'.json');selected=[]
        for cond,variant in data.get('variants',{}).items():
            if self.match(dict(v.split('=') for v in cond.split(',') if v),props):selected.append(variant[0] if isinstance(variant,list) else variant);break
        for part in data.get('multipart',[]):
            if self.match(part.get('when',{}),props):selected.append(part['apply'][0] if isinstance(part['apply'],list) else part['apply'])
        polys=[];opaque=False
        for variant in selected:
            m=self.model(variant['model']);textures=m.get('textures',{});elems=m.get('elements',[])
            if len(elems)==1 and elems[0].get('from')==[0,0,0] and elems[0].get('to')==[16,16,16] and 'glass' not in name:opaque=True
            for e in elems:
                lo=e['from'];hi=e['to']
                for face,spec in e.get('faces',{}).items():
                    norm=base.NORMAL[face];verts=[tuple(lo[i]+p[i]*(hi[i]-lo[i]) for i in range(3)) for p in base.FACES[face]]
                    er=e.get('rotation')
                    if er:
                        verts=[base.rotate(v,er['axis'],er['angle'],er['origin'],er.get('rescale',False)) for v in verts];norm=base.rotate(norm,er['axis'],er['angle'])
                    for axis in ['x','y']:
                        if variant.get(axis):
                            verts=[base.rotate(v,axis,variant[axis],(8,8,8)) for v in verts];norm=base.rotate(norm,axis,variant[axis])
                    ref=self.resolve(spec['texture'],textures)
                    uv=spec.get('uv')
                    if uv is None:
                        if face in ['north','south']:uv=[lo[0],16-hi[1],hi[0],16-lo[1]]
                        elif face in ['east','west']:uv=[lo[2],16-hi[1],hi[2],16-lo[1]]
                        else:uv=[lo[0],lo[2],hi[0],hi[2]]
                    # Side model faces are listed bottom-first; rotate to bitmap TL,TR,BR,BL.
                    order=[3,2,1,0] if face not in ['up','down'] else [0,1,2,3]
                    verts=np.array([verts[i] for i in order],float)/16
                    polys.append((verts,np.array(norm),ref,tuple(uv),spec.get('rotation',0)))
        if not polys:raise ValueError('Unsupported model '+name)
        return polys,opaque
    @lru_cache(4096)
    def shaded(self,ref,uv,rotation,light):
        tex=self.bitmap(ref);scale=tex.width/16
        u1,v1,u2,v2=uv
        tex=tex.crop(tuple(round(n*scale) for n in (min(u1,u2),min(v1,v2),max(u1,u2),max(v1,v2))))
        if u1>u2:tex=tex.transpose(Image.Transpose.FLIP_LEFT_RIGHT)
        if v1>v2:tex=tex.transpose(Image.Transpose.FLIP_TOP_BOTTOM)
        if tex.width<1 or tex.height<1:tex=self.bitmap(ref)
        if rotation:tex=tex.rotate(-rotation,expand=True)
        return ImageEnhance.Brightness(tex).enhance(light/100)

def load(file):
    root=reader.read_nbt(file);w,h,d=root['size'];a=np.zeros((h,d,w),np.uint16)
    for b in root['blocks']:
        x,y,z=b['pos'];a[y,z,x]=b['state']
    return a,root['palette']

def view(a,palette,models,out,title,reverse=False):
    h,d,w=a.shape
    span=max(w,d)
    eye=np.array([w/2-span*.8,span*.78,-span*1.35])
    if reverse:eye=np.array([w/2-span*.8,span*.78,d+span*1.35])
    target=np.array([w/2,h*.38,d/2])
    forward=target-eye;forward/=np.linalg.norm(forward);right=np.cross([0,1,0],forward);right/=np.linalg.norm(right);up=np.cross(forward,right)
    basis=np.array([right,up,forward]);light=np.array([-.5,1.,-.45]);light/=np.linalg.norm(light)
    meshes=[([],False) if s['Name']=='minecraft:air' else models.mesh(s['Name'],tuple(sorted(s.get('Properties',{}).items()))) for s in palette]
    full=np.array([m[1] for m in meshes]);polys=[]
    for y,z,x in np.argwhere(a!=0):
        sid=int(a[y,z,x]);offset=np.array([x,y,z]);center=offset+.5
        for verts,normal,ref,uv,rotation in meshes[sid][0]:
            if np.dot(normal,eye-center)<=0:continue
            dx,dy,dz=np.rint(normal).astype(int)
            on_boundary=any(abs(normal[i])>.99 and np.all(np.abs(verts[:,i]-(1 if normal[i]>0 else 0))<.001) for i in range(3))
            if on_boundary and 0<=x+dx<w and 0<=y+dy<h and 0<=z+dz<d:
                neighbor=int(a[y+dy,z+dz,x+dx])
                if neighbor and (full[neighbor] or neighbor==sid and 'glass' in palette[sid]['Name']):continue
            coords=(verts+offset-eye)@basis.T;proj=np.stack((coords[:,0]/coords[:,2],-coords[:,1]/coords[:,2]),axis=1)
            shade=.63+.36*max(0,np.dot(normal,light))
            if y==9 and normal[1]>.99:
                for n in range(2,55):
                    sx=int(x-.5*n);sy=int(y+1+n);sz=int(z-.45*n)
                    if sy>=h or sx<0 or sz<0 or sx>=w or sz>=d:break
                    if full[int(a[sy,sz,sx])]:shade*=.68;break
            if 'lantern' in ref:shade=max(.94,shade)
            polys.append((float(coords[:,2].mean()),proj,ref,uv,rotation,int(shade*100)))
    print(f'{len(polys)} visible textured faces',flush=True)
    allpoints=np.concatenate([p[1] for p in polys]);lo=allpoints.min(axis=0);hi=allpoints.max(axis=0)
    width,height=2400,1500;s=min((width-100)/(hi[0]-lo[0]),(height-170)/(hi[1]-lo[1]));shift=np.array([width/2,90+(height-180)/2])-(hi+lo)/2*s
    image=Image.new('RGBA',(width,height),(224,226,226,255))
    for _,vs,ref,uv,rotation,shade in sorted(polys,key=lambda p:-p[0]):
        ps=vs*s+shift;low=np.floor(ps.min(axis=0)).astype(int);high=np.ceil(ps.max(axis=0)).astype(int)+1;tw,th=(high-low).tolist()
        if tw<1 or th<1:continue
        local=ps-low;tex=models.shaded(ref,uv,rotation,shade)
        # Per-block affine map; perspective distortion within one block is subpixel at this view.
        src=np.array([[0,0],[tex.width,0],[tex.width,tex.height]],float);dest=np.c_[local[:3],np.ones(3)]
        if abs(np.linalg.det(dest))<.0001:continue
        coeff=np.linalg.solve(dest,src)
        patch=tex.transform((tw,th),Image.Transform.AFFINE,tuple(coeff[:,0])+tuple(coeff[:,1]),Image.Resampling.NEAREST)
        mask=Image.new('L',(tw,th));ImageDraw.Draw(mask).polygon([tuple(p) for p in local],fill=255)
        alpha=np.minimum(np.array(mask),np.array(patch.getchannel('A')));patch.putalpha(Image.fromarray(alpha))
        image.alpha_composite(patch,(int(low[0]),int(low[1])))
    draw=ImageDraw.Draw(image);draw.text((34,24),title+(' · 背面' if reverse else ' · 正面'),font=ImageFont.truetype(FONT,29),fill='#30383c')
    draw.text((34,66),f'实际 NBT：{w} × {h} × {d}  |  原版纹理离线预览，非游戏截图',font=ImageFont.truetype(FONT,20),fill='#596167')
    image.convert('RGB').save(out)


def plans(a,palette,levels,out,title):
    h,d,w=a.shape;pw=600;hh=710;s=min(480//w,480//d)
    im=Image.new('RGB',(pw*len(levels),hh),'#f2f1e9');dr=ImageDraw.Draw(im)
    f=ImageFont.truetype(FONT,20);small=ImageFont.truetype(FONT,15)
    for i,y in enumerate(levels):
        ox=i*pw+65;oy=110
        dr.text((i*pw+24,20),title+f' / Y={y}',font=f,fill='#283b42')
        dr.text((i*pw+24,56),'北 / -Z ↑    一小格 = 一个方块',font=small,fill='#56696c')
        for z in range(d):
            for x in range(w):
                sid=int(a[y,z,x]);above=int(a[y+1,z,x]) if y+1<h else 0
                col='#d0d4d0' if sid else '#f2f1e9'
                if sid and not above:col='#dbe4d6'
                if above:col='#86afbe' if 'glass' in palette[above]['Name'] else '#3e5057'
                dr.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s-1,oy+(z+1)*s-1),fill=col)
        for n in range(0,max(w,d),4):
            if n<w:dr.text((ox+n*s,oy-27),str(n),font=small,fill='#52676b')
            if n<d:dr.text((ox-35,oy+n*s),str(n),font=small,fill='#52676b')
        dr.text((i*pw+24,655),'深灰：墙柱与构件   浅绿：地面   蓝：玻璃',font=small,fill='#52676b')
    im.save(out)


def ground_plan(a,palette,report,out):
    h,d,w=a.shape;s=20;ox=90;oy=135
    im=Image.new('RGB',(w*s+180,d*s+290),'#f0f0e9');dr=ImageDraw.Draw(im)
    font=ImageFont.truetype(FONT,25);small=ImageFont.truetype(FONT,18)
    dr.text((35,25),'梯田农林站 · 实际 NBT 平面 / 场坪7、梯田6 / 4 / 2',font=ImageFont.truetype(FONT,28),fill='#253c4b')
    dr.text((35,75),'北 / -Z ↑   一格 = 一方块   深色为地坪上一层的墙柱或构件；彩框为功能分区',font=font,fill='#5b646b')
    for z in range(d):
        for x in range(w):
            # Highest landscape/floor block reveals terraces without roofs.
            column=np.flatnonzero(a[:10,z,x])
            y=int(column[-1]) if len(column) else 0
            sid=int(a[y,z,x]);above=int(a[y+1,z,x]);c='#f0f0e9'
            if sid:c='#cdd5d6'
            if above:c='#42505d' if 'glass' not in palette[above]['Name'] else '#94c9dd'
            if sid and palette[sid]['Name']=='minecraft:white_concrete':c='white'
            if sid and palette[sid]['Name'] in ['minecraft:yellow_terracotta','minecraft:yellow_concrete']:c='#d4b745'
            if sid and palette[sid]['Name']=='minecraft:green_concrete':c='#47673b'
            dr.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s-1,oy+(z+1)*s-1),fill=c)
    for n in range(0,max(w,d),5):
        if n<w:dr.text((ox+n*s,oy-30),str(n),font=small,fill='#566672')
        if n<d:dr.text((ox-45,oy+n*s),str(n),font=small,fill='#566672')
    cols=['#2853a2','#9d741e','#674aa0','#286172','#467d56','#a16447']
    for i,zone in enumerate(report['zones']):
        x1,z1,x2,z2=zone['rect'];r=(ox+x1*s,oy+z1*s,ox+(x2+1)*s,oy+(z2+1)*s)
        dr.rectangle(r,outline=cols[i%len(cols)],width=3)
        dr.text((r[0]+5,r[1]+4),str(i+1),font=font,fill=cols[i%len(cols)],stroke_width=1,stroke_fill='white')
    y=oy+d*s+25
    for row in range((len(report['zones'])+2)//3):
        dr.text((35,y+35*row),'  '.join(f"{i+1} {z['label']}" for i,z in enumerate(report['zones']) if i//3==row),font=small,fill='#334857')
    im.save(out)


def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('report',type=Path);p.add_argument('assets',type=Path);args=p.parse_args()
    args.assets.mkdir(parents=True,exist_ok=True);models=Textures(args.jar)
    report=json.loads(args.report.read_text(encoding='utf-8'))
    a,palette=load(args.world/'station.nbt')
    view(a,palette,models,args.assets/'station_front.png','VBS 梯田农林站')
    ground_plan(a,palette,report[0],args.assets/'station_plan.png')
    plans(a,palette,[2,4,6,7],args.assets/'levels.png','三级梯田与公共场坪')
    print('Saved presentation view and plans. No NBT edits or post-export validation.')


if __name__=='__main__':main()
