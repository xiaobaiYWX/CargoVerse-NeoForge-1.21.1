"""REX far-reach exchange: independently authored buildings assembled by ground galleries."""
import argparse, json
from pathlib import Path
import numpy as np
from blocks import V, slab, stair

F=3
STONE='stone_bricks'
PALE='end_stone_bricks'
WOOD='stripped_spruce_log[axis=y]'
BX='stripped_spruce_log[axis=x]'
BZ='stripped_spruce_log[axis=z]'
PLANK='spruce_planks'
GLASS='light_gray_stained_glass'
ROOF='deepslate_tiles'

def rect(x1,z1,x2,z2):
    return {(x,z) for x in range(x1,x2+1) for z in range(z1,z2+1)}

class Model(V):
    def __init__(self,*args):
        super().__init__(*args)
        self.void=np.zeros_like(self.a,dtype=bool);self.lamps=[]
    def free(self,x,y,z,s):
        assert self.get(x,y,z)=='air',('detail occupied',self.name,(x,y,z),self.get(x,y,z))
        self.put(x,y,z,s)
    def light(self,x,y,z,hanging=False):self.lamps.append((x,y,z,hanging))
    def complete(self):
        for x,y,z,hanging in self.lamps:
            support=self.get(x,y+1 if hanging else y-1,z)
            assert support!='air',('unsupported lamp',self.name,x,y,z)
            self.free(x,y,z,f'lantern[hanging={str(hanging).lower()},waterlogged=false]')
        # Neighbor connections are authoring, not a later NBT repair pass.
        for y,z,x in np.argwhere(self.a==self.ids.get('spruce_fence',65535)):
            props=[]
            for side,dx,dz in [('north',0,-1),('east',1,0),('south',0,1),('west',-1,0)]:
                props.append(f'{side}={str(self.get(x+dx,y,z+dz)!="air").lower()}')
            self.put(int(x),int(y),int(z),'spruce_fence['+','.join(props)+',waterlogged=false]')
        return self.finish()
    def protect(self,x1,y1,z1,x2,y2,z2):
        s=np.s_[y1:y2+1,z1:z2+1,x1:x2+1]
        self.void[s]|=self.a[s]==0

def foundation(v,r,wood=False):
    x1,z1,x2,z2=r
    v.box(x1,1,z1,x2,2,z2,STONE)
    v.box(x1,F,z1,x2,F,z2,PLANK if wood else 'smooth_stone')
    for x,z in sorted(rect(*r)):
        edge=x in (x1,x2) or z in (z1,z2)
        if edge:v.put(x,F,z,STONE)
        if edge or x%6==0 or z%6==0:v.put(x,0,z,'polished_deepslate')
        if edge and (x*31+z*17)%37==0:v.put(x,2,z,'mossy_stone_bricks')

def shell(v,r,top):
    x1,z1,x2,z2=r
    for y in range(F+1,top+1):
        m=STONE if y==F+1 else PALE
        v.box(x1,y,z1,x2,y,z2,m)
        v.box(x1+1,y,z1+1,x2-1,y,z2-1,'air')

def post(v,x,z,lo,hi,foot=True):
    v.box(x,lo,z,x,hi,z,WOOD)
    if foot:
        v.put(x,lo,z,STONE)
        v.put(x,lo+1,z,STONE)

def beam(v,axis,k,a,b,y):
    if axis=='x':v.box(a,y,k,b,y,k,BX)
    else:v.box(k,y,a,k,y,b,BZ)

def glazing(v,axis,k,c,half,lo,hi):
    # Both edges derive from one center; panes never cut the primary posts.
    a,b=c-half,c+half
    if axis=='x':
        v.box(k,lo,a,k,hi,b,GLASS);v.box(k,lo-1,a,k,lo-1,b,'polished_andesite')
        v.box(k,hi+1,a,k,hi+1,b,BZ)
    else:
        v.box(a,lo,k,b,hi,k,GLASS);v.box(a,lo-1,k,b,lo-1,k,'polished_andesite')
        v.box(a,hi+1,k,b,hi+1,k,BX)

