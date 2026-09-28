"""Reference-faithful second translation. Preview the in-memory design, then export once."""
import argparse
import json
import math
from pathlib import Path
import numpy as np
from blocks import V, slab, stair, state

W, D = 76, 55
STONE = 'stone_bricks'
TRIM = 'polished_andesite'
LIGHT = 'smooth_stone'
DARK = 'polished_deepslate'
PALE = 'smooth_sandstone'
WHITE = 'smooth_quartz'
BLUE = 'blue_concrete'
GLASS = 'light_gray_stained_glass'
ROOF = 'dark_prismarine'
AXES = (24, 34, 44, 54)


class Model(V):
    def __init__(self, w, d, jar, name, title):
        super().__init__(w, d, jar, name, title)
        self.supports = []
        self.local_faces = []

    def detail(self, x, y, z, material):
        assert self.get(x, y, z) == 'air', ('detail overlaps structure', x, y, z, self.get(x, y, z))
        self.put(x, y, z, material)

    def pendant(self, x, y, z, anchor):
        assert anchor > y
        assert self.get(x, anchor, z) != 'air', ('missing lamp anchor', x, anchor, z)
        for yy in range(y + 1, anchor):
            self.detail(x, yy, z, 'chain[axis=y,waterlogged=false]')
        self.detail(x, y, z, 'lantern[hanging=true,waterlogged=false]')
        self.supports.append((x, anchor, z))

    def standing_lamp(self, x, y, z):
        assert self.get(x, y - 1, z) != 'air', ('missing lamp pedestal', x, y, z)
        self.detail(x, y, z, 'lantern[hanging=false,waterlogged=false]')

    def symmetric_face(self, x1, x2, z, y1, y2):
        # Compare actual materials, ignoring orientation-specific door properties.
        for x in range(x1, x2 + 1):
            for y in range(y1, y2 + 1):
                a = self.get(x, y, z).split('[')[0]
                b = self.get(x1 + x2 - x, y, z).split('[')[0]
                assert a == b, ('local facade mismatch', x, y, z, a, b)


def outline(v, r, y, material, gap=lambda x, z: False):
    a, c, b, d = r
    for x in range(a, b + 1):
        for z in range(c, d + 1):
            if (x in (a, b) or z in (c, d)) and not gap(x, z):
                v.put(x, y, z, material)


def deck(v, r, y, supports=()):
    a, c, b, d = r
    v.box(a, y - 2, c, b, y - 1, d, STONE)
    v.box(a, y, c, b, y, d, LIGHT)
    outline(v, r, y - 2, DARK)
    outline(v, r, y, TRIM)
    for x, z in supports:
        v.box(x, 0, z, x, y - 3, z, STONE)
        if y >= 10:
            v.box(x - 1, 0, z - 1, x + 1, y - 5, z + 1, STONE)
        # Stepped corbel rather than a thick filled island.
        for yy, rad in [(y - 4, 1), (y - 3, 2)]:
            v.box(max(a, x - rad), yy, max(c, z - rad), min(b, x + rad), yy,
                  min(d, z + rad), STONE)


def parapet(v, r, y, gap=lambda x, z: False, posts=()):
    outline(v, r, y + 1, STONE, gap)
    outline(v, r, y + 2, 'iron_bars', gap)
    for x, z in posts:
        v.box(x, y + 1, z, x, y + 2, z, TRIM)
        v.standing_lamp(x, y + 3, z)


def shell(v, r, floor, top):
    a, c, b, d = r
    for y, mat in [(floor + 1, BLUE)]:
        outline(v, r, y, mat)
    for y in range(floor + 2, top + 1):
        outline(v, r, y, PALE)


def door(v, axis, k, center, floor):
    # A centered single two-block door with two glass sidelights.
    for q in range(center - 1, center + 2):
        for y in range(floor + 1, floor + 4):
            x, z = (q, k) if axis == 'z' else (k, q)
            v.put(x, y, z, GLASS)
    for n, half in enumerate(('lower', 'upper')):
        x, z = (center, k) if axis == 'z' else (k, center)
        facing = 'north' if axis == 'z' else 'west'
        v.put(x, floor + 1 + n, z, f'iron_door[facing={facing},half={half},hinge=left,open=true,powered=false]')


