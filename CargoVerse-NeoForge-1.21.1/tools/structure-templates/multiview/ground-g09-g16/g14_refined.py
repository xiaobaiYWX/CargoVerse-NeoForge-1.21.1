"""G14: two joined stone gables, offset entry porch and a compact weather mast.

Existing single_reference.png is the design source. Front -Z. Cabin and porch
floor Y=3, outside Y=1. Empty cells remain air; no structure void is authored.
"""
import argparse
import json
from pathlib import Path
from primitives import V, slab, stair, wall, log, safe_lantern

HERE = Path(__file__).resolve().parent
POST = log('spruce', stripped=False)


def add(v, x, y, z, block):
    assert v.get(x, y, z) == 'air', ('detail collision', x, y, z, v.get(x, y, z))
    v.put(x, y, z, block)


def pane(axis):
    arms = ('east', 'west') if axis == 'x' else ('north', 'south')
    return 'glass_pane[' + ','.join(f'{s}={str(s in arms).lower()}' for s in ('east', 'north', 'south', 'west')) + ',waterlogged=false]'


def roof_profile(x, z):
    # Two joined gables are one cabin. The taller left roof begins at the main
    # facade; the lower right roof continues forward to cover the open porch.
    choices = []
    if 2 <= x <= 12 and 7 <= z <= 19:
        choices.append((9 + min(x - 2, 12 - x), 'main'))
    if 10 <= x <= 20 and 3 <= z <= 19:
        choices.append((8 + min(x - 10, 20 - x), 'entry'))
    return max(choices, default=(0, 'none'))


def terrain(v):
    v.box(0, 0, 0, 23, 0, 21, 'dirt')
    v.box(0, 1, 0, 23, 1, 21, 'grass_block[snowy=false]')
    for z in range(1, 21):
        for x in range(1, 23):
            if z <= 7 or z >= 19 or x <= 2 or x >= 20:
                n = (x * 13 + z * 7) % 29
                material = 'cobblestone' if n < 14 else 'gravel' if n < 21 else 'andesite' if n < 26 else 'coarse_dirt'
                v.put(x, 1, z, material)
    # The approach is legible but has no decorative rectangular platform border.
    v.box(14, 1, 0, 16, 1, 2, 'cobblestone')


def foundations_and_walls(v):
    v.box(3, 0, 8, 19, 2, 18, 'cobblestone')
    v.box(3, 3, 8, 19, 3, 18, 'cobblestone')
    v.box(4, 3, 9, 18, 3, 17, 'spruce_planks')
    for x in range(3, 20):
        y, _ = roof_profile(x, 8)
        for z in (8, 18):
            v.box(x, 4, z, x, y - 1, z, 'spruce_planks')
            if x in (4, 5, 17):
                v.put(x, 2, z, 'mossy_cobblestone')
    for x in (3, 19):
        height, _ = roof_profile(x, 10)
        v.box(x, 4, 9, x, height - 1, 17, 'spruce_planks')
        for z in (10, 15, 17):
            v.put(x, 2, z, 'mossy_cobblestone')
    for z, xs in ((8, (3, 7, 11, 19)), (18, (3, 11, 19))):
        for x in xs:
            v.box(x, 4, z, x, 8, z, POST)
        v.box(3, 8, z, 19, 8, z, log('spruce', 'x'))
    for x in (3, 19):
        v.box(x, 4, 13, x, 8, 13, POST)
        v.box(x, 8, 8, x, 8, 18, log('spruce', 'z'))
    # Timber outlined main gable: the fill remains behind the front bargeboard.
    v.box(4, 10, 8, 10, 10, 8, log('spruce', 'x'))
    v.box(7, 9, 8, 7, 13, 8, POST)
    v.box(7, 9, 18, 7, 13, 18, POST)
    v.box(15, 9, 18, 15, 12, 18, POST)
    # An open front porch on the lower gable, aligned with the single doorway X=15.
    v.box(11, 0, 3, 19, 2, 7, 'cobblestone')
    v.box(11, 3, 3, 19, 3, 7, 'spruce_planks')
    for x in (11, 19):
        v.box(x, 2, 4, x, 3, 4, 'cobblestone')
        v.box(x, 4, 4, x, 7, 4, POST)
        v.box(x, 7, 5, x, 7, 7, log('spruce', 'z'))
    v.box(11, 7, 4, 19, 7, 4, log('spruce', 'x'))
    for x, face in ((12, 'west'), (18, 'east')):
        add(v, x, 6, 4, stair('spruce', face, 'top'))
    for x in range(11, 20):
        y, _ = roof_profile(x, 4)
        v.box(x, 8, 4, x, y - 1, 4, 'spruce_planks')
    v.box(12, 8, 4, 18, 8, 4, log('spruce', 'x'))
    v.box(15, 9, 4, 15, 12, 4, POST)
    # Two full-block rises use four half-height treads in front of the landing.
    for x in range(14, 17):
        v.put(x, 2, 1, stair('spruce', 'south'))
        v.put(x, 2, 2, 'cobblestone')
        v.put(x, 3, 2, stair('spruce', 'south'))
    for x in (13, 17):
        v.put(x, 2, 1, wall('cobblestone', south='low'))
        v.box(x, 2, 2, x, 3, 2, 'cobblestone')
        for z in (2, 3):
            add(v, x, 4, z, 'spruce_fence[north=true,south=true,east=false,west=false,waterlogged=false]')