def opening(v,axis,k,c,width=3,height=3,door=False):
    a=c-width//2
    for u in range(a,a+width):
        x,z=(k,u) if axis=='x' else (u,k)
        v.box(x,F+1,z,x,F+height,z,'air')
    if door:
        # Door leaves are an ordinary two blocks high; transom is separate.
        for u in range(c-1,c+1):
            x,z=(k,u) if axis=='x' else (u,k)
            for dy,half in ((1,'lower'),(2,'upper')):
                v.put(x,F+dy,z,f'spruce_door[facing={"east" if axis=="x" else "north"},half={half},hinge={"left" if u<c else "right"},open=false,powered=false]')
            v.put(x,F+3,z,GLASS)

def gable(v,axis,lo,hi,start,end,eave,wall_start,wall_end,pediment=True):
    """Continuous backed stair roof, wood verge, optional pale triangular end walls."""
    center=(lo+hi)//2
    peaks={center,(lo+hi+1)//2}
    for u in range(lo,hi+1):
        y=eave+min(u-lo,hi-u)
        if pediment and lo<u<hi:
            for k in (wall_start,wall_end):
                if axis=='z':v.box(u,eave,k,u,y,k,PALE)
                else:v.box(k,eave,u,k,y,u,PALE)
        if axis=='z':
            v.box(u,y-1,start,u,y-1,end,ROOF)
        else:v.box(start,y-1,u,end,y-1,u,ROOF)
        face=('east' if u<center else 'west') if axis=='z' else ('south' if u<center else 'north')
        for k in range(start,end+1):
            mat=slab('deepslate_tile') if u in peaks else stair('deepslate_tile',face)
            if k in (start,end):
                mat=slab('spruce') if u in peaks else stair('spruce',face)
            if axis=='z':v.put(u,y,k,mat)
            else:v.put(k,y,u,mat)
    for k in (start,end):
        for peak in sorted(peaks):
            x,z=(peak,k) if axis=='z' else (k,peak)
            ridge=eave+min(peak-lo,hi-peak)
            # The finial needs a full bearing block, not a lower half slab.
            v.put(x,ridge,z,PLANK)
            v.put(x,ridge+1,z,WOOD)
            v.put(x,ridge+2,z,slab('spruce'))
    # Eave beams back the half block edges and belong to this roof, not neighbors.
    for u in (lo,hi):
        if axis=='z':beam(v,'z',u,start,end,eave-1)
        else:beam(v,'x',u,start,end,eave-1)

def knee(v,x,z,y,dx=0,dz=0):
    for n in (1,2):
        low=y-3+n
        v.box(x+dx*n,low,z+dz*n,x+dx*n,y-1,z+dz*n,PLANK)
        face='east' if dx>0 else 'west' if dx<0 else 'south' if dz>0 else 'north'
        v.put(x+dx*n,low-1,z+dz*n,stair('spruce',face,'top'))

def lodge(jar):
    v=Model(29,27,jar,'trade_lodge','折翼营业与值守屋')
    foundation(v,(1,3,27,25),True)
    # Main tall volume, lower cross wing. Shared plane ownership is explicit.
    shell(v,(3,7,18,24),11)
    shell(v,(18,14,26,24),9)
    for x in (3,18):
        for z in (7,12,18,24):post(v,x,z,4,11)
    for z in (7,24):
        for x in (3,8,13,18):post(v,x,z,4,11)
        beam(v,'x',z,3,18,10)
    for x in (3,18):beam(v,'z',x,7,24,10)
    for z in (14,24):
        for x in (18,22,26):post(v,x,z,4,9)
        beam(v,'x',z,18,26,9)
    for z in (14,19,24):post(v,26,z,4,9)
    beam(v,'z',26,14,24,9)
    for z in (10,15,21):glazing(v,'x',3,z,1,6,8)
    for x in (6,15):glazing(v,'z',7,x,1,6,8)
    for x in (6,10,15):glazing(v,'z',24,x,1,6,8)
    glazing(v,'z',14,22,1,6,7)
    for z in (16,22):glazing(v,'x',26,z,0,6,7)
    glazing(v,'z',24,22,1,6,7)
    gable(v,'z',2,19,6,25,11,7,24)
    # Wing roof meets the main wall at x=18; it never cuts the main roof volume.
    gable(v,'x',13,25,19,27,9,18,26)
    # Planned cross-roof valley: extend only the higher wing surface into the
    # adjoining main slope. Lower roof layers are removed inside this joint.
    for x in range(14,20):
        for z in range(13,26):
            main_y=11+min(x-2,19-x);wing_y=9+min(z-13,25-z)
            if wing_y>main_y:
                v.box(x,main_y-1,z,x,wing_y+2,z,'air')
                v.put(x,wing_y-1,z,ROOF)
                v.put(x,wing_y,z,slab('deepslate_tile') if z==19 else stair('deepslate_tile','south' if z<19 else 'north'))
    for z in (7,24):
        for x in (8,13):post(v,x,z,11,15,False)
        for x in (6,15):glazing(v,'z',z,x,0,12,13)
        v.box(10,11,z,11,17,z,WOOD)
    # Explicit opening through shared main/wing wall, below both roof systems.
    opening(v,'x',18,20,3,4)
    opening(v,'x',26,19,3,3)
    opening(v,'z',7,11,2,3,True)
    # Front veranda plus east-facing connection at the same floor level.
    for x in (2,7,14,19):post(v,x,3,4,8)
    beam(v,'x',3,1,20,8)
    v.box(1,8,3,20,8,6,PLANK)
    v.box(1,9,3,20,9,6,slab('spruce'))
    for x in (2,19):knee(v,x,3,8,dx=1 if x==2 else -1)
    for x in (5,10,16):v.light(x,7,4,True)
    for x in range(2,20):
        if x not in range(9,13) and x not in (2,7,14,19):v.put(x,4,3,'spruce_fence')
    for n in range(3):
        v.box(8,0,n,13,n,n,STONE)
        v.box(8,n+1,n,13,n+1,n,stair('stone_brick','south'))
    # A small uncovered side landing reaches the planned gallery at the east edge.
    foundation(v,(27,17,28,23),True)
    v.light(27,4,17);v.light(27,4,23)
    v.protect(4,4,8,17,10,23);v.protect(19,4,15,25,8,23)
    v.protect(26,4,18,28,6,20)
    v.entry=[11,3,7];v.levels=[3]
    return v.complete()

def vaults(jar):
    v=Model(33,29,jar,'twin_vaults','高窗中廊双库保管所')
    foundation(v,(1,3,31,27))
    # Three volumes are made together as one coherent building; two party walls.
    shell(v,(2,5,12,26),9);shell(v,(20,5,30,26),9)
    shell(v,(12,5,20,26),15)
    for x in (2,12,20,30):
        for z in (5,10,15,21,26):post(v,x,z,4,15 if x in (12,20) else 9)
        beam(v,'z',x,5,26,15 if x in (12,20) else 9)
    for z in (5,26):
        for x in (2,7,12,20,25,30):post(v,x,z,4,9)
        for a,b in ((2,12),(20,30)):beam(v,'x',z,a,b,9)
        beam(v,'x',z,12,20,10)
    for x in (2,30):
        for z in (8,12,18,23):glazing(v,'x',x,z,1,6,7)
    for z in (5,26):
        for x in (5,9,23,27):glazing(v,'z',z,x,0,6,7)
    gable(v,'z',1,12,4,27,10,5,26)
    gable(v,'z',20,31,4,27,10,5,26)
    gable(v,'z',11,21,4,27,16,5,26)
    for x in (12,20):
        for a,b in ((6,9),(11,14),(16,20),(22,25)):
            v.box(x,13,a,x,14,b,GLASS)
        beam(v,'z',x,5,26,12)
        for z in (10,21):opening(v,'x',x,z,3,4)
    for z in (5,26):
        v.box(15,12,z,17,16,z,GLASS)
        opening(v,'z',z,16,5,5)
        for x in (13,19):post(v,x,z,4,12,False)
        beam(v,'x',z,12,20,11)
        for x in (14,18):
            v.put(x,8,z-1 if z==5 else z+1,slab('spruce','top'))
            v.light(x,7,z-1 if z==5 else z+1,True)
    # West loading/people connection is separate from the frontal ceremonial steps.
    opening(v,'x',2,14,3,3)
    foundation(v,(0,12,1,16))
    for n in range(3):
        v.box(13,0,n,19,n,n,STONE)
        v.box(13,n+1,n,19,n+1,n,stair('stone_brick','south'))
    for x1,x2 in ((3,11),(13,19),(21,29)):
        v.protect(x1,4,6,x2,8,25)
    v.protect(0,4,13,2,6,15)
    v.entry=[16,3,5];v.levels=[3]
    return v.complete()

def pavilion(jar):
    v=Model(29,25,jar,'receiving_lookout','开放接收棚与高位观测甲板')
    foundation(v,(1,0,27,24))
    for x in (3,12,21):
        for z in (8,16,22):
            v.box(x-1,4,z-1,x+1,4,z+1,STONE)
            post(v,x,z,4,12)
    v.box(2,12,7,22,12,23,PLANK)
    v.box(2,13,7,22,13,23,PLANK)
    for z in (7,16,23):beam(v,'x',z,2,22,12)
    for x in (2,12,22):beam(v,'z',x,7,23,12)
    for x in (3,12,21):
        for z in (8,16,22):
            for dx in (-1,1):
                if 2<=x+dx*2<=22:knee(v,x,z,12,dx=dx)
    for z in (17,23):
        for x in (3,12,21):post(v,x,z,14,19,False)
        beam(v,'x',z,2,22,19)
    for x in (3,12,21):beam(v,'z',x,17,23,19)
    gable(v,'x',16,24,2,22,19,3,21,False)
    # Deck front and side rail; the stair landing is an intentional 4-wide break.
    for x,z in sorted(rect(2,7,22,23)):
        if x in (2,22) or z in (7,23):
            if x==22 and 12<=z<=15:continue
            if v.get(x,14,z)=='air':v.put(x,14,z,'spruce_fence')
    for x in (2,12,22):
        v.put(x,14,7,WOOD);v.put(x,15,7,slab('spruce','top'));v.light(x,16,7)
    for x in (7,17):v.light(x,11,8,True)
    # Ten rises, from y=3 to y=13, with an unobstructed landing into the deck.
    for n in range(10):
        y,z=4+n,2+n
        v.box(24,max(3,y-2),z,26,y-1,z,STONE)
        v.box(24,y,z,26,y,z,stair('stone_brick','south'))
        for x in (23,27):
            v.put(x,y,z,STONE);v.put(x,y+1,z,'spruce_fence')
    v.box(22,12,12,27,13,15,PLANK)
    for z in (12,15):
        for x in range(23,28):
            if z==12 and 24<=x<=26:continue
            v.put(x,14,z,'spruce_fence')
    v.box(27,14,12,27,14,15,'spruce_fence')
    for z in (6,11):
        for x in (24,26):v.box(x,3,z,x,4+z-2-3,z,STONE)
    for r in ((4,4,9,11,10,15),(13,4,9,20,10,15),(4,14,8,20,17,15)):
        v.protect(*r)
    v.protect(24,14,12,26,16,15)
    v.entry=[17,3,0];v.levels=[3,13]
    return v.complete()

def platform(jar):
    v=Model(37,33,jar,'cargo_platform','远界异常交换站共用 H 平台')
    foundation(v,(0,0,36,32))
    v.box(6,3,5,30,3,29,'gray_concrete')
    # 25x25 clear operational square, a flush white H and restrained caution corners.
    for x in range(6,31):
        for z in (5,29):v.put(x,3,z,'yellow_terracotta' if x%4<2 else 'deepslate_tiles')
    for z in range(5,30):
        for x in (6,30):v.put(x,3,z,'yellow_terracotta' if z%4<2 else 'deepslate_tiles')
    for x in (13,14,22,23):v.box(x,3,12,x,3,22,'white_concrete')
    v.box(15,3,16,21,3,18,'white_concrete')
    for x in (0,36):
        for z in range(33):v.put(x,4,z,'spruce_fence')
    for z in (0,32):
        for x in range(37):
            if z==0 and 15<=x<=21:continue
            v.put(x,4,z,'spruce_fence')
    for x in (0,36):
        for z in (3,15,29):
            v.put(x,4,z,STONE);v.put(x,5,z,slab('stone_brick','top'));v.light(x,6,z)
    for x1,x2 in ((2,4),(32,34)):
        for z1,z2 in ((8,13),(19,24)):
            v.box(x1,3,z1,x2,3,z2,'polished_andesite')
    v.protect(6,4,5,30,31,29)
    v.entry=[18,3,0];v.levels=[3]
    v.reserve('25×25共用作业面及上空',[6,4,5,30,31,29])
    return v.complete()

def merge(dst,src,origin):
    ox,oy,oz=origin
    target=dst.a[oy:oy+32,oz:oz+src.d,ox:ox+src.w]
    guard=dst.void[oy:oy+32,oz:oz+src.d,ox:ox+src.w]
    solid=src.a!=0
    assert not np.any(solid & ((target!=0)|guard)),('assembly collision',src.name,origin)
    assert not np.any(src.void & (target!=0)),('occupied module air',src.name,origin)
    ids=np.array([dst.sid(s) for s in src.names],np.uint16)
    target[solid]=ids[src.a[solid]];guard|=src.void

def corridors(jar,station):
    v=Model(73,72,jar,'ground_galleries','首层连接廊')
    mask=rect(31,14,35,37)|rect(30,20,30,24)|rect(36,14,37,18)
    mask|=rect(17,33,55,37)|rect(17,38,21,42)|rect(51,38,55,38)
    for x,z in sorted(mask):
        v.box(x,1,z,x,2,z,STONE);v.put(x,3,z,PLANK)
        v.put(x,8,z,PLANK);v.put(x,9,z,slab('deepslate_tile'))
        boundary=any((x+dx,z+dz) not in mask for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)))
        joins=any(station.get(x+dx,3,z+dz)!='air' for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)))
        if boundary and not joins:v.put(x,4,z,'spruce_fence')
    positions={(x,z) for x in (31,35) for z in (15,22,29,36)}
    positions|={(x,z) for x in (18,25,32,39,46,53) for z in (33,37)}
    for x,z in sorted(positions):
        if (x,z) in mask and any((x+dx,z+dz) not in mask for dx,dz in ((1,0),(-1,0),(0,1),(0,-1))):
            post(v,x,z,4,8)
    for x,z in ((33,18),(33,27),(22,35),(41,35),(51,35)):
        v.light(x,7,z,True)
    v.void[4:7]=((v.a[4:7]==0) & np.array([[(x,z) in mask for x in range(73)] for z in range(72)]))
    return v.complete()

