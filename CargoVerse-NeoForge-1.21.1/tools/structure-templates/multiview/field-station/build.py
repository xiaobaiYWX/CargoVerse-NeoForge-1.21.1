"""Build the integrated Horizon field expedition station from its adopted reference board."""
import argparse
import json
import sys
from pathlib import Path

import numpy as np

from blocks import V, door, rail, ring, slab, stair

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
from construction_rules import assert_local_symmetry, bay_centres, hanging_lamp, sealed_slab_edge, wall_lamp

W, D = 70, 61
STONE = 'stone_bricks'
TRIM = 'polished_andesite'
DARK = 'deepslate_bricks'
PALE = 'smooth_sandstone'
WHITE = 'calcite'
BLUE = 'blue_terracotta'
GLASS = 'light_blue_stained_glass'
ROOF = 'waxed_weathered_cut_copper'
ROOF_DARK = 'waxed_oxidized_cut_copper'
FLOOR = 'smooth_stone'


def column(v, x, z, y1, y2, mat=TRIM):
    v.box(x, y1, z, x, y2, z, mat)
    v.put(x, y1, z, STONE)
    v.put(x, y2, z, DARK)


def deck(v, x1, z1, x2, z2):
    v.box(x1, 3, z1, x2, 4, z2, STONE)
    v.box(x1, 5, z1, x2, 5, z2, FLOOR)
    ring(v, (x1, z1, x2, z2), 3, DARK)


def foundation(v):
    # Irregular suspended footprint: aviation foredeck, rear research deck and a short neck.
    deck(v, 0, 0, 38, 34)
    deck(v, 30, 22, 55, 35)
    deck(v, 0, 30, 69, 60)
    for x, z in [(1, 1), (12, 1), (25, 1), (37, 1), (1, 31), (37, 31),
                 (2, 59), (17, 59), (34, 59), (52, 59), (68, 59), (68, 34)]:
        v.box(max(0, x - 1), 0, max(0, z - 1), min(W - 1, x + 1), 2, min(D - 1, z + 1), STONE)
        v.put(x, 0, z, DARK)
    for x in [4, 12, 20, 28, 36]:
        v.box(x, 2, 1, x, 2, 33, DARK)
    for x in [3, 17, 31, 45, 59, 68]:
        v.box(x, 2, 31, x, 2, 59, DARK)


def aviation_deck(v):
    # 25x25 operational H face, kept clear above Y=5.
    v.box(5, 5, 4, 29, 5, 28, 'gray_concrete')
    ring(v, (5, 4, 29, 28), 5, 'yellow_terracotta')
    v.box(11, 5, 14, 23, 5, 17, WHITE)
    v.box(16, 5, 9, 18, 5, 22, WHITE)
    v.box(12, 5, 10, 22, 5, 11, 'gray_concrete')
    v.box(12, 5, 20, 22, 5, 21, 'gray_concrete')
    for x, z in [(5, 4), (29, 4), (5, 28), (29, 28)]:
        v.put(x, 5, z, 'sea_lantern')

    # Equipment strips sit behind the H boundary and preserve the full flight surface.
    for a, b, label in [(7, 14, '装载设备空位'), (20, 27, '卸载设备空位')]:
        for x in range(a, b + 1):
            for z in range(30, 33):
                if x in (a, b) or z in (30, 32):
                    v.put(x, 5, z, 'yellow_terracotta' if (x + z) % 4 < 2 else DARK)
        v.reserve(label, [a, 6, 30, b, 9, 32])

    v.path((1, 3, 3, 27), 5, 'west public bypass')
    v.path((31, 3, 33, 21), 5, 'east public bypass')
    v.path((5, 33, 37, 34), 5, 'rear public cross path')
    v.reserve('25×25 共用航空作业面', [5, 6, 4, 29, 31, 28])
    v.zone('共用 H 科考货运甲板', [5, 4, 29, 28])
    assert not np.any(v.a[6:, 4:29, 5:30]), 'H airspace must remain open'

    # Edge lights stand on their own pedestals; they never replace rails or columns.
    for x, z in [(1, 1), (37, 1), (1, 31), (37, 31)]:
        v.put(x, 6, z, STONE)
        v.put(x, 7, z, 'lantern')
    rail(v, (0, 0, 38, 34), 6, lambda x, z: (z == 34 and 1 <= x <= 37) or
         (x == 0 and 27 <= z <= 31) or (x == 38 and 29 <= z <= 34))


