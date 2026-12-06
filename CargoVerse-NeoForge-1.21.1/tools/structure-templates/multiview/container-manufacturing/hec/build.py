"""HEC flat protective canopy and twin exhaust plinth, following the single concept board."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from blocks import V,slab,stair

GRAY='stone_bricks';DARK='polished_blackstone_bricks';RED='red_terracotta'

def build(jar):
    v=V(31,31,jar,'open_yard_01','HEC 红檐防护制造场 01')
    v.box(0,0,0,30,0,30,GRAY)
    v.box(0,1,0,30,1,30,'smooth_stone')
    v.box(1,1,1,29,1,29,'polished_andesite')
    v.box(4,1,1,27,1,24,'andesite')
    # Flush red/white boundary outside the clear square, as in the master image.
    for x in range(3,29):
        for z in (0,25):v.put(x,1,z,RED if ((x+z)//2)%2 else 'white_concrete')
    for z in range(26):
        for x in (3,28):v.put(x,1,z,RED if ((x+z)//2)%2 else 'white_concrete')
    for x,z,dx,dz in ((5,2,1,1),(26,2,-1,1),(5,23,1,-1),(26,23,-1,-1)):
        for n in range(3):
            v.put(x+dx*n,1,z,'white_concrete');v.put(x,1,z+dz*n,'white_concrete')
    # Low perimeter, with front six-block connection and side four-block pedestrian entry.
    for x in range(31):
        if not 13<=x<=18:v.put(x,2,0,'iron_bars')
    for z in range(1,25):
        v.put(30,2,z,'iron_bars')
        if not 13<=z<=16:v.put(0,2,z,'iron_bars')
    v.box(13,1,0,18,1,0,'smooth_stone')
    v.box(0,1,13,0,1,16,stair('stone_brick','east'))
    for x,z in ((0,0),(12,0),(19,0),(30,0),(0,8),(30,8),(0,20),(30,20),(30,25)):
        v.put(x,2,z,DARK);v.put(x,3,z,RED)
        # Solid cap directly supports a lantern in its own air cell.
        v.put(x,4,z,DARK)
        assert v.get(x,5,z)=='air'
        v.put(x,5,z,'lantern[hanging=false,waterlogged=false]')
    # Rear canopy: continuous load-bearing columns, an uninterrupted flat deck,
    # and half-block lip directly resting on that deck. No roof above Z<25.
    for x1,x2 in ((0,0),(10,11),(22,23)):
        for z in (25,30):v.box(x1,2,z,x2,7,z,DARK)
    for z in (25,30):v.box(0,7,z,23,7,z,RED)
    for x in (0,23):v.box(x,7,25,x,7,30,DARK)
    v.box(0,8,25,23,8,30,GRAY)
    for x in range(24):
        for z in (25,30):v.put(x,9,z,slab('stone_brick'))
    for z in range(26,30):
        for x in (0,23):v.put(x,9,z,slab('stone_brick'))
    for x in (0,23):
        for z in (25,30):v.put(x,9,z,DARK)
    # Left equipment bay is open all the way to the rear. Right bay has a solid
    # shield wall with one continuous inspection band and a red lower fascia.
    v.box(12,2,30,21,6,30,GRAY)
    v.box(13,3,30,20,3,30,RED)
    v.box(13,4,30,20,4,30,'glass')
    v.box(23,2,27,23,6,29,GRAY)
    # Lamps hang from small soffit supports offset from every structural column.
    for x in (2,13,21):
        v.put(x,7,26,DARK)
        assert v.get(x,6,26)=='air'
        v.put(x,6,26,'lantern[hanging=true,waterlogged=false]')
    # Utility corner is confined to the six-block service strip. A stepped rear
    # wall and two capped stacks stand on their own raised masonry base.
    v.box(24,2,26,30,2,30,GRAY)
    v.box(25,3,27,29,3,29,'polished_andesite')
    for x in range(24,31):
        height=7 if x<=28 else (6 if x==29 else 4)
        v.box(x,3,30,x,height,30,GRAY)
        v.put(x,height+1,30,slab('stone_brick'))
    for x in (25,28):
        v.box(x,4,28,x+1,11,29,DARK)
        v.box(x,9,28,x+1,9,29,RED)
        v.box(x,11,28,x+1,11,29,'chiseled_polished_blackstone')
        v.box(x,12,28,x+1,12,29,slab('stone_brick'))
        # Attached louver-like grates sit on the exterior of the stack, not in a window.
        for xx in (x,x+1):v.put(xx,10,27,'iron_trapdoor[facing=south,half=bottom,open=true,powered=false,waterlogged=false]')
    # Essential authoring contracts, before the single NBT export.
    assert not np.any(v.a[2:22,1:25,4:28]),'24x20x24 production clearance'
    assert not np.any(v.a[2:6,25:31,4:9]),'5x4x6 machine installation slot'
    assert not np.any(v.a[2:6,26:29,13:22]),'operator space'
    v.path((1,1,3,24),1,'三格侧通道')
    v.path((13,26,21,28),1,'棚下操作位')
    v.reserve('货柜生成净空',[4,2,1,27,21,24])
    v.reserve('制造台设备位',[4,2,25,8,5,30])
    v.reserve('操作空间',[13,2,26,21,5,28])
    v.zone('露天生产面',[4,1,27,24]);v.zone('红檐防护棚',[0,25,23,30]);v.zone('排气构筑物',[24,26,30,30])
    v.levels=[1];v.entry=[15,1,0];v.finish()
    physical_height=v.h;v.h=22
    return v,physical_height

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    v,physical_height=build(args.jar);row=v.save(args.world)
    row.update(physical_height=physical_height,manufacturer='hec',loading_id='cargoverse:common/container_manufacturing/hec/open_yard_01')
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'size':row['size'],'physical_height':physical_height,'loading_id':row['loading_id']},ensure_ascii=False))

if __name__=='__main__':main()