def create(jar,work):
    modules=[(lodge(jar),(1,0,2)),(vaults(jar),(38,0,2)),(pavilion(jar),(2,0,43)),(platform(jar),(36,0,39))]
    v=Model(73,72,jar,'station','远界异常交换站 · 分栋制作与首层连廊')
    for m,origin in modules:merge(v,m,origin)
    gallery=corridors(jar,v);merge(v,gallery,(0,0,0))
    v.levels=[3,13];v.entry=[27,3,21]
    v.zone('折翼营业屋',[1,2,29,28]);v.zone('双库保管所',[38,2,70,30])
    v.zone('开放接收与观测棚',[2,43,30,67]);v.zone('共用 H 平台',[36,39,72,71])
    # Store independently authored volumes outside the world deliverable directory.
    work.mkdir(parents=True,exist_ok=True)
    for m,origin in modules+[(gallery,(0,0,0))]:
        np.savez_compressed(work/(m.name+'.npz'),a=m.a[:m.h],names=np.array(m.names),origin=np.array(origin))
    return v.finish(),modules

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path)
    args=p.parse_args();v,modules=create(args.jar,args.work)
    rows=[v.save(args.output),modules[-1][0].save(args.output)]
    rows[0]['modules']=[{'name':m.name,'title':m.title,'origin':o,'size':[m.w,m.h,m.d]} for m,o in modules]
    rows[0]['pad_origin']=[36,0,39]
    (args.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in rows]))

if __name__=='__main__':main()
