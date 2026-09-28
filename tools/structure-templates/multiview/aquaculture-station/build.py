"""Yunze: complete master first, independent authored volumes, explicitly owned joints."""
import argparse, json
from pathlib import Path
import numpy as np
from blocks import V, slab, stair, state

W,D,H=76,73,40
F,B=6,7
STONE='stone_bricks'; WHITE='smooth_quartz'; WALL='quartz_bricks'
GLASS='light_blue_stained_glass'; GREEN='lime_concrete'; WOOD='spruce_planks'
ROOF='dark_prismarine'; WATER='water[level=0]'

class Part(V):
    def __init__(self,jar,name,title,bounds):
        x1,z1,x2,z2=bounds
        super().__init__(x2-x1+1,z2-z1+1,jar,name,title)
        self.origin=(x1,0,z1);self.a=np.zeros((H,self.d,self.w),np.uint16)
        self.void=np.zeros_like(self.a,dtype=bool);self.lights=[];self.levels=[B]
    def box(self,x1,y1,z1,x2,y2,z2,s):
        if x2<x1 or y2<y1 or z2<z1:return
        assert 0<=x1<=x2<self.w and 0<=z1<=z2<self.d and 0<=y1<=y2<H,(self.name,(x1,y1,z1,x2,y2,z2))
        self.a[y1:y2+1,z1:z2+1,x1:x2+1]=self.sid(s)
    def get(self,x,y,z):
        return self.names[int(self.a[y,z,x])] if 0<=x<self.w and 0<=z<self.d and 0<=y<H else 'air'
    def light(self,x,y,z,hanging=False):self.lights.append((x,y,z,hanging))
    def protect(self,r):
        x1,y1,z1,x2,y2,z2=r;ox,_,oz=self.origin
        s=np.s_[y1:y2+1,z1-oz:z2-oz+1,x1-ox:x2-ox+1]
        self.void[s]|=self.a[s]==0
    def complete(self):
        for x,y,z,hang in self.lights:
            assert get(self,x,y,z)=='air',('lamp collision',self.name,x,y,z)
            support=get(self,x,y+1 if hang else y-1,z)
            assert support not in ('air',WATER),('lamp support',self.name,x,y,z)
            at(self,x,y,z,f'lantern[hanging={str(hang).lower()},waterlogged=false]')
        self.lights=[]
        return self.finish()

def cub(v,x1,y1,z1,x2,y2,z2,s):
    ox,_,oz=v.origin;v.box(x1-ox,y1,z1-oz,x2-ox,y2,z2-oz,s)
def at(v,x,y,z,s):cub(v,x,y,z,x,y,z,s)
def get(v,x,y,z):
    ox,_,oz=v.origin;return v.get(x-ox,y,z-oz)
def rect(x1,z1,x2,z2):return {(x,z) for x in range(x1,x2+1) for z in range(z1,z2+1)}
def boundary(mask):return {(x,z) for x,z in mask if any((x+dx,z+dz) not in mask for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)))}
def shell(v,r,lo,hi,mat=WALL):
    x1,z1,x2,z2=r
    cub(v,x1,lo,z1,x2,hi,z2,mat);cub(v,x1+1,lo,z1+1,x2-1,hi,z2-1,'air')
def plinth(v,r,y=B,mat='polished_diorite'):
    x1,z1,x2,z2=r;cub(v,x1,4,z1,x2,y,z2,STONE)
    cub(v,x1,y,z1,x2,y,z2,mat)
def pier(v,x,z,lo,hi,mat='quartz_pillar[axis=y]'):
    cub(v,x,lo,z,x,hi,z,mat)
    at(v,x,lo,z,WALL)
