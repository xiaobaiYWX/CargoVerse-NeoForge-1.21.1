"""HRI phase station: bent glazed cloister, three octagons, open ring court.

All plan masks precede construction. Shared apertures derive from overlapping
circulation masks, so a later pod wall cannot silently seal a connecting gallery.
"""
import argparse
import json
import math
from collections import deque
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw
from blocks import V, slab, stair, state

W, D, F = 65, 80, 5
STONE = 'stone_bricks'
TRIM = 'polished_andesite'
DARK = 'deepslate_bricks'
RIB = 'polished_deepslate'
WHITE = 'smooth_quartz'
PALE = 'quartz_bricks'
GLASS = 'light_blue_stained_glass'
BLUE = 'blue_concrete'
COPPER = 'waxed_oxidized_cut_copper'
AIR = 'air'
NEIGHBOURS = ((1, 0), (-1, 0), (0, 1), (0, -1))


def rect(x1, z1, x2, z2):
    return {(x, z) for x in range(x1, x2 + 1) for z in range(z1, z2 + 1)}


def octagon(cx, cz, r, cut):
    return {(x, z) for x in range(cx-r, cx+r+1) for z in range(cz-r, cz+r+1)
            if abs(x-cx)+abs(z-cz) <= 2*r-cut}


def polygon(vertices):
    im = Image.new('1', (W, D))
    ImageDraw.Draw(im).polygon(vertices, fill=1)
    return {(int(x), int(z)) for z, x in np.argwhere(np.asarray(im))}


def tube(a, b, radius=3):
    ax, az = a; bx, bz = b
    dx, dz = bx-ax, bz-az
    points = set()
    for x in range(max(0, min(ax, bx)-4), min(W, max(ax, bx)+5)):
        for z in range(max(0, min(az, bz)-4), min(D, max(az, bz)+5)):
            t = max(0, min(1, ((x-ax)*dx+(z-az)*dz)/(dx*dx+dz*dz)))
            if (x-ax-t*dx)**2+(z-az-t*dz)**2 <= radius*radius:
                points.add((x, z))
    return points


def border(mask):
    return {p for p in mask if any((p[0]+dx, p[1]+dz) not in mask for dx, dz in NEIGHBOURS)}


def dilate(mask, n=1):
    return {(x+dx, z+dz) for x, z in mask for dx in range(-n, n+1) for dz in range(-n, n+1)
            if 0 <= x+dx < W and 0 <= z+dz < D}


def erode(mask):
    return mask-border(mask)


class Model(V):
    def __init__(self, *args):
        super().__init__(*args)
        self.lamps = []

    def fill(self, mask, y1, y2, material):
        for x, z in mask:
            self.box(x, y1, z, x, y2, z, material)

    def detail(self, x, y, z, material):
        assert self.get(x, y, z) == AIR, ('decoration intersects structure', x, y, z, self.get(x,y,z))
        self.put(x, y, z, material)

    def light(self, x, y, z):
        self.lamps.append((x, y, z))

    def complete_lights(self):
        for x, y, z in self.lamps:
            assert self.get(x, y-1, z) != AIR, ('unsupported lamp', x,y,z)
            self.detail(x, y, z, 'lantern[hanging=false,waterlogged=false]')


def plans():
    pods = [('西侧异常隔离舱', 11, 51, 9, 5, 14),
            ('东侧样本分析舱', 53, 51, 9, 5, 14),
            ('后侧相位观测舱', 32, 68, 10, 6, 17)]
    pod_masks = [octagon(cx,cz,r,cut) for _,cx,cz,r,cut,_ in pods]
    foyer = rect(25,35,38,42)
    links = [tube((27,39),(17,46)), tube((37,39),(47,46)),
             tube((18,57),(26,62)), tube((46,57),(38,62))]
    enclosed = set.union(foyer, *pod_masks, *links)
    court = polygon([(24,40),(40,40),(45,49),(42,61),(38,65),(26,65),(22,61),(19,49)])
    radiator = [polygon([(1,64),(6,62),(17,65),(17,72),(12,75),(1,72)]),
                polygon([(63,64),(58,62),(47,65),(47,72),(52,75),(63,72)])]
    access = rect(8,59,13,66) | rect(51,59,56,66)
    main = dilate(enclosed | court) | set.union(*radiator) | access
    return pods, pod_masks, foyer, links, enclosed, court, radiator, main


