"""Image-led integrated reconstruction of the VBS Terrace Agroforestry Station."""
import argparse
import json
from pathlib import Path
import numpy as np
from blocks import V, slab, stair, state

W, D, F = 74, 62, 7
STONE = 'stone_bricks'
MUD = 'mud_bricks'
TIMBER = 'stripped_spruce_log[axis=y]'
BEAM_X = 'stripped_spruce_log[axis=x]'
BEAM_Z = 'stripped_spruce_log[axis=z]'
PALE = 'white_terracotta'
TRIM = 'polished_andesite'
ROOF = 'deepslate_tiles'
GLASS = 'light_gray_stained_glass'
LIME = 'lime_terracotta'
GREEN = 'green_terracotta'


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
    if z == 0:
        return 4 <= x <= 69
    if z == 1:
        return 2 <= x <= 71
    return True


def outline(v, r, y, material, gap=lambda x, z: False):
    x1, z1, x2, z2 = r
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if (x in (x1, x2) or z in (z1, z2)) and not gap(x, z):
                v.put(x, y, z, material)


def terrain(v):
    for y in range(F + 1):
        for z in range(D):
            for x in range(W):
                if not inside(x, z):
                    continue
                max_y = 4 if z == 0 else 5 if z == 1 else 6 if z == 2 else F
                if z < 33 and x == 73:
                    max_y = min(max_y, 5)
                elif z < 33 and x == 72:
                    max_y = min(max_y, 6)
                if y > max_y:
                    continue
                n = (x * 73856093 ^ y * 19349663 ^ z * 83492791) & 255
                if y == 0:
                    material = 'stone' if n < 160 else 'andesite'
                elif y < F:
                    material = 'dirt' if n < 218 else 'coarse_dirt'
                else:
                    material = 'grass_block[snowy=false]'
                v.put(x, y, z, material)
    # A full-block stone rim protects the public yard and prevents exposed dirt faces there.
    for x in range(34, 73):
        v.put(x, 6, 1, STONE)
    for z in range(2, 32):
        v.put(73, 6, z, STONE)


def bed(v, r, floor, label):
    x1, z1, x2, z2 = r
    v.box(x1, floor + 1, z1, x2, 31, z2, 'air')
    # Retaining walls are full blocks with full coping; no slab/full-block voids.
    for y in range(0, floor + 1):
        outline(v, r, y, MUD if y >= max(1, floor - 1) else STONE)
    outline(v, r, floor, 'polished_granite')
    for x in range(x1 + 1, x2):
        for z in range(z1 + 1, z2):
            v.put(x, floor, z, 'coarse_dirt' if (x + 2 * z) % 7 else 'mud')
    # One flush irrigation strip; it is a landscape divider, not machinery.
    channel = x2 - 3
    v.box(channel, floor, z1 + 1, channel, floor, z2 - 1, 'water[level=0]')
    for z in range(z1 + 1, z2):
        v.put(channel - 1, floor, z, 'packed_mud')
        v.put(channel + 1, floor, z, 'packed_mud')
    v.reserve(label, [x1 + 2, floor + 1, z1 + 2, x2 - 5, floor + 3, z2 - 2])


def terrace_stairs(v):
    # Each flight starts one stair block above the lower full-block landing.
    flights = [(8, 2, 2, 'lower to middle'), (17, 4, 2, 'middle to upper'), (27, 6, 1, 'upper to yard')]
    for z0, floor, rise, label in flights:
        for n in range(1, rise + 1):
            y, z = floor + n, z0 + n - 1
            v.box(30, y + 1, z, 32, 31, z, 'air')
            v.box(30, 0, z, 32, y - 1, z, STONE)
            v.box(30, y, z, 32, y, z, stair('stone_brick', 'south'))
            v.box(29, 0, z, 29, y, z, MUD)
            v.box(33, 0, z, 33, y, z, MUD)
            v.put(29, y + 1, z, 'cobblestone_wall[east=none,north=none,south=none,west=none,up=true,waterlogged=false]')
            v.put(33, y + 1, z, 'cobblestone_wall[east=none,north=none,south=none,west=none,up=true,waterlogged=false]')
            v.path((30, z, 32, z), y, 'terrace stair ' + label)
    for z1, z2, floor in ((6, 7, 2), (10, 12, 4), (19, 21, 6), (28, 31, 7)):
        v.box(29, floor + 1, z1, 33, 31, z2, 'air')
        v.box(30, 0, z1, 32, floor, z2, STONE)
        for x in (29, 33):
            v.box(x, 0, z1, x, floor, z2, MUD)
            v.box(x, floor + 1, z1, x, floor + 1, z2, 'cobblestone_wall[east=none,north=none,south=none,west=none,up=true,waterlogged=false]')
        v.path((30, z1, 32, z2), floor, 'terrace stair landing')
    # VBS markers stand beside, not inside, the three-block route.
    for x, y, z in ((29, 3, 7), (33, 5, 12), (29, 7, 21), (33, 8, 31)):
        v.put(x, y, z, LIME)
        v.standing_lamp(x, y + 1, z)


