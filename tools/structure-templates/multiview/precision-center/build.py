"""One locked reference design: stepped HRI laboratory, three bays and rooftop dish.

Export once. Offline views document the exported design, not a remodeling loop.
"""
import argparse,json
from pathlib import Path
from blocks import *

W,D=61,53
WHITE='smooth_quartz'; PANEL='white_concrete'; FRAME='polished_andesite'
STONE='stone_bricks'; DARK='deepslate_bricks'; GLASS='gray_stained_glass'


def deck(v):
    v.box(0,3,0,60,3,52,STONE)
    v.box(0,4,0,60,4,52,'smooth_stone')
    ring(v,(0,0,60,52),4,FRAME)
    for x in [1,15,30,44,59]:
        v.box(x,2,0,x,2,52,DARK)
        for z in [1,18,35,51]:
            v.box(x-1,0,z-1,x+1,2,z+1,STONE)
            v.box(x-1,0,z-1,x+1,0,z+1,DARK)
    for z in [1,18,35,51]:v.box(0,2,z,60,2,z,DARK)
    rail(v,(0,0,60,52),5,lambda x,z:z==0 and 41<=x<=45)
    for x,z in [(0,0),(15,0),(30,0),(45,0),(60,0),(0,18),(0,35),(0,52),(15,52),(30,52),(45,52),(60,52),(60,18),(60,35)]:
        v.put(x,5,z,STONE);lamp(v,x,6,z)


def glazing(v,axis,k,a,b,lo,hi):
    if axis=='x':
        v.box(k,lo,a,k,hi,b,GLASS)
        v.box(k,lo-1,a,k,lo-1,b,FRAME)
        for z in range(a+2,b,3):v.box(k,lo,z,k,hi,z,'iron_bars')
    else:
        v.box(a,lo,k,b,hi,k,GLASS)
        v.box(a,lo-1,k,b,lo-1,k,FRAME)
        for x in range(a+2,b,3):v.box(x,lo,k,x,hi,k,'iron_bars')


def door_at(v,x,z,floor=6,face='north',axis='z'):
    if axis=='z':v.box(x,floor+1,z,x+1,floor+3,z,'air')
    else:v.box(x,floor+1,z,x,floor+3,z+1,'air')
    for n in range(2):
        xx,zz=(x+n,z) if axis=='z' else (x,z+n)
        for y,half in [(floor+1,'lower'),(floor+2,'upper')]:
            v.put(xx,y,zz,f'dark_oak_door[facing={face},half={half},hinge={"left" if n==0 else "right"},open=false,powered=false]')
        v.put(xx,floor+3,zz,GLASS)


