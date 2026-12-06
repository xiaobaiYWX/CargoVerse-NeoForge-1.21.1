"""G10 rebuilt from its single_reference.png, with explicit architectural parts.

Front is -Z. Floor and outside paving share Y=1. Empty cells remain AIR:
structure void is deliberately left for the final manual editing stage.
"""
import argparse
import json
from pathlib import Path

from primitives import V, slab, stair, log, safe_lantern

HERE = Path(__file__).resolve().parent
RAW_OAK = log('oak', stripped=False)


def add(v, x, y, z, block):
    assert v.get(x, y, z) == 'air', ('detail collision', x, y, z, v.get(x, y, z))
    v.put(x, y, z, block)


def pane(axis):
    arms = ('east', 'west') if axis == 'x' else ('north', 'south')
    return 'glass_pane[' + ','.join(f'{s}={str(s in arms).lower()}' for s in ('east', 'north', 'south', 'west')) + ',waterlogged=false]'


def masonry(x, y, z):
    # Broad readable stonework, with occasional rough infill and low damp patches.
    if y <= 3 and (x + z * 2) % 11 in (1, 2):
        return 'mossy_stone_bricks'
    n = (x * 11 + y * 7 + z * 13) % 23
    if n in (0, 1):
        return 'cracked_stone_bricks'
    if n in (4, 5, 6, 7, 8):
        return 'andesite'
    if n in (12, 13):
        return 'cobblestone'
    return 'stone_bricks'


def terrain(v):
    v.box(0, 0, 0, 23, 0, 21, 'dirt')
    v.box(0, 1, 0, 23, 1, 21, 'grass_block[snowy=false]')
    # Ground-level apron, rather than the former continuous raised entrance step.
    for z in range(1, 21):
        for x in range(1, 24):
            if z <= 7 or z >= 18 or x in (1, 2, 22, 23):
                n = (x * 17 + z * 7) % 19
                material = 'stone_bricks' if n < 12 else 'andesite' if n < 17 else 'gravel'
                v.put(x, 1, z, material)
    for x in range(1, 24):
        v.put(x, 1, 0, slab('stone_brick', 'double'))
        v.put(x, 1, 21, slab('stone_brick', 'double'))
    for z in range(22):
        v.put(0, 1, z, slab('stone_brick', 'double'))
        v.put(23, 1, z, slab('stone_brick', 'double'))
    for x, z in ((3, 3), (4, 3), (10, 4), (11, 4), (18, 2), (19, 2), (21, 19)):
        v.put(x, 1, z, 'coarse_dirt')


def foundations_and_walls(v):
    v.box(3, 0, 7, 21, 0, 17, 'cobblestone')
    v.box(3, 1, 7, 21, 1, 17, 'stone_bricks')
    for z in range(8, 17):
        for x in range(4, 21):
            v.put(x, 1, z, 'andesite' if (x + z) % 7 in (0, 1) else 'stone_bricks')
    # Both open front bays derive from one local center axis, X=12.
    for z in range(7, 18):
        for x in range(3, 22):
            boundary = x in (3, 21) or z == 17 or (z == 7 and (x <= 4 or 11 <= x <= 13 or x >= 20))
            if boundary:
                for y in range(2, 8):
                    v.put(x, y, z, masonry(x, y, z))
    # Stone piers have actual bonded footings and headers; wood is one block behind.
    for lo, hi in ((3, 4), (11, 13), (20, 21)):
        v.box(lo, 2, 7, hi, 2, 7, 'polished_andesite')
        v.box(lo, 7, 7, hi, 7, 7, 'stone_bricks')
    for lo, hi in ((5, 10), (14, 19)):
        v.box(lo, 7, 7, hi, 7, 7, 'stone_bricks')
        for x in (lo, hi):
            # Edge quoins follow the opening, not a third smooth-gray wall column.
            edge = x - 1 if x == lo else x + 1
            for y in (3, 5, 6):
                v.put(edge, y, 7, 'polished_andesite' if y == 6 else 'stone_bricks')
            v.box(x, 2, 8, x, 5, 8, RAW_OAK)
        for z in (8, 9):
            v.box(lo, 6, z, hi, 6, z, log('oak', 'x'))
        add(v, lo + 1, 5, 8, stair('oak', 'west', 'top'))
        add(v, hi - 1, 5, 8, stair('oak', 'east', 'top'))
        # A shallow inner doorhead gives the wide openings visible depth.
        for x in range(lo, hi + 1):
            add(v, x, 6, 7, slab('oak', 'top'))
    # The timber ring is not replaced by masonry or lamps later.
    for z in (7, 17):
        v.box(3, 8, z, 21, 8, z, log('oak', 'x'))
    for x in (3, 21):
        v.box(x, 8, 7, x, 8, 17, log('oak', 'z'))
        for z in (12, 17):
            v.box(x, 2, z, x, 8, z, RAW_OAK)
    for x in (9, 15):
        v.box(x, 2, 17, x, 8, 17, RAW_OAK)
    # Exposed internal ties are near the roof, never across the usable repair openings.
    for x in (4, 12, 20):
        v.box(x, 8, 8, x, 8, 16, log('oak', 'z'))


