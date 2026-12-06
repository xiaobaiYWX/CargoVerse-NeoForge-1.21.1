"""REX open salvage yards: coherent plate repairs and compact outdoor fittings."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from blocks import V,slab,stair,wall

COPPER=['waxed_copper_block','waxed_exposed_copper','waxed_weathered_copper','waxed_oxidized_copper',
        'waxed_cut_copper','waxed_exposed_cut_copper','waxed_weathered_cut_copper','waxed_oxidized_cut_copper']
WOOD='stripped_dark_oak_log[axis=y]'
BULB='waxed_oxidized_copper_bulb[lit=true,powered=false]'

def ring(v,r,y,s):
    x1,z1,x2,z2=r
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            if x in (x1,x2) or z in (z1,z2):v.put(x,y,z,s)

def repair_paving(v,unloading):
    v.box(3,1,3,18,1,18,'cracked_stone_bricks')
    patches=[(3,3,6,5,7),(7,3,10,4,0),(13,3,16,6,2),(17,3,18,7,5),
             (5,6,8,8,4),(10,5,12,9,1),(3,9,5,12,6),(6,10,10,12,3),
             (14,8,18,10,0),(12,11,15,14,7),(16,12,18,15,2),
             (3,14,6,17,0),(7,14,9,18,5),(10,16,13,18,6),(15,17,18,18,1)]
    for x1,z1,x2,z2,n in patches:v.box(x1,1,z1,x2,1,z2,COPPER[(n+2)%8 if unloading else n])
    for x1,z1,x2,z2,s in [(3,7,4,8,'spruce_planks'),(11,3,12,4,'deepslate_bricks'),
                         (17,11,18,11,'dark_oak_planks'),(10,13,11,15,'cracked_deepslate_bricks'),
                         (3,18,6,18,'polished_andesite'),(14,14,16,15,'stone_bricks')]:v.box(x1,1,z1,x2,1,z2,s)
    for r,n in [((1,20,6,21),5),((8,22,11,23),1),((18,23,19,26),6),((23,15,27,17),2),((24,1,26,2),0)]:
        x1,z1,x2,z2=r;v.box(x1,1,z1,x2,1,z2,COPPER[n])
    v.box(2,1,22,8,1,25,'spruce_planks')

def rail_segment(v,axis,k,start,end,wood=False):
    # Each complete run terminates in solid piers, so dissimilar thin rails do not meet.
    for n in range(start+1,end):
        x,z=(n,k) if axis=='x' else (k,n)
        if wood:
            props='east=true,west=true,north=false,south=false' if axis=='x' else 'east=false,west=false,north=true,south=true'
            s='dark_oak_fence['+props+',waterlogged=false]'
        else:
            s=wall('stone_brick',east='low' if axis=='x' else 'none',west='low' if axis=='x' else 'none',
                   north='low' if axis=='z' else 'none',south='low' if axis=='z' else 'none',up=False)
        v.put(x,2,z,s)

def perimeter(v):
    for z,ranges in [(0,[(0,7,True),(14,22,False),(22,29,True)]),
                     (27,[(0,8,False),(15,23,True),(23,29,False)])]:
        for a,b,wood in ranges:rail_segment(v,'x',z,a,b,wood)
    for x in (0,29):
        for i,(a,b) in enumerate([(0,9),(9,18),(18,27)]):rail_segment(v,'z',x,a,b,wood=i%2==0)
    points={(x,z) for x in (0,29) for z in (0,9,18,27)}|{(x,0) for x in (7,14,22)}|{(x,27) for x in (8,15,23)}
    for i,(x,z) in enumerate(sorted(points)):
        v.put(x,2,z,COPPER[(i*3)%8])
        v.put(x,3,z,BULB if (x in (0,29) or z==0 or x in (8,15)) else slab('stone_brick'))

def lamp_mast(v,x,z,dx):
    v.put(x,2,z,'stone_bricks');v.put(x,3,z,COPPER[6])
    v.box(x,4,z,x,7,z,WOOD)
    v.box(min(x,x+2*dx),8,z,max(x,x+2*dx),8,z,'stripped_dark_oak_log[axis=x]')
    for y in (6,7):v.put(x+2*dx,y,z,'chain[axis=y,waterlogged=false]')
    assert v.get(x+2*dx,5,z)=='air'
    v.put(x+2*dx,5,z,'lantern[hanging=true,waterlogged=false]')

def rack(v,unloading):
    # Solid continuous plank shelves avoid accidental slab gaps at the supports.
    for x in (2,5,8):
        for z in (23,25):v.box(x,2,z,x,5,z,WOOD)
    v.box(2,2,23,8,2,25,'spruce_planks')
    if unloading:
        v.box(2,4,23,5,4,25,'spruce_planks')
        v.box(6,3,23,8,3,25,'spruce_planks')
    else:v.box(2,4,23,8,4,25,'spruce_planks')
    for x in range(2,9):v.put(x,5,25,'stripped_dark_oak_log[axis=x]')
    if not unloading:
        # A narrow cap belongs to the rack, not a roof over any work area.
        v.box(2,6,23,8,6,25,slab('spruce'))
    else:v.box(2,6,25,8,6,25,slab('spruce'))
    for x,y,z,s in ((3,3,24,COPPER[6]),(6,5 if not unloading else 4,24,COPPER[5]),
                    (4,5,24,COPPER[1]),(7,3 if not unloading else 2,24,COPPER[7])):
        if v.get(x,y,z)=='air':v.put(x,y,z,slab(s.removesuffix('_block')) if s.endswith('cut_copper') else s)

def skid(v,z,n):
    v.box(23,2,z,25,2,z+3,'spruce_planks')
    v.box(23,3,z+1,24,3,z+2,slab('waxed_exposed_cut_copper' if n else 'waxed_oxidized_cut_copper'))
    v.put(25,3,z+2,slab('waxed_cut_copper'))

def make_yard(jar,unloading=False):
    name='unloading_yard_01' if unloading else 'loading_yard_01'
    v=V(30,28,jar,name,'REX '+('卸载场' if unloading else '装载场')+' 01')
    v.box(0,0,0,29,0,27,'stone_bricks')
    v.box(0,1,0,29,1,27,'polished_andesite')
    ring(v,(0,0,29,27),1,'cracked_stone_bricks')
    repair_paving(v,unloading)
    ring(v,(2,2,19,19),1,'white_concrete')
    for x in range(7,15):
        for z in range(7,15):
            marked=(x in (7,8,13,14) or z in (7,8,13,14)) if unloading else (x in (10,11) or z in (10,11))
            if marked:v.put(x,1,z,'white_concrete')
    v.box(8,1,0,13,1,0,stair('stone_brick','south'))
    v.box(9,1,27,14,1,27,'stone_bricks')
    perimeter(v)
    rack(v,unloading)
    lamp_mast(v,1,26,1);lamp_mast(v,28,26,-1)
    # Flat reserved machine foundation, with warning bands only outside the bay.
    v.box(24,1,20,26,1,24,'andesite')
    ring(v,(23,19,27,25),1,'stone_bricks')
    for z in (20,22,24):
        for x in (23,27):v.put(x,1,z,'yellow_terracotta')
    if unloading:
        v.box(23,1,3,27,1,9,'stone_bricks')
        ring(v,(23,3,27,9),2,'cracked_stone_bricks')
        v.box(24,2,6,26,2,6,COPPER[5])
        v.box(24,1,4,26,1,5,'waxed_weathered_copper_grate[waterlogged=false]')
        v.put(24,2,7,COPPER[7]);v.put(25,2,8,slab('waxed_exposed_cut_copper'))
        v.put(28,2,4,'cauldron')
        v.put(28,2,11,'stone_bricks');v.put(28,3,11,'grindstone[face=floor,facing=west]')
    else:
        skid(v,3,0);skid(v,9,1)
        for z in (4,10):v.put(28,2,z,'stone_bricks')
        v.put(28,3,4,'stonecutter[facing=west]')
        v.put(28,3,10,'grindstone[face=floor,facing=west]')
    for label,b in [('露天作业空腔',[3,2,3,18,21,18]),('设备位',[24,2,20,26,4,24]),('操作位',[20,2,20,22,4,24])]:
        x1,y1,z1,x2,y2,z2=b
        assert not np.any(v.a[y1:y2+1,z1:z2+1,x1:x2+1]),label
        v.reserve(label,b)
    for r,label in [((20,1,22,26),'三格右侧人员通路'),((9,25,22,26),'后侧接入通路'),
                    ((9,27,14,27),'六格后侧道路接口'),((8,0,13,1),'六格正面台阶接口'),
                    ((1,20,22,22),'料架前三格通路'),((23,13,28,14),'整理带侧向接入')]:v.path(r,1,label)
    for label,r in [('16x16露天作业面',(3,3,18,18)),('设备位',(24,20,26,24)),('操作位',(20,20,22,24)),
                    ('后侧矮料架',(2,23,8,25)),('回收整理带',(23,3,28,12)),('后侧道路接口',(9,27,14,27))]:v.zone(label,r)
    v.levels=[1];v.entry=[11,1,27];v.finish()
    physical=v.h;v.h=22
    return v,physical

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    args.work.mkdir(parents=True,exist_ok=True)
    for unloading in (False,True):
        v,height=make_yard(args.jar,unloading);row=v.save(args.world)
        row.update(manufacturer='rex',physical_height=height,loading_id=f'cargoverse:common/cargo_yards/rex/{v.name}')
        (args.work/(v.name+'.json')).write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
        print(json.dumps({k:row[k] for k in ('size','physical_height','loading_id')},ensure_ascii=False))

if __name__=='__main__':main()
