"""A compact underslung lift propeller with a central platform mount."""
import argparse
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'container-manufacturing'))
from blocks import V, slab


def inside(dx, dz, r):
    return max(abs(dx), abs(dz)) <= r and abs(dx) + abs(dz) <= round(r * 1.45)


def rotate(x, z, q):
    for _ in range(q):
        x, z = -z, x
    return x, z


def build(jar):
    v = V(15, 15, jar, 'underslung_lift_propeller_01', '下撑式升力螺旋桨')
    v.levels = []
    c = 7

    # Thick horizontal guard: every layer uses the same complete octagonal ring.
    for y in range(1, 4):
        for dx in range(-7, 8):
            for dz in range(-7, 8):
                if inside(dx, dz, 7) and not inside(dx, dz, 5):
                    v.put(c + dx, y, c + dz, 'deepslate_bricks')
    for dx in range(-7, 8):
        for dz in range(-7, 8):
            if inside(dx, dz, 7) and not inside(dx, dz, 5):
                v.put(c + dx, 0, c + dz, slab('deepslate_tile', 'top'))
                v.put(c + dx, 4, c + dz, slab('polished_andesite'))

    # Central motor and lower stationary cross brace.
    v.box(6, 1, 6, 8, 3, 8, 'polished_deepslate')
    v.put(7, 2, 7, 'chiseled_polished_blackstone')
    v.box(1, 0, 7, 13, 0, 7, slab('polished_deepslate', 'top'))
    v.box(7, 0, 1, 7, 0, 13, slab('polished_deepslate', 'top'))

    # One swept blade is rotated four times; coordinates are derived from one pattern.
    blade = [(1, -1), (2, -1), (2, -2), (3, -2), (3, -3), (4, -3), (4, -4)]
    for x, z in blade:
        for q in range(4):
            dx, dz = rotate(x, z, q)
            v.put(c + dx, 2, c + dz, slab('smooth_quartz'))

    # Continuous central neck and complete mounting flange.
    v.box(6, 4, 6, 8, 7, 8, 'deepslate_tiles')
    v.box(5, 8, 5, 9, 8, 9, 'smooth_stone')

    # Four load braces follow face-connected stepped diagonals into the guard ring.
    path = [(2, 1), (2, 2), (3, 2), (3, 3), (4, 3), (4, 4), (5, 4), (5, 5)]
    for q in range(4):
        for i, (x, z) in enumerate(path):
            dx, dz = rotate(x, z, q)
            v.put(c + dx, 5 if i < 4 else 4, c + dz, 'polished_deepslate')

    # Sparse service panels stay on non-structural cardinal ring faces.
    for dx, dz in ((0, -7), (7, 0), (0, 7), (-7, 0)):
        v.put(c + dx, 2, c + dz, 'waxed_copper_grate')
    for dx, dz in ((0, -1), (1, 0), (0, 1), (-1, 0)):
        v.put(c + dx, 4, c + dz, 'waxed_copper_grate')

    v.reserve('top_mount', [5, 8, 5, 9, 8, 9])
    v.finish()
    return v, {
        'face': '+Y',
        'contact': [5, 8, 5, 9, 8, 9],
        'note': '5×5 顶部法兰贴平台底面；平台底层位于局部 Y=9。'
    }


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--jar', type=Path, required=True)
    p.add_argument('--out', type=Path, required=True)
    args = p.parse_args()
    v, mount = build(args.jar)
    item = v.save(args.out)
    item['id'] = 'cargoverse:common/platform_lift/' + v.name
    item['mount'] = mount
    work = Path(__file__).resolve().parent / 'work'
    work.mkdir(exist_ok=True)
    (work / 'underslung_propeller.json').write_text(json.dumps(item, ensure_ascii=False, indent=2), encoding='utf-8')
    print(item['id'], item['size'], item['solid_blocks'], flush=True)


if __name__ == '__main__':
    main()
