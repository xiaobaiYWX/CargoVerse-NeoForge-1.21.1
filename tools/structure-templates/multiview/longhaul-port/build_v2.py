"""Image-led second reconstruction of the SPL Longhaul Freight Hub."""
import argparse
import json
from pathlib import Path
import numpy as np
from blocks import V, slab, stair, state

W, D, F = 72, 62, 5
STONE = 'stone_bricks'
TUFF = 'tuff_bricks'
TRIM = 'polished_andesite'
PALE = 'light_gray_concrete'
WHITE = 'white_concrete'
DARK = 'polished_deepslate'
ROOF = 'deepslate_tiles'
ORANGE = 'orange_concrete'
GLASS = 'light_gray_stained_glass'


class Model(V):
    def detail(self, x, y, z, material):
        assert self.get(x, y, z) == 'air', ('detail collision', x, y, z, self.get(x, y, z))
        self.put(x, y, z, material)

    def standing_lamp(self, x, y, z):
        assert self.get(x, y - 1, z) != 'air', ('lamp lacks base', x, y, z)
        self.detail(x, y, z, 'lantern[hanging=false,waterlogged=false]')

    def pendant(self, x, y, z, anchor):
        assert self.get(x, anchor, z) != 'air', ('lamp lacks anchor', x, anchor, z)
        for yy in range(y + 1, anchor):
            self.detail(x, yy, z, 'chain[axis=y,waterlogged=false]')
        self.detail(x, y, z, 'lantern[hanging=true,waterlogged=false]')

    def symmetric_face(self, x1, x2, z, y1, y2):
        for x in range(x1, x2 + 1):
            for y in range(y1, y2 + 1):
                a = self.get(x, y, z).split('[')[0]
                b = self.get(x1 + x2 - x, y, z).split('[')[0]
                assert a == b, ('local facade asymmetry', x, y, z, a, b)


def inside(x, z):
    if not (0 <= x < W and 0 <= z < D):
        return False
    if z >= 30:
        return 0 <= x < W
    if 4 <= z <= 29:
        inset = max(0, 4 - z)
        return 18 + inset <= x <= 53 - inset
    if 1 <= z <= 3:
        inset = 4 - z
        return 18 + inset <= x <= 53 - inset
    return 23 <= x <= 48


