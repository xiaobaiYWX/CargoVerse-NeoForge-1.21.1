"""VBS revision: one open upper deck, flat production floor and planted lower/peripheral zones."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from blocks import V,stair

WHITE='smooth_quartz';LIME='lime_concrete';FENCE='oak_fence'
LEAF='oak_leaves[distance=1,persistent=true,waterlogged=false]'
AZALEA='flowering_azalea_leaves[distance=1,persistent=true,waterlogged=false]'

def build(jar):
    v=V(32,31,jar,'open_yard_01','VBS 绿植高台制造场 01')
    v.box(0,0,0,31,0,30,'stone_bricks')
    v.box(0,1,0,31,1,30,'polished_andesite')
    for x,z,dx,dz in ((5,2,1,1),(26,2,-1,1),(5,23,1,-1),(26,23,-1,-1)):
        for n in range(3):
            v.put(x+dx*n,1,z,'white_concrete');v.put(x,1,z+dz*n,'white_concrete')
    for z in (4,9,14,19):
        for x in (3,28):v.put(x,1,z,LIME)
    # Small, real plant blocks on the outside edge, never in the production square.
    boundary=[(0,z) for z in range(1,25) if not 13<=z<=16]
    boundary += [(31,z) for z in range(1,18)]
    boundary += [(x,0) for x in list(range(1,12))+list(range(20,31))]
    for i,(x,z) in enumerate(boundary):
        v.put(x,1,z,'coarse_dirt')
        if i%7==3:
            v.put(x,2,z,'large_fern[half=lower]');v.put(x,3,z,'large_fern[half=upper]')
        elif i%7==4:v.put(x,2,z,'oxeye_daisy')
        else:
            v.put(x,2,z,AZALEA if i%5==0 else LEAF)
            if i%7 not in (0,6):v.put(x,3,z,LEAF)
    v.box(13,1,0,18,1,0,'smooth_stone')
    v.box(0,1,13,0,1,16,stair('stone_brick','east'))
    for x,z in ((0,0),(12,0),(19,0),(31,0),(0,10),(0,20),(31,10),(31,17)):
        v.put(x,1,z,'stone_bricks');v.put(x,2,z,WHITE);v.put(x,3,z,LIME)
        v.put(x,4,z,'lantern[hanging=false,waterlogged=false]')
    # Lower rear planting bed. Its left edge stops beyond the dry operating aisle.
    v.box(15,2,26,27,2,30,'stone_bricks')
    v.box(16,2,27,26,2,29,'coarse_dirt')
    for x in range(16,27):
        for z in range(27,30):
            if z==27 and x in (17,21,25):
                v.put(x,3,z,'large_fern[half=lower]');v.put(x,4,z,'large_fern[half=upper]')
            elif z==27 and x in (18,22,26):v.put(x,3,z,'lily_of_the_valley')
            else:
                top=4 if (x+z)%4==0 else 5
                for y in range(3,top+1):v.put(x,y,z,AZALEA if (x+y+z)%5==0 else LEAF)
    # A small planted corner at the rear left stays away from the machine footprint.
    for x in (1,2):
        for z in (28,29):
            v.put(x,1,z,'coarse_dirt');v.put(x,2,z,'fern')
            if x==1:v.put(x,2,z,LEAF);v.put(x,3,z,LEAF)
    # Continuous simple frame, with a real six-block-deep upper operations deck.
    for x1,x2 in ((0,1),(10,11),(22,23),(30,31)):
        for z in (25,30):
            v.box(x1,2,z,x2,2,z,'stone_bricks')
            v.box(x1,3,z,x2,6,z,'stripped_oak_log[axis=y]')
    for z in (25,30):v.box(0,6,z,31,6,z,'stripped_oak_log[axis=x]')
    v.box(0,7,25,31,7,30,'oak_planks')
    for z in (25,30):v.box(0,7,z,31,7,z,WHITE)
    for x in (0,31):v.box(x,7,26,x,7,29,WHITE)
    # Offset hanging lights avoid piers, machine slot and dry operator reserve.
    for x in (2,14,27):
        v.put(x,6,26,'oak_planks')
        assert v.get(x,5,26)=='air'
        v.put(x,5,26,'lantern[hanging=true,waterlogged=false]')
    for x in range(32):
        if x<29:v.put(x,8,25,FENCE)
        v.put(x,8,30,FENCE)
    for z in range(26,30):
        for x in (0,31):v.put(x,8,z,FENCE)
    for x,z in ((0,25),(6,25),(12,25),(18,25),(24,25),(28,25),
                (0,30),(6,30),(12,30),(18,30),(24,30),(31,30)):
        v.put(x,8,z,WHITE);v.put(x,9,z,LIME)
        v.put(x,10,z,'lantern[hanging=false,waterlogged=false]')
    # Side staircase uses two full walkable columns plus two separate guardrails.
    for n in range(6):
        z=19+n;y=2+n
        v.box(29,2,z,30,y-1,z,'stone_bricks')
        v.box(29,y,z,30,y,z,stair('oak','south'))
        for x in (28,31):
            v.box(x,2,z,x,y,z,'stone_bricks')
            v.put(x,y+1,z,FENCE)
        v.path((29,z,30,z),y,f'侧梯第{n+1}级')
    # Explicit fence states, with all neighbors authored already.
    for y,z,x in np.argwhere(v.a==v.ids[FENCE]):
        props=[]
        for side,dx,dz in [('north',0,-1),('east',1,0),('south',0,1),('west',-1,0)]:
            props.append(f'{side}={str(v.get(x+dx,y,z+dz)!="air").lower()}')
        v.put(int(x),int(y),int(z),FENCE+'['+','.join(props)+',waterlogged=false]')
    assert not np.any(v.a[2:22,1:25,4:28]),'24x20x24 production air'
    assert not np.any(v.a[2:6,25:31,4:9]),'machine bay'
    assert not np.any(v.a[2:6,26:30,10:14]),'dry ground operator space'
    assert not np.any(v.a[8:12,26:30,2:30]),'open second-floor operation area'
    v.path((1,1,3,24),1,'侧面通路');v.path((13,0,18,0),1,'六格正面接口')
    v.path((10,26,13,29),1,'首层干燥操作位');v.path((29,18,30,18),1,'侧梯下口')
    v.path((29,25,30,29),7,'梯顶接合');v.path((2,26,29,29),7,'二层开放操作台')
    v.reserve('货柜生成净空',[4,2,1,27,21,24]);v.reserve('首层制造台设备位',[4,2,25,8,5,30])
    v.reserve('首层操作位',[10,2,26,13,5,29]);v.reserve('二层开放操作空间',[2,8,26,29,11,29])
    v.zone('平地生产面',[4,1,27,24]);v.zone('首层设备位',[4,25,8,30])
    v.zone('首层绿植区',[15,26,27,30]);v.zone('二层开放平台',[0,25,31,30]);v.zone('侧梯',[28,19,31,24])
    v.levels=[1,7];v.entry=[15,1,0];v.finish()
    physical_height=v.h;v.h=22
    return v,physical_height

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    v,height=build(args.jar);row=v.save(args.world)
    row.update(physical_height=height,manufacturer='vbs',loading_id='cargoverse:common/container_manufacturing/vbs/open_yard_01')
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'size':row['size'],'physical_height':height,'loading_id':row['loading_id']},ensure_ascii=False))

if __name__=='__main__':main()
