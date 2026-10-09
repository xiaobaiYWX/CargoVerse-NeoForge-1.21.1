"""G15: low patched copper hip, glazed shop and an open bay in one timber frame.

Measured from the existing single_reference.png. Front -Z, shop/working floor
Y=2 and approach Y=1. Empty cells are air, including outside the building.
"""
import argparse
import json
from pathlib import Path
from primitives import V, slab, stair, wall, log, safe_lantern

HERE = Path(__file__).resolve().parent
POST = log('oak', stripped=False)


def add(v, x, y, z, block):
    assert v.get(x, y, z) == 'air', ('detail collision', x, y, z, v.get(x, y, z))
    v.put(x, y, z, block)


def pane(axis):
    arms = ('east', 'west') if axis == 'x' else ('north', 'south')
    return 'glass_pane[' + ','.join(f'{s}={str(s in arms).lower()}' for s in ('east', 'north', 'south', 'west')) + ',waterlogged=false]'


def trap(wood, face, half='top'):
    return f'{wood}_trapdoor[facing={face},half={half},open=true,powered=false,waterlogged=false]'


def terrain(v):
    v.box(0, 0, 0, 23, 0, 21, 'dirt')
    for z in range(22):
        for x in range(24):
            n = (x * 13 + z * 19) % 31
            material = 'cobblestone' if n < 16 else 'mossy_cobblestone' if n < 21 else 'andesite' if n < 27 else 'gravel'
            v.put(x, 1, z, material)
    # Two clear strips: front shop entrance and the side sorting bay.
    v.box(10, 1, 0, 13, 1, 3, 'stone_bricks')
    v.box(17, 1, 0, 19, 1, 3, 'stone_bricks')
    v.box(2, 0, 5, 21, 1, 18, 'cobblestone')
    v.box(2, 2, 5, 14, 2, 18, 'stone_bricks')
    v.box(3, 2, 6, 13, 2, 17, 'spruce_planks')
    for z in range(5, 19):
        for x in range(15, 22):
            v.put(x, 2, z, 'stone_bricks' if (x + z) % 5 else 'mossy_stone_bricks')
    # Landing in front of the double door, then a single full-block rise.
    v.box(10, 2, 4, 13, 2, 4, 'stone_bricks')
    for x in range(10, 14):
        add(v, x, 2, 3, stair('stone_brick', 'south'))
    for x in range(16, 21):
        add(v, x, 2, 4, stair('stone_brick', 'south'))


def walls_and_frame(v):
    # One shop room, attached to an open last bay. No second shed or extra roof.
    for z in (5, 18):
        v.box(2, 3, z, 14, 6, z, 'andesite')
    for x in (2, 14):
        v.box(x, 3, 6, x, 6, 17, 'andesite')
    # Large repair patches, rather than per-block noise over every facade.
    v.box(2, 3, 12, 2, 5, 15, 'tuff_bricks')
    v.box(4, 3, 18, 6, 5, 18, 'stone_bricks')
    v.box(11, 3, 18, 13, 5, 18, 'tuff_bricks')
    v.box(14, 3, 15, 14, 5, 17, 'stone_bricks')
    for z in (5, 18):
        v.box(2, 3, z, 14, 3, z, 'stone_bricks')
    for x in (2, 14):
        v.box(x, 3, 6, x, 3, 17, 'stone_bricks')
    for x, z in ((4, 5), (7, 5), (2, 9), (2, 14), (6, 18), (12, 18), (14, 17)):
        v.put(x, 3, z, 'mossy_stone_bricks')
    # A low rear retaining curb belongs to the same sorting floor.
    v.box(15, 3, 18, 20, 3, 18, 'stone_bricks')
    posts = {(x, z) for x in (2, 14, 21) for z in (5, 11, 18)} | {(9, 5), (8, 18)}
    for x, z in sorted(posts):
        v.put(x, 2, z, 'stone_bricks')
        v.put(x, 3, z, 'stone_bricks')
        v.box(x, 4, z, x, 7, z, POST)
    for z in (5, 18):
        v.box(2, 7, z, 21, 7, z, log('oak', 'x'))
    for x in (2, 14, 21):
        v.box(x, 7, 5, x, 7, 18, log('oak', 'z'))
    v.box(3, 7, 11, 20, 7, 11, log('oak', 'x'))
    # Stone shoulders at exposed feet leave the walking strips unobstructed.
    for x, z in ((2, 5), (9, 5), (14, 5), (21, 5), (2, 18), (21, 18)):
        dz = -1 if z == 5 else 1
        add(v, x, 2, z + dz, stair('stone_brick', 'south' if dz == -1 else 'north'))
        add(v, x, 3, z + dz, wall('stone_brick'))
    for x, z in ((2, 11), (21, 11)):
        dx = -1 if x == 2 else 1
        add(v, x + dx, 2, z, stair('stone_brick', 'east' if dx == -1 else 'west'))
        add(v, x + dx, 3, z, wall('stone_brick'))


