"""G16: finished plaster-and-timber office continuing into an unfinished last bay.

Use the existing single_reference.png: low grey flat roof, framed wall panels,
entry awning, and rear-only timber cover. Front -Z. Blank cells remain air.
"""
import argparse
import json
from pathlib import Path
from primitives import V, slab, stair, log, safe_lantern

HERE = Path(__file__).resolve().parent
POST = log('oak', stripped=False)
PLASTER = 'white_concrete'


def add(v, x, y, z, block):
    assert v.get(x, y, z) == 'air', ('detail collision', x, y, z, v.get(x, y, z))
    v.put(x, y, z, block)


def pane(axis):
    arms = ('east', 'west') if axis == 'x' else ('north', 'south')
    return 'glass_pane[' + ','.join(f'{s}={str(s in arms).lower()}' for s in ('east', 'north', 'south', 'west')) + ',waterlogged=false]'


def fence(axis):
    arms = ('east', 'west') if axis == 'x' else ('north', 'south')
    return 'oak_fence[' + ','.join(f'{s}={str(s in arms).lower()}' for s in ('east', 'north', 'south', 'west')) + ',waterlogged=false]'


def trap(wood, face):
    return f'{wood}_trapdoor[facing={face},half=bottom,open=true,powered=false,waterlogged=false]'


def ground(v):
    v.box(0, 0, 0, 23, 0, 21, 'dirt')
    v.box(0, 1, 0, 23, 1, 21, 'grass_block[snowy=false]')
    # A thin, irregular gravel workyard, with a single clear paved front approach.
    for z in range(1, 21):
        for x in range(1, 23):
            n = (x * 17 + z * 11) % 31
            material = 'coarse_dirt' if n < 16 else 'gravel' if n < 24 else 'cobblestone' if n < 28 else 'andesite'
            v.put(x, 1, z, material)
    v.box(7, 1, 0, 10, 1, 3, 'stone_bricks')
    v.box(16, 1, 2, 19, 1, 4, 'gravel')
    v.box(2, 0, 6, 21, 1, 18, 'cobblestone')
    v.box(2, 2, 6, 15, 2, 18, 'stone_bricks')
    v.box(3, 2, 7, 14, 2, 17, 'oak_planks')
    for z in range(6, 19):
        for x in range(16, 22):
            v.put(x, 2, z, 'andesite' if (x * 3 + z) % 7 < 2 else 'cobblestone')
    # Equal-level shop and frame floors connect directly; steps are only outside.
    v.box(7, 2, 5, 10, 2, 5, 'stone_bricks')
    for x in range(7, 11):
        add(v, x, 2, 4, stair('stone_brick', 'south'))
    for x in range(16, 21):
        add(v, x, 2, 5, stair('stone_brick', 'south'))


def walls_and_frame(v):
    # Closed office panels and the open bay share the same foundation and beam grid.
    for z in (6, 18):
        v.box(2, 3, z, 15, 6, z, PLASTER)
        v.box(2, 3, z, 15, 3, z, 'stone_bricks')
    for x in (2, 15):
        v.box(x, 3, 7, x, 6, 17, PLASTER)
        v.box(x, 3, 7, x, 3, 17, 'stone_bricks')
    # 3/4/3 clear front panels place the double door exactly on X=8.5.
    posts = {(x, z) for x in (2, 6, 11, 15) for z in (6, 18)}
    posts |= {(2, 12), (15, 12), (21, 6), (21, 12), (21, 18)}
    for x, z in sorted(posts):
        v.put(x, 2, z, 'stone_bricks')
        v.box(x, 3, z, x, 7, z, POST)
    for z in (6, 18):
        v.box(2, 7, z, 21, 7, z, log('oak', 'x'))
    for x in (2, 15, 21):
        v.box(x, 7, 6, x, 7, 18, log('oak', 'z'))
    v.box(3, 7, 12, 20, 7, 12, log('oak', 'x'))
    # Broaden just the feet with attached stair shoulders, not two-wide columns.
    for x in (2, 6, 11, 15, 21):
        for z, out, face in ((6, 5, 'south'), (18, 19, 'north')):
            add(v, x, 2, out, stair('stone_brick', face))
    for x, out, face in ((2, 1, 'east'), (21, 22, 'west')):
        for z in (6, 12, 18):
            add(v, out, 2, z, stair('stone_brick', face))


