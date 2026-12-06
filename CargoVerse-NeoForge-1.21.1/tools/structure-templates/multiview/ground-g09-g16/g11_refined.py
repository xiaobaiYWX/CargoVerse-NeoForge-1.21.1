"""G11: a copper-roof pump house, reconstructed part by part from its concept.

The little entry gable projects ahead of the taller main gable. Front is -Z;
inside floor Y=2, paving Y=1. Empty space stays air for subsequent editing.
"""
import argparse
import json
from pathlib import Path
from primitives import V, slab, stair, wall, log, safe_lantern

HERE = Path(__file__).resolve().parent
COPPER = 'waxed_weathered_cut_copper'
TIMBER = 'dark_oak'


def add(v, x, y, z, block):
    assert v.get(x, y, z) == 'air', ('detail collision', x, y, z, v.get(x, y, z))
    v.put(x, y, z, block)


def pane(axis):
    arms = ('east', 'west') if axis == 'x' else ('north', 'south')
    return 'glass_pane[' + ','.join(f'{s}={str(s in arms).lower()}' for s in ('east', 'north', 'south', 'west')) + ',waterlogged=false]'


def grounds(v):
    v.box(0, 0, 0, 23, 0, 21, 'dirt')
    v.box(0, 1, 0, 23, 1, 21, 'grass_block[snowy=false]')
    for z in range(1, 21):
        for x in range(1, 23):
            if z < 7 or z >= 19 or x < 3 or x >= 20:
                r = (x * 7 + z * 13) % 29
                material = 'stone_bricks' if r < 20 else 'andesite' if r < 25 else 'cobblestone'
                v.put(x, 1, z, material)
    for x in range(24):
        for z in (0, 21):
            v.put(x, 1, z, 'stone_bricks')
    for z in range(1, 21):
        for x in (0, 23):
            v.put(x, 1, z, 'stone_bricks')
    for x, z in ((2, 2), (9, 2), (10, 2), (8, 5), (9, 5), (19, 2), (20, 2), (21, 9), (22, 9)):
        v.put(x, 1, z, 'coarse_dirt')


def masonry(v):
    # The porch is a projecting part of this house, not a second detached building.
    for x1, z1, x2, z2 in ((3, 8, 19, 18), (12, 5, 19, 7)):
        v.box(x1, 0, z1, x2, 1, z2, 'cobblestone')
        v.box(x1, 2, z1, x2, 2, z2, 'stone_bricks')
    v.box(4, 2, 9, 18, 2, 17, 'smooth_stone')
    v.box(13, 2, 6, 18, 2, 8, 'smooth_stone')
    for z in (8, 18):
        v.box(3, 3, z, 19, 8, z, 'calcite')
    for x in (3, 19):
        v.box(x, 3, 9, x, 8, 17, 'calcite')
    # Main gables are closed with full infill behind their sloping timber trim.
    for x in range(3, 20):
        roof_y = 8 + min(x - 2, 20 - x)
        for z in (8, 18):
            v.box(x, 9, z, x, roof_y - 1, z, 'calcite')
    for x in (3, 19):
        for z in (8, 18):
            v.box(x, 2, z, x, 8, z, 'stone_bricks')
            for y in (3, 6):
                v.put(x, y, z, 'polished_andesite')
    # White central pier is proud of the main facade, as in the reference.
    v.box(11, 3, 7, 11, 13, 7, 'smooth_quartz')
    v.put(11, 2, 7, 'polished_andesite')
    for x in (12, 19):
        v.box(x, 3, 5, x, 7, 7, 'calcite')
        v.box(x, 3, 5, x, 7, 5, 'stone_bricks')
        v.put(x, 3, 5, 'polished_andesite')
    v.box(13, 3, 5, 18, 7, 5, 'calcite')
    for x in range(12, 20):
        roof_y = 7 + min(x - 11, 20 - x)
        v.box(x, 8, 5, x, roof_y - 1, 5, 'calcite')
    # Only the designed interior interface is opened in the shared main front wall.
    v.box(14, 3, 8, 17, 6, 8, 'air')
    # Two half-block treads bridge the single block floor difference.
    for x in range(14, 18):
        v.put(x, 2, 4, stair('stone_brick', 'south'))
    for x in (13, 18):
        v.put(x, 2, 4, 'stone_bricks')
        v.put(x, 3, 4, slab('stone_brick'))


def front_window(v):
    v.box(5, 4, 8, 9, 6, 8, pane('x'))
    v.box(5, 3, 8, 9, 3, 8, 'polished_andesite')
    v.box(5, 7, 8, 9, 7, 8, 'stone_bricks')
    for x in range(5, 10):
        add(v, x, 3, 7, stair('stone_brick', 'south', 'top'))
    for x in range(4, 11):
        add(v, x, 7, 7, slab('stone_brick', 'top'))


