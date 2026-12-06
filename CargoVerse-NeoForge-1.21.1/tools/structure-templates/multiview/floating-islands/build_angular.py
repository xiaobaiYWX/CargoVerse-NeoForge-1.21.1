"""Angular rock masses based directly on the supplied floating-island screenshot.

The terrain is assembled from irregular rectangular cliff sections and shorter
downward rock feet. It deliberately has no smooth radial taper or material noise.
"""
import argparse
import json
import random
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'container-manufacturing'))
from blocks import V
from build_foundations import in_polygon

SPECS = [
    dict(name='rock_body_01', title='硬朗主体 A', w=32, d=32, h=22, seed=1321,
         center=(14, 19),
         outline=[(6, 0), (17, 0), (17, 2), (24, 2), (24, 5), (29, 5), (29, 10),
                  (32, 10), (32, 22), (29, 22), (29, 27), (24, 27), (24, 32),
                  (11, 32), (11, 29), (5, 29), (5, 25), (1, 25), (1, 16),
                  (0, 16), (0, 8), (3, 8), (3, 3), (6, 3)]),
    dict(name='rock_body_02', title='硬朗主体 B', w=32, d=30, h=24, seed=2807,
         center=(18, 12),
         outline=[(4, 3), (10, 3), (10, 0), (21, 0), (21, 2), (27, 2), (27, 6),
                  (31, 6), (31, 13), (29, 13), (29, 18), (32, 18), (32, 23),
                  (27, 23), (27, 27), (20, 27), (20, 30), (9, 30), (9, 27),
                  (4, 27), (4, 22), (1, 22), (1, 15), (0, 15), (0, 8), (4, 8)]),
    dict(name='rock_body_03', title='硬朗主体 C', w=30, d=32, h=21, seed=4219,
         center=(12, 16),
         outline=[(8, 0), (18, 0), (18, 3), (25, 3), (25, 8), (29, 8), (29, 15),
                  (27, 15), (27, 20), (30, 20), (30, 26), (24, 26), (24, 29),
                  (18, 29), (18, 32), (9, 32), (9, 29), (3, 29), (3, 24),
                  (0, 24), (0, 16), (2, 16), (2, 8), (5, 8), (5, 4), (8, 4)]),
    dict(name='rock_edge_01', title='硬朗薄边', w=32, d=28, h=12, seed=6203,
         center=(17, 9),
         outline=[(5, 1), (13, 1), (13, 0), (23, 0), (23, 2), (28, 2), (28, 6),
                  (32, 6), (32, 15), (29, 15), (29, 21), (24, 21), (24, 25),
                  (18, 25), (18, 28), (9, 28), (9, 25), (4, 25), (4, 21),
                  (0, 21), (0, 13), (2, 13), (2, 6), (5, 6)]),
]


def intervals(length, rng, low=4, high=8):
    cursor = 0
    result = []
    while cursor < length:
        width = rng.randint(low, high)
        if 0 < length - (cursor + width) < 3:
            width = length - cursor
        end = min(length, cursor + width)
        result.append((cursor, end))
        cursor = end
    return result