def openings(v):
    # Tall narrow front lights preserve the reference's solid white wall panels.
    for x in (4, 13):
        v.box(x, 4, 6, x, 5, 6, pane('x'))
        v.put(x, 3, 6, log('oak', 'x'))
        v.box(x - 1, 6, 6, x + 1, 6, 6, log('oak', 'x'))
        add(v, x, 3, 5, stair('oak', 'south', 'top'))
        add(v, x, 6, 5, slab('oak', 'top'))
    for x, hinge in ((8, 'left'), (9, 'right')):
        for y, half in ((3, 'lower'), (4, 'upper')):
            v.put(x, y, 6, f'spruce_door[facing=north,half={half},hinge={hinge},open=false,powered=false]')
    for x in (7, 10):
        v.box(x, 3, 6, x, 5, 6, log('oak'))
    v.box(7, 5, 6, 10, 5, 6, log('oak', 'x'))
    # Thin two-deep awning supported from the jambs; it does not obscure the door.
    for x in range(7, 11):
        for z in (4, 5):
            add(v, x, 6, z, slab('oak'))
    for x in (7, 10):
        add(v, x, 5, 5, stair('oak', 'south', 'top'))
    # Side windows sit at the midpoint of their six-block structural spans.
    for z in (9, 15):
        v.box(2, 4, z, 2, 5, z, pane('z'))
        v.put(2, 3, z, log('oak', 'z'))
        v.box(2, 6, z - 1, 2, 6, z + 1, log('oak', 'z'))
        add(v, 1, 3, z, stair('oak', 'east', 'top'))
    v.box(15, 4, 9, 15, 5, 9, pane('z'))
    v.put(15, 3, 9, log('oak', 'z'))
    v.box(15, 6, 8, 15, 6, 10, log('oak', 'z'))
    # Three rear lights follow the three front panels, including the centered pair.
    for lo, hi in ((4, 4), (8, 9), (13, 13)):
        v.box(lo, 4, 18, hi, 5, 18, pane('x'))
        v.box(lo, 3, 18, hi, 3, 18, log('oak', 'x'))
        v.box(lo, 6, 18, hi, 6, 18, log('oak', 'x'))
        for x in range(lo, hi + 1):
            add(v, x, 3, 19, stair('oak', 'north', 'top'))
    # Passage to the unfinished bay stays below a full lintel and between posts.
    v.box(15, 3, 14, 15, 5, 15, 'air')
    for z in (13, 16):
        v.box(15, 3, z, 15, 5, z, log('oak'))
    v.box(15, 6, 13, 15, 6, 16, log('oak', 'z'))


def framing_detail(v):
    # Full timber fascia under the flat roof, separated from the grey roof edge.
    v.box(1, 7, 5, 16, 7, 5, log('oak', 'x'))
    v.box(1, 7, 19, 16, 7, 19, log('oak', 'x'))
    v.box(1, 7, 6, 1, 7, 18, log('oak', 'z'))
    for x in (2, 6, 11, 15):
        add(v, x, 6, 5, stair('oak', 'south', 'top'))
        add(v, x, 6, 19, stair('oak', 'north', 'top'))
    for z in (6, 12, 18):
        add(v, 1, 6, z, stair('oak', 'east', 'top'))
    # Knee braces mark the unfinished bay's actual load-bearing connections.
    for z in (6, 12, 18):
        add(v, 16, 6, z, stair('oak', 'west', 'top'))
        add(v, 20, 6, z, stair('oak', 'east', 'top'))
    for z in (7, 13):
        add(v, 21, 6, z, stair('oak', 'north', 'top'))
    for z in (11, 17):
        add(v, 21, 6, z, stair('oak', 'south', 'top'))
    # Perimeter guardrails are only at the side and rear; the front remains open.
    for lo, hi in ((7, 11), (13, 17)):
        for z in range(lo, hi + 1):
            add(v, 21, 3, z, fence('z'))
    for x in range(16, 21):
        add(v, x, 3, 18, fence('x'))


def roofs(v):
    # Low finished roof: continuous full-block deck and half-block raised rim.
    v.box(1, 8, 5, 16, 8, 19, 'polished_deepslate')
    for z in (5, 19):
        v.box(1, 8, z, 16, 8, z, 'polished_andesite')
        v.box(1, 9, z, 16, 9, z, slab('polished_deepslate'))
    for x in (1, 16):
        v.box(x, 8, 6, x, 8, 18, 'polished_andesite')
        v.box(x, 9, 6, x, 9, 18, slab('polished_deepslate'))
    # Four low pale corner caps, on the slab itself rather than floating above it.
    for x in (2, 15):
        for z in (6, 18):
            v.put(x, 9, z, slab('stone_brick'))
    # The last bay has no front roof. Only its rear receives a shallow timber cover.
    # At X=16, the deck and cover share a backed seam with no two-slab crack.
    for z in range(13, 20):
        rise = (z - 13) // 2
        y = 8 + rise // 2
        for x in range(16, 23):
            if y > 8:
                v.box(x, 8, z, x, y - 1, z, 'spruce_planks')
            v.put(x, y, z, 'spruce_planks' if rise % 2 else slab('spruce'))
    # Rim ends at the timber-covered portion instead of cutting through the roof join.
    v.box(16, 9, 13, 16, 9, 16, 'air')
    v.box(16, 8, 13, 16, 8, 16, 'spruce_planks')
    # Small rear timber fascia directly meets the supporting rear beam.
    v.box(16, 7, 19, 22, 7, 19, log('spruce', 'x'))