def windows_and_doors(v):
    # Main glazed display: 4 by 3, with visible masonry jambs and a deep sill.
    v.box(4, 4, 5, 7, 6, 5, pane('x'))
    for x in (3, 8):
        v.box(x, 3, 5, x, 6, 5, 'polished_andesite')
    for x in range(4, 8):
        add(v, x, 3, 4, stair('stone_brick', 'south', 'top'))
    # Double oak entrance with a two-high transom, separate from the post grid.
    for x, hinge in ((11, 'left'), (12, 'right')):
        for y, half in ((3, 'lower'), (4, 'upper')):
            v.put(x, y, 5, f'oak_door[facing=north,half={half},hinge={hinge},open=false,powered=false]')
        v.box(x, 5, 5, x, 6, 5, pane('x'))
    for x in (10, 13):
        v.box(x, 3, 5, x, 6, 5, 'polished_andesite')
    # Side glazing repeats clear bay sizes, not arbitrary one-block offsets.
    for x, outside, face in ((2, 1, 'east'), (14, 15, 'west')):
        v.box(x, 4, 7, x, 6, 9, pane('z'))
        for z in range(7, 10):
            add(v, outside, 3, z, stair('stone_brick', face, 'top'))
    v.box(2, 4, 13, 2, 5, 16, pane('z'))
    v.box(2, 6, 13, 2, 6, 16, log('oak', 'z'))
    # The inner connection has a clear two-wide, three-high opening.
    v.box(14, 3, 13, 14, 5, 14, 'air')
    v.box(14, 6, 12, 14, 6, 15, log('oak', 'z'))
    for z in (12, 15):
        v.box(14, 3, z, 14, 5, z, log('oak'))
    # Small rear windows sit centrally within their own framed wall panels.
    for lo, hi in ((4, 6), (10, 12)):
        v.box(lo, 4, 18, hi, 5, 18, pane('x'))
        v.box(lo, 6, 18, hi, 6, 18, log('oak', 'x'))
        for x in range(lo, hi + 1):
            add(v, x, 3, 19, stair('stone_brick', 'north', 'top'))
    # Open timber shutters on the small back lights are shallow wall attachments.
    for x, face in ((3, 'east'), (7, 'west'), (9, 'east'), (13, 'west')):
        for y in (4, 5):
            add(v, x, y, 19, trap('spruce', 'south'))


def timber_details(v):
    # Complete front/rear fascia sits directly under the first roof course.
    v.box(1, 7, 4, 22, 7, 4, log('spruce', 'x'))
    v.box(1, 7, 19, 22, 7, 19, log('spruce', 'x'))
    for x in (1, 22):
        v.box(x, 7, 5, x, 7, 18, log('spruce', 'z'))
    # Knee braces attach below beams in the open bay. They never cut the posts.
    for z in (5, 11, 18):
        for x, face in ((15, 'west'), (20, 'east')):
            add(v, x, 6, z, stair('oak', face, 'top'))
    for x in (2, 9, 14, 21):
        add(v, x, 6, 4, trap('spruce', 'south'))
        for dx, face in ((-1, 'east'), (1, 'west')):
            if 1 <= x + dx <= 22:
                add(v, x + dx, 6, 4, stair('oak', face, 'top'))
    for z in (5, 11, 18):
        add(v, 22, 6, z, trap('spruce', 'west'))
        for dz, face in ((-1, 'south'), (1, 'north')):
            if 5 <= z + dz <= 18:
                add(v, 21, 6, z + dz, stair('oak', face, 'top'))
    for x in (2, 8, 14, 21):
        add(v, x, 6, 19, trap('spruce', 'north'))
    # Vertical wooden repairs are attached alongside closed masonry, away from glazing.
    for y in (4, 5):
        add(v, 1, y, 12, trap('oak', 'east'))
        add(v, 15, y, 16, trap('spruce', 'west'))


