"""VBS open garden terraces, derived from one paired concept reference."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from blocks import V,stair,wall

LEAF='oak_leaves[distance=1,persistent=true,waterlogged=false]'
FLOWER_LEAF='flowering_azalea_leaves[distance=1,persistent=true,waterlogged=false]'
LIME='lime_concrete'
WOOD='stripped_oak_log[axis=y]'

def ring(v,r,y,s):
    x1,z1,x2,z2=r
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            if x in (x1,x2) or z in (z1,z2):v.put(x,y,z,s)

def rail(v,points,y,material='cobblestone',anchors=()):
    points=set(points);connections=points|set(anchors)
    for x,z in sorted(points):
        p={side:'low' if (x+dx,z+dz) in connections else 'none' for side,dx,dz in [('east',1,0),('west',-1,0),('north',0,-1),('south',0,1)]}
        straight=(p['east']==p['west']=='low' and p['north']==p['south']=='none') or (p['north']==p['south']=='low' and p['east']==p['west']=='none')
        v.put(x,y,z,wall(material,up=not straight,**p))

def planted_bed(v,r):
    x1,z1,x2,z2=r
    v.box(x1,1,z1,x2,1,z2,'mossy_cobblestone')
    boundary=[(x,z) for x in range(x1,x2+1) for z in range(z1,z2+1) if x in (x1,x2) or z in (z1,z2)]
    rail(v,boundary,2,'mossy_cobblestone')
    for x in range(x1+1,x2):
        for z in range(z1+1,z2):
            v.put(x,1,z,'dirt')
            if (x+z)%4==0:v.put(x,2,z,'oxeye_daisy')
            elif (x+z)%4==1:v.put(x,2,z,'fern')
            else:v.put(x,2,z,FLOWER_LEAF)

def lower_garden(v,r):
    x1,z1,x2,z2=r
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            v.put(x,1,z,'dirt')
            edge=x in (x1,x2) or z in (z1,z2)
            if edge:
                v.put(x,2,z,FLOWER_LEAF if (x+z)%3 else LEAF)
            elif (x+z)%3==0:v.put(x,2,z,'allium')
            elif (x+z)%3==1:v.put(x,2,z,'oxeye_daisy')
            else:v.put(x,2,z,'fern')

def make_yard(jar,unloading=False):
    name='unloading_yard_01' if unloading else 'loading_yard_01'
    v=V(32,28,jar,name,'VBS '+('卸载场' if unloading else '装载场')+' 01')
    v.box(0,0,0,31,0,27,'andesite')
    v.box(0,1,0,31,1,27,'polished_andesite')
    ring(v,(0,0,31,27),1,'stone_bricks')
    v.box(3,1,3,18,1,18,'smooth_stone')
    ring(v,(2,2,19,19),1,'white_concrete')
    for x in range(7,15):
        for z in range(7,15):
            marked=(x in (7,8,13,14) or z in (7,8,13,14)) if unloading else (x in (10,11) or z in (10,11))
            if marked:v.put(x,1,z,'white_concrete')
    for x,z in ((2,2),(19,2),(2,19),(19,19)):v.put(x,1,z,LIME)
    for x,z in ((2,1),(19,1),(2,20),(19,20)):v.put(x,1,z,'sea_lantern')
    v.box(8,1,0,13,1,0,stair('stone_brick','south'))
    v.box(14,1,27,19,1,27,'smooth_stone')
    # Low outside hedge; the left rim remains separate from the pad.
    rail(v,[(0,z) for z in range(3,27)],2,'mossy_cobblestone')
    for z in range(3,21):
        v.put(1,1,z,'dirt')
        v.put(1,2,z,'oxeye_daisy' if z%5==0 else FLOWER_LEAF if z%3 else LEAF)
    lower_garden(v,(2,22,10,25));lower_garden(v,(24,23,28,25))
    for z in range(15,27):
        v.put(31,1,z,'dirt');v.put(31,2,z,FLOWER_LEAF if z%3 else 'fern')
    # Matching dry planted bed; front bed becomes a contained basin in UNLOAD.
    planted_bed(v,(24,10,28,14))
    if unloading:
        v.box(24,0,3,28,0,7,'stone_bricks')
        for y in (1,2):ring(v,(24,3,28,7),y,'stone_bricks')
        v.box(25,1,4,27,1,6,'water[level=0]')
        v.put(30,2,4,'cauldron')
        v.put(30,2,7,'oak_fence[east=false,north=false,south=false,west=false,waterlogged=false]')
        v.put(30,3,7,'waxed_exposed_copper_trapdoor[facing=north,half=bottom,open=false,powered=false,waterlogged=false]')
        for x,z in ((23,3),(29,3),(23,7),(29,7)):v.put(x,1,z,'sea_lantern')
    else:
        planted_bed(v,(24,3,28,7))
        for z in (10,13):v.put(30,2,z,'composter[level=0]')
    # Seven-deep rear deck with two equal main spans, stair landing at right.
    for x in (1,12,23,30):
        for z in (21,27):
            v.box(x,2,z,x,4,z,'stone_bricks')
            v.put(x,5,z,WOOD)
    for z in (21,27):v.box(1,5,z,30,5,z,'stripped_oak_log[axis=x]')
    for x in (1,12,23,30):v.box(x,5,21,x,5,27,'stripped_oak_log[axis=z]')
    v.box(1,6,21,30,6,27,'oak_planks')
    # Repeat the same centered, six-wide signature in each eleven-block bay.
    for start in (4,15):
        for x in range(start,start+6):v.put(x,6,21,'white_concrete' if x in (start,start+5) else LIME)
    anchors={(x,z) for x in (1,12,23,30) for z in (21,27)}
    points={(x,z) for x in range(1,31) for z in (21,27)}|{(x,z) for x in (1,30) for z in range(22,27)}
    points-={(x,21) for x in range(26,29)}
    points-=anchors
    rail(v,points,7,anchors=anchors)
    for x,z in anchors:v.put(x,7,z,WOOD)
    for x,z in ((1,21),(1,27),(23,21),(23,27),(30,27)):
        v.put(x,8,z,'ochre_froglight[axis=y]')
    # Side staircase rises five blocks to the deck. Rails are not stair treads.
    for n in range(5):
        y=2+n;z=16+n
        v.box(26,2,z,28,y-1,z,'stone_bricks')
        v.box(26,y,z,28,y,z,stair('stone_brick','south'))
        for x in (25,29):
            v.box(x,2,z,x,y,z,'stone_bricks')
            v.put(x,y+1,z,wall('cobblestone'))
        v.path((26,z,28,z),y,f'右侧直梯第{n+1}级')
    # The top stair rails meet the deck rim; no unsupported lamp cuts the posts.
    for x in (25,29):v.put(x,7,20,wall('cobblestone',south='low'))
    for x in (25,29):v.put(x,7,21,wall('cobblestone',north='low',west='low' if x==25 else 'none',east='low' if x==29 else 'none'))
    for x in (25,29):v.put(x,4,16,'ochre_froglight[axis=y]')
    # Upper equipment and operator bays stay bare, with access on their east side.
    for label,b in [('露天作业空腔',[3,2,3,18,21,18]),('二层设备位',[15,7,22,17,9,26]),('二层操作位',[19,7,22,21,9,26])]:
        x1,y1,z1,x2,y2,z2=b
        assert not np.any(v.a[y1:y2+1,z1:z2+1,x1:x2+1]),label
        v.reserve(label,b)
    for r,y,label in [((20,1,22,26),1,'三格地面通路'),((2,20,22,20),1,'高台前横向通路'),
                       ((14,26,22,26),1,'后侧横向接入'),((14,27,19,27),1,'六格后侧道路接口'),
                       ((8,0,13,2),1,'六格前侧台阶接口'),((20,15,28,15),1,'侧梯下口接入'),
                       ((26,21,28,26),6,'梯顶落脚平台'),((18,22,28,26),6,'二层操作与连接通路')]:v.path(r,y,label)
    for label,r in [('16x16露天作业面',(3,3,18,18)),('二层设备位',(15,22,17,26)),('二层操作位',(19,22,21,26)),
                    ('五级直梯',(26,16,28,20)),('右侧绿植与水槽',(24,3,30,14)),('后侧道路接口',(14,27,19,27))]:v.zone(label,r)
    v.entry=[16,1,27];v.levels=[1,6];v.finish()
    physical=v.h;v.h=22
    return v,physical

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    args.work.mkdir(parents=True,exist_ok=True)
    for unloading in (False,True):
        v,height=make_yard(args.jar,unloading);row=v.save(args.world)
        row.update(manufacturer='vbs',physical_height=height,loading_id=f'cargoverse:common/cargo_yards/vbs/{v.name}')
        (args.work/(v.name+'.json')).write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
        print(json.dumps({k:row[k] for k in ('size','physical_height','loading_id')},ensure_ascii=False))

if __name__=='__main__':main()
