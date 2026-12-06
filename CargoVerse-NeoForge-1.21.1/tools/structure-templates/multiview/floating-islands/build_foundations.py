"""Quiet natural rock foundations: three bodies and one thinner edge piece.

Small deterministic fields vary geology and erosion in coherent patches. All
occupied columns remain solid; template voids are non-destructive on overlap.
"""
import argparse
import json
import math
import sys
from functools import lru_cache
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'container-manufacturing'))
from blocks import V

SPECS = [
    dict(name='rock_body_01', title='主体岩块 A', w=32, d=32, h=18, seed=103,
         center=(13, 18), phase=0.0,
         outline=[(9, 0), (20, 1), (25, 4), (29, 9), (31, 17), (28, 23), (24, 27),
                  (17, 31), (11, 30), (7, 27), (2, 24), (0, 17), (2, 10), (6, 7)]),
    dict(name='rock_body_02', title='主体岩块 B', w=32, d=30, h=20, seed=257,
         center=(17, 12), phase=1.9,
         outline=[(7, 1), (15, 0), (22, 2), (29, 6), (31, 11), (29, 17), (30, 22),
                  (24, 26), (15, 29), (8, 27), (3, 23), (1, 15), (0, 9), (3, 5)]),
    dict(name='rock_body_03', title='主体岩块 C', w=30, d=32, h=17, seed=431,
         center=(12, 15), phase=4.1,
         outline=[(11, 0), (21, 1), (25, 5), (29, 12), (27, 18), (29, 23), (23, 29),
                  (15, 31), (8, 29), (1, 24), (0, 18), (3, 13), (2, 7), (7, 4)]),
    dict(name='rock_edge_01', title='薄边岩块', w=32, d=28, h=10, seed=619,
         center=(17, 10), phase=5.3,
         outline=[(6, 2), (15, 0), (21, 2), (27, 1), (31, 8), (28, 15), (27, 21),
                  (20, 26), (14, 27), (9, 24), (4, 23), (0, 18), (1, 10)]),
]