def research_spine(v):
    x1, x2, z1, z2 = 18, 48, 35, 58
    v.box(x1, 5, z1, x2, 5, z2, FLOOR)
    # Envelope first.
    v.box(x1, 6, z1, x2, 13, z1, PALE)
    v.box(x1, 6, z2, x2, 13, z2, PALE)
    v.box(x1, 6, z1, x1, 13, z2, PALE)
    v.box(x2, 6, z1, x2, 13, z2, PALE)
    v.box(x1, 6, z1, x2, 6, z1, STONE)
    v.box(x1, 11, z1, x2, 12, z1, PALE)

    axes = [18, 28, 38, 48]
    assert bay_centres(axes) == [23, 33, 43]
    for x in axes:
        column(v, x, z1, 5, 14)
        column(v, x, z2, 5, 14)
    # Symmetric front windows and centered public door.
    for a, b in [(20, 26), (30, 31), (35, 36), (40, 46)]:
        v.box(a, 7, z1, b, 10, z1, GLASS)
    v.box(32, 6, z1, 34, 9, z1, 'air')
    door(v, 'z', z1, 32, 5, 3)
    v.box(31, 10, z1, 35, 10, z1, BLUE)
    for a, b in [(20, 26), (40, 46)]:
        v.box(a, 12, z1, b, 12, z1, BLUE)

    # Side and rear windows remain continuous glass fields without iron-bar grids.
    for z in [(38, 44), (49, 55)]:
        a, b = z
        v.box(x1, 7, a, x1, 10, b, GLASS)
        v.box(x2, 7, a, x2, 10, b, GLASS)
    for a, b in [(20, 26), (30, 36), (40, 46)]:
        v.box(a, 7, z2, b, 10, z2, GLASS)

    # Two rear partitions create three functional bays while the central cross aisle remains open.
    for x in [28, 38]:
        v.box(x, 6, 47, x, 12, 57, PALE)
        v.box(x, 6, 50, x, 9, 52, 'air')
    v.box(19, 13, 44, 47, 13, 44, DARK)

    # Low roof fields have full-block closure courses; the raised center is a real clerestory.
    v.box(18, 14, 35, 48, 14, 40, ROOF)
    v.box(18, 14, 53, 48, 14, 58, ROOF)
    sealed_slab_edge(v, 'x', 34, 17, 49, 15, slab(ROOF_DARK, 'bottom'), DARK)
    sealed_slab_edge(v, 'x', 59, 17, 49, 15, slab(ROOF_DARK, 'bottom'), DARK)
    v.box(19, 14, 40, 47, 17, 40, DARK)
    v.box(19, 14, 53, 47, 17, 53, DARK)
    v.box(20, 14, 40, 46, 16, 40, GLASS)
    v.box(20, 14, 53, 46, 16, 53, GLASS)
    for x in axes:
        if 20 <= x <= 49:
            v.box(x, 14, 40, x, 17, 40, TRIM)
            v.box(x, 14, 53, x, 17, 53, TRIM)
    v.box(19, 18, 40, 47, 18, 53, ROOF)
    sealed_slab_edge(v, 'x', 39, 18, 48, 19, slab(ROOF_DARK), DARK)
    sealed_slab_edge(v, 'x', 54, 18, 48, 19, slab(ROOF_DARK), DARK)

    # Lamps are computed from bay centres and placed only after the structural beam exists.
    for x in bay_centres(axes):
        hanging_lamp(v, x, 11, 44, drop=1)
    wall_lamp(v, 31, 9, 34, (31, 9, 35))
    wall_lamp(v, 35, 9, 34, (35, 9, 35))

    assert_local_symmetry(v, (18, 6, 35, 48, 13, 35), axis='x', material_sensitive=False,
                          ignore=('lantern', 'dark_oak_door'))
    v.path((32, 32, 34, 34), 5, 'public registration exterior approach')
    v.path((32, 36, 34, 43), 5, 'public registration interior approach')
    v.path((19, 43, 47, 46), 5, 'research spine cross aisle')
    v.path((21, 47, 25, 56), 5, 'west sample bay aisle')
    v.path((31, 47, 35, 56), 5, 'central registration rear aisle')
    v.path((41, 47, 45, 56), 5, 'east sample bay aisle')
    v.reserve('唯一主信息柜', [29, 6, 37, 31, 8, 40])
    v.reserve('已有注册模块终端预留', [35, 6, 37, 37, 8, 40])
    v.reserve('西侧样本分拣设备带', [20, 6, 48, 26, 10, 55])
    v.reserve('中央样本登记与封装位', [30, 6, 48, 36, 10, 55])
    v.reserve('东侧精密测量设备带', [40, 6, 48, 46, 10, 55])
    v.zone('三跨登记与样本研究脊', [18, 35, 48, 58])