def hole(v,axis,k,a,b,floor=B,height=3,doors=False):
    if axis=='z':cub(v,a,floor+1,k,b,floor+height,k,'air')
    else:cub(v,k,floor+1,a,k,floor+height,b,'air')
    if doors:
        for i,t in enumerate(range(a,b+1)):
            x,z=(t,k) if axis=='z' else (k,t)
            for dy,half in ((1,'lower'),(2,'upper')):
                at(v,x,floor+dy,z,f'spruce_door[facing={"north" if axis=="z" else "west"},half={half},hinge={"left" if i%2==0 else "right"},open=false,powered=false]')
            if height>2:at(v,x,floor+3,z,GLASS)
def window(v,axis,k,a,b,y1=10,y2=12):
    if axis=='z':
        cub(v,a,y1,k,b,y2,k,GLASS);cub(v,a,y1-1,k,b,y1-1,k,WHITE)
    else:
        cub(v,k,y1,a,k,y2,b,GLASS);cub(v,k,y1-1,a,k,y1-1,b,WHITE)
def planter(v,x1,z1,x2,z2,y=B):
    cub(v,x1,y,z1,x2,y,z2,'mossy_stone_bricks')
    cub(v,x1,y+1,z1,x2,y+1,z2,'azalea_leaves[distance=1,persistent=true,waterlogged=false]')

def conservatory(jar):
    v=Part(jar,'conservatory','高脊玻璃育种温室',(3,38,29,71))
    plinth(v,(4,41,29,70));shell(v,(4,41,29,70),8,9)
    # Glazing is a continuous infill; solid white ribs own the structural grid.
    for x in (4,29):cub(v,x,10,41,x,15,70,GLASS)
    for z in (41,70):cub(v,4,10,z,29,15,z,GLASS)
    bays=(41,47,53,58,64,70)
    for x in (4,29):
        for z in bays:pier(v,x,z,8,16)
        cub(v,x,15,41,x,15,70,WHITE)
    for z in (41,70):
        for x in (4,10,23,29):pier(v,x,z,8,16)
        cub(v,4,15,z,29,15,z,WHITE)
    # Stepwise pitched glass roof. Its right eave (X=30) is owned by the joint.
    for x in range(3,30):
        rise=min(x-3,30-x);y=16+rise
        face='east' if x<=16 else 'west'
        for z in range(40,72):
            is_rib=z in (40,41,47,53,58,64,70,71)
            at(v,x,y,z,WHITE if x in (16,17) else stair('smooth_quartz',face) if is_rib else GLASS)
            if is_rib:at(v,x,y-1,z,WHITE)
        for z in (41,70):
            cub(v,x,16,z,x,y-1,z,GLASS)
            if x in (4,10,16,17,23,29):cub(v,x,15,z,x,y-1,z,WHITE)
        if 4<=x<=29:
            for z in (40,71):at(v,x,y-2,z,GREEN)
    for x in (16,17):
        cub(v,x,30,40,x,30,71,slab('smooth_quartz'))
    # Four empty breeding bays; the crossing and side connection stay dry.
    for x in (14,19):
        cub(v,x,8,42,x,10,69,GLASS)
        cub(v,x,8,54,x,10,56,'air')
        for z in (48,63):hole(v,'x',x,z,z,height=2,doors=True)
    for z in (53,57):
        for a,b in ((5,14),(19,28)):cub(v,a,8,z,b,10,z,GLASS)
    for z in (41,70):hole(v,'z',z,16,17,doors=True)
    hole(v,'x',29,54,56,height=4)
    # Front portal: real standard doors, two solid branded piers, a supported canopy.
    plinth(v,(12,38,21,40))
    for x in (12,21):pier(v,x,38,8,11)
    for x in (13,20):cub(v,x,8,40,x,11,40,GREEN)
    cub(v,12,12,38,21,12,41,WHITE)
    cub(v,12,13,38,21,13,41,slab('smooth_quartz'))
    for x in (14,19):v.light(x,11,39,True)
    for x in range(15,19):at(v,x,7,38,stair('stone_brick','south'))
    for z in (41,70):
        for x in (5,28):cub(v,x,10,z,x,14,z,GREEN)
    for a,b in ((6,10),(23,27)):planter(v,a,39,b,39,7)
    v.protect((5,8,42,28,14,69));v.protect((29,8,54,29,11,56))
    v.path((12-3,54-38,21-3,56-38),7,'育种十字干道')
    v.entry=[13,7,3]
    return v.complete()

