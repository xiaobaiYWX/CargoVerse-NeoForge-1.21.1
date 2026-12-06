"""G13: pale clinic, layered copper hip roof and a centered timber entry porch.

Authored from the existing single-building concept. Front -Z; indoor and porch
floor Y=2, outdoor paving Y=1. All unused cells remain air for manual editing.
"""
import argparse
import json
from pathlib import Path
from primitives import V, slab, stair, wall, log, safe_lantern

HERE = Path(__file__).resolve().parent
COPPER = 'waxed_weathered_cut_copper'
PLASTER = 'smooth_sandstone'
POST = log('spruce', stripped=False)


def add(v, x, y, z, block):
    assert v.get(x, y, z) == 'air', ('detail collision', x, y, z, v.get(x, y, z))
    v.put(x, y, z, block)


def pane(axis):
    arms = ('east', 'west') if axis == 'x' else ('north', 'south')
    return 'glass_pane[' + ','.join(f'{s}={str(s in arms).lower()}' for s in ('east', 'north', 'south', 'west')) + ',waterlogged=false]'


def terrain(v):
    v.box(0, 0, 0, 23, 0, 21, 'dirt')
    v.box(0, 1, 0, 23, 1, 21, 'grass_block[snowy=false]')
    for z in range(22):
        for x in range(24):
            if z <= 5 or z >= 19 or x in (0, 1, 22, 23):
                n = (x * 13 + z * 7) % 23
                v.put(x, 1, z, 'stone_bricks' if n < 17 else 'andesite' if n < 21 else 'gravel')
    for x, z in ((2, 3), (3, 3), (20, 3), (21, 3), (4, 20), (19, 20)):
        v.put(x, 1, z, 'coarse_dirt')


def shell_and_frame(v):
    # The stone rim remains visible; the interior wooden floor does not replace it.
    v.box(2, 0, 7, 21, 1, 18, 'cobblestone')
    v.box(2, 2, 7, 21, 2, 18, 'stone_bricks')
    v.box(3, 2, 8, 20, 2, 17, 'birch_planks')
    for z in (7, 18):
        v.box(2, 3, z, 21, 7, z, PLASTER)
        for x in (2, 8, 15, 21):
            v.box(x, 3, z, x, 7, z, POST)
        v.box(2, 7, z, 21, 7, z, log('spruce', 'x'))
    for x in (2, 21):
        v.box(x, 3, 8, x, 7, 17, PLASTER)
        v.box(x, 3, 12, x, 7, 12, POST)
        v.box(x, 7, 7, x, 7, 18, log('spruce', 'z'))
    # A second, thin stone course below the windows follows the wall continuously.
    for z in (7, 18):
        for x in range(2, 22):
            if x not in (2, 8, 15, 21):
                v.put(x, 3, z, 'stone_bricks')
    for x in (2, 21):
        for z in range(8, 18):
            if z != 12:
                v.put(x, 3, z, 'stone_bricks')
    for x in (2, 8, 15, 21):
        for z in (7, 18):
            v.put(x, 2, z, 'polished_andesite')
    # Porch shares the door axis X=11.5; only the porch is raised above the front paving.
    v.box(8, 0, 3, 15, 1, 6, 'cobblestone')
    v.box(8, 2, 3, 15, 2, 6, 'stone_bricks')
    for x in (8, 15):
        v.put(x, 3, 3, 'polished_andesite')
        v.box(x, 4, 3, x, 6, 3, POST)
        v.box(x, 6, 4, x, 6, 6, log('spruce', 'z'))
    v.box(8, 6, 3, 15, 6, 3, log('spruce', 'x'))
    for x, face in ((9, 'west'), (14, 'east')):
        add(v, x, 5, 3, stair('spruce', face, 'top'))
    for x in range(10, 14):
        v.put(x, 2, 2, stair('stone_brick', 'south'))