def terraces(v):
    bed(v, (1, 1, 29, 9), 2, '下层粮棉种植床预留')
    bed(v, (1, 10, 29, 18), 4, '中层粮棉种植床预留')
    bed(v, (1, 19, 29, 28), 6, '上层粮棉种植床预留')
    terrace_stairs(v)
    v.zone('三级低矮梯田与三格宽楼梯', [0, 0, 33, 31])


def hall_shell(v):
    r = (18, 34, 50, 59)
    v.box(19, F, 35, 49, F, 58, 'smooth_stone')
    # Full wall shell, then openings and an empty interior.
    v.box(18, 8, 34, 50, 15, 59, PALE)
    v.box(19, 8, 35, 49, 15, 58, 'air')
    v.box(18, 8, 34, 50, 9, 59, STONE)
    v.box(19, 8, 35, 49, 9, 58, 'air')
    # Equal seven-block warehouse openings around the public office.
    for a, b, label in ((21, 27, '农产品仓储整理预留'), (41, 47, '生态物资接收预留')):
        v.box(a, 8, 34, b, 13, 34, 'air')
        v.box(a, 14, 34, b, 14, 34, BEAM_X)
        v.box(a, 14, 35, b, 14, 35, BEAM_X)
        v.box(a, F, 33, b, F, 33, 'polished_andesite')
        c = (a + b) // 2
        v.pendant(c, 12, 35, 14)
        v.path((c - 1, 33, c + 1, 47), F, label + ' aisle')
        v.reserve(label, [a, 8, 43, b, 13, 55])
    # Timber frame axes follow the two opening bays and central office.
    for x in (18, 20, 28, 30, 39, 40, 48, 50):
        v.box(x, 8, 34, x, 15, 34, TIMBER)
        v.put(x, 8, 34, STONE)
    for z in (34, 41, 48, 55, 59):
        for x in (18, 50):
            v.box(x, 8, z, x, 15, z, TIMBER)
            v.put(x, 8, z, STONE)
    # Two-leaf public entrance; transom and fascia are separate.
    v.box(33, 8, 34, 36, 12, 34, PALE)
    for x in (34, 35):
        for n, half in enumerate(('lower', 'upper')):
            v.put(x, 8 + n, 34, f'spruce_door[facing=north,half={half},hinge={"left" if x == 34 else "right"},open=false,powered=false]')
        v.put(x, 10, 34, GLASS)
    v.box(33, 11, 34, 36, 12, 34, GLASS)
    v.box(33, 13, 34, 36, 13, 34, PALE)
    # Side and rear windows are separate continuous panes between timber posts.
    for x in (18, 50):
        for a, b in ((36, 40), (43, 47), (50, 54), (56, 58)):
            v.box(x, 11, a, x, 13, b, GLASS)
            v.box(x, 10, a, x, 10, b, TRIM)
    for a, b in ((20, 27), (30, 38), (41, 48)):
        v.box(a, 11, 59, b, 13, 59, GLASS)
        v.box(a, 10, 59, b, 10, 59, TRIM)
    # Solid gable backing supports every roof stair course.
    for x in range(18, 51):
        rise = min(x - 18, 50 - x) // 2
        y = 16 + rise
        for z in (34, 59):
            v.box(x, 16, z, x, y, z, PALE)
        v.box(x, y, 33, x, y, 60, ROOF)
        roof = slab('deepslate_tile') if x == 34 else stair('deepslate_tile', 'east' if x < 34 else 'west')
        v.box(x, y + 1, 33, x, y + 1, 60, roof)
    # Clerestory cut and frame in the front gable.
    v.box(30, 16, 34, 38, 18, 34, GLASS)
    v.box(29, 15, 34, 39, 15, 34, BEAM_X)
    for x in (29, 39):
        v.box(x, 16, 34, x, 19, 34, TIMBER)
    v.box(30, 19, 34, 38, 19, 34, BEAM_X)
    # Supported public porch, clear of the two storage openings.
    v.box(33, 13, 30, 38, 13, 34, 'spruce_planks')
    v.box(33, 14, 30, 38, 14, 30, slab('spruce'))
    for x in (33, 38):
        v.box(x, 8, 30, x, 12, 30, TIMBER)
        v.put(x, 8, 30, STONE)
        v.pendant(x, 11, 31, 13)
    v.box(33, 13, 29, 36, 13, 29, LIME)
    v.path((34, 29, 35, 33), F, 'public entrance approach')
    v.path((33, 35, 36, 52), F, 'hall central circulation')
    v.reserve('唯一主信息柜与登记终端预留', [30, 8, 39, 37, 11, 42])
    v.zone('农林营业与双开口农业大厅', [18, 29, 50, 60])