def side_window(v, x, z, outside):
    for dz in (-1, 1):
        v.box(x, 2, z + dz, x, 6, z + dz, 'stone_bricks')
        for y in (3, 5):
            v.put(x, y, z + dz, 'polished_andesite')
    v.box(x, 3, z, x, 5, z, pane('z'))
    v.put(x, 2, z, 'polished_andesite')
    v.box(x, 6, z - 1, x, 6, z + 1, 'stone_bricks')
    add(v, outside, 2, z, stair('stone_brick', 'east' if x == 3 else 'west', 'top'))
    for dz in (-1, 0, 1):
        add(v, outside, 6, z + dz, slab('stone_brick', 'top'))


def windows_and_side_door(v):
    for x, outside in ((3, 2), (21, 22)):
        side_window(v, x, 9, outside)
    side_window(v, 3, 15, 2)
    # Secondary entrance matches the reference's rear half of the right gable.
    for z in (14, 16):
        v.box(21, 2, z, 21, 5, z, 'polished_andesite')
    for y, half in ((2, 'lower'), (3, 'upper')):
        v.put(21, y, 15, f'oak_door[facing=east,half={half},hinge=left,open=false,powered=false]')
    v.put(21, 4, 15, log('oak', 'z'))
    v.box(21, 5, 14, 21, 5, 16, 'stone_bricks')
    for z in (14, 15, 16):
        add(v, 22, 5, z, slab('stone_brick', 'top'))
    # Rear infill bays use the same axes X=3/9/15/21, with identical window groups.
    for center in (6, 12, 18):
        v.box(center - 1, 3, 17, center + 1, 4, 17, pane('x'))
        v.box(center - 1, 2, 17, center + 1, 2, 17, 'polished_andesite')
        v.box(center - 1, 5, 17, center + 1, 5, 17, 'stone_bricks')
        for x in range(center - 1, center + 2):
            add(v, x, 2, 18, stair('stone_brick', 'north', 'top'))
            add(v, x, 5, 18, slab('stone_brick', 'top'))


def roof_and_cornice(v):
    # Gable infill is solid directly behind the sloping timber fascia.
    for x in (3, 21):
        for z in range(7, 18):
            roof_y = 8 + min(z - 6, 18 - z)
            v.box(x, 9, z, x, roof_y - 1, z, 'andesite')
        v.box(x, 9, 12, x, 13, 12, RAW_OAK)
    # A horizontal side beam and the sloping oak under-edge remain visibly distinct.
    for x in (2, 22):
        v.box(x, 8, 8, x, 8, 16, log('oak', 'z'))
    for z in range(6, 19):
        height = 8 + min(z - 6, 18 - z)
        if z == 12:
            v.box(3, height, z, 21, height, z, slab('deepslate_brick'))
            for x in (2, 22):
                v.put(x, height, z, slab('stone_brick'))
                v.put(x, height - 1, z, log('oak', 'x'))
        else:
            face = 'south' if z < 12 else 'north'
            v.box(3, height, z, 21, height, z, stair('deepslate_brick', face))
            for x in (2, 22):
                v.put(x, height, z, stair('stone_brick', face))
                v.put(x, height - 1, z, stair('oak', face, 'top'))
    for z, face in ((6, 'south'), (18, 'north')):
        # Full timber fascia under the first roof course prevents the old half-height seam.
        v.box(2, 7, z, 22, 7, z, log('oak', 'x'))
        for x in (3, 4, 12, 20, 21):
            add(v, x, 6, z, stair('oak', face, 'top'))
        for x in (7, 17):
            add(v, x, 6, z, slab('oak', 'top'))
    # Short purlin ends appear below the side trim, anchored into the solid gable wall.
    for x in (2, 22):
        for z in (9, 15):
            add(v, x, 9, z, log('oak', 'x'))


def visible_workshop_parts(v):
    # Only the small, visible benches and raw vanilla tool blocks seen through the bays.
    for lo, hi in ((5, 8), (16, 19)):
        for x in (lo, hi):
            add(v, x, 2, 16, 'oak_fence[east=false,west=false,north=false,south=false,waterlogged=false]')
        for x in range(lo, hi + 1):
            add(v, x, 3, 16, slab('oak', 'top'))
    add(v, 6, 4, 16, 'flower_pot')
    add(v, 18, 4, 16, 'potted_fern')
    add(v, 4, 2, 15, 'furnace[facing=east,lit=false]')
    add(v, 4, 2, 14, 'smithing_table')
    add(v, 8, 2, 15, 'barrel[facing=up,open=false]')
    add(v, 19, 2, 15, 'barrel[facing=up,open=false]')
    add(v, 20, 2, 5, 'barrel[facing=up,open=false]')
    add(v, 22, 2, 7, 'grindstone[face=floor,facing=east]')
    # One small shelf, fixed to the left rear wall; it does not partition the room.
    for z in (12, 14):
        add(v, 4, 4, z, 'oak_fence[east=false,west=true,north=false,south=false,waterlogged=false]')
    for z in range(12, 15):
        add(v, 4, 5, z, slab('oak', 'top'))