def foundation(v, main, enclosed, court):
    # Shallow edge walls and a beam underside follow the irregular footprint.
    e = border(main)
    v.fill(main,3,4,STONE)
    v.fill(main,F,F,'smooth_stone')
    v.fill(e,1,F,STONE)
    v.fill(e,F,F,TRIM)
    for x,z in main:
        if x%6==2 or z%6==2: v.put(x,2,z,RIB)
        if (x+z)%5==0 and (x,z) in court: v.put(x,F,z,TRIM)
    for x,z in e:
        if (x+2*z)%11==0:
            v.box(x,0,z,x,4,z,RIB)
    # Pod foundations have full plinths, avoiding hanging structural columns.
    for cx,cz,r,cut in ((11,51,10,5),(53,51,10,5),(32,68,11,6)):
        m=octagon(cx,cz,r,cut)
        v.fill(m,1,3,STONE)
        v.fill(border(m),4,4,TRIM)


def pod(v, spec, mask, other_masks):
    label,cx,cz,r,cut,top = spec
    joining_core = set.union(*(erode(m) for m in other_masks))
    edge = border(mask)
    visible = edge-joining_core
    v.fill(mask,F,F,'smooth_stone')
    v.fill(visible,F+1,top,PALE)
    v.fill(visible,F+1,F+1,STONE)
    v.fill(visible,F+2,F+2,BLUE)
    v.fill(visible,top-1,top-1,WHITE)
    v.fill(visible,top,top,RIB)

    k=r-cut
    vertices=[(cx-r,cz-k),(cx-r,cz+k),(cx+r,cz-k),(cx+r,cz+k),
              (cx-k,cz-r),(cx+k,cz-r),(cx-k,cz+r),(cx+k,cz+r)]
    # Every facade derives from the same local axes, including diagonal faces.
    for x,z in visible:
        dx,dz=abs(x-cx),abs(z-cz)
        cardinal=max(dx,dz)==r
        across=min(dx,dz)
        is_window = across <= k-2 if cardinal else (x,z) not in vertices
        if is_window:
            v.box(x,F+3,z,x,top-2,z,GLASS)
    for x,z in vertices:
        if (x,z) in joining_core: continue
        v.box(x,F,z,x,top,z,DARK)
        v.put(x,F+1,z,TRIM)
        v.put(x,top,z,TRIM)
        # Small outward foot and separate low lamp plinth.
        ox=0 if abs(x-cx)<r else (1 if x>cx else -1)
        oz=0 if abs(z-cz)<r else (1 if z>cz else -1)
        px,pz=x+ox,z+oz
        if 0<=px<W and 0<=pz<D:
            v.box(px,1,pz,px,F+1,pz,STONE)
            v.put(px,F+2,pz,slab('stone_brick'))
    # Continuous opaque roof first, then backed half-height cornice courses.
    roof0=octagon(cx,cz,r+1,cut)
    v.fill(roof0,top+1,top+1,WHITE)
    v.fill(octagon(cx,cz,r,cut),top+2,top+2,'smooth_stone')
    v.fill(border(octagon(cx,cz,r,cut)),top+2,top+2,WHITE)
    v.fill(border(roof0),top+2,top+2,slab('smooth_quartz'))
    for rr,yy in ((r-2,top+3),(r-5,top+4),(1,top+5)):
        m=octagon(cx,cz,rr,round(rr*0.55))
        v.fill(m,yy,yy,'smooth_stone')
        v.fill(border(m),yy,yy,WHITE)
        # The outward exposed terrace remains full, sealed roof.
        rim=border(octagon(cx,cz,rr+1,round((rr+1)*0.55)))
        for x,z in rim:
            if v.get(x,yy-1,z)!=AIR and v.get(x,yy,z)==AIR:
                v.put(x,yy,z,slab('smooth_quartz'))
    v.put(cx,top+6,cz,RIB)
    v.put(cx,top+7,cz,'polished_deepslate_wall[east=none,north=none,south=none,west=none,up=true,waterlogged=false]')
    v.light(cx,top+8,cz)
    for x,z in ((cx-r,cz),(cx+r,cz),(cx,cz-r),(cx,cz+r)):
        v.light(x,top+3,z)
    # Rectangular reserves stay inside the octagonal room and outside circulation.
    v.reserve(label+'设备预留',[cx-4,F+1,cz-3,cx+4,F+5,cz+3])
    v.zone(label,[cx-r-1,cz-r-1,cx+r+1,cz+r+1])


