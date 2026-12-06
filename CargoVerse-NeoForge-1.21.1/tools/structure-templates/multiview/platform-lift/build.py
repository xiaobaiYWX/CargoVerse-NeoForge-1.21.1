"""Three small lift-decoration candidates, authored from one concept board.

Only NBT goes to --out. Source metadata remains beside this script.
No machines, particles or entities are installed by these decorative structures.
"""
import argparse
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'container-manufacturing'))
from blocks import V, slab, stair, wall


def inside(dx, dz, r):
    return max(abs(dx), abs(dz)) <= r and abs(dx) + abs(dz) <= round(r * 1.45)


def layer(v, c, y, radius, material, hole=-1):
    for dx in range(-radius, radius + 1):
        for dz in range(-radius, radius + 1):
            if inside(dx, dz, radius) and not inside(dx, dz, hole):
                v.put(c + dx, y, c + dz, material)


def rotate(x, z, q):
    for _ in range(q):
        x, z = -z, x
    return x, z


def four(v, c, x, y, z, material):
    for q in range(4):
        dx, dz = rotate(x, z, q)
        v.put(c + dx, y, c + dz, material)


def trap(face, material='waxed_copper'):
    return f'{material}_trapdoor[facing={face},half=bottom,open=true,powered=false,waterlogged=false]'


def ribs(v, c, r, low, high):
    # The entire rib is continuous. Thin wall sections explicitly meet the housing.
    for q, face in enumerate(('north', 'east', 'south', 'west')):
        dx, dz = rotate(0, -r, q)
        for y in range(low, high + 1):
            opposite = ('south', 'west', 'north', 'east')[q]
            mat = wall('polished_deepslate', **{opposite: 'tall'}) if low < y < high else 'polished_deepslate'
            v.put(c + dx, y, c + dz, mat)


def thruster(jar):
    v = V(11, 11, jar, 'underslung_thruster_01', '下挂推进器')
    v.levels = []
    # Nozzle: full backing behind slab lips, an open recessed throat, no flame entity.
    layer(v, 5, 0, 5, slab('deepslate_tile', 'top'), 3)
    layer(v, 5, 1, 5, 'deepslate_tiles', 3)
    layer(v, 5, 2, 4, 'deepslate_tiles', 2)
    layer(v, 5, 3, 4, 'polished_deepslate', 2)
    for q, face in enumerate(('south', 'west', 'north', 'east')):
        for off in (-1, 0, 1):
            dx, dz = rotate(off, -5, q)
            v.put(5 + dx, 2, 5 + dz, stair('deepslate_tile', face))
    layer(v, 5, 3, 2, 'magma_block', 1)
    layer(v, 5, 4, 3, 'magma_block', 1)
    layer(v, 5, 5, 2, 'shroomlight')
    v.put(5, 5, 5, 'magma_block')
    # Upper engine barrel; throat lining below is intentional, not carved afterward.
    layer(v, 5, 4, 4, 'stone_bricks', 3)
    for y in (5, 6, 7):
        layer(v, 5, y, 4, 'polished_andesite', 2)
    layer(v, 5, 8, 4, 'stone_bricks')
    ribs(v, 5, 5, 1, 8)
    # Inspection panels replace declared non-load-bearing barrel panels only.
    for q in range(4):
        for off in (-2, 2):
            for y in (5, 6, 7):
                dx, dz = rotate(off, -4, q)
                v.put(5 + dx, y, 5 + dz, 'waxed_copper_grate')
    # Exposed service covers use empty space and never cut the support ribs.
    for q, face in enumerate(('north', 'east', 'south', 'west')):
        for off in (-2, 2):
            dx, dz = rotate(off, -5, q)
            v.put(5 + dx, 6, 5 + dz, trap(face))
    v.box(3, 9, 3, 7, 9, 7, 'deepslate_bricks')
    v.box(4, 10, 4, 6, 10, 6, 'polished_deepslate')
    v.box(3, 11, 3, 7, 11, 7, 'smooth_stone')
    v.reserve('top_mount', [3, 11, 3, 7, 11, 7])
    return v.finish(), {'face': '+Y', 'contact': [3, 11, 3, 7, 11, 7], 'note': '5×5 顶法兰；法兰上表面贴平台底面。'}