def timber_lean_to(v):
    # Four open bays under a shallow stepped extension of the hall roof.
    for x in (2, 7, 12, 17):
        for z in (36, 56):
            v.box(x, 8, z, x, 12, z, TIMBER)
            v.put(x, 8, z, STONE)
    for z in (36, 56):
        v.box(2, 12, z, 17, 12, z, BEAM_X)
    for x1, x2, y in ((1, 5, 12), (6, 10, 13), (11, 15, 14), (16, 17, 15)):
        v.box(x1, y, 35, x2, y, 57, 'spruce_planks')
        v.box(x1, y + 1, 35, x2, y + 1, 57, slab('spruce'))
    for x in (4, 9, 14):
        v.box(x, 12, 36, x, 12, 56, BEAM_Z)
        v.pendant(x, 10, 39, 12)
        v.pendant(x, 10, 51, 12)
    v.path((3, 37, 16, 38), F, 'timber shed frontage')
    v.path((3, 42, 16, 44), F, 'timber shed middle aisle')
    v.reserve('林木板材与织物空棚', [3, 8, 39, 16, 11, 54])
    v.zone('大厅左侧林木板材与织物廊棚', [1, 34, 17, 58])


def greenhouse(v):
    x1, z1, x2, z2 = 54, 34, 72, 59
    v.box(x1 + 1, F, z1 + 1, x2 - 1, F, z2 - 1, 'smooth_stone')
    # Stone base and pale structural frame.
    outline(v, (x1, z1, x2, z2), 8, STONE)
    outline(v, (x1, z1, x2, z2), 9, 'smooth_quartz')
    for y in range(10, 16):
        outline(v, (x1, z1, x2, z2), y, GLASS)
    for z in (34, 39, 44, 49, 54, 59):
        for x in (x1, x2):
            v.box(x, 8, z, x, 16, z, 'smooth_quartz')
    for x in (54, 59, 63, 67, 72):
        for z in (z1, z2):
            v.box(x, 8, z, x, 16, z, 'smooth_quartz')
    # Two-leaf door at the front, with an independent transom.
    for x in (62, 63):
        for n, half in enumerate(('lower', 'upper')):
            v.put(x, 10 + n, z1, f'birch_door[facing=north,half={half},hinge={"left" if x == 62 else "right"},open=false,powered=false]')
        v.put(x, 12, z1, GLASS)
    # Symmetric glass roof; white ribs are limited to countable z axes.
    ribs = {34, 39, 44, 49, 54, 59}
    for x in range(x1, x2 + 1):
        rise = min(x - x1, x2 - x) // 2
        y = 16 + rise
        for z in range(z1, z2 + 1):
            v.put(x, y, z, 'smooth_quartz' if z in ribs or x in (x1, 63, x2) else GLASS)
        for z in (z1, z2):
            if y > 16:
                v.box(x, 16, z, x, y - 1, z, GLASS)
    v.box(63, 20, 34, 63, 20, 59, 'smooth_quartz')
    # Empty cultivation strips show spatial capacity without pre-furnishing crops.
    for a, b, label in ((56, 59, '温室西侧种植带预留'), (66, 69, '温室东侧种植带预留')):
        v.box(a, F, 38, b, F, 56, 'coarse_dirt')
        v.reserve(label, [a, 8, 38, b, 11, 56])
    v.box(61, F, 36, 64, F, 57, 'smooth_stone')
    v.path((61, 35, 64, 57), F, 'greenhouse central aisle')
    v.path((51, 32, 53, 57), F, 'hall greenhouse link')
    v.zone('果蔬育种温室', [53, 33, 73, 60])