def gallery(v, mask, rest):
    edge=border(mask)-set.union(*(erode(m) for m in rest))
    v.fill(mask,F,F,'smooth_stone')
    v.fill(edge,F+1,F+1,WHITE)
    v.fill(edge,F+2,F+2,BLUE)
    v.fill(edge,F+3,F+5,GLASS)
    v.fill(edge,F+6,F+6,WHITE)
    # The continuous glazed top is bounded by a full quartz perimeter.
    v.fill(mask,F+7,F+7,GLASS)
    v.fill(border(mask),F+7,F+7,WHITE)
    # Structural stations on both walls, never iron-bar window grids.
    for x,z in edge:
        if (x+z)%7 == 0:
            v.box(x,F+1,z,x,F+6,z,WHITE)


def foyer(v, mask, links):
    visible=border(mask)-set.union(*(erode(m) for m in links))
    v.fill(mask,F,F,'smooth_stone')
    v.fill(visible,F+1,F+7,PALE)
    v.fill(visible,F+1,F+1,STONE)
    # Facade pair axes are x=31.5, including actual paired doors.
    for a,b in ((26,28),(35,37)):
        v.box(a,F+2,35,b,F+5,35,GLASS)
        v.box(a,F+1,35,b,F+1,35,BLUE)
    v.box(30,F+1,35,33,F+4,35,WHITE)
    for x in (31,32):
        for i,half in enumerate(('lower','upper')):
            v.put(x,F+1+i,35,f'birch_door[facing=north,half={half},hinge={"left" if x==31 else "right"},open=false,powered=false]')
        v.put(x,F+3,35,GLASS)
    v.box(30,F+4,35,33,F+4,35,BLUE)
    for x in (25,29,34,38):
        v.box(x,F+1,35,x,F+6,35,DARK)
        v.put(x,F+1,35,TRIM)
    # Back opens onto the court, without carving any side-wing support.
    v.box(29,F+1,42,35,F+4,42,AIR)
    v.box(29,F+5,42,35,F+5,42,WHITE)
    v.box(24,F+7,34,39,F+7,43,WHITE)
    v.box(26,F+8,36,37,F+8,41,'smooth_stone')
    for x in (24,39): v.box(x,F+8,34,x,F+8,43,slab('smooth_quartz'))
    for z in (34,43): v.box(24,F+8,z,39,F+8,z,slab('smooth_quartz'))
    # Short supported canopy and independent lamp pedestals beside the stair.
    v.box(29,F+6,33,34,F+6,35,WHITE)
    for x in (29,34):
        v.box(x,3,33,x,F,33,STONE)
        v.box(x,F+1,33,x,F+5,33,WHITE)
    for x in (27,36):
        v.box(x,1,34,x,F+1,34,STONE)
        v.light(x,F+2,34)
    v.path((30,36,33,41),F,'foyer to phase court')
    v.reserve('唯一主信息柜与研究登记',[26,F+1,37,28,F+3,40])
    v.reserve('仓库查询与服务终端',[35,F+1,37,37,F+3,40])
    v.zone('折线前厅与环廊入口',[23,33,40,43])


def phase_ring(v):
    cx,cy,cz=32,19,50
    # The complete circle is two blocks thick in radius and three in depth.
    for x in range(cx-10,cx+11):
        for y in range(cy-10,cy+11):
            distance=math.hypot(x-cx,y-cy)
            if 8.1<=distance<=10.4:
                v.box(x,y,cz-1,x,y,cz+1,DARK)
                if distance<9.0:
                    v.put(x,y,cz-1,BLUE)
                    v.put(x,y,cz+1,BLUE)
    # Stepped buttresses hold the lower quadrants and keep the bottom arc visible.
    for cxp in (23,41):
        v.box(cxp-2,F,47,cxp+2,F+1,53,TRIM)
        v.box(cxp-1,F+2,48,cxp+1,10,52,DARK)
        v.box(cxp,11,49,cxp,17,51,RIB)
        v.box(cxp-1,11,49,cxp+1,13,51,DARK)
    # Clamps explicitly attach to solid ring cells; they do not float in the opening.
    for x,y in ((22,19),(42,19),(32,9),(32,29)):
        for xx in range(x-1,x+2):
            for yy in range(max(0,y-1),min(32,y+2)):
                if v.get(xx,yy,49)!=AIR:
                    v.put(xx,yy,48,COPPER)
                    v.put(xx,yy,52,COPPER)
                    v.put(xx,yy,49,COPPER)
                    v.put(xx,yy,51,COPPER)
    # Two outward braces per pier, clear of all enclosure masks.
    for x in (23,41):
        for z in (47,53): v.box(x,F+2,z,x,9,z,STONE)
    v.reserve('相位环中心净空',[28,14,48,36,23,52])
    v.reserve('露天庭院前部维护作业区',[27,F+1,44,37,F+3,46])
    v.path((29,43,35,47),F,'court entrance walk')
    v.zone('闭合稳相环与露天庭院',[21,43,43,57])