def build(spec, jar):
    w, d, h = spec['w'], spec['d'], spec['h']
    rng = random.Random(spec['seed'])
    mask = np.array([[in_polygon(x + .5, z + .5, spec['outline'])
                      for x in range(w)] for z in range(d)], dtype=bool)
    thin = spec['name'] == 'rock_edge_01'
    v = V(w, d, jar, spec['name'], spec['title'])
    v.levels = []
    top = h - 1
    # A continuous upper mass joins every irregular cliff section and its rock feet.
    ceiling_floor = h - (4 if thin else 7)
    for z, x in np.argwhere(mask):
        v.box(int(x), ceiling_floor, int(z), int(x), top - 1, int(z), 'stone')
        v.put(int(x), top, int(z), 'dirt')

    panels = []
    feet = []
    cx, cz = spec['center']
    for z1, z2 in intervals(d, rng, 4, 7):
        for x1, x2 in intervals(w, rng, 4, 9):
            cells = [(x, z) for z in range(z1, z2) for x in range(x1, x2) if mask[z, x]]
            if not cells:
                continue
            mx = sum(x for x, z in cells) / len(cells)
            mz = sum(z for x, z in cells) / len(cells)
            # Whole panels share one bottom datum; there are no contour rings.
            location = max(0, 1 - abs(mx - cx) / (w * .72) - abs(mz - cz) / (d * .80))
            if thin:
                floor = 4 + rng.randint(-1, 2) - round(2 * location)
            else:
                floor = round(h * .47) + rng.randint(-3, 2) - round(4 * location)
            floor = max(3, min(ceiling_floor, floor))
            for x, z in cells:
                v.box(x, floor, z, x, ceiling_floor, z, 'stone')
            panels.append((x1, z1, x2, z2, floor))

            # One inset rectangular rock foot continues the same parent panel.
            # A few exposed panels keep the full blunt bottom to vary the rhythm.
            if len(cells) < 8 or rng.random() < .15:
                continue
            inset_x1, inset_x2 = rng.randint(0, 1), rng.randint(0, 1)
            inset_z1, inset_z2 = rng.randint(0, 1), rng.randint(0, 1)
            foot = [(x, z) for x, z in cells
                    if x1 + inset_x1 <= x < x2 - inset_x2
                    and z1 + inset_z1 <= z < z2 - inset_z2]
            if not foot:
                continue
            base = max(1, floor - rng.randint(2, 3 if thin else 5))
            for x, z in foot:
                v.box(x, base, z, x, floor - 1, z, 'stone')
            feet.append((foot, base))

            # Sparse shorter tooth on a foot; always attached above, never loose rubble.
            if not thin and rng.random() < .34 and base >= 2:
                anchor_x, anchor_z = rng.choice(foot)
                tooth = [(x, z) for x, z in foot
                         if anchor_x <= x <= anchor_x + 1 and anchor_z <= z <= anchor_z + 1]
                for x, z in tooth:
                    v.box(x, base - 2, z, x, base - 1, z, 'stone')

    # Establish the specified total thickness with one ordinary short continuation.
    # Choose an existing inset foot, not an extra isolated centre spike.
    selected, base = min(feet, key=lambda pair: pair[1])
    ax, az = min(selected, key=lambda p: abs(p[0] - cx) + abs(p[1] - cz))
    for x, z in selected:
        if ax <= x <= ax + 2 and az <= z <= az + 2:
            v.box(x, 0, z, x, base - 1, z, 'stone')

    # One construction-stage continuity check: every stone/soil column reaches the cap.
    assert np.all(v.a[ceiling_floor, :, :][mask] != 0)
    for z, x in np.argwhere(mask):
        occupied = np.flatnonzero(v.a[:, z, x])
        assert len(occupied) == top - int(occupied[0]) + 1
    v.finish()
    assert v.h == h
    count = int(np.count_nonzero(v.a[:h]))
    v.a[:h][v.a[:h] == 0] = v.sid('structure_void')
    return v, count, len(panels)


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--jar', type=Path, required=True)
    p.add_argument('--out', type=Path, required=True)
    args = p.parse_args()
    records = []
    for spec in SPECS:
        v, count, panels = build(spec, args.jar)
        item = v.save(args.out)
        item['solid_blocks'] = count
        item['id'] = 'cargoverse:common/floating_islands/foundations_angular/' + v.name
        item['top_datum'] = spec['h'] - 1
        item['cliff_sections'] = panels
        records.append(item)
        print(item['id'], item['size'], count, flush=True)
    work = Path(__file__).resolve().parent / 'work'
    work.mkdir(exist_ok=True)
    (work / 'angular.json').write_text(json.dumps(records, ensure_ascii=False, indent=2), encoding='utf-8')


if __name__ == '__main__':
    main()