def exterior_items(v):
    # A short waiting/work bench faces the approach beside the door.
    for x in range(12, 15):
        add(v, x, 2, 3, stair('oak', 'south'))
        add(v, x, 2, 4, 'oak_planks')
        add(v, x, 3, 4, trap('oak', 'south'))
    # Two planters and a worktable retain the concept's front detail without crowding.
    for x in (6, 11):
        add(v, x, 2, 3, 'barrel[facing=up,open=false]')
        add(v, x, 3, 3, 'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    add(v, 3, 2, 4, 'crafting_table')
    add(v, 1, 2, 10, 'barrel[facing=up,open=false]')
    add(v, 1, 2, 11, 'crafting_table')
    # Small material silhouettes in the open bay, set outside the passage.
    for z in (8, 9):
        add(v, 20, 3, z, 'barrel[facing=up,open=false]')
    for x in range(17, 20):
        for z in (16, 17):
            add(v, x, 3, z, 'oak_planks')
            add(v, x, 4, z, 'smooth_sandstone')
    for x in (18, 19):
        add(v, x, 5, 17, slab('smooth_sandstone'))
    add(v, 16, 3, 17, 'barrel[facing=up,open=false]')
    # Short stacked boards behind the front crate, with exposed log ends.
    add(v, 20, 3, 10, log('spruce', 'z'))
    add(v, 20, 4, 9, slab('spruce'))
    add(v, 20, 4, 10, slab('spruce'))


def lights(v):
    # Projected lamp brackets are separate from the complete corner posts.
    for x in (3, 14):
        add(v, x, 6, 5, stair('oak', 'south', 'top'))
        safe_lantern(v, x, 5, 5)
    safe_lantern(v, 18, 6, 6)
    safe_lantern(v, 21, 6, 9)
    safe_lantern(v, 18, 6, 18)
    for x in (4, 13):
        safe_lantern(v, x, 6, 12)


def planting(v):
    bushes = [(1, 6), (1, 7), (1, 16), (1, 18), (2, 5), (15, 5),
              (22, 6), (22, 7), (22, 16), (22, 18), (2, 19), (6, 19),
              (11, 19), (15, 19), (20, 19)]
    for x, z in bushes:
        if v.get(x, 2, z) == 'air':
            add(v, x, 2, z, 'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    for x, z in ((1, 7), (1, 16), (22, 7), (22, 16), (20, 19)):
        add(v, x, 3, z, 'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    for x, z in ((1, 3), (3, 2), (5, 1), (12, 1), (15, 2), (21, 3),
                 (23, 8), (23, 14), (21, 20), (17, 20), (12, 20),
                 (7, 20), (2, 20), (0, 9), (0, 15)):
        v.put(x, 1, z, 'grass_block[snowy=false]')
        add(v, x, 2, z, 'fern' if (x + z) % 3 == 0 else 'short_grass')


def construct(v):
    ground(v)
    walls_and_frame(v)
    openings(v)
    framing_detail(v)
    roofs(v)
    exterior_items(v)
    lights(v)
    planting(v)
    v.path((7, 7, 10, 16), 2, 'office entry aisle')
    v.path((16, 6, 19, 13), 2, 'open bay approach')
    v.path((14, 14, 20, 15), 2, 'office to unfinished bay')
    v.levels = [1, 2]
    v.entry = [8, 3, 6]
    v.zone('施工值守屋', [2, 6, 15, 18])
    v.zone('同框架未封闭末开间', [16, 6, 21, 18])
    v.zone('后段遮雨与材料区', [16, 13, 21, 18])
    return []


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--jar', type=Path, required=True)
    parser.add_argument('--world', type=Path, required=True)
    args = parser.parse_args()
    v = V(24, 22, args.jar, 'building', 'G16 边路施工营 · 精细版')
    construct(v)
    v.finish()
    relative = 'trade_points/market/ground_station/wayside_construction_camp/building.nbt'
    record = v.save((args.world / relative).parent)
    record.update(id='g16', title='G16 边路施工营', category='market', slug='wayside_construction_camp',
                  version='refined', empty_space='air',
                  structure_id='cargoverse:trade_points/market/ground_station/wayside_construction_camp/building',
                  relative_file=relative)
    (HERE / 'work').mkdir(exist_ok=True)
    (HERE / 'work/g16_refined.json').write_text(json.dumps(record, ensure_ascii=False, indent=2), encoding='utf8')
    batch_path = HERE / 'work/buildings.json'
    batch = json.loads(batch_path.read_text(encoding='utf8'))
    batch = [record if item['id'] == 'g16' else item for item in batch]
    batch_path.write_text(json.dumps(batch, ensure_ascii=False, indent=2), encoding='utf8')
    print(json.dumps({k: record[k] for k in ('structure_id', 'size', 'solid_blocks')}, ensure_ascii=False), flush=True)


if __name__ == '__main__':
    main()
