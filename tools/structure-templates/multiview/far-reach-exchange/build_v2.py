"""Master-led REX outpost. Separate volumes, owned contact strips, open plaza."""
import argparse, json, math
from pathlib import Path
import numpy as np
from blocks import V, slab, stair, state

W,D,H=74,64,40
F,B=7,8
STONE='stone_bricks';PALE='end_stone_bricks';WOOD='stripped_spruce_log[axis=y]'
BX='stripped_spruce_log[axis=x]';BZ='stripped_spruce_log[axis=z]'
ROOF='deepslate_tiles';PLANK='spruce_planks';GLASS='gray_stained_glass'

def rect(x1,z1,x2,z2):return {(x,z) for x in range(x1,x2+1) for z in range(z1,z2+1)}
def boundary(mask):return {(x,z) for x,z in mask if any((x+dx,z+dz) not in mask for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)))}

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
    def get(self,x,y,z):return self.names[int(self.a[y,z,x])] if 0<=x<self.w and 0<=z<self.d and 0<=y<H else 'air'
    def light(self,x,y,z,hanging=False):self.lights.append((x,y,z,hanging))
    def protect(self,r):
        x1,y1,z1,x2,y2,z2=r;ox,_,oz=self.origin
        s=np.s_[y1:y2+1,z1-oz:z2-oz+1,x1-ox:x2-ox+1]
        self.void[s]|=self.a[s]==0
    def complete(self):
        for x,y,z,hang in self.lights:
            assert get(self,x,y,z)=='air',('lamp collision',self.name,x,y,z)
            assert get(self,x,y+1 if hang else y-1,z)!='air',('lamp support',self.name,x,y,z)
            at(self,x,y,z,f'lantern[hanging={str(hang).lower()},waterlogged=false]')
        for y,z,x in np.argwhere(self.a==self.ids.get('spruce_fence',65535)):
            props=[]
            for side,dx,dz in [('north',0,-1),('east',1,0),('south',0,1),('west',-1,0)]:
                props.append(f'{side}={str(self.get(x+dx,y,z+dz)!="air").lower()}')
            self.put(int(x),int(y),int(z),'spruce_fence['+','.join(props)+',waterlogged=false]')
        return self.finish()

def cub(v,x1,y1,z1,x2,y2,z2,s):
    ox,_,oz=v.origin;v.box(x1-ox,y1,z1-oz,x2-ox,y2,z2-oz,s)
def at(v,x,y,z,s):cub(v,x,y,z,x,y,z,s)
def get(v,x,y,z):
    ox,_,oz=v.origin;return v.get(x-ox,y,z-oz)
def plinth(v,r,floor=B,wood=True):
    x1,z1,x2,z2=r
    cub(v,x1,F,z1,x2,floor,z2,STONE)
    if wood:cub(v,x1+1,floor,z1+1,x2-1,floor,z2-1,PLANK)
def wall_box(v,r,lo,hi):
    x1,z1,x2,z2=r
    for y in range(lo,hi+1):
        mat=STONE if y==lo else PALE
        cub(v,x1,y,z1,x2,y,z2,mat);cub(v,x1+1,y,z1+1,x2-1,y,z2-1,'air')
def post(v,x,z,lo,hi,foot=True):
    cub(v,x,lo,z,x,hi,z,WOOD)
    if foot:at(v,x,lo,z,STONE)
def beam(v,axis,k,a,b,y):
    if axis=='x':cub(v,a,y,k,b,y,k,BX)
    else:cub(v,k,y,a,k,y,b,BZ)
def brace(v,x,z,y,dx=0,dz=0):
    for n in (1,2):
        lo=y-3+n
        cub(v,x+dx*n,lo,z+dz*n,x+dx*n,y-1,z+dz*n,PLANK)
        face='east' if dx>0 else 'west' if dx<0 else 'south' if dz>0 else 'north'
        at(v,x+dx*n,lo-1,z+dz*n,stair('spruce',face,'top'))
def window(v,axis,k,center,half,lo,hi):
    a,b=center-half,center+half
    if axis=='z':
        cub(v,a,lo,k,b,hi,k,GLASS);cub(v,a,lo-1,k,b,lo-1,k,'polished_andesite')
        cub(v,a,hi+1,k,b,hi+1,k,BX)
    else:
        cub(v,k,lo,a,k,hi,b,GLASS);cub(v,k,lo-1,a,k,lo-1,b,'polished_andesite')
        cub(v,k,hi+1,a,k,hi+1,b,BZ)