def office(jar):
    v=Part(jar,'dispatch_office','紧接温室的营业调度翼',(31,42,43,69))
    plinth(v,(31,44,43,67));shell(v,(31,44,43,67),8,12)
    # West face meets the greenhouse-owned wall through X=30, no duplicate wall.
    cub(v,31,8,45,31,12,66,'air')
    for z in (44,67):
        for x in (31,43):pier(v,x,z,8,13)
        for a,b in ((32,34),(40,42)):window(v,'z',z,a,b,10,11)
    cub(v,31,12,44,43,12,44,GREEN)
    cub(v,31,12,67,43,12,67,GREEN)
    for x in range(31,44):
        y=13+min(x-30,44-x)
        for z in range(43,69):
            mat=WHITE if z in (43,68) else ROOF
            at(v,x,y-1,z,mat)
            at(v,x,y,z,slab('smooth_quartz' if mat==WHITE else 'dark_prismarine') if x==37 else stair('smooth_quartz' if mat==WHITE else 'dark_prismarine','east' if x<37 else 'west'))
        for z in (44,67):cub(v,x,13,z,x,y-1,z,WALL)
    hole(v,'z',44,36,37,doors=True)
    hole(v,'z',67,36,37,doors=True)
    hole(v,'x',43,54,56,height=4)
    cub(v,32,8,61,42,11,61,WALL);hole(v,'z',61,35,37,height=3)
    cub(v,35,13,43,39,14,43,GREEN)
    cub(v,34,12,42,40,12,43,WHITE)
    for x in (35,39):v.light(x,11,43,True)
    for x in range(34,40):at(v,x,7,43,stair('stone_brick','south'))
    v.protect((31,8,45,42,11,66));v.protect((43,8,54,43,11,56))
    v.entry=[5,7,2]
    return v.complete()

def service_shed(jar):
    v=Part(jar,'fresh_goods_shed','前开敞整理廊与后部冷藏室',(45,42,73,69))
    plinth(v,(45,44,72,67));cub(v,45,7,44,72,7,49,WOOD)
    shell(v,(45,50,71,67),8,13)
    cub(v,45,8,51,45,13,66,'air')
    cub(v,58,8,51,58,13,66,WALL)
    hole(v,'x',58,56,58,height=3)
    for z in (50,67):
        for x in (45,58,71):pier(v,x,z,8,13)
        for a,b in ((47,49),(53,55),(61,63),(67,69)):window(v,'z',z,a,b,11,12)
    for z in (53,58,64):pier(v,71,z,8,13)
    for z in (55,61):window(v,'x',71,z,z+1,11,12)
    hole(v,'z',50,50,51,doors=True);hole(v,'z',50,64,65,doors=True)
    hole(v,'z',67,63,64,doors=True)
    for z in range(42,69):
        rise=min(z-42,68-z);y=13+rise//2
        for x in range(45,74):
            trim=x==73;root='smooth_quartz' if trim else 'dark_prismarine';mat=WHITE if trim else ROOF
            at(v,x,y-1,z,mat)
            at(v,x,y,z,mat if rise%2 else slab(root))
        for x in (71,72):cub(v,x,13,z,x,y-1,z,WALL)
    cub(v,45,20,55,73,20,55,slab('dark_prismarine'))
    # Posts and beams are authored after roof backing to share a continuous bearing.
    for x in (45,54,63,72):
        pier(v,x,44,8,13,'stripped_spruce_log[axis=y]')
        at(v,x,9,44,WALL)
    cub(v,45,13,44,72,13,44,'stripped_spruce_log[axis=x]')
    for x in (45,54,63,72):
        for dx in (-1,1):
            if 45<=x+dx<=72:at(v,x+dx,12,44,stair('spruce','east' if dx>0 else 'west','top'))
    for x in (49,58,67):v.light(x,12,44,True)
    for x in (46,55,64):cub(v,x,12,43,x+1,12,43,GREEN)
    for x in (49,58,67):
        for xx in range(x-1,x+2):at(v,xx,7,44,stair('stone_brick','south'))
    v.protect((46,8,45,70,11,49));v.protect((45,8,51,70,12,66))
    v.entry=[5,7,2]
    return v.complete()