def step_flight(v, x1, x2, z0, floor, rise, title):
    for n in range(rise):
        y, z = floor + n, z0 + n
        v.box(x1, max(0, y - 2), z, x2, y - 1, z, STONE)
        v.box(x1, y, z, x2, y, z, stair('stone_brick', 'south'))
        for x in (x1 - 1, x2 + 1):
            v.box(x, max(0, y - 2), z, x, y, z, STONE)
            v.put(x, y + 1, z, 'iron_bars')
        v.path((x1, z, x2, z), y, title)
    v.box(x1, floor + rise, z0 + rise, x2, floor + rise, z0 + rise + 1, LIGHT)
    v.path((x1, z0 + rise, x2, z0 + rise + 1), floor + rise, title + ' landing')


def foundations(v):
    deck(v, (18, 0, 56, 33), 5, [(20, 2), (32, 2), (44, 2), (54, 2),
                                  (20, 29), (32, 29), (44, 29), (54, 29)])
    deck(v, (10, 30, 59, 35), 5, [(12, 32), (57, 32)])
    deck(v, (23, 36, 55, 54), 7, [(24, 38), (34, 38), (44, 38), (54, 38),
                                  (24, 52), (34, 52), (44, 52), (54, 52)])
    deck(v, (58, 31, 75, 54), 7, [(60, 33), (73, 33), (60, 52), (73, 52)])
    deck(v, (57, 27, 75, 30), 5, [(58, 28), (74, 28)])
    deck(v, (1, 37, 16, 53), 12, [(3, 39), (14, 39), (3, 51), (14, 51)])
    deck(v, (6, 27, 17, 30), 5, [(7, 28), (16, 28)])
    deck(v, (12, 43, 23, 49), 7, [(19, 46)])
    deck(v, (55, 43, 59, 49), 7)
    # Subfloor ribs remain short and visible underneath the irregular footprint.
    for x in (20, 28, 36, 44, 54):
        v.box(x, 2, 2, x, 2, 30, DARK)


def aviation(v):
    v.box(25, 5, 4, 49, 5, 28, 'gray_concrete')
    # Inset chamfered yellow perimeter, keeping a flat, unobstructed 25x25 face.
    for x in range(25, 50):
        for z in range(4, 29):
            dx, dz = abs(x - 37), abs(z - 16)
            if (max(dx, dz) == 11 and dx + dz <= 19) or dx + dz == 20 and max(dx, dz) <= 11:
                v.put(x, 5, z, 'yellow_terracotta')
    # Real H: two parallel upright strokes connected by the middle crossbar.
    for x in (31, 41):
        v.box(x, 5, 10, x + 1, 5, 22, 'white_concrete')
    v.box(33, 5, 15, 40, 5, 17, 'white_concrete')
    for z in range(4, 29, 4):
        for x in (24, 50):
            v.box(x, 5, z, x, 5, z + 1, 'white_concrete')
    for x in range(26, 50, 4):
        for z in (3, 29):
            v.box(x, 5, z, x + 1, 5, z, 'white_concrete')
    for x1, x2, name in ((19, 21, '装载设备长带'), (53, 55, '卸载设备长带')):
        v.box(x1, 5, 8, x2, 5, 24, STONE)
        for z in range(8, 25):
            v.put(x1, 5, z, 'yellow_terracotta')
            v.put(x2, 5, z, 'yellow_terracotta')
        for z in (7, 25):
            v.box(x1, 6, z, x2, 6, z, STONE)
        v.reserve(name, [x1, 6, 9, x2, 9, 23])
    parapet(v, (18, 0, 56, 33), 5,
            gap=lambda x, z: z == 33 or x == 18 and z >= 27 or x == 56 and z >= 27,
            posts=[(18, 0), (30, 0), (44, 0), (56, 0), (18, 15), (56, 15), (56, 30)])
    for x, z in ((25, 4), (49, 4), (25, 28), (49, 28)):
        v.put(x, 5, z, 'sea_lantern')
    v.path((22, 4, 24, 29), 5, 'H west bypass')
    v.path((50, 4, 52, 29), 5, 'H east bypass')
    v.path((22, 30, 52, 32), 5, 'H rear public apron')
    v.reserve('25×25 共用航空作业面', [25, 6, 4, 49, 31, 28])
    v.zone('前伸共用 H 甲板', [18, 0, 56, 33])


