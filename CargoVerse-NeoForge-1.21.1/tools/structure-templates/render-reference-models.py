"""Offline reference study: vanilla Java model elements with texture-average colors.
No game execution, external downloads, or changes to source templates.
"""
import argparse, importlib, io, json, math, zipfile
from functools import lru_cache
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

nbt=importlib.import_module('analyze-reference-nbt')
FACES={
 'north':[(0,0,0),(1,0,0),(1,1,0),(0,1,0)],
 'south':[(1,0,1),(0,0,1),(0,1,1),(1,1,1)],
 'east':[(1,0,0),(1,0,1),(1,1,1),(1,1,0)],
 'west':[(0,0,1),(0,0,0),(0,1,0),(0,1,1)],
 'up':[(0,1,0),(1,1,0),(1,1,1),(0,1,1)],
 'down':[(0,0,1),(1,0,1),(1,0,0),(0,0,0)]}
NORMAL={'north':(0,0,-1),'south':(0,0,1),'east':(1,0,0),'west':(-1,0,0),'up':(0,1,0),'down':(0,-1,0)}

def rotate(v,axis,degrees,origin=(0,0,0),rescale=False):
    q=[v[i]-origin[i] for i in range(3)];a=math.radians(degrees);c,s=math.cos(a),math.sin(a)
    i,j={'y':(0,2),'x':(1,2),'z':(0,1)}[axis];q[i],q[j]=q[i]*c-q[j]*s,q[i]*s+q[j]*c
    if rescale and abs(c)>0.001:q[i]/=c;q[j]/=c
    return tuple(q[i]+origin[i] for i in range(3))

class Models:
    def __init__(self,jar):self.jar=zipfile.ZipFile(jar);self.missing=set()
    @lru_cache(None)
    def resource(self,key):
        try:return json.loads(self.jar.read(key))
        except KeyError:return {}
    @lru_cache(None)
    def model(self,name):
        if ':' not in name:name='minecraft:'+name
        ns,key=name.split(':',1); own=self.resource(f'assets/{ns}/models/{key}.json')
        inherited=self.model(own['parent']) if own.get('parent') and not own['parent'].startswith('builtin/') else {}
        return {**inherited,**own,'textures':{**inherited.get('textures',{}),**own.get('textures',{})}}
    def match(self,condition,props):
        if 'OR' in condition:return any(self.match(c,props) for c in condition['OR'])
        if 'AND' in condition:return all(self.match(c,props) for c in condition['AND'])
        return all(str(props.get(k,'')) in str(v).split('|') for k,v in condition.items())
    @lru_cache(None)
    def texture(self,name):
        if ':' not in name:name='minecraft:'+name
        ns,key=name.split(':',1)
        try:
            im=Image.open(io.BytesIO(self.jar.read(f'assets/{ns}/textures/{key}.png'))).convert('RGBA');im=im.crop((0,0,im.width,min(im.width,im.height)))
            pixels=[p for p in im.getdata() if p[3]>40]
            return tuple(int(sum(p[c] for p in pixels)/len(pixels)) for c in range(3)) if pixels else (150,165,166)
        except KeyError:return (146,143,128)
    def color(self,ref,textures):
        for _ in range(15):
            if not ref.startswith('#'):break
            ref=textures.get(ref[1:],'minecraft:block/stone')
        return self.texture(ref)
    @lru_cache(None)
    def geometry(self,name,properties):
        props=dict(properties);key=name.split(':',1)[1];data=self.resource(f'assets/minecraft/blockstates/{key}.json');selected=[]
        for condition,variant in data.get('variants',{}).items():
            required=dict(s.split('=') for s in condition.split(',') if s)
            if self.match(required,props):selected.append(variant[0] if isinstance(variant,list) else variant);break
        for part in data.get('multipart',[]):
            if self.match(part.get('when',{}),props):
                selected.append(part['apply'][0] if isinstance(part['apply'],list) else part['apply'])
        polys=[]
        for variant in selected:
            model=self.model(variant['model']);textures=model.get('textures',{})
            for e in model.get('elements',[]):
                lo=e['from'];hi=e['to']
                for face,spec in e.get('faces',{}).items():
                    normal=NORMAL[face];verts=[tuple(lo[i]+p[i]*(hi[i]-lo[i]) for i in range(3)) for p in FACES[face]]
                    er=e.get('rotation')
                    if er:
                        verts=[rotate(v,er['axis'],er['angle'],er['origin'],er.get('rescale',False)) for v in verts];normal=rotate(normal,er['axis'],er['angle'])
                    for axis in ('x','y'):
                        if variant.get(axis):
                            verts=[rotate(v,axis,variant[axis],(8,8,8)) for v in verts];normal=rotate(normal,axis,variant[axis])
                    color=self.color(spec.get('texture','#all'),textures)
                    if 'tintindex' in spec:color=(92,129,53) if 'grass' in key or 'vine' in key or 'leaves' in key else color
                    polys.append((tuple(tuple(c/16 for c in v) for v in verts),normal,color))
        if not polys:
            self.missing.add(name)
            # Block-entity renderers (chests, signs, pots, beds...) have no normal JSON elements.
            boxes=[];color=(126,91,53)
            if 'chest' in key or key=='barrel':boxes=[((.0625,0,.0625),(.9375,.875,.9375))]
            elif 'ladder' in key:boxes=[((.1,0,.85),(.9,1,.95))]
            elif 'sign' in key or 'banner' in key:boxes=[((.08,.25,.85),(.92,.9,.95))]
            elif 'bed' in key:boxes=[((0,0,0),(1,.5625,1))];color=(135,65,55)
            elif 'pot' in key:boxes=[((.2,0,.2),(.8,.875,.8))];color=(149,82,53)
            elif key in ('water','lava'):boxes=[((0,0,0),(1,.85,1))];color=(65,111,159)
            else:boxes=[((.15,0,.15),(.85,.8,.85))];color=(120,126,110)
            for lo,hi in boxes:
                for face in FACES:polys.append((tuple(tuple(lo[i]+p[i]*(hi[i]-lo[i]) for i in range(3)) for p in FACES[face]),NORMAL[face],color))
        return tuple(polys)