def windows_and_doors(v):
    # The two wide front windows mirror around the same center as the doorway.
    for lo, hi in ((4, 7), (16, 19)):
        v.box(lo, 4, 7, hi, 6, 7, pane('x'))
        for x in range(lo, hi + 1):
            add(v, x, 3, 6, stair('stone_brick', 'south', 'top'))
            add(v, x, 7, 6, slab('spruce', 'top'))
            add(v, x, 3, 8, stair('spruce', 'north', 'top'))
    for x, outside, face in ((2, 1, 'east'), (21, 22, 'west')):
        for lo, hi in ((9, 10), (15, 16)):
            v.box(x, 4, lo, x, 6, hi, pane('z'))
            for z in range(lo, hi + 1):
                add(v, outside, 3, z, stair('stone_brick', face, 'top'))
                add(v, outside, 7, z, slab('spruce', 'top'))
    for lo, hi in ((5, 6), (17, 18)):
        v.box(lo, 4, 18, hi, 5, 18, pane('x'))
        v.box(lo, 6, 18, hi, 6, 18, log('spruce', 'x'))
        for x in range(lo, hi + 1):
            add(v, x, 3, 19, stair('stone_brick', 'north', 'top'))
            add(v, x, 6, 19, slab('spruce', 'top'))
    for x, hinge in ((11, 'left'), (12, 'right')):
        for y, half in ((3, 'lower'), (4, 'upper')):
            v.put(x, y, 7, f'spruce_door[facing=north,half={half},hinge={hinge},open=false,powered=false]')
        v.put(x, 5, 7, pane('x'))
    for x in (10, 13):
        v.box(x, 3, 7, x, 5, 7, log('spruce'))
    v.box(10, 6, 7, 13, 6, 7, log('spruce', 'x'))


def roof(v):
    # A continuous half-block rise per inward course creates a shallow hip without
    # the former broad three-block terraces. Solid backing closes every half-step.
    top = {}
    for z in range(6, 20):
        for x in range(1, 23):
            depth = min(x - 1, 22 - x, z - 6, 19 - z)
            y = 8 + depth // 2
            surface = y + (0.5 if depth % 2 == 0 else 1)
            top[x, z] = surface
            v.box(x, 8, z, x, y - 1, z, COPPER)
            # Small coherent variations, rather than noisy substitutions over every course.
            material = 'waxed_oxidized_cut_copper' if (x in (4, 5) and 10 <= z <= 12) or (x in (18, 19) and z == 15) else COPPER
            v.put(x, y, z, slab(material) if depth % 2 == 0 else material)
    # Solid warm fascia is distinct from the green roof; thin window hoods remain below.
    for z in (6, 19):
        v.box(1, 7, z, 22, 7, z, log('spruce', 'x'))
    for x in (1, 22):
        v.box(x, 7, 7, x, 7, 18, log('spruce', 'z'))
    for z, face in ((6, 'south'), (19, 'north')):
        for x in (2, 8, 15, 21):
            # At the front, the middle brackets fall inside the designed porch roof join.
            if z == 6 and x in (8, 15):
                continue
            add(v, x, 6, z, stair('spruce', face, 'top'))
    for x, face in ((1, 'east'), (22, 'west')):
        for z in (7, 12, 18):
            add(v, x, 6, z, stair('spruce', face, 'top'))
    # Porch roof is joined into the hip surface until their heights meet. It never
    # stops abruptly at the front wall or leaves a second roof obstructing the entry.
    for x in range(7, 17):
        y = 7 + min(x - 7, 16 - x)
        crest = x in (11, 12)
        surface = y + (0.5 if crest else 1)
        for z in range(2, 13):
            if top.get((x, z), -1) >= surface:
                continue
            v.box(x, 7 if z < 7 else 8, z, x, y - 1, z, 'spruce_planks')
            v.put(x, y, z, slab(COPPER) if crest else stair(COPPER, 'east' if x < 11 else 'west'))
        # The front overhang is only a bargeboard, not another filled wall
        # screening the plaster pediment and medical panel one block behind it.
        v.box(x, 7, 2, x, y - 2, 2, 'air')
        if crest:
            v.put(x, y - 1, 2, log('spruce', 'x'))
        else:
            v.put(x, y - 1, 2, stair('spruce', 'east' if x < 11 else 'west', 'top'))
    # Plaster pediment and a discrete green panel, behind its timber bargeboard.
    for x in range(8, 16):
        y = 7 + min(x - 7, 16 - x)
        v.box(x, 7, 3, x, y - 1, 3, PLASTER)
    v.box(10, 7, 3, 13, 9, 3, 'green_concrete')
    v.box(11, 7, 3, 12, 9, 3, 'white_concrete')
    v.box(10, 8, 3, 13, 8, 3, 'white_concrete')


def chimney(v):
    # One continuous masonry shaft with a small dark cowl, no loose floating cap.
    v.box(17, 3, 15, 17, 13, 15, 'stone_bricks')
    for y in (4, 10, 13):
        v.put(17, y, 15, 'polished_andesite')
    v.put(17, 14, 15, wall('polished_deepslate'))
    v.put(17, 15, 15, slab('polished_deepslate'))


