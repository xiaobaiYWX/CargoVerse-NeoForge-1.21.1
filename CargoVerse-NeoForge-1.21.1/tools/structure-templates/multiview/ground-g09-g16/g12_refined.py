"""G12: front-facing exposed timber truss and a store under the same long roof.

The concept, rather than the old generic gable routine, determines the ridge,
post grid, braces, roof edge and storage frontage. Empty cells remain air.
"""
import argparse
import json
from pathlib import Path
from primitives import V, slab, stair, log, safe_lantern

HERE = Path(__file__).resolve().parent
POST = log('spruce', stripped=False)


def add(v, x, y, z, block):
    assert v.get(x, y, z) == 'air', ('detail collision', x, y, z, v.get(x, y, z))
    v.put(x, y, z, block)


def pane(axis):
    arms = ('east', 'west') if axis == 'x' else ('north', 'south')
    return 'glass_pane[' + ','.join(f'{s}={str(s in arms).lower()}' for s in ('east', 'north', 'south', 'west')) + ',waterlogged=false]'


def fence(axis):
    arms = ('east', 'west') if axis == 'x' else ('north', 'south')
    return 'spruce_fence[' + ','.join(f'{s}={str(s in arms).lower()}' for s in ('east', 'north', 'south', 'west')) + ',waterlogged=false]'


def collar(face):
    return f'spruce_trapdoor[facing={face},half=top,open=true,powered=false,waterlogged=false]'


def ground(v):
    v.box(0, 0, 0, 23, 0, 21, 'dirt')
    v.box(0, 1, 0, 23, 1, 21, 'grass_block[snowy=false]')
    # Low, irregular workyard: no broad stone platform or raised front step.
    for z in range(2, 20):
        for x in range(2, 22):
            n = (x * 17 + z * 11) % 31
            if 4 <= x <= 18 and 3 <= z <= 17 or n < 16:
                material = 'coarse_dirt' if n < 16 else 'dirt_path' if n < 22 else 'gravel' if n < 27 else 'cobblestone'
                v.put(x, 1, z, material)
    # Continuous full-height walking strips retain clear headroom and smooth thresholds.
    for x1, z1, x2, z2 in ((13, 0, 15, 11), (10, 8, 12, 16), (5, 9, 18, 10)):
        for z in range(z1, z2 + 1):
            for x in range(x1, x2 + 1):
                v.put(x, 1, z, 'gravel' if (x + z) % 5 else 'andesite')
    # Rear room has the same floor height as the open work area.
    v.box(3, 0, 12, 19, 0, 18, 'cobblestone')
    v.box(3, 1, 12, 19, 1, 18, 'cobblestone')
    v.box(4, 1, 13, 18, 1, 17, 'spruce_planks')


def posts_and_beams(v):
    posts = [(x, z) for x in (3, 19) for z in (4, 11, 18)] + [(11, 4), (11, 18)]
    for x, z in posts:
        v.put(x, 1, z, 'cobblestone')
        v.put(x, 2, z, 'mossy_cobblestone' if (x + z) % 3 == 0 else 'cobblestone')
        v.box(x, 3, z, x, 7, z, POST)
    for z in (4, 11, 18):
        v.box(3, 8, z, 19, 8, z, log('spruce', 'x'))
    for x in (3, 19):
        v.box(x, 8, 4, x, 8, 18, log('spruce', 'z'))
    # A second tie on the front frame and the closed rear frame adds the visible depth.
    for z in (4, 18):
        v.box(4, 7, z, 18, 7, z, log('spruce', 'x'))
        v.put(11, 7, z, POST)
    # Quarter-step knee braces connect posts and beams, with real air below them.
    for z in (4, 11):
        xs = (3, 11, 19) if z == 4 else (3, 19)
        for x in xs:
            for dx, face in ((1, 'west'), (-1, 'east')):
                if 3 < x + dx < 19:
                    add(v, x + dx, 6, z, stair('spruce', face, 'top'))
                    if z == 11:
                        add(v, x + dx, 7, z, log('spruce', 'x'))
                    add(v, x + 2 * dx, 6 if z == 4 else 7, z, stair('spruce', face, 'top'))
    for x in (3, 19):
        for z in (4, 11):
            for dz, face in ((1, 'north'), (-1, 'south')):
                if 4 < z + dz < 12:
                    add(v, x, 6, z + dz, stair('spruce', face, 'top'))
                    add(v, x, 7, z + dz, log('spruce', 'z'))
                    add(v, x, 7, z + 2 * dz, stair('spruce', face, 'top'))
    # Thin collars sit on the outside of posts instead of swelling the entire shaft.
    for x in (3, 11, 19):
        add(v, x, 7, 3, collar('south'))
    for z in (4, 11, 18):
        for x, face in ((2, 'east'), (20, 'west')):
            add(v, x, 5, z, collar(face))


