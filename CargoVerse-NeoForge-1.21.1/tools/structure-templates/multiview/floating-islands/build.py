"""Organic floating-island pieces designed for rotation, offset and overlap."""
import argparse
import json
import math
import sys
from collections import deque
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'container-manufacturing'))
from blocks import V


SPECS = [
    dict(name='island_low_mound_01', title='低丘空岛', w=17, d=15, top=7, seed=11,
         blobs=[(8, 7, 7.4, 5.8), (4, 10, 3.6, 3.1), (13, 4, 3.4, 3.0)], cuts=[],
         raises=[(6, 5, 3.8, 2.8)], spikes=[(7, 8, 7, 1.5), (12, 5, 5, 1.7)]),
    dict(name='island_long_ridge_01', title='长脊空岛', w=23, d=13, top=9, seed=23,
         blobs=[(4, 8, 4.5, 3.6), (10, 6, 6.2, 4.1), (18, 4, 5.5, 4.0)], cuts=[(6, 1, 2.5, 2.0)],
         raises=[(15, 4, 5.2, 2.7), (6, 8, 3.2, 2.2)], spikes=[(5, 8, 9, 1.4), (12, 6, 8, 1.6), (19, 4, 7, 1.5)]),
    dict(name='island_crescent_01', title='月牙空岛', w=19, d=17, top=9, seed=37,
         blobs=[(9, 8, 8.1, 7.1), (4, 11, 3.5, 4.0)], cuts=[(13, 8, 5.7, 4.4)],
         raises=[(6, 5, 4.5, 3.1)], spikes=[(5, 10, 9, 1.5), (9, 4, 7, 1.8), (12, 13, 6, 1.6)]),
    dict(name='island_forked_01', title='分叉空岛', w=21, d=19, top=11, seed=49,
         blobs=[(10, 13, 4.5, 5.8), (5, 6, 5.1, 5.1), (16, 5, 4.8, 4.6), (10, 9, 3.7, 5.0)], cuts=[(10, 2, 2.0, 2.2)],
         raises=[(4, 5, 3.8, 3.0), (16, 5, 3.3, 2.7)], spikes=[(5, 6, 11, 1.5), (16, 5, 10, 1.4), (10, 14, 12, 1.5)]),
    dict(name='island_deep_spire_01', title='深锥空岛', w=15, d=13, top=15, seed=61,
         blobs=[(7, 6, 6.4, 5.4), (3, 8, 2.9, 3.0), (10, 3, 3.4, 2.8)], cuts=[(13, 9, 2.0, 2.0)],
         raises=[(5, 4, 3.2, 2.4)], spikes=[(5, 7, 16, 1.2), (10, 4, 9, 1.6)]),
    dict(name='island_rock_shelf_01', title='岩架空岛', w=18, d=22, top=6, seed=73,
         blobs=[(4, 16, 4.4, 5.0), (9, 12, 5.7, 5.0), (13, 6, 4.8, 5.4)], cuts=[(1, 7, 2.5, 3.0)],
         raises=[(13, 5, 3.6, 3.1)], spikes=[(5, 16, 6, 1.6), (10, 12, 7, 1.6), (14, 5, 6, 1.7)]),
]


def hash01(x, y, z, seed):
    n = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791) ^ (seed * 2654435761)
    return (n & 0xffff) / 65535


def ellipse(x, z, blob):
    cx, cz, rx, rz = blob
    return ((x - cx) / rx) ** 2 + ((z - cz) / rz) ** 2 <= 1


def largest_component(mask):
    remaining = set(mask)
    groups = []
    while remaining:
        start = remaining.pop()
        group = {start}
        q = deque([start])
        while q:
            x, z = q.popleft()
            for p in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1)):
                if p in remaining:
                    remaining.remove(p)
                    group.add(p)
                    q.append(p)
        groups.append(group)
    return max(groups, key=len)


def make_mask(spec):
    cells = set()
    for x in range(spec['w']):
        for z in range(spec['d']):
            if any(ellipse(x, z, b) for b in spec['blobs']) and not any(ellipse(x, z, b) for b in spec['cuts']):
                # Only boundary-scale jitter; it creates ragged edges without loose pixels.
                near = sum(1 for nx, nz in ((x + 1, z), (x - 1, z), (x, z + 1), (x, z - 1))
                           if any(ellipse(nx, nz, b) for b in spec['blobs']))
                if near >= 2 or hash01(x, 0, z, spec['seed']) > .28:
                    cells.add((x, z))
    return largest_component(cells)


def edge_depth(mask, x, z):
    for radius in range(1, 8):
        for dx in range(-radius, radius + 1):
            dz = radius - abs(dx)
            if (x + dx, z + dz) not in mask or (x + dx, z - dz) not in mask:
                return radius
    return 8


def top_y(spec, x, z, depth):
    y = spec['top']
    if any(ellipse(x, z, r) for r in spec['raises']):
        y += 1
    # A few coherent edge shelves, deterministic per design.
    if depth == 1 and hash01(x, 1, z, spec['seed']) < .32:
        y -= 1
    return y


def material(spec, x, y, z, top):
    delta = top - y
    r = hash01(x, y, z, spec['seed'])
    if delta == 0:
        return 'grass_block[snowy=false]'
    if delta <= 2:
        if r < .15:
            return 'coarse_dirt'
        if r < .25:
            return 'rooted_dirt'
        return 'dirt'
    if y <= 2 and delta >= 7:
        return 'deepslate[axis=y]' if r < .72 else 'cobbled_deepslate'
    if r < .48:
        return 'stone'
    if r < .70:
        return 'andesite'
    if r < .88:
        return 'tuff'
    return 'cobblestone'


def build(spec, jar):
    v = V(spec['w'], spec['d'], jar, spec['name'], spec['title'])
    v.levels = []
    mask = make_mask(spec)
    for x, z in mask:
        depth = edge_depth(mask, x, z)
        top = top_y(spec, x, z, depth)
        thickness = 2 + min(4, depth) + (1 if hash01(x, 2, z, spec['seed']) > .58 else 0)
        bottom = top - thickness
        for sx, sz, spike_depth, falloff in spec['spikes']:
            distance = math.hypot(x - sx, z - sz)
            extra = round(spike_depth - distance * falloff)
            if extra > 0:
                bottom = min(bottom, top - extra)
        bottom = max(0, bottom)
        for y in range(bottom, top + 1):
            v.put(x, y, z, material(spec, x, y, z, top))
    v.finish()
    physical = sum(1 for y in range(v.h) for z in range(v.d) for x in range(v.w) if v.get(x, y, z) != 'air')
    # Structure void is essential: overlapping a later piece must not erase earlier terrain with air.
    void_id = v.sid('structure_void')
    section = v.a[:v.h]
    section[section == 0] = void_id
    return v, physical


def main():
    p = argparse.ArgumentParser()
    p.add_argument('--jar', type=Path, required=True)
    p.add_argument('--out', type=Path, required=True)
    args = p.parse_args()
    records = []
    for spec in SPECS:
        v, physical = build(spec, args.jar)
        item = v.save(args.out)
        item['id'] = 'cargoverse:common/floating_islands/' + v.name
        item['physical_blocks'] = physical
        item['placement'] = 'rotate, offset and overlap; exterior uses structure_void'
        records.append(item)
        print(item['id'], item['size'], physical, flush=True)
    work = Path(__file__).resolve().parent / 'work'
    work.mkdir(exist_ok=True)
    (work / 'islands.json').write_text(json.dumps(records, ensure_ascii=False, indent=2), encoding='utf-8')


if __name__ == '__main__':
    main()
