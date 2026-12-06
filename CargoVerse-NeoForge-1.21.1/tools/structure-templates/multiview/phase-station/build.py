"""Image-led integrated reconstruction of the HRI Void Phase Research Station."""
import argparse
import json
import math
from pathlib import Path
import numpy as np
from blocks import V, slab, stair, state

W, D, F = 73, 69, 5
DARK = 'deepslate_bricks'
EDGE = 'polished_deepslate'
PALE = 'quartz_bricks'
LIGHT = 'light_gray_terracotta'
STONE = 'polished_andesite'
GLASS = 'light_blue_stained_glass'
BLUE = 'blue_terracotta'
BLUE2 = 'cyan_terracotta'
COPPER = 'oxidized_cut_copper'
ROOF = 'calcite'


class Model(V):
    def detail(self, x, y, z, material):
        assert self.get(x, y, z) == 'air', ('detail collision', x, y, z, self.get(x, y, z))
        self.put(x, y, z, material)

    def standing_lamp(self, x, y, z):
        assert self.get(x, y - 1, z) != 'air', ('lamp lacks base', x, y, z)
        self.detail(x, y, z, 'soul_lantern[hanging=false,waterlogged=false]')

    def pendant(self, x, y, z, anchor):
        assert self.get(x, anchor, z) != 'air', ('lamp lacks anchor', x, anchor, z)
        for yy in range(y + 1, anchor):
            self.detail(x, yy, z, 'chain[axis=y,waterlogged=false]')
        self.detail(x, y, z, 'soul_lantern[hanging=true,waterlogged=false]')


def outline(v, r, y, material, gap=lambda x, z: False):
    x1, z1, x2, z2 = r
    for x in range(x1, x2 + 1):
        for z in range(z1, z2 + 1):
            if (x in (x1, x2) or z in (z1, z2)) and not gap(x, z):
                v.put(x, y, z, material)


def terrain(v):
    # A compact irregular plinth, only one block beyond the occupied station edges.
    for y in range(F + 1):
        for z in range(D):
            inset = 2 if z in (0, D - 1) else 1 if z in (1, D - 2) else 0
            for x in range(inset, W - inset):
                v.put(x, y, z, 'end_stone' if y < F - 1 else 'stone')
    outline(v, (1, 1, W - 2, D - 2), F, 'smooth_stone')


def aviation(v):
    x1, z1, x2, z2 = 24, 1, 48, 25
    v.box(x1, F, z1, x2, F, z2, 'gray_concrete')
    outline(v, (x1 - 1, z1 - 1, x2 + 1, z2 + 1), F, 'smooth_stone')
    outline(v, (x1, z1, x2, z2), F, BLUE)
    v.box(x1 + 2, F, z1 + 2, x2 - 2, F, z2 - 2, 'gray_concrete')
    for x in (30, 41):
        v.box(x, F, 7, x + 1, F, 20, 'white_concrete')
    v.box(32, F, 12, 40, F, 15, 'white_concrete')
    for x, z in ((23, 0), (49, 0), (23, 26), (49, 26)):
        v.box(x, F + 1, z, x, F + 2, z, EDGE)
        v.standing_lamp(x, F + 3, z)
    for x1b, x2b, label in ((19, 21, '西侧平台设备带'), (51, 53, '东侧平台设备带')):
        v.box(x1b, F, 6, x2b, F, 21, STONE)
        for z in range(7, 21, 4):
            v.put(x1b + 1, F + 1, z, BLUE2)
        v.reserve(label, [x1b, F + 1, 7, x2b, F + 4, 20])
    v.box(33, F, 26, 39, F, 32, 'smooth_stone')
    v.path((33, 26, 37, 28), F, 'platform to research lobby approach')
    v.path((18, 27, 30, 27), F, 'platform west rear bypass')
    v.path((39, 27, 54, 27), F, 'platform east rear bypass')
    v.reserve('23×23 共用 H 作业面与净空', [25, F + 1, 2, 47, 31, 24])
    v.zone('共用 H 收发平台', [18, 0, 54, 29])
    assert not np.any(v.a[F + 1:, 2:25, 25:48]), 'H airspace obstruction'


