"""Texture-based software preview from the experiment's delivered NBT."""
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
        props=dict(properties);data=self.resource('assets/minecraft/blockstates/'+name.split(':')[1]+'.json');selected=[]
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

def view(a,palette,models,out):
    h,d,w=a.shape
    scale=np.array([w/79.,h/48.,d/123.])
    eye=np.array([130.,85.,-205.])*scale;target=np.array([39.,18.,60.])*scale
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
            if y==2 and normal[1]>.99:
                for n in range(2,55):
                    sx=int(x-.5*n);sy=int(y+1+n);sz=int(z-.45*n)
                    if sy>=h or sx<0 or sz<0:break
                    if full[int(a[sy,sz,sx])]:shade*=.68;break
            if 'lantern' in ref:shade=max(.94,shade)
            polys.append((float(coords[:,2].mean()),proj,ref,uv,rotation,int(shade*100)))
    print(f'{len(polys)} visible textured faces',flush=True)
    allpoints=np.concatenate([p[1] for p in polys]);lo=allpoints.min(axis=0);hi=allpoints.max(axis=0)
    width,height=2200,1650;s=min((width-100)/(hi[0]-lo[0]),(height-170)/(hi[1]-lo[1]));shift=np.array([width/2,90+(height-180)/2])-(hi+lo)/2*s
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
    draw=ImageDraw.Draw(image);draw.text((34,24),'飞艇总装坞 · 01 尺度校准版',font=ImageFont.truetype(FONT,29),fill='#30383c')
    draw.text((34,66),f'实际 NBT：{w} × {h} × {d}  |  原版纹理离线预览，非游戏截图',font=ImageFont.truetype(FONT,20),fill='#596167')
    image.convert('RGB').save(out)

def plans(a,palette,out):
    h,d,w=a.shape;s=int(min(550/w,870/d));panelw=660;height=1010
    image=Image.new('RGB',(panelw*2,height),'#f2f1e9');dr=ImageDraw.Draw(image);font=ImageFont.truetype(FONT,19);small=ImageFont.truetype(FONT,14)
    for pane,y in enumerate([2,14]):
        ox=pane*panelw+50;oy=85
        dr.text((ox,15),'地面与下层 · Y=2' if pane==0 else '高架步道与后端夹层 · Y=14',font=font,fill='#253538')
        dr.text((ox,46),'北 / -Z ↑    坐标单位：方块',font=small,fill='#556667')
        for z in range(d):
            for x in range(w):
                sid=int(a[y,z,x]);above=int(a[y+1,z,x]);color='#cbd0cd' if sid else '#f2f1e9'
                if above:color='#8bb4c0' if 'glass' in palette[above]['Name'] else '#45515a'
                if y==14 and sid and a[y+1,z,x]==0:color='#d6e5cf'
                dr.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s-1,oy+(z+1)*s-1),fill=color)
        for x in range(0,w,10):dr.text((ox+x*s,oy-22),str(x),font=small,fill='#556667')
        for z in range(0,d,10):dr.text((ox-28,oy+z*s),str(z),font=small,fill='#556667')
        for x1,z1,x2,z2 in [(49,1,51,13),(12,17,14,29)]:dr.rectangle((ox+x1*s,oy+z1*s,ox+(x2+1)*s,oy+(z2+1)*s),outline='#bc7a32',width=3)
        dr.text((ox,960),'深灰：墙柱／构件  蓝：玻璃  棕框：楼梯',font=small,fill='#556667')
    image.save(out)

def main():
    p=argparse.ArgumentParser();p.add_argument('nbt',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);args=p.parse_args();args.assets.mkdir(parents=True,exist_ok=True)
    a,palette=load(args.nbt);models=Textures(args.jar);view(a,palette,models,args.assets/'exterior.png');plans(a,palette,args.assets/'floor_plans.png');print('Saved textured exterior and floor plans.',flush=True)

if __name__=='__main__':main()
