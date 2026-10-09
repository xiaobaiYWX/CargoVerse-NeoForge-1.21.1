"""HEC pipe-and-tank courts authored against one paired concept board."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from blocks import V,slab,stair,wall

DARK='polished_blackstone_bricks'
COPPER='waxed_exposed_cut_copper'
GRATE='waxed_exposed_copper_grate[waterlogged=false]'
BULB='waxed_copper_bulb[lit=true,powered=false]'

def ring(v,r,y,s):
    x1,z1,x2,z2=r
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            if x in (x1,x2) or z in (z1,z2):v.put(x,y,z,s)

def rail(v,axis,k,start,end,y=2,material='stone_brick'):
    for n in range(start,end+1):
        p={'west':'low' if n>start else 'none','east':'low' if n<end else 'none'} if axis=='x' else {'north':'low' if n>start else 'none','south':'low' if n<end else 'none'}
        x,z=(n,k) if axis=='x' else (k,n)
        v.put(x,y,z,wall(material,up=n in (start,end) or (n-start)%4==0,**p))

def tank(v,cz):
    # Five-block cylinder, stepped supported cap, no square silo hidden beneath.
    for dx in range(-2,3):
        for dz in range(-2,3):
            if abs(dx)==2 and abs(dz)==2:continue
            x,z=4+dx,cz+dz
            v.put(x,2,z,DARK)
            if max(abs(dx),abs(dz))==2:
                for y in range(3,7):v.put(x,y,z,'red_terracotta' if y==4 else 'white_concrete')
                face='east' if dx==-2 else 'west' if dx==2 else 'south' if dz==-2 else 'north'
                v.put(x,7,z,stair('smooth_quartz',face))
            else:
                v.put(x,6,z,'smooth_stone')
                v.put(x,7,z,'smooth_stone')
                v.put(x,8,z,slab('smooth_stone'))
    v.put(4,8,cz,COPPER)
    v.put(4,9,cz,'lever[face=floor,facing=north,powered=false]')
    # Valve on the tank face; adjacent shell remains continuous.
    v.put(4,4,cz-3,'lever[face=wall,facing=north,powered=false]')

def status(v,x,z):
    v.box(x,2,z,x,3,z,'stone_bricks')
    v.put(x,4,z,BULB)

def canopy(v,unloading):
    spans=[(9,18,7),(19,29,6)] if unloading else [(9,29,7)]
    for x1,x2,y in spans:
        v.box(x1,y,22,x2,y,28,'smooth_stone')
        v.box(x1,y+1,22,x2,y+1,28,slab('smooth_stone'))
        v.box(x1,y,22,x2,y,22,'red_concrete')
        for z in (22,28):v.box(x1,y-1,z,x2,y-1,z,DARK)
    for x in ((9,16,19,23,29) if unloading else (9,16,23,29)):
        roof=6 if unloading and x>=19 else 7
        for z in (22,28):v.box(x,2,z,x,roof-1,z,DARK)
    # The rear six-block opening leads to the road; glazing occupies other bays.
    for x1,x2 in ((10,15),(24,28)):
        y=4 if unloading and x1>=19 else 5
        v.box(x1,2,28,x2,y,28,'gray_stained_glass')
    if unloading:
        v.box(19,7,22,19,7,28,'smooth_stone')
        v.put(19,7,22,'red_concrete')
    for x in (12,26):
        y=5 if unloading and x>=19 else 6
        assert v.get(x,y,24)=='air'
        v.put(x,y,24,'end_rod[facing=down]')
    # Exposed small indicator cabinet, outside the two reserved equipment bays.
    v.box(10,2,26,11,2,27,COPPER)
    v.put(10,3,27,BULB)
    v.put(11,3,27,'lever[face=floor,facing=north,powered=false]')

def make_yard(jar,unloading=False):
    name='unloading_yard_01' if unloading else 'loading_yard_01'
    v=V(30,30,jar,name,'HEC '+('卸载场' if unloading else '装载场')+' 01')
    v.box(0,0,0,29,0,29,'stone_bricks')
    v.box(0,1,0,29,1,29,'polished_andesite')
    ring(v,(0,0,29,29),1,'stone_bricks')
    v.box(12,1,3,27,1,18,'andesite')
    ring(v,(11,2,28,19),1,'white_concrete')
    for x in range(16,24):
        for z in range(7,15):
            marked=(x in (16,17,22,23) or z in (7,8,13,14)) if unloading else (x in (19,20) or z in (10,11))
            if marked:v.put(x,1,z,'white_concrete')
    for x in (12,27):
        for z in (2,19):v.put(x,1,z,'red_concrete')
    for x,z in ((11,2),(28,2),(11,19),(28,19)):
        v.put(x,0,z,'redstone_block')
        v.put(x,1,z,'redstone_lamp[lit=true]')
    v.box(17,1,0,22,1,0,stair('stone_brick','south'))
    v.box(17,1,29,22,1,29,'smooth_stone')
    # Equipment strip, thin containment rails and pipes lie outside the pad.
    v.box(1,1,2,7,1,20,'smooth_stone')
    rail(v,'z',0,2,27);rail(v,'z',8,2,20)
    rail(v,'z',29,2,20);rail(v,'x',0,0,10);rail(v,'x',0,25,29)
    rail(v,'x',29,0,15);rail(v,'x',29,24,29)
    # Explicit perimeter corners, no unintended missing wall arms.
    v.put(0,2,29,wall('stone_brick',east='low'))
    v.put(29,2,29,wall('stone_brick',west='low'))
    for z in range(3,21):
        v.put(1,3,z,wall('polished_blackstone',north='low' if z>3 else 'none',south='low' if z<20 else 'none',up=z in (3,20)))
    for z in (3,9,17,20):
        v.put(1,2,z,'polished_blackstone')
        v.put(1,3,z,COPPER)
        v.put(0,3,z,'lever[face=wall,facing=west,powered=false]')
    if unloading:
        tank(v,17)
        v.box(2,2,8,6,2,12,DARK)
        v.box(2,3,8,6,5,12,GRATE)
        for x in (2,6):
            for z in (8,12):v.box(x,3,z,x,5,z,DARK)
        ring(v,(2,8,6,12),5,DARK)
        v.box(3,3,9,5,4,11,'air')
        v.put(4,2,4,'cauldron')
        for x,z in ((3,3),(5,3),(3,5),(5,5)):v.put(x,2,z,slab('polished_blackstone'))
    else:
        tank(v,9);tank(v,17)
        v.put(4,2,3,'polished_blackstone')
        v.put(4,3,3,'lever[face=floor,facing=north,powered=false]')
    for x,z in ((0,1),(8,1),(29,1),(16,29),(23,29)):status(v,x,z)
    canopy(v,unloading)
    # Define functional spaces before export; final NBT is not iteratively edited.
    for label,b in [('露天作业空腔',[12,2,3,27,21,18]),('设备位',[24,2,23,26,4,27]),('操作位',[20,2,23,22,4,27])]:
        x1,y1,z1,x2,y2,z2=b
        assert not np.any(v.a[y1:y2+1,z1:z2+1,x1:x2+1]),label
        v.reserve(label,b)
    for r,label in [((9,2,11,20),'三格左侧维护通路'),((9,21,28,21),'棚前横向通路'),
                    ((20,20,22,29),'三格操作通路'),((17,29,22,29),'六格后侧道路接口'),
                    ((17,0,22,1),'正面台阶接入'),((24,20,26,27),'设备安装接入')]:v.path(r,1,label)
    for label,r in [('16x16露天作业面',(12,3,27,18)),('管罐设备带',(1,2,7,20)),
                    ('设备位',(24,23,26,27)),('操作位',(20,23,22,27)),('后侧道路接口',(17,29,22,29))]:v.zone(label,r)
    v.levels=[1];v.entry=[19,1,29];v.finish()
    physical=v.h;v.h=22
    return v,physical

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    args.work.mkdir(parents=True,exist_ok=True)
    for unloading in (False,True):
        v,height=make_yard(args.jar,unloading);row=v.save(args.world)
        row.update(manufacturer='hec',physical_height=height,loading_id=f'cargoverse:common/cargo_yards/hec/{v.name}')
        (args.work/(v.name+'.json')).write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
        print(json.dumps({k:row[k] for k in ('size','physical_height','loading_id')},ensure_ascii=False))

if __name__=='__main__':main()