def drone_hangar(v):
    x1, x2, z1, z2 = 53, 69, 34, 58
    v.box(x1, 5, z1, x2, 5, z2, FLOOR)
    v.box(x1, 6, z1, x1, 14, z2, PALE)
    v.box(x2, 6, z1, x2, 14, z2, PALE)
    v.box(x1, 6, z2, x2, 14, z2, PALE)
    v.box(x1, 6, z1, x2, 14, z1, PALE)
    v.box(56, 6, z1, 66, 13, z1, 'air')
    for x in [53, 55, 67, 69]:
        column(v, x, z1, 5, 15)
    v.box(56, 14, z1, 66, 15, z1, DARK)
    v.box(58, 14, z1, 64, 14, z1, BLUE)
    for a, b in [(37, 43), (48, 54)]:
        v.box(x1, 8, a, x1, 11, b, GLASS)
        v.box(x2, 8, a, x2, 11, b, GLASS)
    door(v, 'x', x1, 42, 5, 3)

    # Full-block stepped barrel roof. Ribs overwrite roof cells but never leave half-slab slots.
    profile = {53: 14, 54: 15, 55: 16, 56: 17, 57: 18, 58: 19,
               59: 19, 60: 19, 61: 19, 62: 19, 63: 19, 64: 19,
               65: 18, 66: 17, 67: 16, 68: 15, 69: 14}
    for x, y in profile.items():
        v.box(x, y, z1, x, y, z2, ROOF)
    for z in [34, 40, 46, 52, 58]:
        for x, y in profile.items():
            v.put(x, y, z, DARK)
    v.box(59, 20, 35, 63, 20, 57, slab(ROOF_DARK))
    v.box(60, 19, 35, 62, 19, 57, GLASS)
    for z in [40, 46, 52]:
        v.box(60, 19, z, 62, 20, z, TRIM)

    hanging_lamp(v, 61, 15, 46, drop=3)
    assert_local_symmetry(v, (53, 6, 34, 69, 15, 34), axis='x', material_sensitive=False,
                          ignore=('lantern',))
    v.path((58, 35, 64, 55), 5, 'drone hangar central aisle')
    v.path((49, 42, 52, 44), 5, 'research to hangar exterior link')
    v.path((54, 42, 58, 44), 5, 'research to hangar interior link')
    v.reserve('西侧无人机检修带', [54, 6, 39, 56, 10, 54])
    v.reserve('右侧仪器整备带', [66, 6, 39, 68, 10, 54])
    v.zone('弧顶野外无人机机库', [53, 34, 69, 58])