def openings(v):
    for lo, hi in ((4, 6), (8, 10)):
        v.box(lo, 5, 8, hi, 7, 8, pane('x'))
        v.box(lo, 4, 8, hi, 4, 8, log('spruce', 'x'))
        for x in range(lo, hi + 1):
            add(v, x, 4, 7, stair('spruce', 'south', 'top'))
            add(v, x, 8, 7, slab('spruce', 'top'))
    for x, outside, face in ((3, 2, 'east'), (19, 20, 'west')):
        for lo, hi in ((10, 11), (15, 16)):
            v.box(x, 5, lo, x, 7, hi, pane('z'))
            v.box(x, 4, lo, x, 4, hi, log('spruce', 'z'))
            for z in range(lo, hi + 1):
                add(v, outside, 4, z, stair('spruce', face, 'top'))
                add(v, outside, 8, z, slab('spruce', 'top'))
    for lo, hi in ((5, 7), (15, 17)):
        v.box(lo, 5, 18, hi, 6, 18, pane('x'))
        v.box(lo, 4, 18, hi, 4, 18, log('spruce', 'x'))
        v.box(lo, 7, 18, hi, 7, 18, log('spruce', 'x'))
        for x in range(lo, hi + 1):
            add(v, x, 4, 19, stair('spruce', 'north', 'top'))
            add(v, x, 7, 19, slab('spruce', 'top'))
    for y, half in ((4, 'lower'), (5, 'upper')):
        v.put(15, y, 8, f'oak_door[facing=north,half={half},hinge=left,open=false,powered=false]')
    v.put(15, 6, 8, pane('x'))
    for x in (14, 16):
        v.box(x, 4, 8, x, 6, 8, log('oak'))
    v.box(14, 7, 8, 16, 7, 8, log('spruce', 'x'))
    # The blue mounting plaque is a separate wall attachment clear of all windows.
    add(v, 17, 5, 7, 'blue_concrete')
    add(v, 17, 6, 7, slab('polished_andesite', 'bottom'))