def furnishings_and_lights(v):
    # Small exterior items visible in the concept; the treatment rooms stay unfurnished.
    for x in (9, 14):
        add(v, x, 3, 5, 'barrel[facing=up,open=false]')
        add(v, x, 4, 5, 'oak_leaves[distance=1,persistent=true,waterlogged=false]')
        safe_lantern(v, x, 4, 3)
    # Three-seat wooden waiting bench, with a separate back and end armrests.
    for x in (4, 5, 6):
        add(v, x, 2, 4, stair('spruce', 'south'))
    for x, face in ((3, 'west'), (7, 'east')):
        add(v, x, 2, 4, f'spruce_trapdoor[facing={face},half=bottom,open=true,powered=false,waterlogged=false]')
    for x in (5, 18):
        add(v, x, 4, 8, 'potted_fern')
    # Interior lights near the broad windows hang from short roof-mounted ties.
    for x in (5, 18):
        v.box(x, 7, 8, x, 7, 10, log('spruce', 'z'))
        safe_lantern(v, x, 6, 8)
    for x in (6, 17):
        add(v, x, 7, 17, stair('spruce', 'south', 'top'))
        safe_lantern(v, x, 6, 17)


def planting(v):
    shrubs = [(1, 7), (1, 8), (1, 11), (1, 12), (1, 13), (1, 17), (1, 18),
              (22, 7), (22, 8), (22, 11), (22, 12), (22, 13), (22, 17), (22, 18),
              (2, 6), (3, 6), (4, 6), (6, 6), (7, 6), (16, 6), (17, 6), (19, 6), (20, 6), (21, 6),
              (3, 19), (4, 19), (8, 19), (9, 19), (14, 19), (15, 19), (19, 19), (20, 19)]
    for x, z in shrubs:
        v.put(x, 1, z, 'grass_block[snowy=false]')
        add(v, x, 2, z, 'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    for x, z in ((1, 8), (1, 13), (22, 8), (22, 13), (3, 6), (20, 6), (9, 19), (14, 19)):
        add(v, x, 3, z, 'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    for x, z, plant in ((0, 8, 'fern'), (0, 15, 'short_grass'), (2, 5, 'short_grass'),
                        (7, 5, 'fern'), (17, 5, 'short_grass'), (21, 5, 'fern'),
                        (23, 9, 'short_grass'), (23, 16, 'fern'), (4, 20, 'fern'),
                        (10, 20, 'short_grass'), (18, 20, 'fern')):
        v.put(x, 1, z, 'grass_block[snowy=false]')
        add(v, x, 2, z, plant)


def construct(v):
    terrain(v)
    shell_and_frame(v)
    windows_and_doors(v)
    roof(v)
    chimney(v)
    furnishings_and_lights(v)
    planting(v)
    v.path((10, 0, 13, 1), 1, 'outdoor approach')
    v.path((10, 3, 13, 6), 2, 'clear central porch')
    v.path((9, 8, 14, 16), 2, 'unfurnished central room')
    v.path((4, 10, 19, 12), 2, 'cross-room circulation')
    v.levels = [1, 2]
    v.entry = [11, 3, 7]
    v.zone('救护主屋', [2, 7, 21, 18])
    v.zone('居中候诊门廊', [8, 3, 15, 6])
    return []


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--jar', type=Path, required=True)
    parser.add_argument('--world', type=Path, required=True)
    args = parser.parse_args()
    v = V(24, 22, args.jar, 'building', 'G13 野外救护所 · 精细版')
    construct(v)
    v.finish()
    relative = 'trade_points/market/ground_station/field_aid_station/building.nbt'
    record = v.save((args.world / relative).parent)
    record.update(id='g13', title='G13 野外救护所', category='market', slug='field_aid_station',
                  version='refined', empty_space='air',
                  structure_id='cargoverse:trade_points/market/ground_station/field_aid_station/building',
                  relative_file=relative)
    (HERE / 'work').mkdir(exist_ok=True)
    (HERE / 'work/g13_refined.json').write_text(json.dumps(record, ensure_ascii=False, indent=2), encoding='utf8')
    batch_path = HERE / 'work/buildings.json'
    batch = json.loads(batch_path.read_text(encoding='utf8'))
    batch = [record if item['id'] == 'g13' else item for item in batch]
    batch_path.write_text(json.dumps(batch, ensure_ascii=False, indent=2), encoding='utf8')
    print(json.dumps({k: record[k] for k in ('structure_id', 'size', 'solid_blocks')}, ensure_ascii=False), flush=True)


if __name__ == '__main__':
    main()