def lighting(v):
    for x in (4, 20):
        add(v, x, 5, 6, 'chain[axis=y,waterlogged=false]')
        safe_lantern(v, x, 4, 6)
    for x in (8, 16):
        add(v, x, 5, 9, 'chain[axis=y,waterlogged=false]')
        safe_lantern(v, x, 4, 9)
    # Side-door lamp is adjacent to the doorway and suspended from its own oak bracket.
    add(v, 22, 7, 13, stair('oak', 'west', 'top'))
    add(v, 22, 6, 13, 'chain[axis=y,waterlogged=false]')
    safe_lantern(v, 22, 5, 13)
    for x in (9, 15):
        add(v, x, 6, 18, stair('oak', 'north', 'top'))
        safe_lantern(v, x, 5, 18)


def planting(v):
    shrubs = [(1, 6), (2, 6), (2, 8), (2, 10), (2, 11), (1, 11), (2, 16), (2, 17),
              (22, 10), (22, 11), (22, 16), (22, 17), (22, 18), (21, 18),
              (4, 18), (4, 19), (8, 18), (9, 18), (15, 18), (20, 18), (20, 19)]
    leaves = 'oak_leaves[distance=1,persistent=true,waterlogged=false]'
    for x, z in shrubs:
        v.put(x, 1, z, 'grass_block[snowy=false]')
        add(v, x, 2, z, leaves)
    for x, z in ((2, 11), (2, 17), (22, 11), (22, 17), (4, 19), (20, 19)):
        add(v, x, 3, z, leaves)
    for x, z, plant in ((1, 5, 'fern'), (2, 5, 'short_grass'), (1, 10, 'short_grass'),
                        (1, 16, 'fern'), (2, 19, 'short_grass'), (22, 8, 'short_grass'),
                        (22, 19, 'fern'), (5, 19, 'short_grass'), (9, 19, 'fern'),
                        (15, 19, 'short_grass'), (21, 20, 'short_grass')):
        v.put(x, 1, z, 'grass_block[snowy=false]')
        add(v, x, 2, z, plant)


def construct(v):
    terrain(v)
    foundations_and_walls(v)
    windows_and_side_door(v)
    roof_and_cornice(v)
    visible_workshop_parts(v)
    lighting(v)
    planting(v)
    v.path((6, 3, 9, 13), 1, 'left repair entrance')
    v.path((15, 3, 18, 13), 1, 'right repair entrance')
    v.path((10, 10, 18, 14), 1, 'shared workshop circulation')
    v.path((20, 14, 20, 16), 1, 'side-door approach')
    v.zone('双开间维修主屋', [3, 7, 21, 17])
    v.zone('平地前场', [3, 1, 21, 6])
    v.levels = [1]
    v.entry = [8, 2, 7]
    return []


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--jar', type=Path, required=True)
    parser.add_argument('--world', type=Path, required=True)
    args = parser.parse_args()
    v = V(24, 22, args.jar, 'building', 'G10 乡野机修所 · 精细版')
    construct(v)
    v.finish()
    # No preserve_exterior call: all unoccupied volume deliberately remains air.
    relative = 'trade_points/factory/ground_station/rural_repair_shop/building.nbt'
    record = v.save((args.world / relative).parent)
    record.update(id='g10', title='G10 乡野机修所', category='factory', slug='rural_repair_shop',
                  version='refined', empty_space='air',
                  structure_id='cargoverse:trade_points/factory/ground_station/rural_repair_shop/building',
                  relative_file=relative)
    (HERE / 'work').mkdir(exist_ok=True)
    (HERE / 'work/g10_refined.json').write_text(json.dumps(record, ensure_ascii=False, indent=2), encoding='utf8')
    batch_file = HERE / 'work/buildings.json'
    batch = json.loads(batch_file.read_text(encoding='utf8'))
    batch = [record if item['id'] == 'g10' else item for item in batch]
    batch_file.write_text(json.dumps(batch, ensure_ascii=False, indent=2), encoding='utf8')
    print(json.dumps({key: record[key] for key in ('structure_id', 'size', 'solid_blocks')}, ensure_ascii=False), flush=True)


if __name__ == '__main__':
    main()