def roof_material(x, z):
    # Whole repair sheets laid across the roof; avoid a repeating checker pattern.
    patches = [
        (2, 4, 5, 7, 'waxed_exposed_cut_copper'),
        (8, 4, 11, 6, 'waxed_oxidized_cut_copper'),
        (16, 4, 19, 8, 'waxed_exposed_cut_copper'),
        (20, 6, 22, 9, 'waxed_cut_copper'),
        (2, 10, 5, 13, 'waxed_oxidized_cut_copper'),
        (8, 10, 11, 13, 'waxed_exposed_cut_copper'),
        (15, 12, 18, 15, 'waxed_oxidized_cut_copper'),
        (19, 16, 22, 19, 'waxed_exposed_cut_copper'),
        (3, 17, 6, 19, 'waxed_exposed_cut_copper'),
        (10, 16, 13, 19, 'waxed_oxidized_cut_copper'),
        (5, 5, 7, 7, 'spruce'),
        (12, 8, 14, 11, 'spruce'),
        (18, 10, 20, 12, 'spruce'),
        (4, 14, 7, 15, 'spruce'),
        (14, 17, 16, 19, 'spruce'),
    ]
    result = 'waxed_weathered_cut_copper'
    for x1, z1, x2, z2, material in patches:
        if x1 <= x <= x2 and z1 <= z <= z2:
            result = material
    return result