def building_joints(jar):
    parts=[]
    # One-column shared strip seals the greenhouse eave and the office attachment.
    v=Part(jar,'greenhouse_office_joint','温室—营业翼接合条带',(30,40,30,71))
    cub(v,30,4,44,30,7,67,STONE);cub(v,30,7,44,30,7,67,'polished_diorite')
    for z in (44,67):cub(v,30,8,z,30,12,z,WALL)
    cub(v,30,12,43,30,12,68,ROOF);cub(v,30,13,43,30,13,68,stair('dark_prismarine','east'))
    for z in range(40,72):
        at(v,30,15,z,WHITE)
        at(v,30,16,z,stair('smooth_quartz','west') if z in (40,41,47,53,58,64,70,71) else GLASS)
    v.protect((30,8,54,30,11,56));parts.append(v.complete())
    # Office east wall owns the shared enclosure; this strip owns the gable closure.
    v=Part(jar,'office_service_joint','营业翼—鲜货棚接合条带',(44,42,44,69))
    cub(v,44,4,44,44,7,67,STONE);cub(v,44,7,44,44,7,67,'polished_diorite')
    for z in range(42,69):
        rise=min(z-42,68-z);y=13+rise//2
        if 50<=z<=67:cub(v,44,8,z,44,y-1,z,WALL)
        else:at(v,44,y-1,z,WHITE)
        at(v,44,y,z,WHITE if rise%2 else slab('smooth_quartz'))
    hole(v,'x',44,54,56,height=4)
    v.protect((44,8,54,44,11,56));parts.append(v.complete())
    return parts

def pools(jar):
    v=Part(jar,'aquaculture_pools','双深池与双浅槽',(2,5,35,35))
    # Full deck only outside each pool; the contained interiors are never terrain-filled.
    cub(v,2,4,5,35,6,35,STONE);cub(v,2,6,5,35,6,35,WOOD)
    tank_rows=[]
    for x1,x2,deep in ((3,16,True),(21,34,False)):
        for z1,z2 in ((6,18),(23,35)):
            bottom=1 if deep else 4
            cub(v,x1,0,z1,x2,6,z2,WALL)
            cub(v,x1+1,bottom,z1+1,x2-1,bottom,z2-1,'prismarine_bricks')
            cub(v,x1+1,bottom+1,z1+1,x2-1,5,z2-1,WATER)
            cub(v,x1+1,6,z1+1,x2-1,6,z2-1,'air')
            for x,z in boundary(rect(x1,z1,x2,z2)):
                at(v,x,6,z,WHITE);at(v,x,7,z,'iron_bars')
            if deep:
                cub(v,x1,3,z1+3,x1,5,z2-3,GLASS)
                cub(v,x1+3,3,z1,x2-3,5,z1,GLASS)
            else:
                cub(v,x2,5,z1+3,x2,5,z2-3,GLASS)
            for x in (x1,x2):
                for z in (z1,z2):
                    cub(v,x,6,z,x,8,z,WHITE);at(v,x,7,z,GREEN);v.light(x,9,z)
            v.protect((x1+1,6,z1+1,x2-1,30,z2-1))
            tank_rows.append({'bounds':[x1,z1,x2,z2],'bottom':bottom,'water_top':5,'water_depth':5-bottom})
    # The quay's front stair continues through this first row into the dry crossing.
    cub(v,17,6,5,20,6,5,'air');cub(v,17,5,5,20,5,5,stair('stone_brick','south'))
    v.protect((17,6,5,20,8,5))
    v.tanks=tank_rows;v.levels=[6];v.entry=[16,5,0]
    v.path((15,1,18,30),6,'池组纵向干道')
    v.path((0,14,33,17),6,'池组横向干道')
    return v.complete()