def observation_deck(v):
    # Ground weather room beneath a raised observation deck.
    v.box(2, 5, 41, 16, 5, 57, FLOOR)
    v.box(2, 6, 41, 16, 11, 41, PALE)
    v.box(2, 6, 57, 16, 11, 57, PALE)
    v.box(2, 6, 41, 2, 11, 57, PALE)
    v.box(16, 6, 41, 16, 11, 57, PALE)
    door(v, 'z', 41, 8, 5, 3)
    for a, b in [(4, 6), (12, 14)]:
        v.box(a, 7, 41, b, 9, 41, GLASS)
        v.box(a, 7, 57, b, 9, 57, GLASS)
    v.box(7, 10, 41, 10, 10, 41, BLUE)
    for x, z in [(2, 41), (9, 41), (16, 41), (2, 57), (9, 57), (16, 57)]:
        column(v, x, z, 5, 13)
    v.box(0, 12, 36, 17, 12, 60, DARK)
    v.box(0, 13, 36, 17, 13, 60, FLOOR)
    ring(v, (0, 36, 17, 60), 13, BLUE)
    rail(v, (0, 36, 17, 60), 14, lambda x, z: z == 36 and 1 <= x <= 4)

    # Three-wide real stair outside the H boundary, rising Y=5..12 to the Y=13 deck.
    for n in range(8):
        y, z = 5 + n, 28 + n
        v.box(1, 0, z, 3, y - 1, z, STONE)
        v.box(1, y, z, 3, y, z, stair('stone_brick', 'south'))
        for x in [0, 4]:
            v.box(x, 0, z, x, y, z, TRIM)
            v.put(x, y + 1, z, 'iron_bars')
        v.path((1, z, 3, z), y, 'observation stair')
    v.path((1, 36, 4, 39), 13, 'observation stair upper landing')
    v.path((4, 38, 14, 40), 13, 'observation front walk')

    # Static vertical parabolic dish facing the foredeck, with a full support frame.
    cx, cy = 9, 24
    for x in range(cx - 6, cx + 7):
        for y in range(cy - 6, cy + 7):
            r2 = (x - cx) ** 2 + (y - cy) ** 2
            if r2 <= 36:
                r = r2 ** 0.5
                z = 52 if r < 1.5 else 51 if r < 3.5 else 50 if r < 5.2 else 49
                v.put(x, y, z, BLUE if 28 <= r2 <= 36 else WHITE)
    v.box(6, 14, 49, 6, 18, 49, DARK)
    v.box(12, 14, 49, 12, 18, 49, DARK)
    v.box(6, 18, 49, 12, 18, 49, DARK)
    v.box(9, 18, 49, 9, 23, 52, TRIM)
    v.box(9, 24, 46, 9, 24, 51, DARK)
    v.put(9, 24, 45, 'sea_lantern')

    wall_lamp(v, 7, 9, 40, (7, 9, 41))
    wall_lamp(v, 11, 9, 40, (11, 9, 41))
    assert_local_symmetry(v, (2, 6, 41, 16, 11, 41), axis='x', material_sensitive=False,
                          ignore=('lantern', 'dark_oak_door'))
    v.reserve('气象与外业记录设备位', [4, 6, 47, 7, 9, 54])
    v.reserve('高位观测设备位', [2, 14, 43, 5, 17, 47])
    v.zone('阶梯观测台与静态抛物面天线', [0, 28, 17, 60])


def connectors(v):
    # The central route is deliberately broad and stays outside the H boundary.
    v.box(30, 5, 29, 55, 5, 34, FLOOR)
    v.box(30, 5, 31, 51, 5, 31, BLUE)
    v.path((30, 29, 32, 34), 5, 'H east exit to research spine')
    v.path((33, 32, 51, 34), 5, 'research and hangar forecourt')
    v.zone('科考站公共连接前场', [30, 29, 55, 34])


def create(jar):
    v = V(W, D, jar, 'station', '地平线野外科考站 · HRI 悬空一体式')
    foundation(v)
    aviation_deck(v)
    research_spine(v)
    drone_hangar(v)
    observation_deck(v)
    connectors(v)
    v.levels = [5, 13]
    v.entry = [34, 5, 34]
    return v.finish()


def platform(v, jar):
    p = V(39, 35, jar, 'cargo_platform', '地平线野外科考站 · 共用甲板编辑组件')
    p.a = v.a[:, :35, :39].copy()
    p.a[10:] = 0
    p.names = list(v.names)
    p.ids = dict(v.ids)
    p.levels = [5]
    p.entry = [34, 5, 33]
    p.zone('25×25 共用 H 平台', [5, 4, 29, 28])
    for r in v.reserves:
        if r['label'] in ('装载设备空位', '卸载设备空位', '25×25 共用航空作业面'):
            p.reserve(r['label'], r['box'])
    return p.finish()


def main():
    p = argparse.ArgumentParser()
    p.add_argument('jar', type=Path)
    p.add_argument('output', type=Path)
    p.add_argument('work', type=Path)
    p.add_argument('--overwrite', action='store_true')
    a = p.parse_args()
    station = create(a.jar)
    pad = platform(station, a.jar)
    for obj in (station, pad):
        if (a.output / (obj.name + '.nbt')).exists() and not a.overwrite:
            raise SystemExit('Explicit --overwrite required')
    rows = [station.save(a.output), pad.save(a.output)]
    rows[0]['pad_origin'] = [0, 0, 0]
    a.work.mkdir(parents=True, exist_ok=True)
    (a.work / 'report.json').write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding='utf-8')
    print(json.dumps([{'file': r['file'], 'size': r['size'], 'solid_blocks': r['solid_blocks']} for r in rows], ensure_ascii=False))


if __name__ == '__main__':
    main()
