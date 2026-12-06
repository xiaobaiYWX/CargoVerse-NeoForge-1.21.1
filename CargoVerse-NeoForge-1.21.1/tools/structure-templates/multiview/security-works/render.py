"""Vanilla textured views read directly from delivered security-workshop NBT."""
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

def view(a,palette,models,out,title,reverse=False):
    h,d,w=a.shape
    span=max(w,d)
    eye=np.array([w/2+span*1.45,span*1.35,-span*1.8])
    if reverse:eye=np.array([w/2-span*1.45,span*1.35,d+span*1.8])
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
            if y==4 and normal[1]>.99:
                for n in range(2,55):
                    sx=int(x-.5*n);sy=int(y+1+n);sz=int(z-.45*n)
                    if sy>=h or sx<0 or sz<0 or sx>=w or sz>=d:break
                    if full[int(a[sy,sz,sx])]:shade*=.68;break
            if 'lantern' in ref:shade=max(.94,shade)
            polys.append((float(coords[:,2].mean()),proj,ref,uv,rotation,int(shade*100)))
    print(f'{len(polys)} visible textured faces',flush=True)
    allpoints=np.concatenate([p[1] for p in polys]);lo=allpoints.min(axis=0);hi=allpoints.max(axis=0)
    width,height=1500,1200;s=min((width-100)/(hi[0]-lo[0]),(height-170)/(hi[1]-lo[1]));shift=np.array([width/2,90+(height-180)/2])-(hi+lo)/2*s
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


def assembly_plan(out):
    im=Image.new('RGB',(1440,1140),'#eeeee8');dr=ImageDraw.Draw(im);f=ImageFont.truetype(FONT,23);small=ImageFont.truetype(FONT,17)
    dr.text((40,25),'安防设施集成厂 · 拼接关系建议',font=ImageFont.truetype(FONT,32),fill='#24363e')
    dr.text((40,75),'以模板包围盒标示模块；地坪统一 Y=4；道路由现场连接。非整站 NBT。',font=f,fill='#52646b')
    s=11;ox=130;oy=150
    # Suggestions use the rotated bounding-box minimum as each placement origin.
    rows=[('01 展示墙 / 营业屋',0,8,32,24,180,'#a8c1c8'),('02 工事装配场',72,2,32,30,180,'#c7b883'),
          ('03 巡逻艇检修泊位',0,38,25,32,0,'#9ab5be'),('04 污染材料返运间',75,38,29,27,0,'#b9bbb4'),
          ('共用收发平台',35,38,32,32,0,'#c5cfb6')]
    dr.rectangle((ox,oy+33*s,ox+104*s,oy+37*s),fill='#d3bd86')
    dr.rectangle((ox+68*s,oy+33*s,ox+72*s,oy+76*s),fill='#d3bd86')
    dr.rectangle((ox+60*s,oy+71*s,ox+72*s,oy+75*s),fill='#d3bd86')
    for label,x,z,w,d,rot,col in rows:
        r=(ox+x*s,oy+z*s,ox+(x+w)*s,oy+(z+d)*s);dr.rectangle(r,fill=col,outline='#465e65',width=3)
        dr.text((r[0]+10,r[1]+12),label,font=small,fill='#20343c')
        dr.text((r[0]+10,r[1]+42),f'{w} × {d} / 旋转 {rot}°',font=small,fill='#354b53')
        dr.text((r[0]+10,r[1]+69),f'建议最小角 ({x}, {z})',font=small,fill='#354b53')
    # Operational 25x25 clear square within the pad.
    dr.rectangle((ox+36*s,oy+40*s,ox+61*s,oy+65*s),outline='#527953',width=3)
    dr.text((ox+45*s,oy+50*s),'H',font=ImageFont.truetype(FONT,55),fill='white')
    dr.text((40,1040),'浅棕：建议公共通路；平台后接口经东侧绕行。入口与转角根据现场修整。',font=f,fill='#52646b')
    dr.text((40,1080),'位置以旋转后包围盒最小角计；不是结构方块直接旋转时的自动定位坐标。',font=small,fill='#52646b')
    im.save(out)


def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('report',type=Path);p.add_argument('assets',type=Path);args=p.parse_args()
    args.assets.mkdir(parents=True,exist_ok=True);models=Textures(args.jar)
    report=json.loads(args.report.read_text(encoding='utf-8'));fronts=[]
    for item in report:
        key=Path(item['file']).stem;a,palette=load(args.world/item['file'])
        for reverse,label in [(False,'front'),(True,'rear')]:view(a,palette,models,args.assets/(key+'_'+label+'.png'),item['name'],reverse)
        plans(a,palette,item['levels'],args.assets/(key+'_plan.png'),item['name'])
        fronts.append(Image.open(args.assets/(key+'_front.png')).convert('RGB'))
    overview=Image.new('RGB',(1800,1060),'#e0e2e2');dr=ImageDraw.Draw(overview)
    dr.text((30,18),'安防设施集成厂 · 实际 NBT 模块总览',font=ImageFont.truetype(FONT,31),fill='#273b41')
    for i,im in enumerate(fronts):
        im.thumbnail((600,480));overview.paste(im,((i%3)*600,75+(i//3)*490))
    overview.save(args.assets/'overview.png');assembly_plan(args.assets/'assembly_plan.png')
    print('Saved five module front/rear views, floor plans, overview and assembly diagram.')

if __name__=='__main__':main()