def main_lab(v):
    # Main structural grid: 6-block transverse and longitudinal bays.
    v.box(33,5,17,51,5,48,STONE);v.box(33,6,17,51,6,48,'smooth_stone')
    shell(v,(33,17,51,48),7,17,PANEL)
    for y in [7,12,17]:ring(v,(33,17,51,48),y,WHITE)
    for x in [33,39,45,51]:
        for z in [17,48]:
            v.box(x,6,z,x,17,z,FRAME)
            v.put(x,6,z,STONE);v.put(x,17,z,STONE)
    for z in [17,23,29,35,41,48]:
        for x in [33,51]:
            v.box(x,6,z,x,17,z,FRAME)
            v.put(x,6,z,STONE);v.put(x,17,z,STONE)
        v.box(34,17,z,50,17,z,FRAME)
    for x in [33,51]:
        for a,b in [(19,21),(25,27),(31,33),(37,39),(43,46)]:
            glazing(v,'x',x,a,b,8 if x==33 or a<35 else 10,10)
            glazing(v,'x',x,a,b,14,16)
    for a,b in [(35,37),(41,43),(47,49)]:
        glazing(v,'z',17,a,b,14,16)
        glazing(v,'z',48,a,b,8,10);glazing(v,'z',48,a,b,14,16)
    # Slender exterior floor-band and slab roof cornice.
    ring(v,(32,16,52,49),12,slab('smooth_quartz','top'))
    v.box(32,18,16,52,18,49,'smooth_stone')
    ring(v,(32,16,52,49),18,STONE)
    rail(v,(32,16,52,49),19)
    # Front shallow mezzanine, east gallery and low rear material-room ceilings.
    v.box(34,12,18,50,12,26,'smooth_stone')
    v.box(47,12,27,50,12,47,'smooth_stone')
    v.box(34,12,34,40,12,47,'smooth_stone')
    v.box(41,12,45,46,12,47,'smooth_stone')
    v.box(45,12,34,50,12,47,'smooth_stone')
    v.box(34,13,26,46,13,26,'iron_bars')
    v.box(47,13,27,47,13,44,'iron_bars')
    v.box(40,13,34,40,13,44,'iron_bars')
    v.box(34,13,34,39,13,34,'iron_bars')
    v.box(41,13,45,46,13,45,'iron_bars')
    # Actual optical/silicon rooms below, sharing the central ground corridor.
    v.box(40,7,34,40,11,47,PANEL)
    v.box(45,7,34,45,11,47,PANEL)
    v.box(34,7,34,39,11,34,PANEL)
    v.box(46,7,34,50,11,34,PANEL)
    door_at(v,36,34);door_at(v,47,34)
    v.box(34,7,17,50,11,17,'air')
    door_at(v,41,17,12)
    # Rear side connection to the drone bay via an enclosed short link.
    door_at(v,33,43,6,'west','x')
    v.path((41,18,44,46),6,'ground central corridor')
    v.path((34,42,39,45),6,'optical room to link')
    v.path((36,18,44,24),12,'upper front mezzanine')
    v.path((48,27,50,46),12,'upper east gallery')
    v.zone('营业前厅与电子设备仓',[33,8,51,33])
    v.zone('光学与硅材双室',[34,34,50,47])
    v.reserve('唯一主信息柜',[36,7,13,38,9,15])
    v.reserve('仓库查询终端',[47,7,13,49,9,15])
    v.reserve('电子设备柜空位',[35,7,22,38,10,30])
    v.reserve('电子设备备用空位',[47,7,22,49,10,30])
    v.reserve('光学材料空位',[35,7,37,38,10,40])
    v.reserve('硅材封闭空位',[47,7,37,49,10,44])


def front_wing(v):
    # Three-block chamfer, visible glass corner and thin terrace fascia.
    footprint={(x,z) for x in range(33,52) for z in range(8,18) if x+z>=44}
    boundary={(x,z) for x,z in footprint if any((x+dx,z+dz) not in footprint for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)])}
    for x,z in footprint:
        v.put(x,5,z,STONE);v.put(x,6,z,'smooth_stone');v.put(x,12,z,'smooth_stone')
    for x,z in boundary:
        if z==17:continue
        v.box(x,7,z,x,11,z,WHITE)
        v.put(x,7,z,STONE);v.put(x,12,z,WHITE)
        v.put(x,13,z,'iron_bars')
    # Directly connected to the electronics hall, no internal duplicate entrance.
    v.box(34,7,17,50,11,17,'air')
    glazing(v,'x',33,12,15,8,10)
    glazing(v,'z',8,37,39,8,10)
    for x,z in [(34,10),(35,9)]:v.box(x,8,z,x,10,z,GLASS)
    for x,z in [(33,11),(36,8),(41,8),(46,8),(51,8)]:v.box(x,7,z,x,11,z,FRAME)
    glazing(v,'z',8,48,49,8,10)
    door_at(v,43,8)
    # Sign is the small HRI brand accent; no text-bearing block entities.
    v.box(41,11,7,49,11,7,'blue_terracotta')
    v.box(41,12,7,49,12,7,slab('smooth_quartz'))
    for x in [42,46]:lamp(v,x,9,7,True);v.put(x,10,7,slab('stone_brick','top'))
    for z,y in [(6,5),(7,6)]:
        v.box(42,4,z,46,y-1,z,STONE)
        v.box(42,y,z,46,y,z,stair('stone_brick','south'))
        v.path((42,z,46,z),y,'entry tread')
    for x in [41,47]:v.put(x,5,6,STONE);v.put(x,6,6,slab('stone_brick'))
    v.path((42,10,45,16),6,'front reception route')
    # Roof terrace eastern gate to the first stair landing.
    v.box(51,13,12,51,14,14,'air')
    v.path((36,10,50,14),12,'front terrace')