def research(v):
    shell(v, (24, 37, 54, 53), 7, 13)
    # Three independently framed but connected research bays.
    for cx in (29, 39, 49):
        for z in (37, 53):
            v.box(cx - 2, 9, z, cx + 2, 11, z, GLASS)
            v.box(cx - 2, 8, z, cx + 2, 8, z, TRIM)
            v.box(cx - 2, 12, z, cx + 2, 12, z, PALE)
        v.box(cx - 4, 13, 37, cx + 4, 13, 37, STONE)
    door(v, 'z', 37, 39, 7)
    # Solid portal edges, sidelights and two steps match the reference's modest entrance.
    for x in (36, 42):
        v.box(x, 7, 35, x, 12, 36, TRIM)
    v.box(36, 12, 35, 42, 12, 36, STONE)
    v.box(36, 13, 35, 42, 13, 36, slab('stone_brick'))
    v.box(37, 11, 36, 41, 11, 36, BLUE)
    v.box(37, 7, 35, 41, 7, 36, LIGHT)
    step_flight(v, 37, 41, 33, 5, 2, 'registration entrance stairs')
    # Rear bays split without blocking the front cross-aisle.
    for x in (34, 44):
        v.box(x, 8, 44, x, 15, 52, PALE)
        v.box(x, 8, 46, x, 10, 48, 'air')
    for x in (24, 54):
        for a, b in ((39, 42), (48, 51)):
            v.box(x, 9, a, x, 11, b, GLASS)
        v.box(x, 8, 45, x, 10, 47, 'air')

    # A single roof section repeated across three bays: visible sloping glass at the front,
    # low dark-green crown behind it, and full grey cross frames at the bay boundaries.
    profile = {z: (14 + z - 37 if z <= 40 else 17 if z <= 49 else 17 - (z - 49))
               for z in range(37, 53)}
    profile[53] = 14
    for x in range(24, 55):
        for z, y in profile.items():
            prev = profile.get(z - 1, y)
            lo = min(prev, y)
            mat = 'light_blue_stained_glass' if z <= 40 and x not in AXES else ROOF
            v.box(x, lo, z, x, y, z, mat)
    # Close the sides of the slope, including the complete under-roof gable volume.
    for x in (24, 54):
        for z, y in profile.items():
            v.box(x, 13, z, x, y, z, PALE)
    for x in AXES:
        for z in (36, 37, 53):
            v.box(x, 7, z, x, 14, z, TRIM)
            v.put(x, 7, z, STONE)
        v.box(x, 9, 36, x, 11, 36, BLUE)
        for z, y in profile.items():
            v.box(x, y, z, x, y + 1, z, STONE)
        v.box(x, 14, 36, x, 15, 36, STONE)
        # One slender fin per frame, no gratuitous rooftop rooms.
        v.box(x, 18, 42, x, 20, 42, 'stone_brick_wall[east=none,north=none,south=none,west=none,up=true,waterlogged=false]')
    for cx in (29, 39, 49):
        v.box(cx - 1, 18, 48, cx + 1, 18, 49, TRIM)
        v.box(cx - 1, 19, 48, cx + 1, 19, 49, slab('stone_brick'))
        v.box(cx - 4, 13, 43, cx + 4, 13, 43, STONE)
        v.pendant(cx, 11, 43, 13)
    # Exterior lamp brackets stand forward of the columns instead of replacing them.
    for x in AXES:
        v.detail(x, 13, 35, slab('stone_brick'))
        v.pendant(x, 12, 35, 13)
    for x in (36, 42):
        v.detail(x, 10, 34, slab('stone_brick'))
        v.pendant(x, 9, 34, 10)
    for cx in (29, 39, 49):
        v.symmetric_face(cx - 4, cx + 4, 37, 8, 13)
    # Shallow stone sill beds below the two outer window groups, with empty tops.
    for cx in (29, 49):
        v.box(cx - 3, 7, 35, cx + 3, 7, 36, STONE)
        for x in (cx - 4, cx + 4):
            v.put(x, 7, 35, slab('stone_brick'))
    v.path((38, 35, 40, 36), 7, 'entrance landing')
    v.path((38, 38, 40, 42), 7, 'registration approach')
    v.path((25, 42, 53, 43), 7, 'cross research aisle')
    v.path((25, 46, 53, 48), 7, 'rear sample circulation')
    v.reserve('唯一主信息柜', [35, 8, 39, 37, 10, 40])
    v.reserve('HRI注册终端', [41, 8, 39, 43, 10, 40])
    for a, b, name in ((26, 32, '西侧样本区'), (36, 42, '登记封装区'), (46, 52, '东侧测量区')):
        v.reserve(name, [a, 8, 50, b, 11, 52])
    v.zone('三跨斜玻璃采光顶研究楼', [24, 35, 54, 53])