def front_gallery(v):
    # Shallow public/research wing; the rear wall opens toward the phase court.
    v.box(11, F, 29, 61, F, 42, 'smooth_stone')
    v.box(12, F + 1, 29, 60, 13, 41, PALE)
    v.box(13, F + 1, 30, 59, 13, 40, 'air')
    # Regular six-block structural rhythm on both faces.
    posts = [12, 18, 24, 30, 36, 42, 48, 54, 60]
    for x in posts:
        for z in (29, 41):
            v.box(x, F + 1, z, x, 13, z, DARK)
            v.put(x, F + 1, z, EDGE)
    for a, b in zip(posts[:-1], posts[1:]):
        if (a, b) == (30, 36):
            continue
        v.box(a + 1, F + 4, 29, b - 1, F + 7, 29, GLASS)
        v.box(a + 1, F + 3, 29, b - 1, F + 3, 29, BLUE)
        v.box(a + 1, F + 8, 29, b - 1, F + 8, 29, STONE)
    # Locally symmetric double door, transom, and fully supported canopy.
    for x in (34, 35):
        for n, half in enumerate(('lower', 'upper')):
            v.put(x, F + 1 + n, 29, f'dark_oak_door[facing=north,half={half},hinge={"left" if x == 34 else "right"},open=false,powered=false]')
        v.put(x, F + 3, 29, GLASS)
    v.box(32, F + 4, 29, 37, F + 4, 29, BLUE)
    v.box(31, F + 5, 27, 38, F + 5, 29, 'smooth_quartz')
    for x in (31, 38):
        v.box(x, F + 1, 27, x, F + 4, 27, DARK)
        v.put(x, F + 1, 27, EDGE)
        v.pendant(x, F + 3, 28, F + 5)
    # Rear openings: two side links and one broad court opening.
    v.box(16, F + 1, 41, 20, F + 5, 41, 'air')
    v.box(52, F + 1, 41, 56, F + 5, 41, 'air')
    v.box(31, F + 1, 41, 41, F + 6, 41, 'air')
    v.box(11, 14, 29, 61, 14, 42, LIGHT)
    # Two repeated skylights break up the shallow roof without changing its structure.
    v.box(14, 14, 34, 27, 14, 36, GLASS)
    v.box(45, 14, 34, 58, 14, 36, GLASS)
    outline(v, (10, 28, 62, 43), 14, DARK)
    outline(v, (11, 29, 61, 42), 15, slab('polished_deepslate'), lambda x, z: not (x in (11, 61) or z in (29, 42)))
    v.box(12, 15, 29, 60, 15, 29, BLUE)
    v.path((33, 30, 36, 40), F, 'public lobby main aisle')
    v.path((16, 34, 56, 38), F, 'front gallery cross aisle')
    v.reserve('唯一主信息柜与研究登记终端', [25, F + 1, 32, 30, F + 4, 36])
    v.zone('营业前厅与环廊前翼', [10, 27, 62, 43])


def oct_inside(x, z, cx, cz, r):
    dx, dz = abs(x - cx), abs(z - cz)
    return max(dx, dz) <= r and dx + dz <= r + r // 2


