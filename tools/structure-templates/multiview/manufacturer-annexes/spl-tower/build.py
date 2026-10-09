"""12x18x12 circular SPL tower, glazed observation drum and internal four-flight stair."""
import argparse,json,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from blocks import V,slab,stair

DARK='polished_deepslate';WHITE='smooth_quartz';ORANGE='orange_concrete'

def disk(radius):
    return {(x,z) for x in range(12) for z in range(12) if (x-5.5)**2+(z-5.5)**2<=radius**2}

def border(cells):
    return {(x,z) for x,z in cells if any((x+dx,z+dz) not in cells for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)))}

def build(jar):
    v=V(12,12,jar,'control_tower_01','SPL 圆柱物流塔台 01')
    shaft=disk(4.45);shaft_wall=border(shaft)
    cabin=disk(5.25);cabin_wall=border(cabin)
    roof=disk(5.9);roof_edge=border(roof)
    for x,z in sorted(roof):v.put(x,0,z,'stone_bricks')
    for x,z in sorted(cabin):v.put(x,1,z,'polished_andesite')
    v.box(4,1,0,7,1,0,stair('stone_brick','south'))
    v.box(4,1,1,7,1,1,'smooth_stone')
    # Digital circle boundaries give a closed shell while preserving a six-wide
    # square stair core inside the curved exterior. No square outer bounding walls.
    for x,z in sorted(shaft_wall):
        v.box(x,2,z,x,11,z,WHITE)
        v.put(x,2,z,'polished_andesite');v.put(x,11,z,ORANGE)
    piers=((3,2),(2,3),(8,2),(9,3),(2,8),(3,9),(9,8),(8,9))
    for x,z in piers:v.box(x,1,z,x,11,z,DARK)
    for x,z in ((2,2),(9,2),(2,9),(9,9)):
        v.put(x,1,z,'deepslate_bricks')
        v.put(x,10,z,stair('polished_deepslate','south' if z<6 else 'north','top'))
        v.put(x,11,z,DARK)
    # The paired slit windows share exact local axes on each facade.
    for x in (4,7):v.box(x,6,2,x,9,2,'glass')
    for lo,hi in ((3,5),(8,10)):
        for x in (4,7):v.box(x,lo,9,x,hi,9,'glass')
        for x in (2,9):
            for z in (4,7):v.box(x,lo,z,x,hi,z,'glass')
    # Centered functional entrance: two ordinary hand-operable doors.
    for x in (4,7):v.box(x,2,2,x,4,2,ORANGE)
    v.box(5,4,2,6,4,2,DARK)
    for x,hinge in ((5,'left'),(6,'right')):
        for y,half in ((2,'lower'),(3,'upper')):
            v.put(x,y,2,f'birch_door[facing=north,half={half},hinge={hinge},open=false,powered=false]')
    v.box(3,5,0,8,5,2,slab('polished_deepslate',half='bottom'))
    # Interior full-height core supports the four staggered flights.
    v.box(5,2,4,6,11,6,'light_gray_terracotta')
    flights=[(3,4,[4,5,6],2,'south'),(7,8,[6,5,4],5,'north'),
             (3,4,[4,5,6],8,'south'),(7,8,[6,5],11,'north')]
    for index,(x1,x2,zs,y0,face) in enumerate(flights,1):
        for n,z in enumerate(zs):
            y=y0+n
            v.box(x1,y-1,z,x2,y-1,z,'stone_bricks')
            v.box(x1,y,z,x2,y,z,stair('polished_andesite',face))
            v.path((x1,z,x2,z),y,f'第{index}段楼梯第{n+1}级')
    v.box(3,4,7,8,4,8,'polished_andesite')
    v.box(3,7,3,8,7,3,'polished_andesite')
    v.box(3,10,7,8,10,8,'polished_andesite')
    # Expanded circular cabin and eaves follow concentric stepped voxel outlines.
    for x,z in sorted(cabin):v.put(x,12,z,'polished_andesite' if (x,z) in cabin_wall else 'smooth_stone')
    # Explicit stair opening preserves two air blocks above the upper landing/flight.
    v.box(3,12,7,8,12,8,'air')
    v.box(3,12,6,4,12,6,'air')
    v.box(7,12,6,8,12,6,'air')
    # Restore the final stair geometry where the slab would otherwise overwrite it.
    v.box(7,12,5,8,12,5,stair('polished_andesite','north'))
    for x,z in sorted(cabin_wall):v.box(x,13,z,x,15,z,'glass')
    for x,z in ((2,2),(9,2),(2,9),(9,9)):v.box(x,13,z,x,15,z,DARK)
    for x,z in sorted(roof):
        v.put(x,16,z,ORANGE if (x,z) in roof_edge else 'smooth_stone')
        v.put(x,17,z,slab('smooth_stone',half='bottom'))
    # Internal stairwell guardrails only; the observation glass has no iron grid.
    guards=[(3,5),(4,5),(5,6),(6,6),(6,5)]
    guards += [(2,z) for z in (6,7,8)]+[(x,9) for x in range(3,9)]+[(9,z) for z in range(5,9)]
    for x,z in guards:
        assert v.get(x,12,z)!='air','guard needs an actual floor'
        if v.get(x,13,z)=='air':v.put(x,13,z,'iron_bars')
    # Fixture sockets are known air positions, never overwritten wall or column cells.
    for x in (4,7):
        assert v.get(x,4,1)=='air' and v.get(x,3,1)=='air'
        v.put(x,4,1,'chain[axis=y,waterlogged=false]')
        v.put(x,3,1,'lantern[hanging=true,waterlogged=false]')
    for x,z in ((2,1),(10,2),(9,10),(1,9),(3,3),(8,3)):
        assert v.get(x,15,z)=='air' and v.get(x,16,z)!='air'
        v.put(x,15,z,'lantern[hanging=true,waterlogged=false]')
    # Only critical build-time route checks, before export; doors are intentionally
    # excluded because opening their vanilla blockstate provides passage.
    v.path((5,0,6,1),1,'入口台阶');v.path((3,3,8,3),1,'入口至楼梯')
    v.path((3,8,8,8),4,'第一休息平台');v.path((3,3,8,3),7,'第二休息平台')
    v.path((3,8,8,8),10,'第三休息平台');v.path((3,3,8,4),12,'上层观察室操作区')
    v.reserve('观察室主要操作空间',[3,13,3,8,14,4])
    v.zone('圆柱塔身外接范围',[2,2,9,9]);v.zone('环形观察室外接范围',[1,1,10,10])
    v.levels=[1,7,12];v.entry=[5,1,0];v.finish()
    assert (v.w,v.h,v.d)==(12,18,12),'all eaves and fixtures included'
    return v

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    v=build(args.jar);row=v.save(args.world)
    row.update(manufacturer='spl',loading_id='cargoverse:common/manufacturer_annexes/spl/control_tower_01')
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'size':row['size'],'loading_id':row['loading_id']},ensure_ascii=False))

if __name__=='__main__':main()