def opening(v,axis,k,center,width=3,height=3,door=False,floor=B):
    lo=center-width//2
    for u in range(lo,lo+width):
        x,z=(k,u) if axis=='x' else (u,k)
        cub(v,x,floor+1,z,x,floor+height,z,'air')
    if door:
        for u in range(center-1,center+1):
            x,z=(k,u) if axis=='x' else (u,k)
            for dy,half in ((1,'lower'),(2,'upper')):
                at(v,x,floor+dy,z,f'spruce_door[facing={"east" if axis=="x" else "north"},half={half},hinge={"left" if u<center else "right"},open=false,powered=false]')
            at(v,x,floor+3,z,GLASS)

def roof_material(x,z):
    # Coherent repairs in the master, not per-block noise.
    if (31<=x<=36 and 48<=z<=54) or (51<=x<=55 and 43<=z<=52) or (9<=x<=12 and 10<=z<=20):
        return 'waxed_weathered_cut_copper'
    if (29<=x<=30 and 49<=z<=52) or (48<=x<=50 and 44<=z<=49):return 'waxed_exposed_cut_copper'
    return ROOF
def roof_state(mat,kind,face='north',half='bottom'):
    root='deepslate_tile' if mat==ROOF else mat
    return stair(root,face,half) if kind=='stair' else slab(root,half)