def edge_cells():
    for x in range(W):
        for z in range(D):
            if inside(x, z) and any(not inside(x + dx, z + dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                yield x, z


def outline(v, r, y, material, gap=lambda x, z: False):
    x1, z1, x2, z2 = r
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if (x in (x1, x2) or z in (z1, z2)) and not gap(x, z):
                v.put(x, y, z, material)


def foundation(v):
    edges = list(edge_cells())
    for x in range(W):
        for z in range(D):
            if not inside(x, z):
                continue
            v.box(x, 3, z, x, 4, z, STONE)
            v.put(x, F, z, TRIM if (x, z) in edges else ('andesite' if (x * 13 + z * 17) % 31 < 3 else 'smooth_stone'))
            if x % 6 == 2 or z % 6 == 2:
                v.put(x, 2, z, DARK)
    # Shallow port edge and repeated hanging structural teeth.
    for x, z in edges:
        v.put(x, 4, z, STONE)
        if (x + 2 * z) % 9 in (0, 1):
            v.put(x, 3, z, ORANGE if (x + z) % 4 == 0 else DARK)
    support_points = [(24, 0), (47, 0), (18, 8), (53, 8), (18, 20), (53, 20),
                      (0, 34), (0, 48), (0, 61), (71, 34), (71, 48), (71, 61),
                      (12, 61), (28, 61), (43, 61), (59, 61)]
    for x, z in support_points:
        if not inside(x, z):
            continue
        v.box(x, 0, z, x, 4, z, TUFF)
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if inside(x + dx, z + dz):
                v.box(x + dx, 2, z + dz, x + dx, 4, z + dz, STONE)
        v.put(x, 6, z, TRIM)
        v.standing_lamp(x, 7, z)
    # Guardrails stay at the outer edge and remain independent of windows.
    for x, z in edges:
        if z == 0 and 33 <= x <= 38:
            continue
        if z == 30 and 20 <= x <= 51:
            continue
        v.put(x, 6, z, 'iron_bars')


def column(v, x, z, lo, hi):
    v.box(x, lo, z, x, hi, z, TRIM)
    v.put(x, lo, z, TUFF)
    v.put(x, hi, z, DARK)


def shell(v, r, lo, hi, material):
    x1, z1, x2, z2 = r
    v.box(x1, lo, z1, x2, hi, z2, material)
    v.box(x1 + 1, lo, z1 + 1, x2 - 1, hi, z2 - 1, 'air')


def continuous_window(v, axis, k, a, b, lo, hi):
    if axis == 'z':
        v.box(a, lo, k, b, hi, k, GLASS)
        v.box(a, lo - 1, k, b, lo - 1, k, TRIM)
        v.box(a, hi + 1, k, b, hi + 1, k, DARK)
    else:
        v.box(k, lo, a, k, hi, b, GLASS)
        v.box(k, lo - 1, a, k, lo - 1, b, TRIM)
        v.box(k, hi + 1, a, k, hi + 1, b, DARK)


def low_roof(v, r, y):
    x1, z1, x2, z2 = r
    # Full backing seals the slab edge; every apparent half-block rests on a roof block.
    v.box(x1, y, z1, x2, y, z2, ROOF)
    outline(v, r, y, DARK)
    outline(v, (x1 - 1, z1 - 1, x2 + 1, z2 + 1), y + 1, slab('deepslate_tile'))


def wing(v, r, bay_ranges, label, reserve_labels):
    x1, z1, x2, z2 = r
    v.box(x1 + 1, F, z1 + 1, x2 - 1, F, z2 - 1, 'smooth_stone')
    shell(v, r, 6, 13, PALE)
    # Equal portal bays are cut only after the shell and share one structural lintel.
    for a, b in bay_ranges:
        v.box(a, 6, z1, b, 11, z1, 'air')
        v.box(a, 12, z1, b, 12, z1, WHITE)
        v.box(a, 13, z1, b, 13, z1, DARK)
        v.box(a, F, z1 - 1, b, F, z1 - 1, 'yellow_terracotta')
        c = (a + b) // 2
        v.box(a, 13, z1 + 1, b, 13, z1 + 1, DARK)
        v.pendant(c, 11, z1 + 1, 13)
        v.path((c - 1, z1, c + 1, z1 + 9), F, label + ' main aisle')
    axes = [x1] + [b + 1 for _, b in bay_ranges[:-1]] + [x2]
    for x in axes:
        v.box(x, 6, z1 - 1, x, 14, z1, TRIM)
        v.put(x, 6, z1 - 1, TUFF)
        v.put(x, 14, z1 - 1, DARK)
    # Side walls receive separate continuous window bands, never bar grids.
    for x in (x1, x2):
        for a, b in ((z1 + 4, z1 + 8), (z1 + 11, z1 + 15), (z1 + 18, z2 - 2)):
            continuous_window(v, 'x', x, a, b, 10, 12)
        for z in (z1, z1 + 8, z1 + 16, z2):
            column(v, x, z, 5, 14)
    # Rear high windows repeat the same bay axes.
    for a, b in bay_ranges:
        continuous_window(v, 'z', z2, a, b, 10, 12)
    # The bay header carries secondary SPL colours without painting the whole facade.
    for a, b in bay_ranges:
        c = (a + b) // 2
        v.box(c - 1, 13, z1 - 1, c + 1, 13, z1 - 1, ORANGE)
        v.put(c, 12, z1 - 1, WHITE)
    low_roof(v, (x1, z1, x2, z2), 15)
    for (a, b), reserve_label in zip(bay_ranges, reserve_labels):
        v.reserve(reserve_label, [a, 6, z1 + 8, b, 11, z2 - 3])
    v.zone(label, [x1, z1 - 1, x2, z2 + 1])


def central_hall(v):
    r = (25, 34, 46, 57)
    v.box(26, F, 35, 45, F, 56, 'smooth_stone')
    shell(v, r, 6, 20, PALE)
    # Ground entrance is a centered two-leaf door with a separate glass transom.
    v.box(34, 6, 34, 37, 12, 34, 'air')
    for x in (35, 36):
        for n, half in enumerate(('lower', 'upper')):
            v.put(x, 6 + n, 34, f'dark_oak_door[facing=north,half={half},hinge={"left" if x == 35 else "right"},open=false,powered=false]')
    v.box(34, 8, 34, 37, 10, 34, GLASS)
    v.box(34, 11, 34, 37, 11, 34, PALE)
    # Symmetric front piers and a broad upper control-room window.
    for x in (25, 28, 43, 46):
        v.box(x, 6, 33, x, 20, 34, TRIM)
        v.put(x, 6, 33, TUFF)
        v.put(x, 20, 33, DARK)
    continuous_window(v, 'z', 34, 29, 42, 15, 18)
    v.box(31, 14, 34, 40, 14, 34, TRIM)
    # Separate entrance awning with two outer supports; no lamp replaces facade blocks.
    v.box(32, 12, 31, 39, 12, 34, DARK)
    v.box(32, 13, 31, 39, 13, 31, slab('deepslate_tile'))
    for x in (32, 39):
        v.box(x, 6, 31, x, 11, 31, TRIM)
        v.put(x, 6, 31, TUFF)
        v.pendant(x, 10, 32, 12)
    v.box(34, 12, 30, 37, 13, 30, ORANGE)
    # Upper floor and internal circulation remain empty.
    v.box(26, 14, 35, 45, 14, 56, 'smooth_stone')
    for x in (25, 46):
        for a, b in ((37, 42), (45, 50), (53, 56)):
            continuous_window(v, 'x', x, a, b, 15, 18)
        for z in (34, 42, 50, 57):
            column(v, x, z, 5, 20)
    continuous_window(v, 'z', 57, 29, 42, 15, 18)
    # Ground side windows are lower and remain distinct from the operations glazing.
    for a, b in ((28, 32), (39, 43)):
        continuous_window(v, 'z', 34, a, b, 8, 10)
    v.box(25, 21, 34, 46, 21, 57, ROOF)
    outline(v, (24, 33, 47, 58), 22, slab('deepslate_tile'))
    # Raised monitor uses a full roof below the slab cap.
    v.box(31, 22, 43, 40, 24, 53, GLASS)
    for x in (31, 40):
        for z in (43, 53):
            v.box(x, 22, z, x, 24, z, TRIM)
    v.box(30, 25, 42, 41, 25, 54, ROOF)
    outline(v, (30, 42, 41, 54), 26, slab('deepslate_tile'))
    for x in (28, 43):
        v.pendant(x, 19, 40, 21)
        v.pendant(x, 19, 51, 21)
    # Check the repeated upper facade itself; the stair is outside this local axis.
    v.symmetric_face(25, 46, 34, 15, 20)
    v.path((34, 30, 37, 33), F, 'central public entry')
    v.path((34, 36, 37, 55), F, 'dispatch ground aisle')
    v.path((33, 36, 38, 55), 14, 'upper operations circulation')
    v.reserve('唯一主信息柜及港务营业预留', [28, 6, 39, 32, 9, 43])
    v.reserve('上层调度设备预留', [32, 15, 46, 39, 18, 53])
    v.zone('中央两层港务调度厅', [24, 30, 47, 58])


def switchback_stair(v):
    # First flight: deck Y5 to landing Y10, ascending south.
    for n in range(1, 6):
        y, z = F + n, 31 + n - 1
        v.box(20, y + 1, z, 22, y + 2, z, 'air')
        v.box(20, 3, z, 22, y - 1, z, STONE)
        v.box(20, y, z, 22, y, z, stair('polished_andesite', 'south'))
        for x in (19, 23):
            v.box(x, 3, z, x, y, z, TRIM)
            v.put(x, y + 1, z, 'iron_bars')
        v.path((20, z, 22, z), y, 'tower stair lower flight')
    v.box(19, 11, 36, 27, 12, 39, 'air')
    v.box(19, 3, 36, 27, 9, 39, STONE)
    v.box(19, 10, 36, 27, 10, 39, 'smooth_stone')
    for x in range(19, 28):
        v.put(x, 11, 39, 'iron_bars')
    v.path((20, 36, 26, 38), 10, 'tower stair middle landing')
    # Second flight: landing Y10 to operations floor Y14, returning north.
    for n in range(1, 5):
        y, z = 10 + n, 36 - n
        v.box(24, y + 1, z, 26, y + 2, z, 'air')
        v.box(24, 3, z, 26, y - 1, z, STONE)
        v.box(24, y, z, 26, y, z, stair('polished_andesite', 'north'))
        for x in (23, 27):
            v.box(x, 3, z, x, y, z, TRIM)
            v.put(x, y + 1, z, 'iron_bars')
        v.path((24, z, 26, z), y, 'tower stair upper flight')
    v.box(23, 15, 30, 29, 16, 34, 'air')
    v.box(23, 13, 30, 27, 13, 32, STONE)
    v.box(23, 14, 30, 27, 14, 32, 'smooth_stone')
    v.box(27, 13, 30, 29, 13, 34, STONE)
    v.box(27, 14, 30, 29, 14, 34, 'smooth_stone')
    for x, z in ((23, 30), (23, 32), (27, 30), (29, 30), (29, 34)):
        v.put(x, 15, z, TRIM)
    # Two-block side door opens onto the actual upper landing.
    v.box(27, 15, 34, 28, 17, 34, 'air')
    for x in (27, 28):
        for n, half in enumerate(('lower', 'upper')):
            v.put(x, 15 + n, 34, f'dark_oak_door[facing=north,half={half},hinge={"left" if x == 27 else "right"},open=false,powered=false]')
        v.put(x, 17, 34, GLASS)
    v.path((24, 30, 26, 32), 14, 'tower stair upper landing')
    v.path((28, 31, 28, 33), 14, 'tower stair balcony link')
    v.zone('三格宽双跑外梯', [19, 30, 27, 39])


def rear_service(v):
    # A low rectangular static portal in the rear service strip, subordinate to the hall.
    for x in (51, 68):
        for z in (58, 60):
            v.box(x, 5, z, x, 14, z, DARK)
            v.box(x - 1, 5, z - 1, x + 1, 6, z + 1, STONE)
        v.box(x, 14, 58, x, 14, 60, TRIM)
    v.box(51, 14, 58, 68, 14, 59, DARK)
    v.box(51, 16, 58, 68, 16, 59, DARK)
    for x in range(52, 68):
        v.put(x, 15, 58, TRIM if x % 4 == 0 else 'iron_bars')
    for x in (52, 67):
        v.box(x, 14, 57, x + 1, 16, 57, ORANGE)
    v.path((47, 57, 49, 60), F, 'rear service court passage')
    v.reserve('后部开放检修预留', [51, 6, 57, 68, 12, 60])
    v.zone('后部低位静态检修门架', [49, 56, 70, 61])


def aviation(v):
    v.box(23, F, 3, 49, F, 29, 'gray_concrete')
    outline(v, (22, 2, 50, 30), F, WHITE)
    # H strokes are thick enough to read at station scale.
    for x in (30, 41):
        v.box(x, F, 9, x + 1, F, 23, WHITE)
    v.box(32, F, 15, 40, F, 17, WHITE)
    for x, z in ((24, 4), (48, 4), (24, 28), (48, 28)):
        v.box(x, F, z, x + 1, F, z + 1, ORANGE)
    for x, z in ((23, 3), (49, 3), (23, 29), (49, 29)):
        v.put(x, F, z, 'sea_lantern')
    # Equipment strips stay outside the white border.
    for x1, x2, name in ((18, 20, '西侧装载设备预留'), (52, 54, '东侧卸载设备预留')):
        v.box(x1, F, 9, x2, F, 23, DARK)
        for z in range(9, 24):
            if z % 4 < 2:
                v.put(x1, F, z, ORANGE)
        v.reserve(name, [x1, 6, 10, x2, 10, 22])
    v.path((21, 3, 22, 29), F, 'H west public bypass')
    v.path((50, 3, 51, 29), F, 'H east public bypass')
    v.path((33, 0, 38, 2), F, 'H front entry')
    v.path((21, 30, 31, 30), F, 'west cross apron')
    v.path((40, 30, 50, 30), F, 'east cross apron')
    v.reserve('27×27 共用 H 航空作业面', [23, 6, 3, 49, 31, 29])
    v.zone('共用 H 收发平台', [18, 0, 54, 33])
    assert not np.any(v.a[6:, 3:30, 23:50]), 'H airspace obstruction'


def accents_and_routes(v):
    # Repeated accents sit on existing parapets or posts, never in glass.
    for x, z in ((1, 46), (70, 46)):
        if inside(x, z):
            v.put(x, 6, z, DARK)
            v.standing_lamp(x, 7, z)
            if inside(x + 1, z):
                v.put(x + 1, 6, z, ORANGE)
    v.path((4, 31, 17, 32), F, 'left wing forecourt')
    v.path((54, 31, 67, 32), F, 'right wing forecourt')


def create(jar):
    v = Model(W, D, jar, 'station', '远航货运枢纽 · 一体式重做第二版')
    foundation(v)
    wing(v, (2, 34, 20, 56), [(4, 10), (12, 18)], '建设物资接收翼', ['建设物资西仓预留', '建设物资东仓预留'])
    wing(v, (50, 34, 69, 56), [(52, 58), (61, 67)], '航修与地勤翼', ['航修库预留', '地勤库预留'])
    central_hall(v)
    switchback_stair(v)
    rear_service(v)
    aviation(v)
    accents_and_routes(v)
    v.levels = [5, 10, 14]
    v.entry = [35, 5, 30]
    return v.finish()


def platform(v, jar):
    p = Model(37, 34, jar, 'cargo_platform', '远航货运枢纽 · 同平台编辑组件')
    p.a = v.a[:, :34, 18:55].copy()
    p.a[8:] = 0
    p.names, p.ids = list(v.names), dict(v.ids)
    p.levels, p.entry = [5], [17, 5, 0]
    p.zone('同一座共用 H 收发平台', [0, 0, 36, 33])
    for r in v.reserves:
        if r['box'][0] >= 18 and r['box'][3] <= 54 and r['box'][2] <= 29:
            b = list(r['box'])
            b[0] -= 18
            b[3] -= 18
            p.reserve(r['label'], b)
    return p.finish()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('jar', type=Path)
    parser.add_argument('output', type=Path)
    parser.add_argument('work', type=Path)
    parser.add_argument('--preview', type=Path)
    parser.add_argument('--export', action='store_true')
    args = parser.parse_args()
    station = create(args.jar)
    pad = platform(station, args.jar)
    if args.preview:
        from render import Textures, view
        args.preview.parent.mkdir(parents=True, exist_ok=True)
        view(station.a[:station.h], [state(s) for s in station.names], Textures(args.jar), args.preview,
             'SPL 远航货运枢纽 · 导出前对应')
    if args.export:
        rows = [station.save(args.output), pad.save(args.output)]
        rows[0]['pad_origin'] = [18, 0, 0]
        args.work.mkdir(parents=True, exist_ok=True)
        (args.work / 'report_v2.json').write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding='utf-8')
    print(json.dumps([{'file': m.name + '.nbt', 'size': [m.w, m.h, m.d], 'blocks': int(np.count_nonzero(m.a))}
                      for m in (station, pad)], ensure_ascii=False))


if __name__ == '__main__':
    main()