def cargo_pad(jar):
    v=Part(jar,'cargo_platform','共用收发 H 平台',(40,3,74,36))
    cub(v,40,4,3,74,8,36,STONE);cub(v,40,8,3,74,8,36,'smooth_stone')
    cub(v,45,8,7,69,8,31,'gray_concrete')
    for x,z in boundary(rect(45,7,69,31)):at(v,x,8,z,'white_concrete')
    cub(v,51,8,13,52,8,25,'white_concrete');cub(v,62,8,13,63,8,25,'white_concrete')
    cub(v,53,8,18,61,8,20,'white_concrete')
    for x,z in boundary(rect(40,3,74,36)):
        if x==40 and 20<=z<=25 or z==36 and 54<=x<=58:continue
        at(v,x,9,z,'iron_bars')
    # Low lime strips repeat at the edge; all operational markings stay flush.
    for a,b in ((43,48),(53,58),(63,68)):
        cub(v,a,8,3,b,8,3,GREEN)
        cub(v,a,8,36,b,8,36,GREEN)
    for x in (40,74):
        for z in (3,14,27,36):
            cub(v,x,0,z,x,9,z,STONE);at(v,x,9,z,WHITE);at(v,x,10,z,WHITE);v.light(x,11,z)
    for x in (48,57,66):cub(v,x,0,3,x,7,3,STONE)
    cub(v,55,5,3,59,7,3,GREEN)
    for x,y in ((40,7),(41,8)):
        cub(v,x,y,20,x,8,25,'air')
        cub(v,x,y,20,x,y,25,stair('stone_brick','east'))
    for z,y in ((36,7),(35,8)):
        cub(v,54,y,z,58,8,z,'air')
        cub(v,54,y,z,58,y,z,stair('stone_brick','north'))
    for r in ((42,7,43,13),(42,28,43,33),(71,7,72,14),(71,26,72,33)):
        x1,z1,x2,z2=r;cub(v,x1,8,z1,x2,8,z2,'polished_andesite')
    v.protect((45,9,7,69,39,31));v.levels=[8];v.entry=[0,7,19]
    v.reserve('共用收发净空',[5,9,4,29,39,28])
    return v.complete()

def merge(dst,src):
    ox,_,oz=src.origin;target=dst.a[:,oz:oz+src.d,ox:ox+src.w];guard=dst.void[:,oz:oz+src.d,ox:ox+src.w]
    solid=src.a!=0
    collision=solid & ((target!=0)|guard)
    assert not np.any(collision),('unowned overlap',src.name,np.argwhere(collision)[:3].tolist())
    assert not np.any(src.void & (target!=0)),('needed air occupied',src.name)
    ids=np.array([dst.sid(s) for s in src.names],np.uint16)
    target[solid]=ids[src.a[solid]];guard|=src.void