def render(root,models,title,cut=None,side=False):
    rows=[r for r in nbt.blocks(root) if r[1]['Name'].startswith('minecraft:') and (cut is None or r[0][1]<=cut)]
    polygons=[]
    for (x,y,z),state,_ in rows:
        for vertices,normal,color in models.geometry(state['Name'],tuple(sorted(state.get('Properties',{}).items()))):
            verts=[(x+v[0],y+v[1],z+v[2]) for v in vertices]
            if side:verts=[(-v[0],v[1],-v[2]) for v in verts];normal=(-normal[0],normal[1],-normal[2])
            if normal[0]+normal[1]*1.6-normal[2]<=.01:continue
            shade=.62+.26*max(0,normal[1])+.14*max(0,-normal[2])+.04*max(0,normal[0]);rgb=tuple(min(255,int(c*shade)) for c in color)
            projected=[(v[0]+v[2],(v[0]-v[2])*.5-v[1]) for v in verts]
            depth=sum(v[0]-v[2]+v[1]*1.6 for v in verts)/4
            polygons.append((depth,projected,rgb))
    minx=min(p[0] for _,vs,_ in polygons for p in vs);maxx=max(p[0] for _,vs,_ in polygons for p in vs)
    miny=min(p[1] for _,vs,_ in polygons for p in vs);maxy=max(p[1] for _,vs,_ in polygons for p in vs)
    s=min(730/(maxx-minx),490/(maxy-miny));ox=430-(maxx+minx)/2*s;oy=350-(maxy+miny)/2*s
    im=Image.new('RGB',(860,670),(240,238,228));draw=ImageDraw.Draw(im)
    for _,vs,rgb in sorted(polygons,key=lambda x:x[0]):draw.polygon([(ox+x*s,oy+y*s) for x,y in vs],fill=rgb)
    font=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',23);small=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',15)
    draw.text((24,17),title,font=font,fill=(42,46,42))
    note='原版模型几何与材质平均色；隐藏模组方块、实体'
    if cut is not None:note+=f'；保留 Y≤{cut}'
    draw.text((24,52),note,font=small,fill=(79,83,77));draw.text((24,637),'离线分析示意；特殊方块实体外形有简化，非游戏截图',font=small,fill=(79,83,77))
    return im

def main():
    p=argparse.ArgumentParser();p.add_argument('source',type=Path);p.add_argument('jar',type=Path);p.add_argument('output',type=Path);args=p.parse_args();args.output.mkdir(parents=True,exist_ok=True)
    models=Models(args.jar);views=[]
    for key,title in [('barn','谷仓'),('hangar','机库'),('kitchen','厨房'),('merchant_camp','商人营地'),('tool_shed','工具棚')]:
        root=nbt.read_nbt(args.source/(key+'_north.nbt'))
        ext=render(root,models,title+' / '+key);ext.save(args.output/(key+'_exterior.png'));views.append(ext)
        cut=render(root,models,title+' / 下部空间',2);cut.save(args.output/(key+'_cutaway.png'))
        rear=render(root,models,title+' / 背侧',side=True);rear.save(args.output/(key+'_rear.png'))
    sheet=Image.new('RGB',(1720,2010),(240,238,228))
    for i,im in enumerate(views):sheet.paste(im,((i%2)*860,(i//2)*670))
    sheet.save(args.output/'overview.png')
    print(json.dumps({'rendered':len(views),'special_renderer_simplifications':sorted(models.missing)},ensure_ascii=False))

if __name__=='__main__':main()