def store(v):
    # Last part of the same timber frame becomes an enclosed plank store.
    for z in (12, 18):
        for x in range(3, 20):
            if v.get(x, 2, z) == 'air':
                v.put(x, 2, z, 'mossy_cobblestone' if x in (5, 17) else 'cobblestone')
            for y in range(3, 8):
                if v.get(x, y, z) == 'air':
                    v.put(x, y, z, 'oak_planks')
    for x in (3, 19):
        for z in range(12, 19):
            if v.get(x, 2, z) == 'air':
                v.put(x, 2, z, 'cobblestone')
            for y in range(3, 8):
                if v.get(x, y, z) == 'air':
                    v.put(x, y, z, 'oak_planks')
        v.box(x, 3, 15, x, 7, 15, POST)
    for x in (3, 7, 15, 19):
        v.box(x, 3, 12, x, 7, 12, POST)
    v.box(3, 8, 12, 19, 8, 12, log('spruce', 'x'))
    # Rear triangular infill closes the store; the front triangle deliberately stays open.
    for x in range(3, 20):
        height = 8 + min(x - 2, 20 - x)
        v.box(x, 9, 18, x, height - 1, 18, 'oak_planks')
    v.box(11, 9, 18, 11, 16, 18, POST)
    v.box(10, 2, 12, 12, 4, 12, 'air')
    for x in (9, 13):
        v.box(x, 2, 12, x, 5, 12, log('spruce'))
    v.box(9, 5, 12, 13, 5, 12, log('spruce', 'x'))
    # Open double leaves flank the clear three-wide store passage.
    for x, hinge in ((9, 'left'), (13, 'right')):
        for y, half in ((2, 'lower'), (3, 'upper')):
            add(v, x, y, 11, f'spruce_door[facing=north,half={half},hinge={hinge},open=true,powered=false]')


def windows(v):
    # Paired small lights on the warehouse frontage; centered between its structural posts.
    for lo, hi in ((5, 6), (16, 17)):
        v.box(lo, 4, 12, hi, 5, 12, pane('x'))
        v.box(lo, 3, 12, hi, 3, 12, log('spruce', 'x'))
        v.box(lo, 6, 12, hi, 6, 12, log('spruce', 'x'))
    # Side bays are paired around Z=15; the back pair is mirrored around X=11.
    for x, outside, face in ((3, 2, 'east'), (19, 20, 'west')):
        for lo, hi in ((13, 14), (16, 17)):
            v.box(x, 4, lo, x, 5, hi, pane('z'))
            v.box(x, 3, lo, x, 3, hi, log('spruce', 'z'))
            v.box(x, 6, lo, x, 6, hi, log('spruce', 'z'))
            for z in range(lo, hi + 1):
                add(v, outside, 3, z, stair('spruce', face, 'top'))
                add(v, outside, 6, z, slab('spruce', 'top'))
    for lo, hi in ((6, 8), (14, 16)):
        v.box(lo, 4, 18, hi, 5, 18, pane('x'))
        v.box(lo, 3, 18, hi, 3, 18, log('spruce', 'x'))
        v.box(lo, 6, 18, hi, 6, 18, log('spruce', 'x'))
        for x in range(lo, hi + 1):
            add(v, x, 3, 19, stair('spruce', 'north', 'top'))
            add(v, x, 6, 19, slab('spruce', 'top'))