def side_window(v, x, lo, hi):
    outside = x - 1 if x == 3 else x + 1
    v.box(x, 4, lo, x, 6, hi, pane('z'))
    v.box(x, 3, lo, x, 3, hi, 'polished_andesite')
    v.box(x, 7, lo, x, 7, hi, 'smooth_quartz')
    for z in range(lo, hi + 1):
        add(v, outside, 3, z, stair('stone_brick', 'east' if x == 3 else 'west', 'top'))
        add(v, outside, 7, z, slab('smooth_quartz', 'top'))


def openings(v):
    front_window(v)
    # A broad right-hand display window and two smaller left-hand light bays.
    side_window(v, 19, 10, 13)
    for lo, hi in ((10, 11), (15, 16)):
        side_window(v, 3, lo, hi)
    # The two rear windows share the same centerline and stone framing rules.
    for center in (6, 15):
        v.box(center, 4, 18, center + 1, 5, 18, pane('x'))
        v.box(center, 3, 18, center + 1, 3, 18, 'polished_andesite')
        v.box(center, 6, 18, center + 1, 6, 18, 'smooth_quartz')
        for x in (center, center + 1):
            add(v, x, 3, 19, stair('stone_brick', 'north', 'top'))
            add(v, x, 6, 19, slab('smooth_quartz', 'top'))
    # Two actual two-high doors plus a glazed transom, centered on the small gable.
    for x, hinge in ((15, 'left'), (16, 'right')):
        for y, half in ((3, 'lower'), (4, 'upper')):
            v.put(x, y, 5, f'spruce_door[facing=north,half={half},hinge={hinge},open=false,powered=false]')
        v.put(x, 5, 5, pane('x'))
    for x in (14, 17):
        v.box(x, 3, 5, x, 5, 5, log('spruce'))
    v.box(14, 6, 5, 17, 6, 5, log('spruce', 'x'))


def roof(v):
    # The main ridge runs along Z. Green copper rests on an independent dark timber edge.
    for x in range(2, 21):
        height = 8 + min(x - 2, 20 - x)
        for z in range(7, 20):
            copper = 'waxed_oxidized_cut_copper' if (x, z) in ((4, 13), (4, 14), (17, 10), (17, 11), (18, 16)) else COPPER
            if x == 11:
                v.put(x, height, z, slab(copper))
            else:
                v.put(x, height, z, stair(copper, 'east' if x < 11 else 'west'))
        for z in (7, 19):
            if x == 11:
                v.put(x, height, z, COPPER)
                v.put(x, height - 1, z, log(TIMBER, 'z'))
            else:
                v.put(x, height - 1, z, stair(TIMBER, 'east' if x < 11 else 'west', 'top'))
    for x, facing in ((2, 'east'), (20, 'west')):
        v.box(x, 7, 7, x, 7, 19, log(TIMBER, 'z'))
        for z in (8, 13, 18):
            add(v, x, 6, z, stair(TIMBER, facing, 'top'))
    # Smaller gable roof extends three blocks ahead of the main facade.
    for x in range(11, 21):
        height = 7 + min(x - 11, 20 - x)
        face = 'east' if x <= 15 else 'west'
        for z in range(4, 8):
            # This is the explicitly designed roof junction at the right main eave.
            v.put(x, height, z, slab(COPPER) if x in (15, 16) else stair(COPPER, face))
        if x in (15, 16):
            v.put(x, height - 1, 4, log(TIMBER, 'x'))
        else:
            v.put(x, height - 1, 4, stair(TIMBER, face, 'top'))
    # Solid rim under the low edges closes their half-block junctions.
    for x, face in ((11, 'east'), (20, 'west')):
        for z in range(5, 8):
            if v.get(x, 6, z) == 'air':
                v.put(x, 6, z, log(TIMBER, 'z'))
        add(v, x, 5, 5, stair(TIMBER, face, 'top'))
    # Purlins behind the main gable support the shell without subdividing usable space.
    for x, y in ((7, 12), (11, 16), (15, 12)):
        v.box(x, y, 9, x, y, 17, log(TIMBER, 'z'))


def water_details(v):
    # Low sealed well: shallow stone surround with a grating over a solid dark cover.
    for x in range(4, 8):
        for z in range(2, 5):
            v.put(x, 1, z, 'polished_deepslate')
            if x in (4, 7) or z in (2, 4):
                add(v, x, 2, z, slab('stone_brick'))
            else:
                add(v, x, 2, z, 'iron_trapdoor[facing=north,half=bottom,open=false,powered=false,waterlogged=false]')
    # Right-wall pipe: grounded shaft, upper elbow, attached flange and one small valve.
    v.put(21, 2, 17, 'polished_andesite')
    v.box(21, 3, 17, 21, 5, 17, COPPER)
    v.put(21, 6, 17, stair(COPPER, 'west'))
    v.put(20, 6, 17, COPPER)
    v.put(20, 5, 17, 'waxed_chiseled_copper')
    add(v, 22, 4, 17, 'waxed_weathered_copper_trapdoor[facing=west,half=bottom,open=true,powered=false,waterlogged=false]')
    # A second short return pipe is visible on the back-left, attached to the same house.
    v.put(2, 2, 17, 'polished_andesite')
    v.box(2, 3, 17, 2, 5, 17, COPPER)
    v.put(2, 6, 17, stair(COPPER, 'east'))