def exterior_stairs(v):
    # Two sequential three-wide flights; each has a real landing, no roof obstacle.
    for i in range(8):
        y,z=5+i,4+i
        v.box(53,y-1,z,55,y-1,z,STONE)
        v.box(53,y,z,55,y,z,stair('stone_brick','south'))
        for x in [52,56]:v.put(x,y,z,FRAME);v.put(x,y+1,z,'iron_bars')
        v.path((53,z,55,z),y,'terrace stair '+str(i))
    v.box(51,12,12,56,12,14,'smooth_stone')
    v.box(56,13,12,56,13,14,'iron_bars')
    for i in range(6):
        y,z=13+i,15+i
        v.box(53,y-1,z,55,y-1,z,STONE)
        v.box(53,y,z,55,y,z,stair('stone_brick','south'))
        for x in [52,56]:v.put(x,y,z,FRAME);v.put(x,y+1,z,'iron_bars')
        v.path((53,z,55,z),y,'roof stair '+str(i))
    v.box(51,18,21,56,18,24,'smooth_stone')
    v.box(51,19,21,55,20,24,'air')
    v.box(56,19,21,56,19,24,'iron_bars')
    v.box(53,19,24,55,19,24,'iron_bars')
    for x,z,top in [(53,13,11),(55,13,11),(53,22,17),(55,22,17)]:
        v.box(x,5,z,x,top,z,FRAME);v.put(x,5,z,STONE)
    v.path((51,12,55,14),12,'terrace landing')
    v.path((50,21,55,23),18,'roof landing')


def drone_bay(v):
    # Three equal open bays as in the main reference, not three extra buildings.
    v.box(3,5,38,24,5,49,'smooth_stone')
    v.box(3,6,49,24,10,49,DARK)
    v.box(3,6,38,3,10,48,STONE)
    v.box(24,6,38,24,10,48,STONE)
    for x in [3,10,17,24]:
        for z in [38,49]:
            v.box(x,5,z,x,10,z,FRAME);v.put(x,5,z,STONE)
        v.box(x,10,38,x,10,49,STONE)
    for x in [4,11,18]:
        v.box(x,10,38,x+5,10,38,STONE)
        v.box(x,5,37,x+5,5,37,stair('stone_brick','south'))
        lamp(v,x+2,9,38,True)
    v.box(2,11,37,25,11,50,'smooth_stone')
    for x in [2,9,16,23,25]:v.box(x,12,37,x,12,50,slab('stone_brick'))
    # Empty structural mounting rails, not furnished maintenance machinery.
    for x in [5,12,19]:
        v.box(x,6,44,x+2,6,46,slab('polished_andesite'))
        v.reserve('无人机整备空位',[x,7,42,x+2,9,46])
    for a in [5,12,19]:v.path((a,39,a+3,42),5,'open maintenance bay')
    # Enclosed link, with a step up from the bay and two normal door leaves.
    v.box(25,5,41,32,5,47,STONE);v.box(25,6,41,32,6,47,'smooth_stone')
    shell(v,(25,41,32,47),7,10,PANEL)
    v.box(25,7,43,25,9,45,'air');v.box(32,7,43,32,9,45,'air')
    v.box(24,6,43,24,9,45,'air')
    v.box(24,6,43,24,6,45,stair('stone_brick','east'))
    door_at(v,28,41)
    glazing(v,'z',41,26,27,8,9)
    v.box(25,11,40,32,11,48,'smooth_stone')
    for z,y in [(39,5),(40,6)]:
        v.box(28,4,z,30,y-1,z,STONE)
        v.box(28,y,z,30,y,z,stair('stone_brick','south'))
    v.path((26,43,31,45),6,'covered link')
    v.zone('三跨无人机整备棚',[3,38,24,49])