def fan(jar):
    v = V(13, 18, jar, 'side_ducted_fan_01', '侧挂导管风扇')
    v.levels = []
    layer(v, 6, 0, 6, slab('stone_brick', 'top'), 5)
    for y in (1, 2, 3):
        layer(v, 6, y, 6, 'deepslate_bricks', 5)
    layer(v, 6, 4, 6, slab('polished_andesite'), 5)
    # Lower stationary motor supports; top slabs meet the motor immediately above.
    v.box(0, 1, 6, 12, 1, 6, slab('polished_deepslate', 'top'))
    v.box(6, 1, 0, 6, 1, 12, slab('polished_deepslate', 'top'))
    v.box(5, 1, 5, 7, 3, 7, 'polished_deepslate')
    v.put(6, 3, 6, 'chiseled_polished_blackstone')
    # A single swept blade pattern rotated exactly four times around the motor.
    blade = [(1, -1), (2, -1), (2, -2), (3, -2), (2, -3), (3, -3)]
    for x, z in blade:
        for q in range(4):
            dx, dz = rotate(x, z, q)
            if max(abs(dx), abs(dz)) > 1:
                v.put(6 + dx, 3, 6 + dz, slab('smooth_quartz'))
    # Perimeter inspection openings are intentional, with solid shroud above/below.
    for q in range(4):
        for off in (-1, 0, 1):
            dx, dz = rotate(off, -6, q)
            v.put(6 + dx, 2, 6 + dz, 'waxed_copper_grate')
    # Cantilever enters the rear shroud and transfers load to a vertical mounting plate.
    v.box(5, 3, 11, 7, 4, 16, 'stone_bricks')
    for z in range(12, 17):
        y = 1 + (z - 12) // 2
        for x in (5, 7):
            v.box(x, y, z, x, 3, z, 'polished_deepslate')
    v.box(4, 3, 17, 8, 7, 17, 'deepslate_tiles')
    v.box(4, 7, 17, 8, 7, 17, 'polished_andesite')
    for x in (4, 8):
        for y in (5, 6):
            v.put(x, y, 16, trap('north'))
    v.reserve('rear_mount', [4, 3, 17, 8, 7, 17])
    return v.finish(), {'face': '+Z', 'contact': [4, 3, 17, 8, 7, 17], 'note': '5×5 竖法兰位于 +Z 端，平台在法兰后方；转子朝天、风道朝下。'}


def generator(jar):
    v = V(13, 13, jar, 'levitation_generator_01', '悬浮发生器')
    v.levels = []
    # Low lip + recessed emitter form a continuous saucer underside.
    layer(v, 6, 0, 6, slab('deepslate_tile', 'top'), 4)
    layer(v, 6, 0, 4, slab('waxed_oxidized_cut_copper', 'top'), 2)
    layer(v, 6, 1, 6, 'stone_bricks', 4)
    layer(v, 6, 1, 4, 'dark_prismarine')
    layer(v, 6, 1, 2, 'sea_lantern')
    layer(v, 6, 2, 5, 'waxed_oxidized_cut_copper', 3)
    for q in range(4):
        for off in (-2, -1, 1, 2):
            dx, dz = rotate(off, -5, q)
            v.put(6 + dx, 2, 6 + dz, 'sea_lantern')
    layer(v, 6, 3, 6, 'stone_bricks', 3)
    layer(v, 6, 4, 5, 'waxed_weathered_cut_copper', 3)
    layer(v, 6, 5, 5, slab('polished_andesite'), 3)
    v.box(5, 2, 5, 7, 6, 7, 'sea_lantern')
    for q in range(4):
        dx, dz = rotate(0, -1, q)
        for y in (4, 5):
            v.put(6 + dx, y, 6 + dz, 'waxed_weathered_copper_grate')
    # Physical radial brackets connect each outer shell to the central cap.
    ribs(v, 6, 6, 1, 5)
    for q, face in enumerate(('south', 'west', 'north', 'east')):
        for distance, low, high in ((5, 3, 5), (4, 5, 6), (3, 6, 7)):
            dx, dz = rotate(0, -distance, q)
            v.box(6 + dx, low, 6 + dz, 6 + dx, high, 6 + dz, 'polished_deepslate')
            v.put(6 + dx, high, 6 + dz, stair('polished_deepslate', face))
        # Copper housing panels sit in declared shell positions, away from radial arms.
        for off in (-2, 2):
            dx, dz = rotate(off, -5, q)
            v.put(6 + dx, 4, 6 + dz, 'waxed_copper_grate')
    v.box(4, 7, 4, 8, 7, 8, 'polished_andesite')
    v.box(5, 8, 5, 7, 8, 7, 'deepslate_bricks')
    v.box(4, 9, 4, 8, 9, 8, 'smooth_stone')
    v.reserve('top_mount', [4, 9, 4, 8, 9, 8])
    return v.finish(), {'face': '+Y', 'contact': [4, 9, 4, 8, 9, 8], 'note': '5×5 顶法兰上表面贴平台底面，冷色发射盘朝下。'}


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--jar', type=Path, required=True)
    p.add_argument('--out', type=Path, required=True)
    args = p.parse_args()
    records = []
    for make in (thruster, fan, generator):
        v, mount = make(args.jar)
        item = v.save(args.out)
        item['id'] = 'cargoverse:common/platform_lift/' + v.name
        item['mount'] = mount
        records.append(item)
        print(item['id'], item['size'], item['solid_blocks'], flush=True)
    work = Path(__file__).resolve().parent / 'work'
    work.mkdir(exist_ok=True)
    (work / 'components.json').write_text(json.dumps(records, ensure_ascii=False, indent=2), encoding='utf-8')


if __name__ == '__main__':
    main()