def aviation(v):
    v.box(40, F, 3, 64, F, 27, 'gray_concrete')
    outline(v, (39, 2, 65, 28), F, 'white_concrete')
    outline(v, (40, 3, 64, 27), F, LIME)
    # Restore the charcoal interior after the accent ring, then draw the H.
    v.box(42, F, 5, 62, F, 25, 'gray_concrete')
    for x in (47, 56):
        v.box(x, F, 9, x + 1, F, 22, 'white_concrete')
    v.box(49, F, 15, 55, F, 17, 'white_concrete')
    for x, z in ((40, 3), (64, 3), (40, 27), (64, 27)):
        v.put(x, F, z, 'sea_lantern')
    for x1, x2, label in ((35, 37, '西侧装载设备带'), (68, 70, '东侧卸载设备带')):
        v.box(x1, F, 8, x2, F, 22, TRIM)
        for z in range(8, 23):
            if z % 4 < 2:
                v.put(x1, F, z, LIME)
        v.reserve(label, [x1, 8, 9, x2, 11, 21])
    v.path((35, 3, 38, 27), F, 'H west bypass')
    v.path((66, 3, 69, 27), F, 'H east bypass')
    # Five-wide entrance stair follows the natural three-level front cut.
    for n in range(1, 4):
        y, z = 4 + n, n - 1
        v.box(49, 0, z, 55, y - 1, z, STONE)
        v.box(49, y, z, 55, y, z, stair('stone_brick', 'south'))
        v.path((49, z, 55, z), y, 'H front access stair')
    v.path((39, 29, 71, 32), F, 'station public cross yard')
    v.reserve('25×25 共用 H 作业面与净空', [40, 8, 3, 64, 31, 27])
    v.zone('共用 H 收发平台', [34, 0, 72, 32])
    assert not np.any(v.a[8:, 3:28, 40:65]), 'H airspace obstruction'


def yard_details(v):
    # Short supported markers repeat VBS identity without flooding the buildings with colour.
    for x, z in ((0, 33), (73, 33), (34, 60), (52, 60)):
        v.put(x, F + 1, z, TRIM)
        v.put(x, F + 2, z, LIME)
        v.standing_lamp(x, F + 3, z)
    v.path((2, 29, 28, 32), F, 'terrace to hall yard')
    v.path((2, 31, 17, 33), F, 'timber shed approach')


def create(jar):
    v = Model(W, D, jar, 'station', '梯田农林站 · 一体式重做')
    terrain(v)
    terraces(v)
    hall_shell(v)
    timber_lean_to(v)
    greenhouse(v)
    aviation(v)
    yard_details(v)
    v.levels = [2, 4, 6, 7]
    v.entry = [34, 7, 29]
    return v.finish()


def platform(v, jar):
    p = Model(39, 32, jar, 'cargo_platform', '梯田农林站 · 同平台编辑组件')
    p.a = v.a[:, :32, 34:73].copy()
    p.a[11:] = 0
    p.names, p.ids = list(v.names), dict(v.ids)
    p.levels, p.entry = [7], [18, 7, 0]
    p.zone('同一座共用 H 收发平台', [0, 0, 38, 31])
    for r in v.reserves:
        if r['box'][0] >= 34 and r['box'][3] <= 72 and r['box'][2] <= 27:
            b = list(r['box'])
            b[0] -= 34
            b[3] -= 34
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
             'VBS 梯田农林站 · 导出前对应')
    if args.export:
        rows = [station.save(args.output), pad.save(args.output)]
        rows[0]['pad_origin'] = [34, 0, 0]
        args.work.mkdir(parents=True, exist_ok=True)
        (args.work / 'report.json').write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding='utf-8')
    print(json.dumps([{'file': m.name + '.nbt', 'size': [m.w, m.h, m.d], 'blocks': int(np.count_nonzero(m.a))}
                      for m in (station, pad)], ensure_ascii=False))


if __name__ == '__main__':
    main()