def rooftop(v):
    # Low equipment-room shell occupies the rear roof, well away from the apron.
    shell(v,(36,38,43,44),19,21,STONE)
    v.box(35,22,37,44,22,45,slab('stone_brick'))
    door_at(v,39,38,18)
    for x in [36,43]:v.put(x,20,41,'waxed_exposed_copper_grate[waterlogged=false]')
    for z in [38,42]:
        v.box(46,19,z,47,20,z+1,FRAME)
        v.box(46,21,z,47,21,z+1,'waxed_exposed_copper_grate[waterlogged=false]')
    # Short open tower attached to the main-view front/right rooftop position.
    v.box(43,18,24,51,18,32,STONE)
    for x in [44,50]:
        for z in [25,31]:
            v.box(x,19,z,x,21,z,FRAME)
            v.put(x,19,z,STONE)
    v.box(43,22,24,51,22,32,slab('stone_brick','top'))
    rail(v,(43,24,51,32),23)
    for x,z in [(43,24),(51,24),(43,32),(51,32)]:
        v.put(x,23,z,STONE);lamp(v,x,24,z)
    # Supported ladder emerges through a small floor opening on the inside.
    v.box(44,19,25,44,22,25,FRAME)
    for y in range(19,23):v.put(45,y,25,'ladder[facing=east,waterlogged=false]')
    for x,z in [(46,25),(45,26)]:v.put(x,23,z,'iron_bars')
    v.box(47,23,30,47,27,31,'polished_deepslate')
    # Seven-block segmented shallow dish, opening toward -Z, static architecture.
    cx,cy=47,27
    for dx in range(-3,4):
        for dy in range(-3,4):
            rr=dx*dx+dy*dy
            if rr>11:continue
            z=30-round(rr/4.5)
            v.put(cx+dx,cy+dy,z,WHITE)
    for z in range(25,30):v.put(47,27,z,'chain[axis=z,waterlogged=false]')
    v.put(47,27,24,'blue_terracotta')
    for y in range(24,30):v.put(50,y,31,'iron_bars')
    v.put(50,30,31,'lightning_rod[facing=up,powered=false,waterlogged=false]')
    v.path((34,19,40,23),18,'roof public walk')
    v.path((48,34,50,46),18,'roof equipment access')
    v.zone('外梯与通信观测设施',[43,24,56,32])


def apron(v):
    v.box(4,4,8,28,4,32,'light_gray_concrete')
    ring(v,(4,8,28,32),4,'yellow_concrete')
    for x in [10,20]:v.box(x,4,14,x+1,4,26,'white_concrete')
    v.box(12,4,19,19,4,21,'white_concrete')
    for x,z in [(4,8),(28,8),(4,32),(28,32)]:v.put(x,4,z,'sea_lantern')
    for x,label in [(9,'装载设备位'),(22,'卸载设备位')]:
        ring(v,(x,2,x+3,5),4,'yellow_terracotta')
        v.reserve(label,[x,5,2,x+3,8,5])
    v.path((1,6,40,7),4,'front public bypass')
    v.path((41,5,50,5),4,'entrance approach')
    v.path((29,8,31,36),4,'apron east bypass')
    v.path((2,34,31,36),4,'apron rear bypass')
    v.reserve('共用货柜作业面',[4,5,8,28,24,32])
    v.zone('25×25 共用H平台',[4,8,28,32])
    assert not np.any(v.a[5:,8:33,4:29]),'No structures over the cargo square'


def create(jar):
    v=V(W,D,jar,'station','精密电子与测绘中心 · HRI 一体式')
    deck(v);main_lab(v);front_wing(v);exterior_stairs(v);drone_bay(v);rooftop(v);apron(v)
    v.levels=[4,6,12,18,22];v.entry=[43,4,5]
    return v.finish()


def platform(v,jar):
    p=V(32,36,jar,'cargo_platform','精密电子与测绘中心 · 平台编辑组件')
    p.a=v.a[:,:36,:32].copy();p.names=list(v.names);p.ids=dict(v.ids)
    p.entry=[31,4,6];p.levels=[4]
    p.zone('25×25 共用H平台',[4,8,28,32])
    for r in v.reserves:
        if r['label'] in ['装载设备位','卸载设备位','共用货柜作业面']:p.reserve(r['label'],r['box'])
    return p.finish()


def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');args=p.parse_args()
    v=create(args.jar);pad=platform(v,args.jar)
    for obj in [v,pad]:
        if (args.output/(obj.name+'.nbt')).exists() and not args.overwrite:raise SystemExit('Explicit --overwrite required')
    rows=[v.save(args.output),pad.save(args.output)];rows[0]['pad_origin']=[0,0,0]
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in rows],ensure_ascii=False))


if __name__=='__main__':main()
