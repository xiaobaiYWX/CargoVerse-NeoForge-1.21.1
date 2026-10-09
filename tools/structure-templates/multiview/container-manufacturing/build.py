"""BDS container workyard 01, classified from the approved first annex."""
import argparse, json
from pathlib import Path
import numpy as np
from blocks import V, slab, stair

F=1
STONE='stone_bricks'; DARK='polished_deepslate'; POST='deepslate_bricks'
COPPER='waxed_weathered_cut_copper'; YELLOW='yellow_terracotta'

def build(jar):
    v=V(31,31,jar,'open_yard_01','BDS 货柜生产附属结构 01 · 露天制造场')
    v.box(0,0,0,30,0,30,STONE)
    v.box(0,F,0,30,F,30,'smooth_stone')
    v.box(1,F,1,29,F,29,'polished_andesite')
    # Factory marking belongs to the floor, never the clear volume above it.
    for x in range(3,29):
        for z in (0,25):v.put(x,F,z,YELLOW if (x//2)%2==0 else 'black_concrete')
    for z in range(26):
        for x in (3,28):v.put(x,F,z,YELLOW if (z//2)%2==0 else 'black_concrete')
    for x,z,dx,dz in ((5,2,1,1),(26,2,-1,1),(5,23,1,-1),(26,23,-1,-1)):
        for n in range(3):
            v.put(x+dx*n,F,z,'yellow_concrete');v.put(x,F,z+dz*n,'yellow_concrete')
    # Boundary railing, with one six-wide attachment and a four-wide service opening.
    for x in range(31):
        for z in (0,30):
            if z==0 and 13<=x<=18:continue
            if z==30 and 3<=x<=8:continue # Full equipment depth remains empty.
            v.put(x,2,z,'iron_bars')
    for z in range(1,30):
        for x in (0,30):
            if x==0 and 13<=z<=16:continue
            v.put(x,2,z,'iron_bars')
    for x in (0,30):
        for z in (0,10,20,30):
            v.box(x,0,z,x,3,z,POST);v.put(x,4,z,slab('polished_deepslate'))
    for x in (12,19):
        v.box(x,0,0,x,2,0,POST);v.put(x,3,0,slab('polished_deepslate'))
    # Flush primary attachment, optional stair approach on the left boundary.
    v.box(13,F,0,18,F,0,'smooth_stone')
    v.box(0,F,13,0,F,16,stair('stone_brick','east'))
    # Rear canopy is wholly outside Z=1..24 of the open production square.
    v.box(2,F,26,20,F,30,'smooth_stone')
    for x in (0,10,18):
        for z in (25,30):
            v.box(x,2,z,x,7,z,POST)
            v.put(x,2,z,DARK);v.put(x,6,z,'polished_basalt[axis=y]')
    for z in (25,30):v.box(0,7,z,20,7,z,DARK)
    for x in (0,10,18):v.box(x,7,25,x,7,30,DARK)
    for z in range(25,31):
        # Continuous backing removes the slab/full-block slit at the gentle pitch.
        for x in range(21):
            if v.get(x,7,z)=='air':v.put(x,7,z,COPPER)
            v.put(x,8,z,slab(COPPER) if z<28 else COPPER)
    for x in (0,10,18,20):
        v.box(x,8,25,x,8,30,COPPER)
        v.box(x,9,25,x,9,30,slab(COPPER))
    # The equipment bay X=4..8 stays open through all six rows, including the rear.
    v.box(11,2,30,17,5,30,STONE)
    v.box(13,3,30,15,4,30,DARK);v.put(14,4,30,YELLOW)
    # Blank architectural sign wall in the back-right reserve, no fictitious device.
    v.box(22,2,29,28,4,29,STONE)
    v.box(23,3,29,27,4,29,'gray_concrete')
    for x in (21,29):
        v.box(x,2,29,x,5,29,POST)
        v.put(x,3,28,'orange_terracotta')
    v.box(22,5,29,28,5,29,slab('stone_brick'))
    # Four lamps sit under cantilevered brackets beside continuous corner pillars.
    lights=[]
    for x in (0,30):
        for z in (0,30):
            dx=1 if x==0 else -1
            v.box(x,2,z,x,7,z,POST)
            for n in (1,2):v.put(x+dx*n,7,z,DARK)
            assert v.get(x+dx*2,6,z)=='air',('chain collision',x,z)
            v.put(x+dx*2,6,z,'chain[axis=y,waterlogged=false]')
            lights.append((x+dx*2,5,z,True))
    for x in (6,14):lights.append((x,6,25,True))
    # Shelf brackets and the canopy grid are never replaced by lamps.
    for x,y,z,hang in lights:
        assert v.get(x,y,z)=='air',('lamp collision',x,y,z)
        assert v.get(x,y+1,z)!='air',('lamp support',x,y,z)
        v.put(x,y,z,'lantern[hanging=true,waterlogged=false]')
    # Limited authoring contracts, before export: the two real reserved volumes.
    assert not np.any(v.a[2:22,1:25,4:28]),'24×20×24 production clearance'
    assert not np.any(v.a[2:6,25:31,4:9]),'5×4×6 equipment reservation'
    v.path((1,1,2,29),F,'左侧人员通道内沿')
    v.path((11,26,17,28),F,'棚下操作位')
    v.reserve('户外货柜生成空间',[4,2,1,27,21,24])
    v.reserve('制造台设备位',[4,2,25,8,5,30])
    v.reserve('棚下操作位',[11,2,26,17,5,28])
    v.zone('露天生产面',[4,1,27,24]);v.zone('设备棚',[0,25,20,30])
    v.levels=[1];v.entry=[15,1,0]
    v.finish()
    physical_height=v.h
    # Save twenty clear layers over the floor; this is still a <=32 module in all axes.
    v.h=22
    return v,physical_height

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    v,physical_height=build(args.jar)
    row=v.save(args.world);row['physical_height']=physical_height
    row['loading_id']='cargoverse:common/container_manufacturing/bds/open_yard_01'
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'file':row['file'],'size':row['size'],'physical_height':physical_height,'clear_space':[24,20,24]},ensure_ascii=False))

if __name__=='__main__':main()