def roofs(v):
    # Author the union once, preserving the lower porch gable and higher left roof.
    for z in range(3, 20):
        for x in range(2, 21):
            y, part = roof_profile(x, z)
            if not y:
                continue
            center = 7 if part == 'main' else 15
            face = 'east' if x < center else 'west'
            if z >= 7 and x in (11, 12):
                # Full valley tiles close the meeting of opposing stair slopes.
                v.put(x, y, z, 'stone_bricks')
            else:
                v.put(x, y, z, slab('stone_brick') if x == center else stair('stone_brick', face))
            edge = z == 19 or (part == 'main' and z == 7) or (part == 'entry' and z == 3)
            if edge:
                v.put(x, y, z, slab('andesite') if x == center else stair('andesite', face))
                # Bargeboard only: do not fill the facade's frontmost plane.
                v.put(x, y - 1, z, log('spruce', 'z') if x == center else stair('spruce', face, 'top'))
    for x, z1, z2, y, face in ((2, 7, 19, 8, 'east'), (20, 3, 19, 7, 'west')):
        v.box(x, y, z1, x, y, z2, log('spruce', 'z'))
        for z in (z1 + 1, 13, 18):
            if v.get(x, y - 1, z) == 'air':
                add(v, x, y - 1, z, stair('spruce', face, 'top'))
    # Purlins lie inside the roof, outside head-height circulation.
    v.box(7, 13, 9, 7, 13, 17, log('spruce', 'z'))
    v.box(15, 12, 5, 15, 12, 17, log('spruce', 'z'))
    # Small blue end caps are HRI accents on the porch trim, not replacement posts.
    for x in (10, 20):
        v.put(x, 7, 3, 'blue_concrete')
    # Masonry stove flue on the rear left slope, with a supported dark cowl.
    v.box(5, 4, 15, 5, 15, 15, 'cobblestone')
    v.put(5, 14, 15, 'stone_bricks')
    v.put(5, 16, 15, wall('polished_deepslate'))
    v.put(5, 17, 15, slab('polished_deepslate'))


def observation_box(v):
    # Compact white louvered screen beside the steps, on its own narrow stand.
    for y in (2, 3):
        add(v, 20, y, 2, wall('andesite'))
    add(v, 20, 4, 2, 'chiseled_quartz_block')
    for x, z, face in ((19, 2, 'west'), (21, 2, 'east'), (20, 1, 'north'), (20, 3, 'south')):
        add(v, x, 4, z, f'birch_trapdoor[facing={face},half=bottom,open=true,powered=false,waterlogged=false]')
    for x in range(19, 22):
        for z in range(1, 4):
            add(v, x, 5, z, slab('smooth_quartz'))
    # A small complete slab below the sensor closes the half-step to the canopy.
    v.put(20, 5, 2, slab('smooth_quartz', 'double'))
    add(v, 20, 6, 2, 'end_rod[facing=up]')


def mast(v):
    # Scaffolding provides an actually climbable, thin lattice instead of a solid log tower.
    v.box(21, 0, 17, 21, 2, 17, 'cobblestone')
    for y in range(3, 19):
        add(v, 21, y, 17, 'scaffolding[bottom=false,distance=0,waterlogged=false]')
    # A short tie attaches to the closed wall patch, not a glazed bay.
    add(v, 20, 6, 17, wall('andesite', east='tall', west='tall'))
    # The upper instrument housing is centered on the mast's real vertical support.
    add(v, 21, 19, 17, 'polished_andesite')
    for z in range(13, 17):
        add(v, 21, 19, z, 'red_wool' if z % 2 == 0 else 'white_wool')
    add(v, 21, 20, 17, 'end_rod[facing=up]')
    for x in range(20, 23):
        add(v, x, 21, 17, 'iron_bars[east=true,west=true,north=false,south=false,waterlogged=false]')
    for x in (20, 22):
        add(v, x, 22, 17, wall('polished_deepslate'))
    add(v, 21, 22, 17, 'lightning_rod[facing=up,powered=false,waterlogged=false]')


