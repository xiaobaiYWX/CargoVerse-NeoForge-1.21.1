"""DMC surface mine: one image-led integrated structure, preview then export once."""
import argparse
import json
from pathlib import Path
import numpy as np
from blocks import V, stair, slab, state

W, D, F = 74, 62, 9
STONE, TRIM, DARK = 'stone_bricks', 'polished_andesite', 'polished_deepslate'
GLASS, YELLOW = 'light_gray_stained_glass', 'yellow_concrete'


class Model(V):
    def detail(self, x, y, z, s):
        assert self.get(x, y, z) == 'air', ('detail collision', x, y, z)
        self.put(x, y, z, s)

    def lamp(self, x, y, z):
        assert self.get(x, y - 1, z) != 'air', ('lamp support', x, y, z)
        self.detail(x, y, z, 'lantern[hanging=false,waterlogged=false]')

    def pendant(self, x, y, z, anchor):
        assert self.get(x, anchor, z) != 'air'
        for yy in range(y + 1, anchor):
            self.detail(x, yy, z, 'chain[axis=y,waterlogged=false]')
        self.detail(x, y, z, 'lantern[hanging=true,waterlogged=false]')

    def symmetric(self, x1, x2, z, y1, y2):
        for x in range(x1, x2 + 1):
            for y in range(y1, y2 + 1):
                assert self.get(x, y, z).split('[')[0] == self.get(x1 + x2 - x, y, z).split('[')[0], ('bay symmetry', x, y, z)


def outline(v, r, y, s, gap=lambda x, z: False):
    x1, z1, x2, z2 = r
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if (x in (x1, x2) or z in (z1, z2)) and not gap(x, z):
                v.put(x, y, z, s)