def oct_shell(v, cx, cz, r, wall_top, crown, label, door_side):
    pts = [(x, z) for x in range(cx-r, cx+r+1) for z in range(cz-r, cz+r+1) if oct_inside(x,z,cx,cz,r)]
    for x, z in pts:
        v.put(x, F, z, 'smooth_stone')
    edge = [(x,z) for x,z in pts if any(not oct_inside(x+dx,z+dz,cx,cz,r) for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)))]
    for y in range(F + 1, wall_top + 1):
        for x, z in edge:
            v.put(x, y, z, PALE)
    # Countable posts at cardinal and diagonal transition points.
    q = r // 2
    posts = [(cx-r,cz-q),(cx-r,cz+q),(cx+r,cz-q),(cx+r,cz+q),
             (cx-q,cz-r),(cx+q,cz-r),(cx-q,cz+r),(cx+q,cz+r)]
    for x,z in posts:
        v.box(x, F + 1, z, x, wall_top + 1, z, DARK)
        v.put(x, F + 1, z, EDGE)
    # Continuous glass bands between the structural corner posts.
    for x,z in edge:
        if v.get(x,F+2,z) == PALE and ((x+z) % 3 != 0):
            v.box(x, F + 3, z, x, F + 6, z, GLASS)
            v.put(x, F + 2, z, BLUE)
            v.put(x, F + 7, z, STONE)
    # Door faces the central court; its opening is symmetric around a local axis.
    if door_side == 'east':
        k = cx + r
        for z in (cz-1, cz):
            v.box(k, F + 1, z, k, F + 4, z, 'air')
            for n,half in enumerate(('lower','upper')): v.put(k,F+1+n,z,f'dark_oak_door[facing=east,half={half},hinge={"left" if z==cz-1 else "right"},open=false,powered=false]')
            v.put(k,F+3,z,GLASS)
    elif door_side == 'west':
        k = cx - r
        for z in (cz-1, cz):
            v.box(k, F + 1, z, k, F + 4, z, 'air')
            for n,half in enumerate(('lower','upper')): v.put(k,F+1+n,z,f'dark_oak_door[facing=west,half={half},hinge={"left" if z==cz else "right"},open=false,powered=false]')
            v.put(k,F+3,z,GLASS)
    else:
        k = cz - r
        for x in (cx-1,cx):
            v.box(x,F+1,k,x,F+4,k,'air')
            for n,half in enumerate(('lower','upper')): v.put(x,F+1+n,k,f'dark_oak_door[facing=north,half={half},hinge={"left" if x==cx-1 else "right"},open=false,powered=false]')
            v.put(x,F+3,k,GLASS)
    # Stepped solid crown. Each slab course has a full-block roof below.
    for n in range(crown):
        rr = r - 1 - 2*n
        if rr < 2: break
        y = wall_top + 1 + n
        for x in range(cx-rr,cx+rr+1):
            for z in range(cz-rr,cz+rr+1):
                if oct_inside(x,z,cx,cz,rr): v.put(x,y,z,ROOF)
        for x in range(cx-rr,cx+rr+1):
            for z in range(cz-rr,cz+rr+1):
                if oct_inside(x,z,cx,cz,rr) and any(not oct_inside(x+dx,z+dz,cx,cz,rr) for dx,dz in ((1,0),(-1,0),(0,1),(0,-1))):
                    v.put(x,y+1,z,slab('smooth_quartz'))
    v.put(cx, wall_top + crown + 2, cz, COPPER)
    v.reserve(label + '内部空舱', [cx-r+2,F+1,cz-r+2,cx+r-2,wall_top-1,cz+r-2])


def labs(v):
    oct_shell(v, 13, 51, 10, 14, 4, '西侧异常隔离', 'east')
    oct_shell(v, 59, 51, 10, 14, 4, '东侧样本分析', 'west')
    oct_shell(v, 36, 58, 10, 16, 4, '后侧相位观测', 'north')
    # Short continuous-glass links, fully floored and framed.
    for x1,z1,x2,z2 in ((23,48,29,53),(43,48,49,53),(32,43,40,48)):
        v.box(x1,F,z1,x2,F,z2,'smooth_stone')
        for y in range(F+1,F+5):
            outline(v,(x1,z1,x2,z2),y,GLASS)
        outline(v,(x1,z1,x2,z2),F+1,DARK)
        v.box(x1,F+5,z1,x2,F+5,z2,LIGHT)
        outline(v,(x1,z1,x2,z2),F+6,slab('polished_andesite'))
    v.zone('三叶式实验舱组', [2, 40, 70, 68])


