"""HRI observation courts: low working pad, two-step terraces and clear glass."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from blocks import V,slab,stair,wall

BLUE='blue_concrete';DARK='polished_deepslate';WHITE='smooth_quartz'
GLASS='gray_stained_glass';PANE='light_gray_stained_glass_pane'

def ring(v,r,y,s):
    x1,z1,x2,z2=r
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            if x in (x1,x2) or z in (z1,z2):v.put(x,y,z,s)

def panes(v,points,y,anchors=()):
    points=set(points);joined=points|set(anchors)
    for x,z in sorted(points):
        props=','.join(f'{side}={str((x+dx,z+dz) in joined).lower()}' for side,dx,dz in [('east',1,0),('north',0,-1),('south',0,1),('west',-1,0)])
        v.put(x,y,z,PANE+'['+props+',waterlogged=false]')

def terrace(v):
    for x1,z1,x2,z2 in ((1,21,29,27),(23,12,29,20)):
        v.box(x1,2,z1,x2,2,z2,'stone_bricks')
        v.box(x1,3,z1,x2,3,z2,'polished_andesite')
    for x in (3,7,17):v.put(x,2,21,'sea_lantern')
    for z in (14,18):v.put(23,2,z,'sea_lantern')
    for x in (1,22):v.put(x,2,21,BLUE)
    # Front three-wide stair and rear six-wide road stair, with solid backing.
    for n in range(2):
        y=2+n;z=19+n
        v.box(11,2,z,13,y-1,z,'stone_bricks')
        v.box(11,y,z,13,y,z,stair('stone_brick','south'))
        for x in (10,14):
            v.box(x,2,z,x,y,z,'stone_bricks');v.put(x,y+1,z,wall('andesite'))
        v.path((11,z,13,z),y,f'观察台前梯第{n+1}级')
    for z,y in ((27,2),(26,3)):
        v.box(8,y+1,z,13,4,z,'air')
        v.box(8,y,z,13,y,z,stair('stone_brick','north'))
        v.path((8,z,13,z),y,'后侧道路阶梯')
    # Planned pane runs terminate against full andesite posts, leaving stair gaps.
    points={(x,21) for x in range(1,24) if not 11<=x<=13}
    points|={(1,z) for z in range(22,28)}
    points|={(x,27) for x in range(2,23) if not 8<=x<=13}
    points|={(23,z) for z in range(12,21)}|{(29,z) for z in range(12,21)}
    points|={(x,12) for x in range(24,29)}
    anchors={(1,21),(10,21),(14,21),(22,21),(1,27),(7,27),(14,27),(22,27),(23,12),(29,12),(23,20),(29,20)}
    panes(v,points-anchors,4,anchors)
    for x,z in anchors:v.put(x,4,z,'polished_andesite')
    for x,z in ((1,21),(22,21),(1,27),(29,12),(29,20)):
        v.put(x,5,z,wall('andesite'))
        v.put(x,6,z,'pearlescent_froglight[axis=y]')

def shelter(v):
    for x in (23,29):
        for z in (21,27):v.box(x,4,z,x,7,z,DARK)
    v.box(24,4,27,28,7,27,GLASS)
    v.box(29,4,22,29,7,26,GLASS)
    v.box(23,8,21,29,8,27,'smooth_stone')
    v.box(23,8,21,29,8,21,BLUE)
    v.box(23,9,21,29,9,27,slab('smooth_stone'))
    for x in (25,27):
        assert v.get(x,7,23)=='air'
        v.put(x,7,23,'end_rod[facing=down]')

def mast(v):
    v.box(3,4,23,5,4,25,DARK)
    v.put(4,5,24,'polished_andesite')
    for y in range(6,12):v.put(4,y,24,wall('polished_deepslate'))
    v.box(3,9,24,5,9,24,'polished_basalt[axis=x]')
    v.put(2,9,24,'end_rod[facing=west]');v.put(6,9,24,'end_rod[facing=east]')
    v.put(4,12,24,'sea_lantern')

def sensor(v,unloading):
    if unloading:
        v.box(25,2,5,27,2,7,'white_concrete')
        for x in (24,28):
            v.put(x,2,6,DARK);v.box(x,3,6,x,6,6,WHITE)
        v.box(24,7,6,28,7,6,DARK)
        for x in (25,26,27):v.put(x,6,6,'end_rod[facing=down]')
        v.put(23,5,6,'end_rod[facing=west]')
    else:
        v.box(25,2,5,27,2,7,WHITE)
        v.put(26,3,6,DARK)
        v.box(25,4,6,27,5,7,WHITE)
        v.put(25,4,6,'tinted_glass');v.put(25,5,6,DARK)
        v.put(28,5,7,'end_rod[facing=east]')
    v.put(28,2,10,WHITE)
    v.put(28,3,10,'daylight_detector[inverted=false,power=0]')
    v.box(24,1,3,24,1,4,'waxed_exposed_copper_grate[waterlogged=false]')
    v.put(24,1,2,'sea_lantern')

def make_yard(jar,unloading=False):
    name='unloading_yard_01' if unloading else 'loading_yard_01'
    v=V(30,28,jar,name,'HRI '+('卸载场' if unloading else '装载场')+' 01')
    v.box(0,0,0,29,0,27,'stone_bricks')
    v.box(0,1,0,29,1,27,'smooth_stone')
    ring(v,(0,0,29,27),1,'polished_andesite')
    v.box(3,1,2,18,1,17,WHITE)
    ring(v,(2,1,19,18),1,'white_concrete')
    for x in range(7,15):
        for z in range(6,14):
            marked=(x in (7,8,13,14) or z in (6,7,12,13)) if unloading else (x in (10,11) or z in (9,10))
            if marked:v.put(x,1,z,BLUE)
    for x,z in ((2,1),(19,1),(2,18),(19,18)):v.put(x,1,z,BLUE)
    for x,z in ((2,2),(19,2),(2,17),(19,17)):v.put(x,1,z,'sea_lantern')
    v.box(8,1,0,13,1,0,stair('stone_brick','south'))
    terrace(v);shelter(v);mast(v);sensor(v,unloading)
    # The low outer glass edge is separate from the upper terrace railing.
    anchors={(0,1),(0,10),(0,20),(29,1),(29,10)}
    points={(0,z) for z in range(1,21)}|{(29,z) for z in range(1,11)}
    panes(v,points-anchors,2,anchors)
    for x,z in anchors:
        v.put(x,2,z,'polished_andesite')
        v.put(x,3,z,'sea_lantern')
    for label,b in [('露天作业空腔',[3,2,2,18,21,17]),('高台设备位',[24,4,22,26,6,26]),('高台操作位',[20,4,22,22,6,26])]:
        x1,y1,z1,x2,y2,z2=b
        assert not np.any(v.a[y1:y2+1,z1:z2+1,x1:x2+1]),label
        v.reserve(label,b)
    for r,y,label in [((20,1,22,18),1,'三格地面侧通路'),((1,18,22,18),1,'前梯下口连接'),
                       ((8,0,13,1),1,'六格前侧入口'),((11,21,13,22),3,'前梯上口'),
                       ((8,24,22,25),3,'后侧高台通路'),((18,22,22,26),3,'设备前操作通路'),
                       ((24,13,26,20),3,'右側观察通路')]:v.path(r,y,label)
    for label,r in [('16x16露天作业面',(3,2,18,17)),('高台设备位',(24,22,26,26)),('高台操作位',(20,22,22,26)),
                    ('两级前梯',(11,19,13,20)),('后侧道路阶梯',(8,26,13,27)),('监测或检查构件',(24,3,28,10))]:v.zone(label,r)
    v.entry=[10,2,27];v.levels=[1,3];v.finish()
    physical=v.h;v.h=22
    return v,physical

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    args.work.mkdir(parents=True,exist_ok=True)
    for unloading in (False,True):
        v,height=make_yard(args.jar,unloading);row=v.save(args.world)
        row.update(manufacturer='hri',physical_height=height,loading_id=f'cargoverse:common/cargo_yards/hri/{v.name}')
        (args.work/(v.name+'.json')).write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
        print(json.dumps({k:row[k] for k in ('size','physical_height','loading_id')},ensure_ascii=False))

if __name__=='__main__':main()