def rock(x, y, z):
    # Coherent strata with small deterministic inclusions, rather than an ore display.
    n = (x * 73856093 ^ y * 19349663 ^ z * 83492791) & 255
    seam = 2 + ((x // 9 + z // 13) % 3 == 0)
    if y == seam:
        return 'brown_terracotta' if n < 130 else 'granite'
    if y < 2:
        return 'deepslate[axis=y]' if n < 120 else 'tuff'
    return 'tuff' if n < 65 else 'andesite' if n < 115 else 'cobblestone' if n < 155 else 'stone'


def ground(v):
    for y in range(F + 1):
        for z in range(D):
            for x in range(W):
                v.put(x, y, z, rock(x, y, z))
    # The mass is a terrain insert for the mine, not a floating platform.
    for x in range(W):
        for z in range(D):
            v.put(x, F, z, 'andesite' if (x * 13 + z * 17) % 19 < 3 else 'stone')
    outline(v, (0, 0, 73, 61), F, STONE)
    v.box(0, 7, 0, 73, 8, 0, STONE)
    v.box(73, 7, 0, 73, 8, 61, STONE)


def fence_line(v, axis, k, lo, hi, y, gap=lambda t: False, posts=()):
    for t in range(lo, hi + 1):
        if gap(t):
            continue
        x, z = (t, k) if axis == 'z' else (k, t)
        v.put(x, y, z, TRIM)
        v.put(x, y + 1, z, 'iron_bars')
    for t in posts:
        x, z = (t, k) if axis == 'z' else (k, t)
        v.put(x, y + 1, z, DARK)
        v.lamp(x, y + 2, z)
        if t + 1 <= hi and not gap(t + 1):
            xx, zz = (t + 1, k) if axis == 'z' else (k, t + 1)
            v.put(xx, y + 1, zz, YELLOW)


def quarry(v):
    # Three U-shaped benches descend toward the front cutaway, like the main image.
    for rect, floor in [((1, 1, 36, 33), 6), ((5, 1, 32, 28), 3), ((9, 1, 28, 23), 1)]:
        x1, z1, x2, z2 = rect
        v.box(x1, floor + 1, z1, x2, 31, z2, 'air')
        for x in range(x1, x2 + 1):
            for z in range(z1, z2 + 1):
                v.put(x, floor, z, 'andesite' if (x + 3 * z) % 7 < 2 else 'stone')
        # Horizontal bench nose is a full block flush with the ledge; no half gap.
        v.box(x1, floor, z2, x2, floor, z2, TRIM)
        for x in (x1, x2):
            v.box(x, floor, z1, x, floor, z2, TRIM)
    # Open front rim follows the low floor, not a high wall masking the quarry.
    for x in range(1, 37):
        floor = 1 if 9 <= x <= 28 else 3 if 5 <= x <= 32 else 6
        v.box(x, floor + 1, 0, x, 31, 0, 'air')
        v.put(x, floor, 0, STONE)
    # Sparse vertical excavation scars confined to exposed rock, away from stairs.
    for x in (11, 17, 23, 29):
        for z, lo, hi in ((34, 7, 8), (29, 4, 5), (24, 2, 2)):
            v.box(x, lo, z, x, hi, z, 'tuff')
    fence_line(v, 'z', 34, 0, 37, 9, gap=lambda x: 1 <= x <= 5, posts=(8, 16, 24, 37))
    fence_line(v, 'x', 37, 0, 33, 9, posts=(0, 8, 16, 24, 32))
    fence_line(v, 'x', 0, 0, 34, 9, posts=(0, 8, 16, 24, 34))
    # Three-wide stair: start above each lower landing and finish at upper floor Y.
    # n=1..rise is important; beginning at floor Y leaves a full-block jump at the top.
    for z, floor, rise in [(19, 1, 2), (23, 3, 3), (28, 6, 3)]:
        v.box(2, 1, z - 1, 6, 31, z + rise - 1, 'air')
        for n in range(1, rise + 1):
            zz, yy = z + n - 1, floor + n
            v.box(3, 0, zz, 5, yy - 1, zz, STONE)
            v.box(3, yy, zz, 5, yy, zz, stair('stone_brick', 'south'))
            for x in (2, 6):
                v.box(x, 0, zz, x, yy, zz, STONE)
                v.put(x, yy + 1, zz, 'iron_bars')
            v.path((3, zz, 5, zz), yy, 'quarry stair')
    for z1, z2, floor in [(17, 18, 1), (21, 22, 3), (26, 27, 6), (31, 33, 9)]:
        v.box(2, floor + 1, z1, 6, 31, z2, 'air')
        v.box(3, 0, z1, 5, floor, z2, STONE)
        for x in (2, 6):
            v.box(x, 0, z1, x, floor, z2, STONE)
            v.box(x, floor + 1, z1, x, floor + 1, z2, 'iron_bars')
        v.path((3, z1, 5, z2), floor, 'quarry stair landing')
    # Bottom exit opens sideways into the actual pit floor.
    v.box(3, 2, 15, 10, 31, 18, 'air')
    v.box(3, 1, 15, 10, 1, 18, STONE)
    v.path((3, 16, 12, 18), 1, 'bottom landing to pit')
    for z, y in ((20, 4), (25, 7), (30, 10)):
        v.put(2, y, z, DARK)
        v.lamp(2, y + 1, z)
    v.reserve('矿坑底部空地', [11, 2, 3, 26, 5, 16])
    v.zone('三级阶梯矿口与下坑楼梯', [0, 0, 37, 34])


def gantry(v):
    # A low static lifting frame on the rear ledge; never extends over the H pad.
    for x in (8, 33):
        v.box(x - 1, 6, 30, x + 1, 7, 32, STONE)
        v.box(x, 8, 30, x + 1, 19, 31, DARK)
        v.box(x - 1, 19, 30, x + 1, 21, 31, 'waxed_cut_copper')
        v.put(x, 17, 29, DARK)
        v.pendant(x, 16, 29, 17)
    for z in (30, 31):
        v.box(10, 19, z, 32, 19, z, slab('polished_deepslate', 'top'))
        v.box(10, 21, z, 32, 21, z, slab('polished_deepslate'))
        for x in range(10, 33):
            if (x - 10) % 4 == 0:
                v.put(x, 20, z, DARK)
            else:
                v.put(x, 20, z, 'iron_bars')
    v.zone('矿口低位静态龙门架', [7, 29, 35, 32])


def hangar(v):
    r = (18, 38, 40, 59)
    for y in range(10, 21):
        outline(v, r, y, STONE)
    v.box(19, F, 39, 39, F, 58, 'smooth_stone')
    # Four stout front/rear pilasters and repeated side frames.
    for z in (38, 59):
        for x in (18, 21, 37, 40):
            v.box(x, 10, z, x, 20, z, DARK)
            v.put(x, 10, z, TRIM)
    for z in (39, 45, 51, 58):
        for x in (18, 40):
            v.box(x, 10, z, x, 20, z, DARK)
            v.put(x, 10, z, TRIM)
    for a, b in ((22, 28), (30, 36)):
        v.box(a, 17, 38, b, 18, 38, GLASS)
        v.box(a, 16, 38, b, 16, 38, TRIM)
        v.box(a, 17, 59, b, 18, 59, GLASS)
    # Centered 11-wide, 6-high opening, alternating warning jambs outside the void.
    v.box(24, 10, 38, 34, 15, 38, 'air')
    v.box(23, 16, 37, 35, 16, 38, TRIM)
    for x in (23, 35):
        for y in range(10, 16):
            v.put(x, y, 38, YELLOW if y % 2 == 0 else DARK)
    for x in (18, 40):
        for a, b in ((40, 44), (46, 50), (52, 57)):
            v.box(x, 16, a, x, 18, b, GLASS)
            v.box(x, 15, a, x, 15, b, TRIM)
    # Gable uses solid backing under overlapping roof stair courses.
    for x in range(17, 42):
        rise = min(x - 17, 41 - x) // 2
        y = 20 + rise
        for z in (38, 59):
            if 18 <= x <= 40 and y > 20:
                v.box(x, 21, z, x, y, z, STONE)
        v.box(x, y, 37, x, y, 60, 'deepslate_tiles')
        if x < 29:
            roof = stair('deepslate_tile', 'east')
        elif x > 29:
            roof = stair('deepslate_tile', 'west')
        else:
            roof = slab('deepslate_tile')
        v.box(x, y + 1, 37, x, y + 1, 60, roof)
    # Structural rafters and ridge, not arbitrary interior decoration.
    for z in (39, 45, 51, 58):
        v.box(19, 20, z, 39, 20, z, DARK)
    v.box(29, 19, 38, 29, 25, 38, DARK)
    v.box(28, 27, 42, 30, 27, 55, 'deepslate_tile_slab[type=bottom,waterlogged=false]')
    # The ridge cap has continuous full backing, no hovering side strips.
    for x in (28, 30):
        v.box(x, 26, 42, x, 26, 55, 'deepslate_tiles')
    for x in (21, 37):
        v.put(x, 13, 37, DARK)
        v.pendant(x, 12, 37, 13)
    for z in (45, 51):
        v.pendant(29, 18, z, 20)
    v.symmetric(18, 40, 38, 10, 25)
    v.path((24, 36, 34, 44), F, 'hangar approach and opening')
    v.path((28, 39, 30, 57), F, 'hangar center aisle')
    v.reserve('空置维修与车辆设备位', [22, 10, 45, 36, 16, 55])
    v.zone('宽门维修机库', [17, 37, 41, 60])


def service_wing(v):
    # Closed reception (left) and three open sampling bays (right), one low roof.
    r = (41, 44, 71, 58)
    for y in range(10, 16):
        outline(v, r, y, STONE)
    v.box(42, F, 45, 70, F, 57, 'smooth_stone')
    v.box(54, 10, 45, 54, 14, 57, STONE)
    v.box(54, 10, 49, 54, 12, 51, 'air')
    # Two same-width office bays, each derived from its local center.
    for c in (44, 50):
        v.box(c - 1, 11, 44, c + 1, 13, 44, GLASS)
        v.box(c - 1, 10, 44, c + 1, 10, 44, TRIM)
        for x in (c - 2, c + 2):
            v.box(x, 10, 44, x, 14, 44, TRIM)
    # Entry uses the left bay, with a real two-block-high wooden door.
    for x in (43, 45):
        for y in range(10, 13):
            v.put(x, y, 44, YELLOW if y % 2 == 0 else DARK)
    for n, half in enumerate(('lower', 'upper')):
        v.put(44, 10 + n, 44, f'spruce_door[facing=north,half={half},hinge=left,open=false,powered=false]')
    v.put(44, 12, 44, GLASS)
    v.put(44, 13, 44, STONE)
    for c in (57, 63, 69):
        v.box(c - 2, 10, 44, c + 2, 13, 44, 'air')
        # Centered rear window repeated across all three open bays.
        v.box(c - 1, 11, 58, c + 1, 13, 58, GLASS)
        v.box(c - 1, 10, 58, c + 1, 10, 58, TRIM)
        v.symmetric(c - 2, c + 2, 58, 10, 14)
    for x in (54, 60, 66, 72):
        v.box(x, 10, 43, x, 14, 44, STONE)
        v.put(x, 10, 43, TRIM)
        v.put(x, 14, 43, TRIM)
    # Rear and west windows are uninterrupted glass, no artificial iron mullions.
    for c in (44, 50):
        v.box(c - 1, 11, 58, c + 1, 13, 58, GLASS)
    for a, b in ((46, 48), (52, 56)):
        v.box(41, 11, a, 41, 13, b, GLASS)
    # Lower shell is sealed with a full-block roof and a bottom-slab surface.
    v.box(41, 15, 43, 72, 15, 59, 'deepslate_tiles')
    v.box(42, 16, 44, 71, 16, 58, slab('deepslate_tile'))
    for x in (41, 53, 59, 65, 72):
        v.box(x, 15, 43, x, 15, 59, DARK)
    for x in (43, 45, 56, 58, 62, 64, 68, 70):
        v.pendant(x, 14, 43, 15)
    v.path((44, 41, 44, 43), F, 'office door approach')
    v.path((43, 45, 45, 51), F, 'office circulation')
    v.path((46, 49, 69, 51), F, 'linked service interior')
    for c in (57, 63, 69):
        v.path((c - 1, 41, c + 1, 48), F, 'sampling bay approach')
    v.reserve('唯一主信息柜预留', [47, 10, 46, 50, 12, 47])
    v.reserve('矿业登记终端预留', [47, 10, 54, 50, 12, 56])
    v.reserve('岩芯采样与分类设备预留', [56, 10, 53, 69, 12, 56])
    v.zone('矿务接待与三跨采样翼', [41, 43, 72, 59])


def aviation(v):
    v.box(43, F, 4, 67, F, 28, 'gray_concrete')
    outline(v, (42, 3, 68, 29), F, 'white_concrete')
    for x in range(43, 68):
        for z in range(4, 29):
            dx, dz = abs(x - 55), abs(z - 16)
            if (max(dx, dz) == 10 and dx + dz <= 16) or (dx + dz == 17 and max(dx, dz) <= 10):
                v.put(x, F, z, YELLOW)
    for x in (50, 58):
        v.box(x, F, 10, x + 1, F, 22, 'white_concrete')
    v.box(52, F, 15, 57, F, 17, 'white_concrete')
    for x in (43, 67):
        for z in (4, 28):
            v.put(x, F, z, 'sea_lantern')
    # Long strips are outside the flight surface and leave outer public bypasses.
    for x1, x2 in ((39, 40), (70, 71)):
        v.box(x1, F, 8, x2, F, 25, DARK)
        for z in range(8, 26):
            v.put(x1, F, z, YELLOW if z % 4 < 2 else DARK)
        for z in (7, 26):
            v.box(x1, F + 1, z, x2, F + 1, z, STONE)
        v.reserve('共用收发设备带', [x1, F + 1, 9, x2, F + 3, 24])
    # Front rail is open at the personnel entry; side accesses connect to station yard.
    fence_line(v, 'z', 0, 38, 73, F, gap=lambda x: 53 <= x <= 57, posts=(38, 46, 62, 73))
    fence_line(v, 'x', 73, 1, 34, F, gap=lambda z: 30 <= z <= 33, posts=(8, 16, 24, 34))
    v.path((38, 1, 41, 6), F, 'pad west front bypass')
    v.path((38, 27, 41, 36), F, 'pad west rear bypass')
    v.path((42, 30, 71, 33), F, 'pad rear public apron')
    v.path((53, 0, 57, 2), F, 'pad front entry')
    v.reserve('25×25 H 共用起降面及净空', [43, 10, 4, 67, 31, 28])
    v.zone('共用 H 平台与两侧设备带', [38, 0, 73, 34])


def yard(v):
    # Deliberate full-block joints; broad routes serve all buildings without crossing H.
    for x in (38, 41):
        v.box(x, F, 30, x, F, 42, TRIM)
    v.box(1, F, 35, 72, F, 35, TRIM)
    v.box(1, F, 36, 16, F, 60, 'andesite')
    fence_line(v, 'x', 0, 35, 61, F, posts=(42, 50, 58))
    fence_line(v, 'z', 61, 0, 73, F, posts=(8, 16, 43, 53, 63, 73))
    fence_line(v, 'x', 73, 35, 60, F, posts=(41, 49, 57))
    v.path((1, 35, 72, 36), F, 'continuous front-of-building yard')
    v.path((42, 35, 72, 40), F, 'H to service frontage')
    v.path((1, 37, 6, 58), F, 'west mine-rim route')
    # Modest DMC cues, repeated at people-scale guard and door locations.
    for x, z in ((14, 34), (46, 34), (71, 34)):
        v.put(x, 10, z, DARK)
        v.lamp(x, 11, z)


def create(jar):
    v = Model(W, D, jar, 'station', '深岩露天矿站 · 一体式重做')
    ground(v)
    quarry(v)
    gantry(v)
    hangar(v)
    service_wing(v)
    aviation(v)
    yard(v)
    assert not np.any(v.a[10:, 4:29, 43:68]), 'H surface has an overhead obstruction'
    v.levels, v.entry = [1, 3, 6, 9], [44, 9, 44]
    return v.finish()


def platform(v, jar):
    p = Model(36, 35, jar, 'cargo_platform', '深岩露天矿站 · 同平台编辑组件')
    p.a = v.a[:, :35, 38:74].copy()
    p.names, p.ids = list(v.names), dict(v.ids)
    p.levels, p.entry = [9], [17, 9, 0]
    p.zone('同一座共用 H 平台', [0, 0, 35, 34])
    for r in v.reserves:
        if r['box'][0] >= 38 and r['box'][2] <= 28:
            b = list(r['box'])
            b[0] -= 38
            b[3] -= 38
            p.reserve(r['label'], b)
    return p.finish()


def main():
    p = argparse.ArgumentParser()
    p.add_argument('jar', type=Path)
    p.add_argument('output', type=Path)
    p.add_argument('work', type=Path)
    p.add_argument('--preview', type=Path)
    p.add_argument('--export', action='store_true')
    args = p.parse_args()
    v = create(args.jar)
    pad = platform(v, args.jar)
    if args.preview:
        from render import Textures, view
        args.preview.parent.mkdir(parents=True, exist_ok=True)
        view(v.a[:v.h], [state(s) for s in v.names], Textures(args.jar), args.preview,
             'DMC 深岩露天矿站 · 导出前对应')
    if args.export:
        rows = [v.save(args.output), pad.save(args.output)]
        rows[0]['pad_origin'] = [38, 0, 0]
        args.work.mkdir(parents=True, exist_ok=True)
        (args.work / 'report.json').write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding='utf-8')
    print(json.dumps([{'file': m.name + '.nbt', 'size': [m.w, m.h, m.d], 'blocks': int(np.count_nonzero(m.a))} for m in (v, pad)], ensure_ascii=False))


if __name__ == '__main__':
    main()