@lru_cache(None)
def lattice(x, y, z, seed):
    n = ((x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (seed * 2654435761)) & 0xffffffff
    n = ((n ^ (n >> 16)) * 2246822519) & 0xffffffff
    n = ((n ^ (n >> 13)) * 3266489917) & 0xffffffff
    return ((n ^ (n >> 16)) & 0xffff) / 32767.5 - 1


def noise(x, y, z, seed):
    ix, iy, iz = math.floor(x), math.floor(y), math.floor(z)
    ax, ay, az = x - ix, y - iy, z - iz
    ax, ay, az = (t * t * (3 - 2 * t) for t in (ax, ay, az))
    value = 0.0
    for dx, wx in ((0, 1 - ax), (1, ax)):
        for dy, wy in ((0, 1 - ay), (1, ay)):
            for dz, wz in ((0, 1 - az), (1, az)):
                value += lattice(ix + dx, iy + dy, iz + dz, seed) * wx * wy * wz
    return value


def in_polygon(x, z, vertices):
    inside = False
    x1, z1 = vertices[-1]
    for x2, z2 in vertices:
        if (z1 > z) != (z2 > z) and x < (x2 - x1) * (z - z1) / (z2 - z1) + x1:
            inside = not inside
        x1, z1 = x2, z2
    return inside


def footprint(spec):
    w, d, seed = spec['w'], spec['d'], spec['seed']
    out = np.zeros((d, w), bool)
    for z in range(d):
        for x in range(w):
            # Gentle correlated warp breaks long flat edges without a pixel-noise fringe.
            xx = x + .75 * noise(x / 3.6, 0, z / 4.0, seed)
            zz = z + .75 * noise(x / 4.0, 1, z / 3.4, seed + 11)
            out[z, x] = in_polygon(xx, zz, spec['outline'])
    return out


def geometry(spec):
    mask = footprint(spec)
    d, w = mask.shape
    # Distance to the nearest exterior cell gives a continuous receding underside.
    outer = np.argwhere(~np.pad(mask, 1, constant_values=False)) - 1
    distances = np.zeros((d, w), float)
    for z, x in np.argwhere(mask):
        distances[z, x] = np.sqrt(np.min(np.sum((outer - (z, x)) ** 2, axis=1)))
    maximum = distances.max()
    raw = np.zeros((d, w), float)
    cx, cz = spec['center']
    for z, x in np.argwhere(mask):
        near = distances[z, x]
        inner = max(0, (near - 1) / (maximum - 1))
        belly = max(0, 1 - ((x - cx) / (w * .43)) ** 2 - ((z - cz) / (d * .43)) ** 2)
        blend = .67 * inner + .33 * math.sqrt(belly)
        erosion = .075 * noise(x / 4.4, 0, z / 4.9, spec['seed'] + 31)
        raw[z, x] = max(0, blend + erosion) ** .60
    raw /= raw.max()
    bottom = np.full((d, w), -1, int)
    top = np.full((d, w), -1, int)
    for z, x in np.argwhere(mask):
        y = spec['h'] - 1
        # Only the outer ledge drops; the broad mounting surface keeps one datum.
        if distances[z, x] <= 2.1 and noise(x / 5.2, 0, z / 5.2, spec['seed'] + 17) < -.10:
            y -= 1
        top[z, x] = y
        cliff = 2 if spec['name'] == 'rock_edge_01' else 3
        thickness = cliff + round((spec['h'] - 1 - cliff) * raw[z, x])
        bottom[z, x] = max(0, spec['h'] - 1 - thickness)
    return mask, bottom, top


def material(spec, x, y, z, top):
    seed = spec['seed']
    earth = noise(x / 6.4, 0, z / 6.0, seed + 63)
    if y == top and earth > .34:
        return 'coarse_dirt'
    if y == top - 1 and earth > .48:
        return 'dirt'
    # Volume-coherent patches wrap around the rock; no per-block random material scatter.
    geology = .82 * noise((x + .20 * y) / 5.6, y / 5.8, (z - .13 * y) / 6.1, seed + 97)
    geology += .18 * noise(x / 11, y / 9, z / 10, seed + 101)
    if geology > .29:
        return 'andesite'
    if geology < -.48:
        return 'tuff'
    return 'stone'


def build(spec, jar):
    v = V(spec['w'], spec['d'], jar, spec['name'], spec['title'])
    v.levels = []
    mask, bottom, top = geometry(spec)
    for z, x in np.argwhere(mask):
        for y in range(int(bottom[z, x]), int(top[z, x]) + 1):
            v.put(int(x), y, int(z), material(spec, int(x), y, int(z), int(top[z, x])))
    # Construction checks run in memory only: all mass joins, the surface is broad,
    # and there are no loose chips. Exported NBT is not repeatedly audited or reshaped.
    visited = set()
    pending = [tuple(np.argwhere(mask)[0])]
    while pending:
        z, x = pending.pop()
        if (z, x) in visited:
            continue
        visited.add((z, x))
        for nz, nx in ((z - 1, x), (z + 1, x), (z, x - 1), (z, x + 1)):
            if 0 <= nz < spec['d'] and 0 <= nx < spec['w'] and mask[nz, nx]:
                assert max(bottom[z, x], bottom[nz, nx]) <= min(top[z, x], top[nz, nx])
                if (nz, nx) not in visited:
                    pending.append((nz, nx))
    assert len(visited) == int(mask.sum()), 'Disconnected terrain footprint'
    assert int(np.sum(top == spec['h'] - 1)) > int(mask.sum()) * .70
    v.finish()
    assert v.h == spec['h']
    physical = int(np.count_nonzero(v.a[:v.h]))
    material_counts = {name: int(np.count_nonzero(v.a[:v.h] == sid))
                       for name, sid in v.ids.items() if name != 'air'}
    v.a[:v.h][v.a[:v.h] == 0] = v.sid('structure_void')
    return v, physical, material_counts


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--jar', type=Path, required=True)
    p.add_argument('--out', type=Path, required=True)
    args = p.parse_args()
    records = []
    for spec in SPECS:
        v, physical, counts = build(spec, args.jar)
        item = v.save(args.out)
        item['solid_blocks'] = physical
        item['id'] = 'cargoverse:common/floating_islands/foundations/' + v.name
        item['top_datum'] = spec['h'] - 1
        item['material_counts'] = counts
        item['placement'] = 'Nonstandard overlapping masses; exterior is structure_void.'
        records.append(item)
        print(item['id'], item['size'], physical, flush=True)
    work = Path(__file__).resolve().parent / 'work'
    work.mkdir(exist_ok=True)
    (work / 'foundations.json').write_text(json.dumps(records, ensure_ascii=False, indent=2), encoding='utf-8')


if __name__ == '__main__':
    main()
