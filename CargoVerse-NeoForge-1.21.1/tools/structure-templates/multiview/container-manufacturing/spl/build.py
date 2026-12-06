"""SPL: ground-floor logistics and operations under an elevated open production deck."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from blocks import V,slab,stair

DARK='polished_deepslate';BEAM='deepslate_bricks';ORANGE='orange_concrete';WHITE='smooth_quartz'

def container(v,x,z,color):
    """Static vanilla block prop, not a container entity or an inventory."""
    body='orange_terracotta' if color=='orange' else 'light_gray_terracotta'
    rib=ORANGE if color=='orange' else 'quartz_bricks'
    v.box(x,2,z,x+4,5,z+8,body)
    v.box(x+1,3,z+1,x+3,4,z+7,'air')
    for xx in (x,x+4):
        for zz in range(z,z+9):
            if (zz-z)%2==0:v.box(xx,3,zz,xx,4,zz,rib)
        for zz in (z,z+8):v.box(xx,2,zz,xx,5,zz,DARK)
    for zz in range(z,z+9):
        v.box(x+1,5,zz,x+3,5,zz,rib if (zz-z)%2==0 else body)
    # Door face and external locking bars. These are not glass frames.
    v.box(x+1,3,z,x+3,4,z,rib)
    for xx in (x+1,x+3):v.box(xx,3,z-1,xx,4,z-1,'iron_bars')
    for xx in (x,x+4):v.put(xx,2,z,'yellow_terracotta')

def build(jar):
    v=V(32,31,jar,'open_yard_01','SPL 双层物流制造场 01')
    v.box(0,0,0,31,0,30,'stone_bricks')
    v.box(0,1,0,31,1,30,'polished_andesite')
    # A three-by-three pier grid leaves two wide ground-level logistics bays.
    for x in (0,13,27):
        for z in (0,14,29):
            v.box(x,2,z,x+1,7,z+1,DARK)
            v.box(x,2,z,x+1,2,z+1,ORANGE)
            v.box(x,4,z,x+1,4,z+1,WHITE)
    for x in (0,13,27):v.box(x,7,0,x+1,7,30,BEAM)
    for z in (0,14,29):v.box(0,7,z,28,7,z+1,BEAM)
    # Rear infill respects the whole ground machine slot, including its rear edge.
    for x in range(2,27):
        if 4<=x<=8 or 13<=x<=14:continue
        v.put(x,2,30,'stone_bricks')
        v.box(x,3,30,x,6,30,'light_gray_terracotta')
    # Full slab/roof structure, with no upper slab floating over an unfinished wall.
    v.box(0,8,0,28,8,30,'smooth_stone')
    for z in (0,30):v.box(0,7,z,28,7,z,ORANGE)
    for x in (0,28):v.box(x,7,1,x,7,29,ORANGE)
    v.box(4,8,1,27,8,24,'andesite')
    for x,z,dx,dz in ((5,2,1,1),(26,2,-1,1),(5,23,1,-1),(26,23,-1,-1)):
        for n in range(3):
            v.put(x+dx*n,8,z,'white_concrete');v.put(x,8,z+dz*n,'white_concrete')
    # Perimeter rails never enter X4..27 / Z1..24 / Y9..28 production air.
    for x in range(29):
        for z in (0,30):v.put(x,9,z,'iron_bars')
    for z in range(1,30):
        v.put(0,9,z,'iron_bars')
        if not 25<=z<=27:v.put(28,9,z,'iron_bars')
    posts=[(x,z) for x in (0,7,14,21,28) for z in (0,30)]
    posts += [(x,z) for x in (0,28) for z in (7,14,21)]
    for x,z in posts:
        v.put(x,9,z,DARK);v.put(x,10,z,ORANGE)
    for x,z in ((0,0),(28,0),(0,30),(28,30)):
        v.put(x,10,z,WHITE);v.put(x,11,z,ORANGE)
        v.put(x,12,z,'lantern[hanging=false,waterlogged=false]')
    # External stairs: seven actual steps, two full walkable columns, separate rails.
    for n in range(7):
        z=17+n;y=2+n
        v.box(29,2,z,30,y-1,z,BEAM)
        v.box(29,y,z,30,y,z,stair('polished_deepslate','south'))
        v.box(31,2,z,31,y,z,DARK);v.put(31,y+1,z,'iron_bars')
        if n in (0,3,6):v.put(31,y+1,z,ORANGE)
        v.path((29,z,30,z),y,f'侧梯第{n+1}级')
    v.box(29,8,24,31,8,30,'smooth_stone')
    v.box(29,7,24,31,7,24,BEAM);v.box(29,7,30,31,7,30,BEAM)
    v.box(31,2,24,31,7,24,DARK);v.box(31,2,30,31,7,30,DARK)
    for z in range(24,31):v.put(31,9,z,'iron_bars')
    for x in (29,30):
        v.put(x,9,24,'iron_bars');v.put(x,9,30,'iron_bars')
    # The landing's front railing must leave the two stair columns open.
    v.box(29,9,24,30,10,24,'air')
    for z in (24,30):v.put(31,9,z,DARK);v.put(31,10,z,ORANGE)
    # Ground operation and logistics props are separate from the rooftop generation volume.
    container(v,5,4,'orange');container(v,22,4,'white')
    for x in (4,10,21,27):
        for z in range(3,14):v.put(x,1,z,'yellow_terracotta' if z%2 else 'black_concrete')
    for x in (12,21):v.box(x,1,16,x,1,28,'white_concrete')
    for x in range(3,10):
        for z in (24,):v.put(x,1,z,'white_concrete')
    for x in (3,9):v.box(x,1,25,x,1,30,'white_concrete')
    # A small pallet stack and an unconfigured work counter remain outside all routes.
    for x,z in ((23,21),(25,21),(23,23)):
        v.box(x,2,z,x+1,2,z+1,slab('spruce',half='bottom'))
    v.box(23,2,27,26,2,28,'spruce_planks')
    v.box(23,3,27,26,3,28,slab('spruce',half='bottom'))
    v.put(26,3,28,ORANGE)  # Full-height lamp plinth beside the lower countertop.
    v.put(26,4,28,'lantern[hanging=false,waterlogged=false]')
    # Fixtures hang from explicit ceiling supports between piers, outside device reserve.
    for x,z in ((7,2),(20,2),(7,16),(20,16),(11,26),(23,25)):
        v.put(x,7,z,BEAM);v.put(x,6,z,'chain[axis=y,waterlogged=false]')
        assert v.get(x,5,z)=='air'
        v.put(x,5,z,'lantern[hanging=true,waterlogged=false]')
    # Ground connector differs from prior yards because the middle pier needs its own bay.
    v.box(15,1,0,20,1,0,'smooth_stone')
    v.box(0,1,7,0,1,10,stair('stone_brick','east'))
    assert not np.any(v.a[9:29,1:25,4:28]),'upper 24x20x24 production air'
    assert not np.any(v.a[2:6,25:31,4:9]),'ground 5x4x6 machine bay'
    assert not np.any(v.a[2:6,25:30,15:21]),'ground operating area'
    v.path((15,0,20,29),1,'中央通道与操作位')
    v.path((2,2,4,24),1,'左侧人员通道');v.path((1,7,4,10),1,'左侧入口')
    v.path((15,16,30,16),1,'中央通道至楼梯下口');v.path((29,24,30,29),8,'二层梯顶平台')
    v.path((1,25,30,27),8,'二层后侧通路');v.path((1,1,3,27),8,'二层左侧通路')
    v.reserve('二层生成净空',[4,9,1,27,28,24]);v.reserve('首层制造台设备位',[4,2,25,8,5,30])
    v.reserve('首层操作位',[15,2,25,20,5,29])
    v.zone('二层露天生产面',[4,1,27,24]);v.zone('首层设备位',[4,25,8,30])
    v.zone('首层操作位',[15,25,20,29]);v.zone('右侧楼梯',[29,17,31,23])
    v.levels=[1,8];v.entry=[17,1,0];v.finish()
    physical_height=v.h;v.h=29
    return v,physical_height

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    v,height=build(args.jar);row=v.save(args.world)
    row.update(physical_height=height,manufacturer='spl',loading_id='cargoverse:common/container_manufacturing/spl/open_yard_01')
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'size':row['size'],'physical_height':height,'loading_id':row['loading_id']},ensure_ascii=False))

if __name__=='__main__':main()