def hangar(v):
    shell(v, (60, 34, 74, 53), 7, 13)
    for x in (60, 74):
        for a, b in ((37, 41), (46, 50)):
            v.box(x, 9, a, x, 12, b, GLASS)
    v.box(63, 8, 34, 71, 13, 34, 'air')
    v.box(60, 8, 45, 60, 10, 47, 'air')
    v.box(61, 13, 34, 73, 14, 34, STONE)
    v.box(63, 13, 34, 71, 13, 34, BLUE)
    # Two-deep portal: gray outside, narrow blue returns inside.
    for x in (61, 62, 72, 73):
        v.box(x, 8, 33, x, 13, 34, TRIM if x in (61, 73) else PALE)
    for x in (62, 72):
        v.box(x, 8, 33, x, 12, 33, BLUE)
    v.box(62, 13, 33, 72, 13, 33, BLUE)
    v.box(60, 14, 33, 74, 14, 33, STONE)
    profile = [14, 15, 16, 17, 18, 18, 18, 18, 18, 18, 18, 17, 16, 15, 14]
    for i, y in enumerate(profile):
        x = 60 + i
        adjacent = profile[max(0, i - 1):min(len(profile), i + 2)]
        lo = min(adjacent)
        v.box(x, lo, 34, x, y, 53, ROOF)
        # Both gable ends close all space above the lintel, rather than exposing the roof void.
        for z in (34, 53):
            v.box(x, 14, z, x, y, z, PALE)
        for z in (33, 34, 43, 53):
            v.box(x, lo, z, x, y, z, STONE)
    for z in (34, 43, 53):
        for x in (60, 74):
            v.box(x, 7, z, x, 14, z, TRIM)
    v.box(64, 15, 33, 70, 15, 33, BLUE)
    v.box(64, 16, 33, 70, 16, 33, STONE)
    v.box(65, 19, 35, 69, 19, 52, slab('dark_prismarine'))
    step_flight(v, 63, 71, 29, 5, 2, 'hangar approach steps')
    v.pendant(67, 11, 43, 18)
    for x in (61, 73):
        v.detail(x, 11, 32, slab('stone_brick'))
        v.pendant(x, 10, 32, 11)
    v.symmetric_face(60, 74, 33, 8, 18)
    v.path((64, 34, 70, 50), 7, 'hangar main aisle')
    v.path((59, 45, 64, 47), 7, 'hangar side link')
    v.reserve('左侧仪器检修带', [61, 8, 37, 62, 11, 41])
    v.reserve('右侧无人机整备带', [72, 8, 37, 73, 11, 50])
    v.zone('闭合筒拱无人机机库', [58, 29, 75, 54])