def grounds(v):
    mask=rect(0,4,75,72)|rect(40,3,74,36)|rect(16,0,21,4)|rect(35,0,40,4)
    for x,z in sorted(mask):
        for y in range(0,6):
            if get(v,x,y,z)=='air' and not v.void[y,z,x]:at(v,x,y,z,STONE if y in (0,4,5) or x in (0,75) or z in (4,72) else 'stone')
        if get(v,x,6,z)=='air' and not v.void[6,z,x]:
            mat=WOOD if 16<=x<=20 or 35<=x<=39 or 37<=z<=39 else 'polished_andesite'
            at(v,x,6,z,mat)
    for x,z in boundary(mask):
        if x in range(16,22) and z<=4 or x in range(35,41) and z<=4:continue
        if 40<=x<=74 and 3<=z<=36:continue
        if get(v,x,7,z)=='air':at(v,x,7,z,'iron_bars')
    # Shared quay foundation and periodic solid buttresses.
    for x in (0,10,24,33,44,54,64,75):
        z=4
        for xx in range(max(0,x-1),min(75,x+1)+1):
            for y in range(0,6):
                if get(v,xx,y,z) in ('stone',STONE):at(v,xx,y,z,STONE)
    for x,z in ((0,4),(0,20),(0,37),(0,53),(0,72),(34,4),(35,36),(75,40),(75,56),(75,72),(37,72)):
        if get(v,x,7,z) in ('air','iron_bars'):
            at(v,x,7,z,WHITE);at(v,x,8,z,GREEN);at(v,x,9,z,WHITE);v.light(x,10,z)
    for a,b in ((17,20),(36,39)):
        for n in range(7):
            for x in range(a,b+1):
                if n: cub(v,x,0,n,x,n-1,n,STONE)
                cub(v,x,n,n,x,10,n,'air')
                at(v,x,n,n,stair('stone_brick','south'))
            for x in (a-1,b+1):
                if n>=5 or x==40 and n>=3:continue
                cub(v,x,0,n,x,1+n,n,STONE)
                cub(v,x,2+n,n,x,10,n,'air')
                at(v,x,2+n,n,slab('stone_brick'))
    # Rear service thresholds and greenhouse porch have one-step approaches.
    for x in (16,17):at(v,x,7,71,stair('stone_brick','north'))
    for x in (36,37):at(v,x,7,68,stair('stone_brick','north'))
    for x in (63,64):at(v,x,7,68,stair('stone_brick','north'))
    # Small coherent exterior planting beds visible in the master, no interior decoration.
    for z in (44,51,58,65):planter(v,1,z,2,z+3,6)
    for x in (48,66):planter(v,x,39,x+4,39,6)

def authoring_contacts(v):
    for x in range(28,34):
        for y in range(8,12):assert get(v,x,y,55)=='air',('greenhouse entry',x,y)
    for x in range(42,48):
        for y in range(8,12):assert get(v,x,y,55)=='air',('service entry',x,y)
    for x in (17,18):
        for z in range(43,69):assert get(v,x,8,z)=='air',('dry aisle',x,z)

def create(jar,work):
    parts=[conservatory(jar),office(jar),service_shed(jar),*building_joints(jar),pools(jar),cargo_pad(jar)]
    v=Part(jar,'station','云泽水产与育种站 · 总图先行整站',(0,0,W-1,D-1))
    for p in parts:merge(v,p)
    grounds(v);authoring_contacts(v)
    v.levels=[6,7,8];v.entry=[37,6,5]
    for name,r in [('育种温室',[4,41,29,70]),('营业调度翼',[31,44,43,67]),('整理冷藏棚',[45,44,72,67]),('深浅池组',[2,5,35,35]),('共用 H 平台',[40,3,74,36])]:v.zone(name,r)
    v.complete();work.mkdir(parents=True,exist_ok=True)
    for p in parts:np.savez_compressed(work/(p.name+'.npz'),a=p.a[:p.h],names=np.array(p.names),origin=np.array(p.origin))
    return v,parts

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path)
    p.add_argument('--preview',type=Path);p.add_argument('--export',action='store_true');args=p.parse_args()
    v,parts=create(args.jar,args.work)
    if args.preview:
        from render import render
        render.view(v.a[:v.h],[state(s) for s in v.names],render.Textures(args.jar),args.preview,'VBS 云泽水产与育种站 · 搭建稿')
    if args.export:
        report=[v.save(args.world),parts[-1].save(args.world)]
        report[0]['modules']=[{'name':q.name,'title':q.title,'origin':q.origin,'size':[q.w,q.h,q.d]} for q in parts]
        report[0]['pools']=parts[-2].tanks;report[0]['pad_origin']=list(parts[-1].origin)
        (args.work/'report.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'station':[v.w,v.h,v.d],'parts':[[q.name,[q.w,q.h,q.d],q.origin] for q in parts]}))

if __name__=='__main__':main()
