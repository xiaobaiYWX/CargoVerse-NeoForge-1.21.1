"""G09: construction-specific reconstruction of single_reference.png.

The roof edge, glazing, shutters, porch section and plinth are authored here;
the old generic shell/window/porch routines are deliberately not used.
Coordinates: front -Z; exterior floor Y=1; house/veranda floor Y=3.
"""
import argparse
import json
from pathlib import Path
import numpy as np
from primitives import V, slab, stair, wall, log, safe_lantern, preserve_exterior

HERE=Path(__file__).resolve().parent
FRAME=log('spruce',stripped=False)
INFILL='smooth_sandstone'


def trap(wood,face,opened=True,half='bottom'):
    return f'{wood}_trapdoor[facing={face},half={half},open={str(opened).lower()},powered=false,waterlogged=false]'


def pane(axis):
    return 'glass_pane['+','.join(f'{side}={str((side in ("east","west"))==(axis=="x")).lower()}' for side in ('east','north','south','west'))+',waterlogged=false]'


def detail(v,x,y,z,block):
    # Exterior additions must not silently erase a frame, wall, roof or other detail.
    assert v.get(x,y,z)=='air',(x,y,z,'detail collision',v.get(x,y,z),block)
    v.put(x,y,z,block)


def terrain(v):
    # Low-key planted soil rather than a broad, bare rectangular dirt apron.
    for z in range(22):
        for x in range(24):
            v.put(x,0,z,'dirt')
            v.put(x,1,z,'grass_block[snowy=false]')
    paths=[(10,0,14,2),(1,2,8,3),(16,2,22,3),
           (0,7,1,19),(22,7,23,19),(4,19,20,20)]
    palette=['gravel','coarse_dirt','andesite','dirt_path']
    for x1,z1,x2,z2 in paths:
        for z in range(z1,z2+1):
            for x in range(x1,x2+1):
                v.put(x,1,z,palette[(x*3+z*5+(x//3))%len(palette)])
    for x,z in ((11,0),(13,0),(10,1),(14,1),(11,2),(13,2),(1,12),(23,11),(11,20),(13,20)):
        v.put(x,1,z,'stone_bricks')


def foundations(v):
    # Continuous two-course visible stone plinth; timber floor is inside its rim.
    v.box(3,0,8,21,2,18,'cobblestone')
    v.box(3,3,8,21,3,18,'stone_bricks')
    v.box(4,3,9,20,3,17,'spruce_planks')
    for x in range(3,22):
        for z in (8,18):
            v.put(x,2,z,'andesite' if x in (5,6,17,18) else 'cobblestone')
            if x in (4,19,20):v.put(x,2,z,'mossy_cobblestone')
    for x in (3,21):
        for z in range(9,18):
            v.put(x,2,z,'andesite' if z in (10,11,15) else 'cobblestone')
            if z in (16,17):v.put(x,2,z,'mossy_cobblestone')
    # Low veranda floor with a stone skirt, and actual stone footings at each post.
    v.box(3,1,3,21,2,7,'cobblestone')
    v.box(3,3,3,21,3,7,'spruce_planks')
    for x in (3,9,15,21):
        for y in (2,3):v.put(x,y,4,'cobblestone')
        v.put(x,3,3,stair('stone_brick','south','top'))
    for x in range(11,14):
        v.put(x,2,1,stair('stone_brick','south'))
        v.put(x,2,2,'stone_bricks')
        v.put(x,3,2,stair('stone_brick','south'))
    # Short entrance cheeks terminate below the veranda rail.
    for x in (10,14):
        v.put(x,2,1,wall('stone_brick',north='low',south='none'))
        v.put(x,2,2,'stone_bricks')
        v.put(x,3,2,slab('stone_brick'))


def walls_and_frame(v):
    # Four planar walls with a genuinely empty interior.
    for z in (8,18):v.box(3,4,z,21,7,z,INFILL)
    for x in (3,21):v.box(x,4,9,x,7,17,INFILL)
    for z in (8,18):
        for x in (3,9,15,21):v.box(x,4,z,x,8,z,FRAME)
        v.box(3,8,z,21,8,z,log('spruce','x'))
    for x in (3,21):
        v.box(x,4,13,x,8,13,FRAME)
        v.box(x,8,8,x,8,18,log('spruce','z'))
    # Horizontal timber sills belong to the wall grid, not to an oversized stone window block.
    for z in (8,18):
        for a,b in ((4,8),(10,14),(16,20)):v.box(a,4,z,b,4,z,'spruce_planks')
    for x in (3,21):
        for a,b in ((9,12),(14,17)):v.box(x,4,a,x,4,b,'spruce_planks')


def front_window(v,center,z,outside,front=True):
    # Identical three-wide by two-high windows, framed in timber with proud shutters.
    v.box(center-1,5,z,center+1,6,z,pane('x'))
    v.box(center-1,7,z,center+1,7,z,log('spruce','x'))
    face='north' if front else 'south'
    for x in (center-2,center+2):
        for y in (5,6):detail(v,x,y,outside,trap('oak',face))
    for x in range(center-1,center+2):
        detail(v,x,4,outside,stair('spruce','south' if front else 'north','top'))
        detail(v,x,7,outside,slab('spruce','top'))


def side_window(v,x,midz,outside,left=True):
    v.box(x,5,midz,x,6,midz+1,pane('z'))
    v.box(x,7,midz,x,7,midz+1,log('spruce','z'))
    for z in (midz-1,midz+2):
        for y in (5,6):detail(v,outside,y,z,trap('oak','west' if left else 'east'))
    for z in (midz,midz+1):
        detail(v,outside,4,z,stair('spruce','east' if left else 'west','top'))
        detail(v,outside,7,z,slab('spruce','top'))


def windows_and_doors(v):
    for center in (6,18):
        front_window(v,center,8,7,True)
        # The rear reference uses smaller windows; shutters and timber lintels remain.
        front_window(v,center,18,19,False)
    for x,outside,left in ((3,2,True),(21,22,False)):
        for z in (10,15):side_window(v,x,z,outside,left)
    for z,face in ((8,'north'),(18,'south')):
        # A deliberate framed door opening, not a cut through one of the structural posts.
        for x in (11,13):v.box(x,4,z,x,6,z,log('spruce'))
        v.put(12,4,z,f'spruce_door[facing={face},half=lower,hinge=left,open=false,powered=false]')
        v.put(12,5,z,f'spruce_door[facing={face},half=upper,hinge=left,open=false,powered=false]')
        v.put(12,6,z,'glass')
        v.box(11,7,z,13,7,z,log('spruce','x'))
    # Grounded rear step and a short capped door hood.
    for x in (11,12,13):
        v.put(x,2,20,stair('stone_brick','north'))
        v.put(x,2,19,'stone_bricks')
        v.put(x,3,19,stair('stone_brick','north'))
        detail(v,x,7,19,slab('spruce','top'))


def roof(v):
    # The roof is designed as brick infill BETWEEN two continuous wooden bargeboards.
    # End-gable plaster, cross beam and a small framed attic window are separate parts.
    for z in range(8,19):
        top=8+min(z-7,19-z)
        for x in (3,21):
            v.box(x,9,z,x,top-1,z,INFILL)
    for x in (3,21):
        v.box(x,9,10,x,9,16,log('spruce','z'))
        # Central upright is split around the explicitly framed attic aperture.
        v.put(x,12,13,FRAME);v.put(x,13,13,FRAME)
        for z in (12,14):v.box(x,10,z,x,11,z,log('spruce'))
        v.box(x,10,13,x,11,13,pane('z'))
        v.box(x,12,12,x,12,14,log('spruce','z'))
    for x,left in ((2,True),(22,False)):
        for z in (12,14):
            for y in (10,11):detail(v,x,y,z,trap('oak','west' if left else 'east'))
        detail(v,x,9,13,stair('spruce','east' if left else 'west','top'))
    for z in range(7,20):
        height=8+min(z-7,19-z)
        if z in (7,19):
            # Solid timber eave closes the wall/roof connection, with a carved lower edge.
            v.box(2,8,z,22,8,z,log('spruce','x'))
            for x in range(2,23):
                if v.get(x,7,z)=='air':v.put(x,7,z,stair('spruce','south' if z==7 else 'north','top'))
            continue
        if z==13:
            v.box(3,height,z,21,height,z,slab('brick'))
            for x in (2,22):
                v.put(x,height,z,log('spruce'))
                v.put(x,height+1,z,slab('spruce'))
        else:
            facing='south' if z<13 else 'north'
            v.box(3,height,z,21,height,z,stair('brick',facing))
            for x in (2,22):
                v.put(x,height,z,stair('spruce',facing))
                # A fitted underside, with the same sloped outline rather than an inset zigzag.
                if v.get(x,height-1,z)=='air':v.put(x,height-1,z,stair('spruce',facing,'top'))
    # Visible purlin ends at the timber fascia; only empty cells are used.
    for x in (2,22):
        for z,y in ((9,9),(17,9)):
            if v.get(x,y,z)=='air':v.put(x,y,z,log('spruce','x'))
    # Chimney with a stone shaft, widened collar and a cap, matching the rear-right reference.
    v.box(17,4,15,17,15,15,'cobblestone')
    v.put(17,13,15,'andesite')
    v.put(17,14,15,'mossy_cobblestone')
    v.put(17,16,15,slab('stone_brick'))


def porch(v):
    # Three bays share the main-wall axes. Each post has a distinct collar and knee brackets.
    for x in (3,9,15,21):
        v.box(x,4,4,x,6,4,FRAME)
        v.put(x,7,4,log('spruce','x'))
        v.box(x,7,5,x,7,6,log('spruce','z'))
    v.box(3,7,4,21,7,4,log('spruce','x'))
    for x in (3,9,15,21):
        if x<21:detail(v,x+1,6,4,stair('oak','west','top'))
        if x>3:detail(v,x-1,6,4,stair('oak','east','top'))
        # A short collar on the front of each column adds depth without enlarging the shaft.
        detail(v,x,6,3,slab('spruce','top'))
    # Shallow pitched porch roof: low edge, half-step, then a solid attachment to main eave.
    v.box(2,7,3,22,7,3,stair('spruce','south','top'))
    for x in range(2,23):
        if v.get(x,7,4)=='air':v.put(x,7,4,slab('spruce','top'))
    for z in (5,6):
        v.box(2,8,z,22,8,z,slab('spruce'))
    # Seal the upward step; it is a roof riser, not an unintended half-block slot.
    for x in range(2,23):
        if v.get(x,7,5)=='air':v.put(x,7,5,slab('spruce','top'))
    for x in (2,22):
        v.put(x,7,6,slab('spruce','top'))
    # Thin actual timber rails, only on the two window bays; the middle bay stays open.
    for lo,hi in ((4,8),(16,20)):
        for x in range(lo,hi+1):
            detail(v,x,4,4,'spruce_fence[east=true,north=false,south=false,west=true,waterlogged=false]')
    for x in (6,18):
        detail(v,x,6,4,'chain[axis=y,waterlogged=false]')
        safe_lantern(v,x,5,4)
    safe_lantern(v,12,6,4)
    # Side access bays receive their own properly supported low lanterns.
    for x in (2,22):
        detail(v,x,6,8,stair('spruce','east' if x==2 else 'west','top'))
        safe_lantern(v,x,5,8)


def surroundings(v):
    # Barrel planters flank the entrance. They contain no inventory or extra block entity data.
    for x in (9,15):
        detail(v,x,4,3,'barrel[facing=up,open=false]')
        detail(v,x,5,3,'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    # Bench is next to the front steps, not embedded in the porch structure.
    for x in (4,5,6):detail(v,x,2,2,stair('spruce','south'))
    detail(v,3,2,2,trap('spruce','east'))
    detail(v,7,2,2,trap('spruce','west'))
    # Two small pots on usable ledges are enough; no inventory-heavy indoor furnishing.
    detail(v,6,5,7,'potted_fern')
    detail(v,18,5,7,'potted_fern')
    shrubs=[(2,9,2),(2,10,2),(2,11,2),(2,15,2),(2,16,2),(2,17,2),
            (22,9,2),(22,10,2),(22,11,2),(22,15,2),(22,16,2),(22,17,2),
            (4,19,2),(5,19,2),(6,19,2),(18,19,2),(19,19,2),(20,19,2),
            (18,2,2),(19,2,2),(20,2,2),(2,5,2)]
    for x,z,y in shrubs:
        if v.get(x,y,z)=='air':detail(v,x,y,z,'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    for x,z in ((2,10),(2,16),(22,10),(22,16),(5,19),(19,19)):
        detail(v,x,3,z,'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    for x,z,plant in ((1,6,'fern'),(1,8,'short_grass'),(1,17,'fern'),(2,20,'short_grass'),
                      (22,5,'fern'),(23,6,'short_grass'),(22,20,'fern'),(6,21,'short_grass'),
                      (17,21,'fern'),(19,1,'short_grass'),(20,1,'dandelion'),(1,4,'azure_bluet')):
        detail(v,x,2,z,plant)
    # Creepers stay on masonry/post patches, clear of shutters and lights.
    for x,face in ((2,'east'),(22,'west')):
        for y in (3,4):
            for z in (17,):
                if v.get(x,y,z)=='air':v.put(x,y,z,'vine['+','.join(f'{s}={str(s==face).lower()}' for s in ('east','north','south','up','west'))+']')


def construct(v):
    terrain(v)
    foundations(v)
    walls_and_frame(v)
    windows_and_doors(v)
    roof(v)
    porch(v)
    surroundings(v)
    # Source-level constraints concern the actual main entrance, not every decorative bay.
    v.path((11,3,13,7),3,'central veranda passage')
    v.path((11,9,13,12),3,'entry room')
    v.zone('主屋',[3,8,21,18]);v.zone('三开间前廊',[3,3,21,7])
    v.levels=[1,3];v.entry=[12,4,8]
    return [(3,4,8,21,14,18),(3,4,3,21,7,7),(10,2,0,14,6,2),(10,3,19,14,6,21)]


def main():
    p=argparse.ArgumentParser()
    p.add_argument('--jar',type=Path,required=True)
    p.add_argument('--world',type=Path,required=True)
    args=p.parse_args()
    v=V(24,22,args.jar,'building','G09 路畔货运驿站 · 精细版')
    clear=construct(v)
    v.finish();height=v.h
    preserve_exterior(v,clear);v.h=height
    folder=args.world/'trade_points/market/ground_station/roadside_freight_inn'
    record=v.save(folder)
    record.update(id='g09',title='G09 路畔货运驿站',category='market',slug='roadside_freight_inn',
                  version='refined',structure_id='cargoverse:trade_points/market/ground_station/roadside_freight_inn/building',
                  relative_file='trade_points/market/ground_station/roadside_freight_inn/building.nbt',clear_volumes=clear)
    record['solid_blocks']=int(np.count_nonzero((v.a[:height]!=0)&(v.a[:height]!=v.ids['structure_void'])))
    (HERE/'work').mkdir(exist_ok=True)
    (HERE/'work/g09_refined.json').write_text(json.dumps(record,ensure_ascii=False,indent=2),encoding='utf8')
    path=HERE/'work/buildings.json'
    batch=json.loads(path.read_text(encoding='utf8'))
    batch=[record if entry['id']=='g09' else entry for entry in batch]
    path.write_text(json.dumps(batch,ensure_ascii=False,indent=2),encoding='utf8')
    print(json.dumps({k:record[k] for k in ('structure_id','size','solid_blocks')},ensure_ascii=False),flush=True)


if __name__=='__main__':main()