def radiator(v, mirror=False):
    def at(x,z): return (64-x,z) if mirror else (x,z)
    nodes=[(3,67,15),(8,69,17),(13,71,19)]
    for x,z,h in nodes:
        x,z=at(x,z)
        v.box(x-1,F,z-1,x+1,F+1,z+1,TRIM)
        v.box(x,F+2,z,x,h,z,DARK)
        v.put(x,h,z,RIB)
    for (ax,az,ay),(bx,bz,by) in zip(nodes[:-1],nodes[1:]):
        for x in range(ax,bx+1):
            t=(x-ax)/(bx-ax); z=round(az+t*(bz-az)); y=round(ay+t*(by-ay))
            xx,zz=at(x,z)
            v.box(xx,y-1,zz,xx,y,zz,COPPER)
    # Flat two-block fins hang from each supported crossbeam. They are not walls.
    for x,z,y in ((5,68,16),(10,70,18)):
        xx,zz=at(x,z)
        v.box(xx,y-5,zz,xx,y-2,zz,RIB)
    for x,z in ((5,65),(12,73)):
        xx,zz=at(x,z)
        v.put(xx,F+1,zz,TRIM); v.light(xx,F+2,zz)
    v.zone('东侧散热构架' if mirror else '西侧散热构架', [47,62,63,75] if mirror else [1,62,17,75])


def aviation(v):
    deck=octagon(32,15,14,3)
    bands=rect(14,6,17,24)|rect(47,6,50,24)
    bridge=rect(28,29,35,34)
    whole=deck|bands|bridge
    v.fill(whole,1,2,STONE)
    v.fill(whole,3,3,'smooth_stone')
    v.fill(border(whole),0,2,STONE)
    v.fill(border(deck),3,3,TRIM)
    # Actual 25x25 unobstructed rectangle; paint is flush, including white H.
    v.box(20,3,3,44,3,27,'smooth_stone')
    for x in (20,44): v.box(x,3,3,x,3,27,BLUE)
    for z in (3,27): v.box(20,3,z,44,3,z,BLUE)
    for x,z in ((20,3),(44,3),(20,27),(44,27)):
        v.put(x,3,z,WHITE)
    for x in (27,36): v.box(x,3,9,x+1,3,21,'white_concrete')
    v.box(29,3,14,35,3,16,'white_concrete')
    # Small perimeter buttresses and lights stand outside the operational rectangle.
    for x,z in ((19,5),(45,5),(19,25),(45,25),(25,1),(39,1),(25,29),(39,29)):
        v.box(x,0,z,x,3,z,DARK)
        v.put(x,4,z,'sea_lantern')
    for x in (14,50):
        v.box(x,4,7,x,4,23,'iron_bars')
    for x in (15,49):
        for z in (8,15,22):
            v.put(x,4,z,TRIM);v.light(x,5,z)
    # Platform equipment footprints stay empty between the outer lights.
    v.reserve('装载设备带',[16,4,9,18,7,21])
    v.reserve('卸载设备带',[46,4,9,48,7,21])
    v.reserve('共用 H 作业面及二十格净空',[20,4,3,44,23,27])
    for x in (28,35):
        v.box(x,4,30,x,4,32,'iron_bars')
    # Stair floor heights 4 then 5 lead to the research deck; each has full backing.
    for z,y in ((33,4),(34,5)):
        v.box(30,1,z,33,y-1,z,STONE)
        v.box(30,y,z,33,y,z,stair('stone_brick','south'))
        for x in (28,35):
            v.box(x,1,z,x,y,z,STONE)
            v.put(x,y+1,z,'iron_bars')
    # Ground approach before the H surface; the top stair is outside the H.
    for z,y in ((0,1),(1,2),(2,3)):
        v.box(30,0,z,34,y-1,z,STONE)
        v.box(30,y,z,34,y,z,stair('stone_brick','south'))
    v.path((29,29,34,32),3,'bridge approach')
    v.path((30,33,33,33),4,'lower foyer stair')
    v.path((30,34,33,34),5,'upper foyer stair')
    v.path((18,6,19,24),3,'H west bypass')
    v.path((45,6,46,24),3,'H east bypass')
    v.zone('25×25 共用 H 平台、设备带与短桥',[14,0,50,34])