def lights(v):
    # All lamps are separate from the stone corner columns and the white gable pier.
    for x, z, y in ((3, 7, 7), (19, 4, 6)):
        add(v, x, y, z, stair(TIMBER, 'south', 'top'))
        add(v, x, y - 1, z, 'chain[axis=y,waterlogged=false]')
        safe_lantern(v, x, y - 2, z)
    add(v, 16, 7, 4, stair(TIMBER, 'south', 'top'))
    safe_lantern(v, 16, 6, 4)
    add(v, 11, 13, 6, stair(TIMBER, 'south', 'top'))
    add(v, 11, 12, 6, 'chain[axis=y,waterlogged=false]')
    safe_lantern(v, 11, 11, 6)
    # This location uses the already-built side-eave bracket at Y=6.
    add(v, 20, 5, 8, 'chain[axis=y,waterlogged=false]')
    safe_lantern(v, 20, 4, 8)
    for x in (3, 10):
        add(v, x, 2, 2, wall('stone_brick'))
        safe_lantern(v, x, 3, 2, hanging=False)
    # Two rear interior lamps hang from new cross-ties, clear of the window glass.
    for center in (6, 15):
        v.box(center, 7, 15, center, 7, 17, log(TIMBER, 'z'))
        safe_lantern(v, center, 6, 17)


def plants(v):
    leaves = 'oak_leaves[distance=1,persistent=true,waterlogged=false]'
    bushes = [(2, 7), (2, 8), (3, 6), (4, 6), (5, 6), (6, 6), (7, 6), (9, 6), (10, 6),
              (11, 4), (12, 4), (19, 3), (20, 4), (20, 5), (21, 6), (20, 9),
              (20, 10), (20, 11), (20, 13), (20, 14), (20, 15), (20, 16),
              (22, 18), (21, 19), (19, 19), (18, 19), (16, 19), (14, 19),
              (11, 19), (9, 19), (6, 19), (4, 19), (2, 18), (2, 15), (2, 13), (2, 10)]
    for x, z in bushes:
        v.put(x, 1, z, 'grass_block[snowy=false]')
        add(v, x, 2, z, leaves)
    for x, z in ((2, 8), (20, 14), (20, 16), (21, 19), (4, 19), (2, 13)):
        add(v, x, 3, z, leaves)
    for x, z, plant in ((1, 7, 'fern'), (1, 12, 'short_grass'), (1, 16, 'fern'),
                        (4, 5, 'fern'), (9, 4, 'short_grass'), (11, 2, 'short_grass'),
                        (19, 1, 'short_grass'), (22, 7, 'fern'), (22, 12, 'short_grass'),
                        (22, 16, 'fern'), (18, 20, 'short_grass'), (8, 20, 'fern')):
        v.put(x, 1, z, 'grass_block[snowy=false]')
        add(v, x, 2, z, plant)


def construct(v):
    grounds(v)
    masonry(v)
    openings(v)
    roof(v)
    water_details(v)
    lights(v)
    plants(v)
    v.path((14, 6, 17, 12), 2, 'entry vestibule to pump room')
    v.path((6, 10, 17, 16), 2, 'empty main work area')
    v.path((14, 0, 17, 3), 1, 'outdoor approach')
    v.levels = [1, 2]
    v.entry = [15, 3, 5]
    v.zone('净水主屋', [3, 8, 19, 18])
    v.zone('前伸双门厅', [12, 5, 19, 7])
    v.zone('封闭井盖', [4, 2, 7, 4])
    return []


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--jar', type=Path, required=True)
    parser.add_argument('--world', type=Path, required=True)
    args = parser.parse_args()
    v = V(24, 22, args.jar, 'building', 'G11 泉源净水所 · 精细版')
    construct(v)
    v.finish()
    relative = 'trade_points/factory/ground_station/spring_water_station/building.nbt'
    record = v.save((args.world / relative).parent)
    record.update(id='g11', title='G11 泉源净水所', category='factory', slug='spring_water_station',
                  version='refined', empty_space='air',
                  structure_id='cargoverse:trade_points/factory/ground_station/spring_water_station/building',
                  relative_file=relative)
    (HERE / 'work').mkdir(exist_ok=True)
    (HERE / 'work/g11_refined.json').write_text(json.dumps(record, ensure_ascii=False, indent=2), encoding='utf8')
    batch_path = HERE / 'work/buildings.json'
    batch = json.loads(batch_path.read_text(encoding='utf8'))
    batch = [record if item['id'] == 'g11' else item for item in batch]
    batch_path.write_text(json.dumps(batch, ensure_ascii=False, indent=2), encoding='utf8')
    print(json.dumps({k: record[k] for k in ('structure_id', 'size', 'solid_blocks')}, ensure_ascii=False), flush=True)


if __name__ == '__main__':
    main()