def gable(v,axis,lo,hi,start,end,eave,shallow=False,ends=None,trim=True):
    mid=(lo+hi)//2
    for u in range(lo,hi+1):
        rise=min(u-lo,hi-u);y=eave+(rise//2 if shallow else rise)
        face=('east' if u<mid else 'west') if axis=='z' else ('south' if u<mid else 'north')
        for k in range(start,end+1):
            x,z=(u,k) if axis=='z' else (k,u)
            mat=roof_material(x,z)
            # Fill the wall-to-roof contact first; no exposed half-block slit.
            at(v,x,y-1,z,mat)
            if shallow:
                shape=mat if rise%2 else roof_state(mat,'slab')
            else:shape=roof_state(mat,'slab') if u==mid else roof_state(mat,'stair',face)
            if trim and k in (start,end):
                shape=(PLANK if rise%2 else slab('spruce')) if shallow else (slab('spruce') if u==mid else stair('spruce',face))
            at(v,x,y,z,shape)
        if ends and lo<u<hi:
            for k in ends:
                if axis=='z':cub(v,u,eave-1,k,u,y-1,k,PALE)
                else:cub(v,k,eave-1,u,k,y-1,u,PALE)
    for u in (lo,hi):
        if axis=='z':beam(v,'z',u,start,end,eave-1)
        else:beam(v,'x',u,start,end,eave-1)

def main_hall(jar):
    v=Part(jar,'main_hall','高脊营业厅',(17,34,40,62))
    plinth(v,(17,34,40,62))
    wall_box(v,(19,38,39,60),9,16)
    for x in (19,39):
        for z in (38,44,50,55,60):post(v,x,z,9,16)
        beam(v,'z',x,38,60,16)
    for z in (38,60):
        for x in (19,24,34,39):post(v,x,z,9,16)
        beam(v,'x',z,19,39,16)
    for x in (19,39):
        for z in (41,47,53,58):window(v,'x',x,z,1,11,14)
    for z in (38,60):
        for x in (21,37):window(v,'z',z,x,0,11,14)
    gable(v,'z',18,40,37,61,17,ends=(38,60))
    for z in (38,60):
        for x in (25,29,33):post(v,x,z,14,23,False)
        for x in (27,31):window(v,'z',z,x,1,15,21)
        beam(v,'x',z,24,34,23)
        post(v,29,z,23,27,False)
        for dx in (-1,1):
            for n in (1,2,3):at(v,29+dx*n,26-n,z,PLANK)
    opening(v,'z',38,29,2,3,True)
    opening(v,'z',60,29,3,3)
    opening(v,'x',19,50,3,4)
    opening(v,'x',39,50,3,4)
    # Low veranda follows the master, its roof stays below the tall front glazing.
    for x in (18,24,34,40):post(v,x,35,9,12)
    beam(v,'x',35,17,40,12)
    for z,y in ((34,13),(35,13),(36,14),(37,14)):
        cub(v,17,y-1,z,40,y-1,z,ROOF)
        cub(v,17,y,z,40,y,z,ROOF if z%2 else slab('deepslate_tile'))
    for x in (21,27,32,37):v.light(x,11,35,True)
    for x in range(25,34):at(v,x,8,34,stair('stone_brick','south'))
    # Explicitly transfer contact strips to the connector parts.
    cub(v,17,7,48,18,16,52,'air')
    cub(v,40,7,43,40,H-1,59,'air')
    # Chimney has a continuous masonry shaft, no floating roof prop.
    cub(v,35,8,56,36,27,57,STONE);cub(v,35,28,56,36,28,57,slab('stone_brick'))
    v.protect((20,9,39,38,15,59));v.protect((19,9,49,19,12,51));v.protect((39,9,49,39,12,51))
    v.entry=[12,8,4];return v.complete()

def low_wing(jar):
    v=Part(jar,'vault_wing','低保管翼',(41,40,70,62))
    plinth(v,(41,40,70,61))
    wall_box(v,(41,43,68,59),9,13)
    # Its west cut face belongs to the main hall's shared wall and one-column joint.
    cub(v,41,9,44,41,13,58,'air')
    for z in (43,59):
        for x in (41,47,54,61,68):post(v,x,z,9,13)
        beam(v,'x',z,41,68,13)
        for x in (50,57,64):window(v,'z',z,x,1,10,11)
    for z in (43,48,54,59):post(v,68,z,9,13)
    for z in (46,51,57):window(v,'x',68,z,0,10,11)
    gable(v,'x',42,60,41,69,14,shallow=True,ends=(68,),trim=False)
    opening(v,'z',43,44,2,3,True)
    for x in range(42,47):at(v,x,8,40,stair('stone_brick','south'))
    for x in (48,55,62,67):
        at(v,x,12,42,PLANK);v.light(x,11,42,True)
    # Two usable storage zones; doors are planned openings, not later punches through frames.
    cub(v,55,9,44,55,12,58,PALE);opening(v,'x',55,51,3,3)
    cub(v,61,8,56,61,20,56,STONE);at(v,61,21,56,slab('stone_brick'))
    v.protect((41,9,44,67,12,58));v.entry=[3,8,3]
    return v.complete()

def watchtower(jar):
    v=Part(jar,'watchtower','附着观测塔',(2,43,16,57))
    plinth(v,(3,44,15,56));wall_box(v,(4,45,14,55),9,22)
    for x in (4,14):
        for z in (45,55):post(v,x,z,9,22)
    for y in (16,22):
        for z in (45,55):beam(v,'x',z,4,14,y)
        for x in (4,14):beam(v,'z',x,45,55,y)
    for lo,hi in ((11,14),(18,20)):
        for z in (45,55):window(v,'z',z,9,0,lo,hi)
        window(v,'x',4,50,0,lo,hi)
    opening(v,'x',14,50,3,3)
    # Two return landings and three five-rise flights: 8 -> 13 -> 18 -> 23.
    flights=[(5,7,47,1,9),(11,13,51,-1,14),(5,7,47,1,19)]
    for x1,x2,z0,dz,y0 in flights:
        for n in range(5):
            y,z=y0+n,z0+dz*n
            cub(v,x1,y-1,z,x2,y-1,z,PLANK)
            cub(v,x1,y,z,x2,y,z,stair('spruce','south' if dz>0 else 'north'))
    cub(v,5,13,52,13,13,54,PLANK)
    cub(v,5,18,46,13,18,46,PLANK)
    # Upper deck surrounds the stair opening; last tread reaches the same deck level.
    cub(v,3,22,44,15,23,56,PLANK)
    cub(v,5,22,47,7,23,50,'air')
    cub(v,5,22,51,7,23,51,'air')
    cub(v,5,22,51,7,22,51,PLANK)
    cub(v,5,23,51,7,23,51,stair('spruce','south'))
    for x,z in sorted(boundary(rect(3,44,15,56))):at(v,x,24,z,'spruce_fence')
    for x in (4,14):
        for z in (45,55):post(v,x,z,24,28,False)
    for z in (45,55):beam(v,'x',z,4,14,28)
    for x in (4,14):beam(v,'z',x,45,55,28)
    for x in range(2,17):
        for z in range(43,58):
            depth=min(x-2,16-x,z-43,57-z);y=29+depth//2
            at(v,x,y-1,z,ROOF)
            at(v,x,y,z,ROOF if depth%2 else slab('deepslate_tile'))
    at(v,9,33,50,'waxed_weathered_cut_copper')
    # Summit is carried by the full ridge block, not by a lower slab gap.
    at(v,9,32,50,ROOF)
    for x in (6,12):
        for z in (45,55):v.light(x,27,z,True)
    # Remove only the plinth overlap owned by the short enclosed join.
    cub(v,15,7,48,15,16,52,'air')
    v.protect((5,9,46,13,11,54));v.protect((14,9,49,14,11,51))
    v.protect((5,24,47,7,26,52));v.levels=[8,13,18,23];v.entry=[12,8,7]
    return v.complete()

def tight_joints(jar):
    v=Part(jar,'tight_joints','主体接合段',(15,43,40,59))
    plinth(v,(15,48,18,52))
    for z in (48,52):
        cub(v,15,9,z,18,13,z,PALE);beam(v,'x',z,15,18,13)
    cub(v,15,14,48,18,14,52,ROOF)
    cub(v,15,15,48,18,15,52,slab('deepslate_tile'))
    for z in range(43,60):
        cub(v,40,7,z,40,8,z,STONE)
        if z in (43,59):cub(v,40,9,z,40,16,z,PALE)
        rise=min(z-42,60-z);y=max(17,14+math.ceil(rise/2))
        cub(v,40,17,z,40,y,z,ROOF)
        at(v,40,y+1,z,slab('deepslate_tile'))
    v.protect((15,9,49,18,12,51));v.protect((40,9,49,40,12,51))
    return v.complete()

def receiving_shed(jar):
    v=Part(jar,'receiving_shed','独立开放接收棚',(2,8,26,26))
    plinth(v,(3,9,25,25),floor=7,wood=False)
    for x in (5,14,23):
        for z in (11,23):
            post(v,x,z,8,13);at(v,x,9,z,STONE)
    for z in (11,23):beam(v,'x',z,4,24,13)
    for x in (5,14,23):beam(v,'z',x,10,24,13)
    for x in (5,14,23):
        for z in (11,23):
            for dx in (-1,1):
                if 3<=x+2*dx<=25:brace(v,x,z,13,dx=dx)
    gable(v,'x',9,25,3,25,14,shallow=True,trim=True)
    for x in (9,18):
        for z in (11,23):v.light(x,12,z,True)
    v.protect((6,8,12,22,11,22));v.levels=[7];v.entry=[12,7,17]
    return v.complete()

def cargo_pad(jar):
    v=Part(jar,'cargo_platform','共用 H 平台',(35,1,71,33))
    cub(v,35,5,1,71,7,33,STONE)
    cub(v,36,7,2,70,7,32,'smooth_stone')
    # All H markings are flush, including the white operational border.
    cub(v,41,7,5,65,7,29,'gray_concrete')
    for x,z in sorted(boundary(rect(41,5,65,29))):at(v,x,7,z,'white_concrete')
    cub(v,47,7,11,48,7,23,'white_concrete');cub(v,58,7,11,59,7,23,'white_concrete')
    cub(v,49,7,16,57,7,18,'white_concrete')
    for x in (35,71):
        for z in range(1,34):
            if x==35 and z>=27:continue
            at(v,x,8,z,'spruce_fence')
    for x in range(35,72):at(v,x,8,1,'spruce_fence')
    for x in (35,71):
        for z in (3,13,23):
            at(v,x,8,z,STONE);at(v,x,9,z,'polished_andesite');v.light(x,10,z)
            cub(v,x,0,z,x,6,z,STONE)
    for x in (42,53,64):
        cub(v,x,1,1,x,6,1,STONE)
    for r in ((37,7,37,12),(67,7,69,12),(67,20,69,25)):
        x1,z1,x2,z2=r;cub(v,x1,7,z1,x2,7,z2,'polished_andesite')
    v.protect((41,8,5,65,35,29));v.levels=[7];v.entry=[0,7,28]
    v.reserve('25×25共用作业面',[6,8,4,30,35,28])
    return v.complete()

def merge(dst,src):
    ox,_,oz=src.origin
    target=dst.a[:,oz:oz+src.d,ox:ox+src.w];guard=dst.void[:,oz:oz+src.d,ox:ox+src.w]
    solid=src.a!=0
    collision=solid & ((target!=0)|guard)
    assert not np.any(collision),('unowned contact',src.name,np.argwhere(collision)[:4].tolist())
    assert not np.any(src.void & (target!=0)),('room/route occupied',src.name)
    ids=np.array([dst.sid(s) for s in src.names],np.uint16)
    target[solid]=ids[src.a[solid]];guard|=src.void

def terrace(v):
    mask=rect(2,3,72,61)|rect(35,1,71,33)|rect(24,0,33,5)
    mask-={(x,z) for x in range(2,6) for z in range(3,7) if x+z<9}
    mask-={(x,z) for x in range(69,73) for z in range(58,62) if x+z>130}
    edges=boundary(mask)
    for x,z in sorted(mask):
        # A contiguous shallow End-stone apron supports the reference's outer skirt.
        edge_depth=min(x-2,72-x,z,61-z)
        bottom=max(0,4-max(0,edge_depth)//3)
        bottom=max(0,min(4,bottom+int(math.sin(x*.39+z*.21)>0.6)))
        for y in range(bottom,7):
            if get(v,x,y,z)=='air':at(v,x,y,z,'end_stone')
        if get(v,x,7,z)=='air':
            at(v,x,7,z,'polished_andesite' if (x+2*z)%11==0 else STONE)
    # Regular masonry buttresses, continuous into the platform instead of floating tips.
    for x in (5,15,24,34,45,56,68):
        front=min((z for xx,z in mask if xx==x),default=3)
        for xx in range(x-1,x+2):
            for y in range(1,7):
                if (xx,front) in mask and get(v,xx,y,front) in ('air','end_stone'):at(v,xx,y,front,STONE)
    for x,z in sorted(edges):
        if 24<=x<=33 and z<=5:continue
        if 35<=x<=71 and 1<=z<=33:continue # platform owns its perimeter
        if get(v,x,8,z)=='air':at(v,x,8,z,'spruce_fence')
    for x,z in ((4,4),(15,4),(3,28),(25,29),(32,5),(72,39),(71,60)):
        if get(v,x,8,z)=='air' or 'fence' in get(v,x,8,z):
            at(v,x,8,z,STONE);at(v,x,9,z,'polished_andesite');v.light(x,10,z)
    # Front access steps arrive on the plaza, away from the flight operation square.
    for n in range(4):
        for x in range(25,33):
            cub(v,x,0,n,x,3+n,n,STONE)
            at(v,x,4+n,n,stair('stone_brick','south'))
            for y in range(5+n,10):at(v,x,y,n,'air')
    return mask

def authored_contacts(v):
    # Only the designed joints and staircase landings are checked while authoring.
    for x in range(13,21):
        for y in (9,10,11):
            assert get(v,x,y,50)=='air',('tower/hall passage',x,y)
    for x in range(38,44):
        for y in (9,10,11):assert get(v,x,y,50)=='air',('hall/wing passage',x,y)
    assert all(get(v,x,23,52)!='air' for x in range(5,8)),'tower landing floor'
    assert all(get(v,x,y,52)=='air' for x in range(5,8) for y in (24,25)),'tower landing headroom'

def create(jar,work):
    parts=[main_hall(jar),low_wing(jar),watchtower(jar),tight_joints(jar),receiving_shed(jar),cargo_pad(jar)]
    v=Part(jar,'station','远界异常交换站 · 总图驱动的紧密主体与开放前场',(0,0,W-1,D-1))
    for part in parts:merge(v,part)
    terrace(v);authored_contacts(v);v.levels=[7,8,23];v.entry=[29,8,38]
    for name,r in [('营业厅',[17,34,40,62]),('保管翼',[41,40,70,62]),('观测塔',[2,43,16,57]),('接收棚',[2,8,26,26]),('H 平台',[35,1,71,33])]:v.zone(name,r)
    v.complete();work.mkdir(parents=True,exist_ok=True)
    for p in parts:np.savez_compressed(work/(p.name+'.npz'),a=p.a[:p.h],names=np.array(p.names),origin=np.array(p.origin))
    return v,parts

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path)
    p.add_argument('--export',action='store_true');p.add_argument('--preview',type=Path);args=p.parse_args()
    v,parts=create(args.jar,args.work)
    if args.preview:
        from render import render
        render.view(v.a[:v.h],[state(s) for s in v.names],render.Textures(args.jar),args.preview,'REX 远界异常交换站 · 总图驱动')
    if args.export:
        rows=[v.save(args.world),parts[-1].save(args.world)]
        rows[0]['modules']=[{'name':p.name,'title':p.title,'origin':p.origin,'size':[p.w,p.h,p.d]} for p in parts]
        rows[0]['pad_origin']=[35,0,1]
        (args.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'station':[v.w,v.h,v.d],'parts':[[p.name,[p.w,p.h,p.d],p.origin] for p in parts]}))

if __name__=='__main__':main()