def roof_and_truss(v):
    # Ridge follows Z, facing the work entrance. A dark roof is bounded by warmer spruce.
    for x in range(2, 21):
        height = 8 + min(x - 2, 20 - x)
        face = 'east' if x < 11 else 'west'
        for z in range(3, 20):
            wood = 'spruce' if z in (3, 19) else 'dark_oak'
            v.put(x, height, z, slab(wood) if x == 11 else stair(wood, face))
        for z in (3, 19):
            if x == 11:
                v.put(x, height, z, log('spruce', 'z'))
                v.put(x, height - 1, z, log('spruce', 'z'))
            else:
                v.put(x, height - 1, z, stair('spruce', face, 'top'))
    # Exposed sloping rafters sit one block behind the bargeboard, not a solid gable wall.
    for z in (4, 11):
        for x in range(4, 19):
            height = 8 + min(x - 2, 20 - x)
            if v.get(x, height - 1, z) == 'air':
                v.put(x, height - 1, z, log('spruce', 'x'))
        v.box(11, 9, z, 11, 16, z, POST)
        v.box(6, 10, z, 16, 10, z, log('spruce', 'x'))
        for x in (7, 15):
            v.box(x, 9, z, x, 12, z, POST)
    # Purlins connect the two open trusses with the rear supporting wall.
    for x, y in ((6, 11), (11, 16), (16, 11)):
        v.box(x, y, 5, x, y, 17, log('spruce', 'z'))
    for x, face in ((2, 'east'), (20, 'west')):
        # Solid timber eave seals the bottom roof course; collars remain below it.
        v.box(x, 7, 3, x, 7, 19, log('spruce', 'z'))
        for z in (4, 11, 18):
            add(v, x, 6, z, stair('spruce', face, 'top'))
    # Front collars are on the exposed tie, below the open triangular truss.
    for x in (7, 11, 15):
        if v.get(x, 10, 3) == 'air':
            add(v, x, 10, 3, collar('south'))


def yard_fittings(v):
    # A short log rack fills part of the left bay, keeping the right entry entirely clear.
    for z in (5, 8):
        for x in (5, 9):
            add(v, x, 2, z, fence('x'))
        for x in range(6, 9):
            add(v, x, 2, z, slab('spruce', 'top'))
    for x in (5, 7, 9):
        v.box(x, 3, 5, x, 3, 8, log('spruce', 'z', False))
    for x in (6, 8):
        v.box(x, 4, 6, x, 4, 8, log('spruce', 'z', False))
    for z in range(5, 11):
        add(v, 3, 2, z, fence('z'))
    # Low plank stock stays under the roof and out of the central circulation strip.
    v.box(5, 2, 10, 8, 2, 11, 'spruce_planks')
    v.box(5, 3, 10, 8, 3, 11, slab('spruce'))
    # A one-block worktop with a vanilla stonecutter expresses the saw bench.
    for z in (6, 7):
        for x in range(16, 19):
            block = slab('oak', 'top') if x == 17 else stair('oak', 'west' if x == 16 else 'east', 'top')
            add(v, x, 2, z, block)
    add(v, 17, 3, 6, 'stonecutter[facing=north]')
    add(v, 18, 2, 10, 'barrel[facing=up,open=false]')