def courtyard_details(v, enclosed, court, main):
    # Exposed perimeter handrails are independent of glazed building walls.
    for x,z in border(main):
        if (x,z) not in dilate(enclosed) and z>=59 and v.get(x,F+1,z)==AIR:
            v.put(x,F+1,z,'iron_bars')
    for x,z in ((24,44),(40,44),(24,57),(40,57)):
        if v.get(x,F+1,z)==AIR:
            v.put(x,F+1,z,TRIM); v.light(x,F+2,z)
    # Rear observation door uses a precise two-leaf opening on its cardinal front face.
    for x in (31,32):
        for i,half in enumerate(('lower','upper')):
            v.put(x,F+1+i,58,f'birch_door[facing=north,half={half},hinge={"left" if x==31 else "right"},open=false,powered=false]')
        v.put(x,F+3,58,GLASS)


def connected_rooms(v):
    """One author-time check of real room connectivity; doors count as openable."""
    def walkable(x,z):
        if not (0<=x<W and 0<=z<D) or v.get(x,F,z)==AIR: return False
        return all(v.get(x,y,z)==AIR or '_door[' in v.get(x,y,z) for y in (F+1,F+2))
    start=(31,38); targets={(11,51),(53,51),(32,68),(32,45)}
    visited={start}; q=deque([start])
    while q:
        x,z=q.popleft()
        for dx,dz in NEIGHBOURS:
            p=x+dx,z+dz
            if p not in visited and walkable(*p): visited.add(p);q.append(p)
    assert targets<=visited, ('unreachable authored room',targets-visited)
    # Verify just the façade symmetry expected by the design, ignoring door hinges.
    for x in range(25,39):
        for y in range(F+1,F+7):
            assert v.get(x,y,35).split('[')[0]==v.get(63-x,y,35).split('[')[0],('foyer local symmetry',x,y)
    assert not np.any(v.a[4:,3:28,20:45]), 'H operational airspace'
    # This square lies strictly within the circular aperture and is clear in all ring slices.
    assert not np.any(v.a[14:24,48:53,28:37]),'phase aperture blocked'


def create(jar):
    v=Model(W,D,jar,'station','虚空相位研究站 · 折线环廊三叶庭院重做')
    specs,pods,foyer_mask,links,enclosed,court,radiators,main=plans()
    foundation(v,main,enclosed,court)
    for i,(spec,mask) in enumerate(zip(specs,pods)):
        pod(v,spec,mask,links+[foyer_mask]+[p for j,p in enumerate(pods) if i!=j])
    for i,mask in enumerate(links):
        gallery(v,mask,pods+[foyer_mask]+[m for j,m in enumerate(links) if i!=j])
    foyer(v,foyer_mask,links)
    phase_ring(v)
    radiator(v);radiator(v,True)
    aviation(v)
    courtyard_details(v,enclosed,court,main)
    v.complete_lights()
    connected_rooms(v)
    v.levels=[3,5,14]
    v.entry=[31,5,34]
    return v.finish()


def platform(v,jar):
    p=Model(37,33,jar,'cargo_platform','虚空相位研究站 · 同平台编辑组件')
    p.a=v.a[:,:33,14:51].copy()
    p.names,p.ids=list(v.names),dict(v.ids)
    p.levels=[3];p.entry=[17,3,32]
    p.zone('共用平台与短桥前段',[0,0,36,32])
    for row in v.reserves:
        b=row['box']
        if b[0]>=14 and b[3]<=50 and b[5]<=32:
            p.reserve(row['label'],[b[0]-14,b[1],b[2],b[3]-14,b[4],b[5]])
    return p.finish()


def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('jar',type=Path);parser.add_argument('output',type=Path);parser.add_argument('work',type=Path)
    parser.add_argument('--preview',type=Path);parser.add_argument('--export',action='store_true')
    args=parser.parse_args();station=create(args.jar);pad=platform(station,args.jar)
    if args.preview:
        from render import Textures,view
        args.preview.parent.mkdir(parents=True,exist_ok=True)
        view(station.a[:station.h],[state(s) for s in station.names],Textures(args.jar),args.preview,'HRI 虚空相位研究站 · 构建中')
    if args.export:
        rows=[station.save(args.output),pad.save(args.output)];rows[0]['pad_origin']=[14,0,0]
        args.work.mkdir(parents=True,exist_ok=True)
        (args.work/'report-v2.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':m.name+'.nbt','size':[m.w,m.h,m.d],'solid_blocks':int(np.count_nonzero(m.a))} for m in (station,pad)]))


if __name__=='__main__': main()
