"""REX: wholly outdoor salvage yard; all production paving is full-height and flush."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from blocks import V,slab,stair

COPPER=['waxed_copper_block','waxed_exposed_copper','waxed_weathered_copper','waxed_oxidized_copper',
        'waxed_cut_copper','waxed_exposed_cut_copper','waxed_weathered_cut_copper','waxed_oxidized_cut_copper']
FENCE='dark_oak_fence'

def patched_floor(v):
    v.box(4,1,1,27,1,24,'stone_bricks')
    # Broad plates have offset boundaries. Small interventions follow their seams,
    # instead of generating a random block-by-block noise field.
    patches=[
        (4,1,7,5,3),(8,1,12,3,0),(13,1,16,6,2),(19,1,23,4,1),
        (24,1,27,3,6),(7,4,11,8,4),(12,4,14,7,5),(17,3,19,8,6),
        (20,5,25,9,0),(26,4,27,8,1),(4,7,6,11,2),(10,9,14,13,1),
        (15,9,19,11,3),(22,10,27,14,5),(5,12,9,15,0),(11,14,15,17,2),
        (16,12,20,16,7),(21,15,24,18,2),(25,15,27,18,4),
        (4,17,8,20,6),(9,18,12,22,4),(13,19,18,23,0),(19,19,23,21,5),
        (24,20,27,24,7),(4,22,7,24,0),(9,23,12,24,6),(19,23,22,24,1),
    ]
    for x1,z1,x2,z2,n in patches:v.box(x1,1,z1,x2,1,z2,COPPER[n])
    repairs=[
        (7,1,7,2,COPPER[7]),(12,2,12,3,COPPER[5]),(14,6,16,6,COPPER[6]),
        (20,4,22,4,COPPER[4]),(25,8,25,9,COPPER[1]),(6,10,7,10,COPPER[5]),
        (9,13,9,15,COPPER[4]),(12,13,14,13,COPPER[5]),(18,11,19,12,COPPER[7]),
        (22,14,24,14,COPPER[6]),(27,16,27,17,COPPER[0]),(8,18,9,18,COPPER[2]),
        (15,18,16,19,COPPER[6]),(20,21,22,21,COPPER[1]),(24,23,24,24,COPPER[3]),
        (4,6,5,6,'spruce_planks'),(8,10,9,11,'andesite'),
        (15,1,18,2,'deepslate_bricks'),(26,9,27,10,'spruce_planks'),
        (4,16,8,16,'dark_oak_planks'),(10,15,10,17,'cracked_stone_bricks'),
        (19,13,20,14,'waxed_weathered_copper'),(25,18,27,19,'deepslate_tiles'),
        (20,22,23,22,'spruce_planks'),(4,21,6,21,'polished_andesite'),
        (11,4,12,5,'cracked_deepslate_bricks'),(16,17,18,18,'andesite'),
        (8,23,8,24,'cracked_stone_bricks'),(19,7,19,8,'waxed_exposed_copper'),
    ]
    for x1,z1,x2,z2,s in repairs:v.box(x1,1,z1,x2,1,z2,s)

def build(jar):
    v=V(31,31,jar,'open_yard_01','REX 露天修补制造场 01')
    v.box(0,0,0,30,0,30,'stone_bricks')
    v.box(0,1,0,30,1,30,'polished_andesite')
    patched_floor(v)
    # Continuous full-block paths surround the paving. No inset grate or slab gaps.
    for x,z in [(3,n) for n in range(31)]+[(28,n) for n in range(31)]:
        v.put(x,1,z,'stone_bricks')
    v.box(0,1,0,30,1,0,'stone_bricks')
    v.box(0,1,25,30,1,25,'stone_bricks')
    for x in (3,9):v.box(x,1,26,x,1,30,'waxed_exposed_cut_copper')
    v.box(4,1,25,8,1,30,'smooth_stone')
    v.box(13,1,0,18,1,0,'polished_andesite')
    v.box(0,1,13,0,1,16,stair('stone_brick','east'))
    # Salvaged rails stay low. Openings are structural, not added by destructive carving.
    boundary=[(x,0) for x in range(31) if not 13<=x<=18]
    boundary += [(x,30) for x in range(31) if not 4<=x<=8]
    boundary += [(0,z) for z in range(1,30) if not 13<=z<=16]
    boundary += [(30,z) for z in range(1,30)]
    for x,z in boundary:
        k=x if z in (0,30) else z
        v.put(x,1,z,'cracked_stone_bricks' if k%7==3 else 'stone_bricks')
        v.put(x,2,z,'iron_bars' if k%9 in (4,5) else FENCE)
        if k%5==0:
            v.put(x,2,z,COPPER[(k//5+z//10)%8])
            v.put(x,3,z,slab('stone_brick'))
    for x,z,n in ((0,0,7),(30,0,0),(0,30,0),(30,30,7),(12,0,1),(19,0,2),
                  (0,10,5),(0,20,6),(30,10,6),(30,20,5)):
        v.put(x,2,z,'stone_bricks');v.put(x,3,z,COPPER[n])
        v.put(x,4,z,'lantern[hanging=false,waterlogged=false]')
    # Two freestanding rear lamps: the lantern hangs off the side, never through its post.
    for x in (1,29):
        v.box(x,2,29,x,3,29,'deepslate_bricks')
        v.box(x,4,29,x,8,29,'dark_oak_fence')
        v.put(x,9,29,slab('stone_brick'))
        v.put(x,8,28,'dark_oak_fence')
        v.put(x,7,28,'chain[axis=y,waterlogged=false]')
        assert v.get(x,6,28)=='air'
        v.put(x,6,28,'lantern[hanging=true,waterlogged=false]')
    # Rear equipment and operator reservations remain empty; only the far right gets
    # short open shelves and a low static counter, without any functional machine.
    for left in (18,26):
        for x in (left,left+2):v.box(x,2,29,x,5,29,'stripped_dark_oak_log[axis=y]')
        for y in (2,4):v.put(left+1,y,29,slab('spruce',half='top'))
        v.put(left+1,3,29,'waxed_exposed_cut_copper')
        v.put(left+1,5,29,slab('waxed_oxidized_cut_copper'))
    for x in (21,25):v.put(x,2,29,'stripped_spruce_log[axis=y]')
    v.box(21,3,29,25,3,29,slab('spruce',half='top'))
    v.put(22,4,29,'lantern[hanging=false,waterlogged=false]')
    v.put(24,4,29,'waxed_chiseled_copper')
    # Explicit fence states are needed when loaded without neighbor updates.
    for y,z,x in np.argwhere(v.a==v.ids[FENCE]):
        props=[]
        for side,dx,dz in [('north',0,-1),('east',1,0),('south',0,1),('west',-1,0)]:
            props.append(f'{side}={str(v.get(x+dx,y,z+dz)!="air").lower()}')
        v.put(int(x),int(y),int(z),FENCE+'['+','.join(props)+',waterlogged=false]')
    assert not np.any(v.a[2:22,1:25,4:28]),'24x20x24 production air'
    assert not np.any(v.a[2:6,25:31,4:9]),'5x4x6 machine bay'
    assert not np.any(v.a[2:6,26:30,10:17]),'open operator reserve'
    v.path((1,1,3,24),1,'左侧人员通路');v.path((13,0,18,0),1,'六格主接口')
    v.path((10,26,16,29),1,'露天操作位');v.path((18,26,28,27),1,'工作台前通路')
    v.reserve('生成净空',[4,2,1,27,21,24]);v.reserve('制造台设备位',[4,2,25,8,5,30])
    v.reserve('露天操作位',[10,2,26,16,5,29])
    v.zone('混合修补地坪',[4,1,27,24]);v.zone('设备位',[4,25,8,30])
    v.zone('露天操作位',[10,26,16,29]);v.zone('静态工作台与矮架',[18,28,28,29])
    v.levels=[1];v.entry=[15,1,0];v.finish()
    physical_height=v.h;v.h=22
    return v,physical_height

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    v,height=build(args.jar);row=v.save(args.world)
    row.update(physical_height=height,manufacturer='rex',loading_id='cargoverse:common/container_manufacturing/rex/open_yard_01')
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'size':row['size'],'physical_height':height,'loading_id':row['loading_id']},ensure_ascii=False))

if __name__=='__main__':main()
