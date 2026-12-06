"""DMC elevated control gallery; a flat court and a guarded side stair derived from the master."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from blocks import V,slab,stair

GRAY='polished_andesite';DARK='polished_blackstone_bricks';YELLOW='yellow_terracotta'

def build(jar):
    v=V(32,31,jar,'open_yard_01','DMC 二层监控制造场 01')
    v.box(0,0,0,31,0,30,'deepslate_bricks')
    v.box(0,1,0,31,1,30,'smooth_stone')
    v.box(1,1,1,30,1,29,GRAY)
    # Flush warning boundary preserves the complete open 24x24 production square.
    for x in range(3,29):
        for z in (0,25):v.put(x,1,z,'yellow_concrete' if (x+z)%2 else 'black_concrete')
    for z in range(26):
        for x in (3,28):v.put(x,1,z,'yellow_concrete' if (x+z)%2 else 'black_concrete')
    for x,z,dx,dz in ((5,2,1,1),(26,2,-1,1),(5,23,1,-1),(26,23,-1,-1)):
        for n in range(3):
            v.put(x+dx*n,1,z,'yellow_concrete');v.put(x,1,z+dz*n,'yellow_concrete')
    v.box(13,1,0,18,1,0,'smooth_stone')
    v.box(0,1,13,0,1,16,stair('stone_brick','east'))
    for x in range(32):
        if not 13<=x<=18:v.put(x,2,0,'iron_bars')
    for z in range(1,25):
        if not 13<=z<=16:v.put(0,2,z,'iron_bars')
        if z<19:v.put(31,2,z,'iron_bars')
    for x,z in ((0,0),(12,0),(19,0),(31,0),(0,8),(31,8),(0,20),(31,17)):
        v.put(x,2,z,DARK);v.put(x,3,z,YELLOW)
        assert v.get(x,4,z)=='air'
        v.put(x,4,z,'lantern[hanging=false,waterlogged=false]')
    # Solid piers and two continuous beams carry the upper floor. The left machine
    # slot remains open through its full six-block depth beneath these beams.
    for x1,x2 in ((0,1),(10,11),(22,23),(30,31)):
        for z in (25,30):
            v.box(x1,2,z,x2,6,z,DARK)
            for x in (x1,x2):v.put(x,2,z,YELLOW if x==x1 else DARK)
    for z in (25,30):v.box(0,6,z,31,6,z,DARK)
    v.box(0,7,25,31,7,30,'smooth_stone')
    for z in (25,30):v.box(0,7,z,31,7,z,'polished_deepslate')
    # Lower-level lighting is offset from both columns and reserved equipment.
    for x in (2,12,21):
        v.put(x,6,27,DARK)
        assert v.get(x,5,27)=='air'
        v.put(x,5,27,'lantern[hanging=true,waterlogged=false]')
    # Cabin has three mirrored window bays (3,4,3 wide), rather than random cuts.
    v.box(13,8,27,26,11,30,GRAY)
    v.box(14,8,28,25,11,29,'air')
    for z in (27,30):
        for x1,x2 in ((14,16),(18,21),(23,25)):
            v.box(x1,9,z,x2,11,z,'glass')
        for x in (13,17,22,26):v.box(x,8,z,x,12,z,DARK)
    for x in (13,26):
        v.box(x,9,28,x,11,29,'glass')
        for z in (27,30):v.put(x,10,z,YELLOW)
    # East doorway faces the stair landing, with headroom continuous to the cabin.
    v.box(26,8,28,26,11,29,'air')
    v.box(13,12,27,26,12,30,GRAY)
    v.box(13,13,27,26,13,30,slab('stone_brick'))
    for x in (16,23):
        assert v.get(x,11,29)=='air'
        v.put(x,11,29,'lantern[hanging=true,waterlogged=false]')
    # Open upper deck at left and balcony in front of the room; all above Z>=25.
    for x in range(32):
        if x<29:v.put(x,8,25,'iron_bars')
        if x<13 or x>26:v.put(x,8,30,'iron_bars')
    for z in range(26,30):
        for x in (0,31):v.put(x,8,z,'iron_bars')
    for x,z in ((0,25),(5,25),(10,25),(16,25),(22,25),(28,25),(0,30),(6,30),(12,30),(31,30)):
        v.put(x,8,z,DARK);v.put(x,9,z,YELLOW)
    # The reference's right-side stair needs four horizontal columns: two for
    # actual passage and two for guardrails. Hence width=32 rather than 31.
    for n in range(6):
        z=19+n;y=2+n
        v.box(29,2,z,30,y-1,z,GRAY)
        v.box(29,y,z,30,y,z,stair('polished_andesite','south'))
        for x in (28,31):
            v.box(x,2,z,x,y,z,DARK)
            v.put(x,y+1,z,'iron_bars')
            if n in (0,5):v.put(x,y+1,z,YELLOW)
        v.path((29,z,30,z),y,f'外梯第{n+1}级')
    # Upper right landing joins the gallery and the cabin entry without a rail
    # across the stair mouth. Far edge posts are outside the two-wide route.
    v.box(29,7,25,30,7,26,'smooth_stone')
    # Only essential construction contracts before the single NBT write.
    assert not np.any(v.a[2:22,1:25,4:28]),'24x20x24 production volume'
    assert not np.any(v.a[2:6,25:31,4:9]),'ground-floor machine space'
    assert not np.any(v.a[2:5,26:30,13:21]),'ground-level operating route'
    # Lamps occupy the ceiling-adjacent layer only; reserve the usable control area below.
    assert not np.any(v.a[8:11,28:30,14:26]),'upper control space'
    v.path((13,0,18,0),1,'主接合口')
    v.path((1,1,3,24),1,'地面侧通道')
    v.path((29,18,30,18),1,'外梯底部')
    v.path((29,25,30,27),7,'二层梯顶平台')
    v.path((26,28,30,29),7,'梯顶至控制室入口')
    v.path((2,26,12,29),7,'二层开放操作台')
    v.path((14,28,25,29),7,'控制室操作空间')
    v.reserve('货柜生成净空',[4,2,1,27,21,24]);v.reserve('首层制造台设备位',[4,2,25,8,5,30])
    v.reserve('首层操作位',[13,2,26,20,4,29]);v.reserve('二层控制室操作位',[14,8,28,25,10,29])
    v.zone('平地露天生产面',[4,1,27,24]);v.zone('首层设备区',[0,25,23,30])
    v.zone('二层开放操作台',[1,26,12,29]);v.zone('二层控制室',[13,27,26,30]);v.zone('侧梯',[28,19,31,24])
    v.levels=[1,7];v.entry=[15,1,0];v.finish()
    physical_height=v.h;v.h=22
    return v,physical_height

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    v,height=build(args.jar);row=v.save(args.world)
    row.update(physical_height=height,manufacturer='dmc',loading_id='cargoverse:common/container_manufacturing/dmc/open_yard_01')
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'size':row['size'],'physical_height':height,'loading_id':row['loading_id']},ensure_ascii=False))

if __name__=='__main__':main()