def phase_court(v):
    # Exposed court with a single load-bearing vertical phase ring.
    v.box(27, F, 42, 45, F, 56, 'polished_andesite')
    outline(v,(27,42,45,56),F,BLUE)
    cx, cy = 36, 18
    for z in (45,46):
        for x in range(25,48):
            for y in range(8,29):
                d = math.sqrt((x-cx)**2 + (y-cy)**2)
                if 7.4 <= d <= 9.5:
                    v.put(x,y,z,BLUE if 7.4 <= d < 8.3 else DARK)
    for x1,x2 in ((25,29),(43,47)):
        v.box(x1,F+1,44,x2,9,47,DARK)
        v.box(x1-1,F,43,x2+1,F,48,EDGE)
        v.box(x1,10,45,x2,11,46,COPPER)
    v.box(29,9,45,43,10,46,DARK)
    # Low court lights stay on their own bases and never intersect the ring.
    for x,z in ((28,54),(44,54),(28,43),(44,43)):
        v.box(x,F+1,z,x,F+2,z,EDGE)
        v.standing_lamp(x,F+3,z)
    v.reserve('稳相环中央贯通净空', [29,10,44,43,27,47])
    v.zone('露天中央相位庭院', [25, 41, 47, 57])


def cooling_frames(v):
    # Two open, grounded support arrays beyond the side pods.
    for side in (-1,1):
        xs = [2,5,8] if side < 0 else [70,67,64]
        for i,x in enumerate(xs):
            z = 43 + i*4
            height = 18 - i*2
            v.box(x,F+1,z,x,height,z,DARK)
            v.put(x,F+1,z,EDGE)
            v.put(x,height,z,COPPER)
        for i in range(2):
            x1,x2 = xs[i],xs[i+1]
            z1,z2 = 43+i*4,47+i*4
            steps = max(abs(x2-x1),abs(z2-z1))
            for n in range(steps+1):
                x = round(x1+(x2-x1)*n/steps); z = round(z1+(z2-z1)*n/steps)
                y = round((18-i*2)+(16-i*2-(18-i*2))*n/steps)
                v.put(x,y,z,COPPER)
        # Grounded triangular brace.
        for n in range(7):
            x = xs[0] + (n if side < 0 else -n)
            if 0 <= x < W: v.put(x,F+1+n,43+n//2,DARK)
    v.zone('弧形保障与散热框架', [0, 40, 72, 56])


def create(jar):
    v = Model(W,D,jar,'station','虚空相位研究站 · 一体式重做')
    terrain(v)
    aviation(v)
    front_gallery(v)
    labs(v)
    phase_court(v)
    cooling_frames(v)
    v.levels=[5,14,18]
    v.entry=[35,6,27]
    return v.finish()


def platform(v,jar):
    p=Model(37,30,jar,'cargo_platform','虚空相位研究站 · 同平台编辑组件')
    p.a=v.a[:,:30,18:55].copy()
    p.names,p.ids=list(v.names),dict(v.ids)
    p.levels,p.entry=[5],[17,6,29]
    p.zone('同一座共用 H 收发平台',[0,0,36,29])
    for r in v.reserves:
        b=r['box']
        if b[0]>=18 and b[3]<=54 and b[2]<30:
            p.reserve(r['label'],[b[0]-18,b[1],b[2],b[3]-18,b[4],b[5]])
    return p.finish()


def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('jar',type=Path);parser.add_argument('output',type=Path);parser.add_argument('work',type=Path)
    parser.add_argument('--preview',type=Path);parser.add_argument('--export',action='store_true')
    args=parser.parse_args()
    station=create(args.jar);pad=platform(station,args.jar)
    if args.preview:
        from render import Textures,view
        args.preview.parent.mkdir(parents=True,exist_ok=True)
        view(station.a[:station.h],[state(s) for s in station.names],Textures(args.jar),args.preview,'HRI 虚空相位研究站 · 导出前对应')
    if args.export:
        rows=[station.save(args.output),pad.save(args.output)];rows[0]['pad_origin']=[18,0,0]
        args.work.mkdir(parents=True,exist_ok=True)
        (args.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':m.name+'.nbt','size':[m.w,m.h,m.d],'blocks':int(np.count_nonzero(m.a))} for m in (station,pad)],ensure_ascii=False))


if __name__=='__main__':main()