def lights(v):
    # Short suspension under the beam keeps two full air blocks above the porch floor.
    safe_lantern(v, 15, 6, 4)
    for x in (5, 9):
        v.box(x, 8, 9, x, 8, 10, log('spruce', 'z'))
        safe_lantern(v, x, 7, 9)
    for x in (7, 15):
        add(v, x, 8, 17, stair('spruce', 'south', 'top'))
        safe_lantern(v, x, 7, 17)


def planting(v):
    bushes = [(2, 8), (2, 9), (2, 12), (2, 13), (2, 17), (2, 18),
              (3, 7), (4, 7), (5, 7), (6, 7), (8, 7), (9, 7), (10, 7),
              (20, 8), (20, 9), (20, 12), (20, 13), (20, 16), (20, 18),
              (4, 19), (5, 19), (9, 19), (11, 19), (13, 19), (17, 19), (19, 19)]
    for x, z in bushes:
        v.put(x, 1, z, 'grass_block[snowy=false]')
        add(v, x, 2, z, 'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    for x, z in ((2, 9), (2, 13), (20, 9), (20, 13), (5, 7), (9, 7), (11, 19)):
        add(v, x, 3, z, 'oak_leaves[distance=1,persistent=true,waterlogged=false]')
    for x, z, plant in ((1, 8, 'fern'), (1, 16, 'short_grass'), (3, 6, 'short_grass'),
                        (6, 6, 'oxeye_daisy'), (9, 6, 'fern'), (10, 4, 'short_grass'),
                        (12, 1, 'short_grass'), (18, 1, 'fern'), (22, 4, 'oxeye_daisy'),
                        (22, 9, 'short_grass'), (22, 14, 'fern'), (22, 19, 'short_grass'),
                        (5, 20, 'fern'), (10, 20, 'oxeye_daisy'), (17, 20, 'short_grass')):
        v.put(x, 1, z, 'grass_block[snowy=false]')
        add(v, x, 2, z, plant)


def construct(v):
    terrain(v)
    foundations_and_walls(v)
    openings(v)
    roofs(v)
    observation_box(v)
    mast(v)
    lights(v)
    planting(v)
    v.path((14, 3, 16, 7), 3, 'centered porch approach')
    v.path((13, 9, 17, 16), 3, 'clear cabin entry')
    v.path((6, 10, 17, 12), 3, 'unfurnished main room')
    v.levels = [1, 3]
    v.entry = [15, 4, 8]
    v.zone('值守木屋', [3, 8, 19, 18])
    v.zone('偏右入口门廊', [11, 3, 19, 7])
    v.zone('百叶观测箱', [19, 1, 21, 3])
    v.zone('贴墙观测桅杆', [20, 13, 22, 17])
    return []


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--jar', type=Path, required=True)
    parser.add_argument('--world', type=Path, required=True)
    args = parser.parse_args()
    v = V(24, 22, args.jar, 'building', 'G14 气象观测哨 · 精细版')
    construct(v)
    v.finish()
    relative = 'trade_points/market/ground_station/weather_observation_post/building.nbt'
    record = v.save((args.world / relative).parent)
    record.update(id='g14', title='G14 气象观测哨', category='market', slug='weather_observation_post',
                  version='refined', empty_space='air',
                  structure_id='cargoverse:trade_points/market/ground_station/weather_observation_post/building',
                  relative_file=relative)
    (HERE / 'work').mkdir(exist_ok=True)
    (HERE / 'work/g14_refined.json').write_text(json.dumps(record, ensure_ascii=False, indent=2), encoding='utf8')
    batch_path = HERE / 'work/buildings.json'
    batch = json.loads(batch_path.read_text(encoding='utf8'))
    batch = [record if item['id'] == 'g14' else item for item in batch]
    batch_path.write_text(json.dumps(batch, ensure_ascii=False, indent=2), encoding='utf8')
    print(json.dumps({k: record[k] for k in ('structure_id', 'size', 'solid_blocks')}, ensure_ascii=False), flush=True)


if __name__ == '__main__':
    main()
