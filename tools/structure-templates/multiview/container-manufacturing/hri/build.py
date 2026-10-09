"""HRI lowered production court with raised equipment and observation terraces."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from blocks import V,slab,stair

GRAY='polished_andesite';DARK='polished_deepslate';BLUE='blue_concrete'
PANE='light_gray_stained_glass_pane'

def build(jar):
    v=V(31,31,jar,'open_yard_01','HRI 下沉观察制造场 01')
    v.box(0,0,0,30,0,30,'stone_bricks')
    v.box(0,1,0,30,1,30,'smooth_stone')
    v.box(4,1,1,27,1,24,'andesite')
    # The production square and front cargo interface remain level. Only the
    # peripheral paths and rear terrace rise by two blocks.
    for x1,z1,x2,z2 in ((0,0,3,30),(28,0,30,30),(0,25,30,30)):
        v.box(x1,2,z1,x2,2,z2,'deepslate_bricks')
        v.box(x1,3,z1,x2,3,z2,GRAY)
    for x1,x2 in ((4,12),(19,27)):
        v.box(x1,2,0,x2,2,0,BLUE);v.box(x1,3,0,x2,3,0,GRAY)
    for x in (3,28):v.box(x,2,1,x,2,24,BLUE)
    v.box(4,2,25,27,2,25,BLUE)
    for x,z,dx,dz in ((5,2,1,1),(26,2,-1,1),(5,23,1,-1),(26,23,-1,-1)):
        for n in range(3):
            v.put(x+dx*n,1,z,'white_concrete');v.put(x,1,z+dz*n,'white_concrete')
    for x,z in ((15,1),(15,24),(4,12),(27,12)):v.put(x,1,z,BLUE)
    # Recessed wall lights have a solid backing and never touch structural piers.
    for x in (3,28):
        for z in (5,12,20):v.put(x,2,z,'sea_lantern')
    for x in (6,21):v.put(x,2,25,'sea_lantern')
    # Glass balustrades at the two terrace levels; leave equipment and steps clear.
    for x in range(31):
        if not 13<=x<=18:v.put(x,4,0,PANE)
        if not 4<=x<=8:v.put(x,4,30,PANE)
    for z in range(1,25):
        for x in (0,3,28,30):
            if x==0 and 13<=z<=16:continue
            v.put(x,4,z,PANE)
    # Solid ends of the front balustrade don't encroach on the six-block opening.
    for x in (0,3,12,19,28,30):v.put(x,4,0,GRAY)
    # Four-wide left entrance: local floor Y1 -> stairs Y2, Y3 -> landing Y3.
    for z in range(13,17):
        v.put(0,2,z,stair('polished_andesite','east'));v.put(0,3,z,'air')
        v.put(1,3,z,stair('polished_andesite','east'))
    # Three-wide rear stair remains fully outside the 24x24 production rectangle.
    for x in range(10,13):
        v.put(x,2,25,stair('polished_andesite','south'));v.put(x,3,25,'air')
        v.put(x,3,26,stair('polished_andesite','south'))
    # Slim equipment canopy. The full machine slot is raised to Y4..7 and stays
    # open at the rear; no railing, lamps or columns consume its installation depth.
    for x in (0,9):
        for z in (25,30):v.box(x,4,z,x,9,z,DARK)
    v.box(0,9,25,9,9,30,'smooth_stone')
    v.box(0,9,25,9,9,25,BLUE)
    v.box(0,10,25,9,10,30,slab('smooth_stone'))
    for x in (2,7):
        assert v.get(x,8,27)=='air'
        v.put(x,8,27,'sea_lantern')
    # Compact glass observation cabin, with a west-side entrance directly facing
    # the stair landing. Repeated window bays use the same local dimensions.
    v.box(14,4,25,25,8,30,'glass')
    v.box(15,4,26,24,8,29,'air')
    for z in (25,30):
        v.box(14,4,z,25,4,z,GRAY)
        for x in (14,18,22,25):v.box(x,4,z,x,9,z,DARK)
    for x in (14,25):
        v.box(x,4,26,x,4,29,GRAY)
        v.box(x,9,25,x,9,30,BLUE)
    # Two-wide, four-high opening and clear approach from the center stair.
    v.box(14,4,27,14,7,28,'air')
    v.box(14,9,25,25,9,30,BLUE)
    v.box(15,9,26,24,9,29,'smooth_stone')
    v.box(14,10,25,25,10,30,slab('smooth_stone'))
    for x in (17,22):v.put(x,8,28,'sea_lantern')
    # Small mast in its own raised corner, well beyond production clearance.
    v.box(28,4,28,29,5,29,GRAY)
    v.box(28,6,28,28,11,28,DARK)
    v.put(28,9,28,BLUE);v.put(28,12,28,'end_rod[facing=up]')
    v.put(28,13,28,'end_rod[facing=up]')
    for x in (27,29):
        v.put(x,10,28,GRAY);v.put(x,11,28,'end_rod[facing=up]')
    # Connect panes to actual adjacent cells, independently of the iron-bar helper.
    for y,z,x in np.argwhere(v.a==v.ids[PANE]):
        props=[]
        for side,dx,dz in [('north',0,-1),('east',1,0),('south',0,1),('west',-1,0)]:
            props.append(f'{side}={str(v.get(x+dx,y,z+dz)!="air").lower()}')
        v.put(int(x),int(y),int(z),PANE+'['+','.join(props)+',waterlogged=false]')
    # A small set of authoring contracts, no export/reload repair loop.
    assert not np.any(v.a[2:22,1:25,4:28]),'production clearance'
    assert not np.any(v.a[4:8,25:31,4:9]),'raised machine installation slot'
    assert not np.any(v.a[4:8,27:30,16:24]),'observation operator space'
    v.path((13,0,18,0),1,'六格平接入口')
    v.path((10,25,12,25),2,'后梯下级');v.path((10,26,12,26),3,'后梯上级')
    v.path((10,27,14,28),3,'梯顶至观察舱入口')
    v.path((1,1,2,12),3,'左高台步道前段');v.path((1,17,2,24),3,'左高台步道后段')
    v.path((16,27,23,29),3,'观察操作位')
    v.reserve('货柜生成净空',[4,2,1,27,21,24]);v.reserve('高台制造台设备位',[4,4,25,8,7,30])
    v.reserve('观察舱操作位',[16,4,27,23,7,29])
    v.zone('下沉露天生产面',[4,1,27,24]);v.zone('高台设备棚',[0,25,9,30])
    v.zone('双级连接梯',[10,25,12,26]);v.zone('高台观察舱',[14,25,25,30])
    v.levels=[1,3];v.entry=[15,1,0];v.finish()
    physical_height=v.h;v.h=22
    return v,physical_height

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    v,height=build(args.jar);row=v.save(args.world)
    row.update(physical_height=height,manufacturer='hri',loading_id='cargoverse:common/container_manufacturing/hri/open_yard_01')
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'size':row['size'],'physical_height':height,'loading_id':row['loading_id']},ensure_ascii=False))

if __name__=='__main__':main()