def roof(v):
    # Shallow asymmetric hip: the ridge stays over the shop; the long right slope
    # covers the sorting bay. Half-block courses preserve the concept's low roof.
    for z in range(4, 20):
        for x in range(1, 23):
            rise = min(x - 1, (22 - x) // 2, z - 4, 19 - z, 6)
            y = 8 + rise // 2
            material = roof_material(x, z)
            # Timber backing closes the riser beneath every raised half slab.
            # This also gives the interior a continuous ceiling, rather than cracks.
            if y > 8:
                v.box(x, 8, z, x, y - 1, z, 'spruce_planks')
            full = 'spruce_planks' if material == 'spruce' else material
            v.put(x, y, z, full if rise % 2 else slab(material))
    # Small masonry flue, supported from the shop floor to its cap.
    v.box(5, 3, 14, 5, 12, 14, 'cobblestone')
    v.put(5, 11, 14, 'mossy_stone_bricks')
    v.put(5, 12, 14, 'stone_bricks')
    add(v, 5, 13, 14, wall('stone_brick'))
    add(v, 5, 14, 14, slab('stone_brick'))


def rack(v, z):
    # Thin dark uprights and wooden shelves are distinct pieces, like the reference.
    for x, inward in ((17, 'east'), (20, 'west')):
        for y in range(3, 6):
            arms = {inward: 'low'} if y in (3, 5) else {}
            add(v, x, y, z, wall('polished_deepslate', **arms))
    for x in (18, 19):
        for y in (3, 5):
            add(v, x, y, z, slab('spruce', 'top'))
    # A few full-size silhouettes, rather than invented miniature items.
    for x, y, block in ((18, 4, 'barrel[facing=north,open=false]'),
                         (19, 4, 'chiseled_stone_bricks'),
                         (18, 6, 'waxed_exposed_cut_copper'),
                         (19, 6, 'polished_andesite')):
        add(v, x, y, z, block)


def salvage_details(v):
    # The first shelf is visible from the entrance; the second faces the rear.
    rack(v, 10)
    rack(v, 17)
    # Two small side piles leave the central approach and internal passage clear.
    for x, z, height in ((15, 6, 1), (15, 10, 2), (22, 7, 1), (22, 17, 1)):
        for y in range(3, 3 + height):
            add(v, x, y, z, 'barrel[facing=up,open=false]')
    # Footings under exterior barrels meet their bottom face without a gap.
    for z in (7, 17):
        add(v, 22, 2, z, 'stone_bricks')
    # A small off-route stone worktop with a vanilla wheel conveys the shop's use.
    add(v, 16, 3, 16, 'stone_bricks')
    add(v, 16, 4, 16, 'grindstone[face=floor,facing=east]')


def lighting(v):
    # All lantern locations are reserved air beside, never inside, structural posts.
    for x in (4, 11, 18):
        add(v, x, 6, 4, log('oak', 'z'))
        add(v, x, 6, 3, stair('oak', 'south', 'top'))
        safe_lantern(v, x, 5, 3)
    for z in (8, 15):
        safe_lantern(v, 21, 6, z)
    for x in (5, 11, 18):
        safe_lantern(v, x, 6, 18 if x == 18 else 11)


def planting(v):
    bushes = [(1, 5), (1, 6), (1, 17), (1, 18), (2, 4), (3, 4),
              (8, 4), (9, 4), (14, 4), (15, 4), (22, 18), (21, 19),
              (2, 19), (3, 19), (8, 19), (14, 19), (15, 19)]
    for x, z in bushes:
        if v.get(x, 2, z) == 'air':
            add(v, x, 2, z, 'oak_leaves[distance=1,persistent=true,waterlogged=false]')
        if (x, z) in ((1, 6), (1, 17), (8, 4), (15, 4), (22, 18), (15, 19)):
            add(v, x, 3, z, 'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    # Small planter at the display window, clear of the entry steps.
    add(v, 4, 2, 2, 'barrel[facing=up,open=false]')
    add(v, 4, 3, 2, 'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    for x, z in ((0, 7), (1, 20), (7, 20), (23, 14)):
        v.put(x, 1, z, 'grass_block[snowy=false]')
        add(v, x, 2, z, 'short_grass')


def construct(v):
    terrain(v)
    walls_and_frame(v)
    windows_and_doors(v)
    timber_details(v)
    roof(v)
    salvage_details(v)
    lighting(v)
    planting(v)
    v.path((10, 6, 12, 16), 2, 'shop entry aisle')
    v.path((16, 5, 19, 9), 2, 'sorting bay front approach')
    v.path((13, 13, 20, 14), 2, 'shop to open bay connection')
    v.levels = [1, 2]
    v.entry = [11, 3, 5]
    v.zone('旧件检验铺', [2, 5, 14, 18])
    v.zone('同屋顶开放分类间', [15, 5, 21, 18])
    v.zone('前侧入口与台阶', [10, 3, 13, 4])
    return []


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--jar', type=Path, required=True)
    parser.add_argument('--world', type=Path, required=True)
    args = parser.parse_args()
    v = V(24, 22, args.jar, 'building', 'G15 旧件回收铺 · 精细版')
    construct(v)
    v.finish()
    relative = 'trade_points/market/ground_station/salvage_parts_shop/building.nbt'
    record = v.save((args.world / relative).parent)
    record.update(id='g15', title='G15 旧件回收铺', category='market', slug='salvage_parts_shop',
                  version='refined', empty_space='air',
                  structure_id='cargoverse:trade_points/market/ground_station/salvage_parts_shop/building',
                  relative_file=relative)
    (HERE / 'work').mkdir(exist_ok=True)
    (HERE / 'work/g15_refined.json').write_text(json.dumps(record, ensure_ascii=False, indent=2), encoding='utf8')
    batch_path = HERE / 'work/buildings.json'
    batch = json.loads(batch_path.read_text(encoding='utf8'))
    batch = [record if item['id'] == 'g15' else item for item in batch]
    batch_path.write_text(json.dumps(batch, ensure_ascii=False, indent=2), encoding='utf8')
    print(json.dumps({k: record[k] for k in ('structure_id', 'size', 'solid_blocks')}, ensure_ascii=False), flush=True)


if __name__ == '__main__':
    main()