def lighting(v):
    for x in (7, 15):
        # Both lamps derive from the center of each front bay, not from a column coordinate.
        add(v, x, 6, 4, 'chain[axis=y,waterlogged=false]')
        safe_lantern(v, x, 5, 4)
    for x in (7, 15):
        add(v, x, 7, 11, 'chain[axis=y,waterlogged=false]')
        safe_lantern(v, x, 6, 11)
    # Storefront lamps attach to independent small timber brackets.
    for x in (4, 18):
        add(v, x, 5, 11, stair('spruce', 'south', 'top'))
        safe_lantern(v, x, 4, 11)
    for x in (7, 15):
        add(v, x, 7, 17, stair('spruce', 'south', 'top'))
        safe_lantern(v, x, 6, 17)


def vegetation(v):
    bushes = [(2, 4), (2, 5), (2, 10), (2, 11), (2, 12), (2, 15), (2, 17), (2, 18),
              (20, 10), (20, 11), (20, 12), (20, 15), (20, 17), (20, 18),
              (4, 19), (5, 19), (10, 19), (11, 19), (12, 19), (17, 19), (18, 19),
              (3, 3), (10, 3), (19, 3)]
    for x, z in bushes:
        v.put(x, 1, z, 'grass_block[snowy=false]')
        add(v, x, 2, z, 'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    for x, z in ((2, 11), (2, 18), (20, 11), (20, 18), (11, 19)):
        add(v, x, 3, z, 'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    for x, z, plant in ((1, 4, 'fern'), (1, 10, 'short_grass'), (2, 3, 'short_grass'),
                        (4, 2, 'fern'), (9, 2, 'short_grass'), (11, 2, 'fern'),
                        (19, 2, 'short_grass'), (21, 6, 'fern'), (21, 10, 'short_grass'),
                        (21, 12, 'dandelion'), (21, 16, 'short_grass'), (20, 19, 'fern'),
                        (18, 20, 'dandelion'), (12, 20, 'short_grass'), (5, 20, 'fern')):
        v.put(x, 1, z, 'grass_block[snowy=false]')
        add(v, x, 2, z, plant)


def construct(v):
    ground(v)
    posts_and_beams(v)
    store(v)
    windows(v)
    roof_and_truss(v)
    yard_fittings(v)
    lighting(v)
    vegetation(v)
    v.path((13, 0, 15, 10), 1, 'right bay approach')
    v.path((10, 8, 12, 16), 1, 'clear store passage')
    v.path((4, 14, 18, 16), 1, 'empty rear store')
    v.levels = [1]
    v.entry = [14, 2, 4]
    v.zone('开放木作厅', [3, 4, 19, 11])
    v.zone('同屋架后部料库', [3, 12, 19, 18])
    return []


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--jar', type=Path, required=True)
    parser.add_argument('--world', type=Path, required=True)
    args = parser.parse_args()
    v = V(24, 22, args.jar, 'building', 'G12 林间制材所 · 精细版')
    construct(v)
    v.finish()
    relative = 'trade_points/factory/ground_station/woodland_processing_yard/building.nbt'
    record = v.save((args.world / relative).parent)
    record.update(id='g12', title='G12 林间制材所', category='factory', slug='woodland_processing_yard',
                  version='refined', empty_space='air',
                  structure_id='cargoverse:trade_points/factory/ground_station/woodland_processing_yard/building',
                  relative_file=relative)
    (HERE / 'work').mkdir(exist_ok=True)
    (HERE / 'work/g12_refined.json').write_text(json.dumps(record, ensure_ascii=False, indent=2), encoding='utf8')
    batch_path = HERE / 'work/buildings.json'
    batch = json.loads(batch_path.read_text(encoding='utf8'))
    batch = [record if item['id'] == 'g12' else item for item in batch]
    batch_path.write_text(json.dumps(batch, ensure_ascii=False, indent=2), encoding='utf8')
    print(json.dumps({k: record[k] for k in ('structure_id', 'size', 'solid_blocks')}, ensure_ascii=False), flush=True)


if __name__ == '__main__':
    main()