def glazed_links(v):
    for x1, x2 in ((12, 23), (55, 59)):
        # Floor, sill, uninterrupted glass, top closure and thin cap.
        for z in (44, 48):
            v.box(x1, 8, z, x2, 8, z, STONE)
            v.box(x1, 9, z, x2, 10, z, GLASS)
            v.box(x1, 11, z, x2, 11, z, TRIM)
        v.box(x1, 11, 44, x2, 11, 48, GLASS)
        for x in range(x1, x2 + 1, 4):
            for z in (44, 48):
                v.box(x, 8, z, x, 11, z, PALE)
            v.box(x, 11, 44, x, 11, 48, TRIM)
        v.path((x1, 45, x2, 47), 7, 'glazed field connector')
    v.path((23, 45, 25, 47), 7, 'west research side doorway')
    v.path((53, 45, 59, 47), 7, 'east research side doorway')
    v.zone('两侧玻璃短廊', [12, 43, 59, 49])


def line(v, p, q, mat):
    steps = int(max(abs(b - a) for a, b in zip(p, q)) * 4) + 1
    for t in np.linspace(0, 1, steps):
        v.put(*(int(round(a + t * (b - a))) for a, b in zip(p, q)), mat)


def observation(v):
    parapet(v, (1, 37, 16, 53), 12, gap=lambda x, z: z == 37 and 6 <= x <= 10,
            posts=[(1, 37), (16, 37), (1, 53), (16, 53)])
    step_flight(v, 7, 9, 30, 5, 7, 'observation main stairs')
    # Upstairs weather cabin with cut corners; the space below remains an open support frame.
    def cabin_inside(x, z):
        return 4 <= x <= 13 and 42 <= z <= 51 and min(x - 4, 13 - x) + min(z - 42, 51 - z) >= 2
    for x in range(4, 14):
        for z in range(42, 52):
            if not cabin_inside(x, z):
                continue
            v.put(x, 12, z, LIGHT)
            edge = any(not cabin_inside(x + dx, z + dz) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if edge:
                v.box(x, 13, z, x, 17, z, PALE)
            v.put(x, 18, z, STONE)
            v.put(x, 19, z, slab('stone_brick'))
    # Clear the corners' interior trim; walls are opaque except deliberate vertical windows.
    for x in (6, 11):
        v.box(x, 14, 42, x, 16, 42, GLASS)
        v.box(x, 14, 51, x, 16, 51, GLASS)
    for z in (44, 48):
        for x in (4, 13):
            v.box(x, 14, z, x, 16, z, GLASS)
    for x in (7, 10):
        v.box(x, 13, 42, x, 16, 42, GLASS)
    for x in (8, 9):
        for yy, half in ((13, 'lower'), (14, 'upper')):
            v.put(x, yy, 42, f'spruce_door[facing=north,half={half},hinge={"left" if x == 8 else "right"},open=false,powered=false]')
        v.box(x, 15, 42, x, 16, 42, GLASS)
    v.box(6, 17, 42, 11, 17, 42, BLUE)
    for x, z in ((5, 43), (12, 43), (5, 50), (12, 50)):
        v.box(x, 13, z, x, 17, z, TRIM)
    # Independent lamp bases surround the cabin, leaving columns uninterrupted.
    for x, z in ((3, 40), (13, 40), (3, 51)):
        v.put(x, 13, z, TRIM)
        v.standing_lamp(x, 14, z)
    # A distinct two-step gallery entrance avoids the observation tower's corbels.
    deck(v, (17, 33, 22, 42), 5)
    step_flight(v, 18, 20, 41, 5, 2, 'gallery lower approach')
    # Open the gallery front only at its designed three-wide entrance.
    v.box(18, 8, 44, 20, 10, 44, 'air')
    v.path((18, 35, 20, 40), 5, 'gallery exterior approach')
    v.path((18, 43, 20, 47), 7, 'gallery entry and landing')
    # Tilted concave reflector. n is the outward/upward normal; the center is recessed.
    center = np.array([9., 25.5, 47.])
    n = np.array([.6, .55, -.58]); n /= np.linalg.norm(n)
    horizontal = np.array([-n[2], 0., n[0]]); horizontal /= np.linalg.norm(horizontal)
    vertical = np.cross(horizontal, n)
    for x in range(2, 17):
        for y in range(18, 32):
            for z in range(39, 55):
                q = np.array([x, y, z], float) - center
                u, t, depth = float(q @ horizontal), float(q @ vertical), float(q @ n)
                r = math.hypot(u, t)
                surface = -2.3 + 2.3 * (r / 6.25) ** 2
                if r <= 6.55 and abs(depth - surface) <= .62:
                    mat = WHITE if r < 5.35 else 'polished_diorite'
                    v.put(x, y, z, mat)
    # Azimuth pedestal and A supports visibly continue into the rear of the reflector.
    v.box(7, 19, 47, 11, 20, 50, TRIM)
    v.box(8, 21, 48, 10, 22, 50, STONE)
    for x in (6, 12):
        line(v, (x, 20, 49), (x, 25, 51), TRIM)
    line(v, (10, 21, 45), (11, 27, 45), DARK)
    line(v, (11, 27, 45), (12, 28, 45), DARK)
    v.put(12, 28, 45, TRIM)
    # Slim weather mast stays beside the dish rather than piercing it.
    v.box(2, 14, 48, 2, 23, 48, 'iron_bars')
    v.put(2, 24, 48, 'lightning_rod[facing=up,powered=false,waterlogged=false]')
    v.path((7, 38, 9, 41), 12, 'observation upper landing')
    v.path((7, 43, 9, 49), 12, 'weather room circulation')
    v.reserve('气象记录设备位', [10, 13, 45, 11, 15, 48])
    v.reserve('观测平台设备位', [2, 13, 43, 3, 15, 46])
    v.zone('上层气象舱与倾斜凹面天线', [1, 30, 16, 54])


def create(jar):
    v = Model(W, D, jar, 'station', '地平线野外科考站 · 主图还原第二版')
    foundations(v)
    aviation(v)
    research(v)
    hangar(v)
    glazed_links(v)
    observation(v)
    v.path((14, 31, 35, 32), 5, 'public cross frontage')
    v.path((53, 27, 71, 28), 5, 'east public frontage')
    for x, y, z in v.supports:
        assert v.get(x, y, z) != 'air', ('lost lamp support', x, y, z)
    assert not np.any(v.a[6:, 4:29, 25:50]), 'H airspace'
    v.levels = [5, 7, 12]
    v.entry = [39, 7, 36]
    return v.finish()


def platform(v, jar):
    p = Model(39, 34, jar, 'cargo_platform', '地平线野外科考站 · 同平台编辑件')
    p.a = v.a[:, :34, 18:57].copy()
    p.names, p.ids = list(v.names), dict(v.ids)
    p.levels, p.entry = [5], [19, 5, 32]
    p.zone('25×25 共用H面', [7, 4, 31, 28])
    for r in v.reserves[:3]:
        b = list(r['box'])
        b[0] -= 18
        b[3] -= 18
        p.reserve(r['label'], b)
    return p.finish()


def describe(v):
    return {'file': v.name + '.nbt', 'name': v.title, 'size': [v.w, v.h, v.d],
            'solid_blocks': int(np.count_nonzero(v.a)), 'levels': v.levels, 'entry': v.entry,
            'zones': v.zones, 'reserves': v.reserves, 'routes': v.routes}


def main():
    p = argparse.ArgumentParser()
    p.add_argument('jar', type=Path)
    p.add_argument('output', type=Path)
    p.add_argument('work', type=Path)
    p.add_argument('--preview', type=Path)
    p.add_argument('--export', action='store_true')
    a = p.parse_args()
    v = create(a.jar)
    pad = platform(v, a.jar)
    rows = [describe(v), describe(pad)]
    rows[0]['pad_origin'] = [18, 0, 0]
    if a.preview:
        from render import Textures, view
        a.preview.parent.mkdir(parents=True, exist_ok=True)
        view(v.a[:v.h], [state(s) for s in v.names], Textures(a.jar), a.preview,
             '地平线野外科考站 · 导出前模型对应')
    if a.export:
        rows = [v.save(a.output), pad.save(a.output)]
        rows[0]['pad_origin'] = [18, 0, 0]
        a.work.mkdir(parents=True, exist_ok=True)
        (a.work / 'report.json').write_text(json.dumps(rows, ensure_ascii=False, indent=2), encoding='utf-8')
    print(json.dumps([{'file': r['file'], 'size': r['size'], 'blocks': r['solid_blocks']} for r in rows], ensure_ascii=False))


if __name__ == '__main__':
    main()
