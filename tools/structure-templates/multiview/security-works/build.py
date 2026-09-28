"""Security works: module geometry translated from the per-module multiview sheets."""
import argparse,json
from pathlib import Path
from blocks import *

def display(jar):
    v=V(32,24,jar,'building_01','安防系统展示墙');base(v)
    # Four four-block bays, rather than scaling up the standard-height front door.
    v.box(5,5,17,22,9,18,'stone_bricks')
    for a in [5,9,13,17]:
        v.box(a+1,5,17,a+3,9,17,'polished_andesite')
        v.box(a+1,8,16,a+3,8,16,M['blue'])
        v.box(a+1,5,16,a+3,5,16,M['yellow'])
        v.box(a+1,9,16,a+3,9,16,slab('smooth_quartz','top'))
        v.box(a+2,10,15,a+2,10,17,slab('stone_brick','top'))
        lamp(v,a+2,9,15,True)
        v.box(a+1,8,19,a+3,8,19,M['blue'])
    for x in [5,9,13,17,21]:
        v.box(x,5,16,x,10,19,M['dark'])
        v.box(x,4,15,x,5,16,M['trim']);v.put(x,6,15,stair('stone_brick','south'))
        v.put(x,11,17,wall());lamp(v,x,12,17)
        v.box(x,4,19,x,5,20,M['trim'])
    v.box(4,10,17,23,10,21,'smooth_stone')
    rail(v,(4,17,23,21),11,lambda x,z:x==4 and z>=18 or x==23 and 18<=z<=20)
    flight(v,1,3,10,4,10,'wall stair')
    v.box(1,10,17,4,10,21,'smooth_stone')
    rail(v,(0,17,4,21),11,lambda x,z:x==4 and z>=18 or z==17 and 1<=x<=3)
    v.box(4,11,18,4,13,20,'air')
    for z in [17,21]:lamp(v,0,12,z)
    # Compact 9-wide house, real first/upper floors and an upper link to wall walkway.
    shell(v,(22,6,30,21),6,15,M['panel'])
    v.box(22,5,6,30,5,21,'polished_andesite')
    v.box(22,10,6,30,10,21,'smooth_stone')
    for x in [22,30]:
        for z in [6,13,21]:column(v,x,z,5,15)
    for z in [6,21]:
        v.box(25,11,z,25,15,z,M['blue'])
        for a,b in [(23,24),(27,29)]:window(v,'z',z,a,b,12,13)
    for x in [22,30]:
        for a,b in [(8,11),(15,18)]:window(v,'x',x,a,b,12,13)
        v.box(x,9,7,x,9,20,M['trim'])
    for a,b in [(23,24),(28,29)]:window(v,'z',6,a,b,7,8)
    door(v,'z',6,26,5)
    v.box(25,5,5,28,5,5,stair())
    v.box(24,9,4,29,9,5,slab('smooth_quartz','top'))
    for x in [24,29]:lamp(v,x,8,4,True)
    # Three clear blocks into upper floor; opening deliberately has no closed door.
    v.box(22,11,18,22,13,20,'air')
    v.box(21,10,18,24,10,20,'smooth_stone')
    v.box(21,16,5,31,16,22,M['trim'])
    v.box(22,17,6,30,17,21,'smooth_stone')
    ring(v,(22,6,30,21),18,slab('smooth_quartz'))
    v.box(27,18,17,29,18,19,M['dark']);v.box(28,19,18,28,20,18,M['edge'])
    v.put(28,21,18,wall('deepslate_brick'));v.put(28,22,18,'lightning_rod[facing=up,powered=false,waterlogged=false]')
    lamp(v,29,19,18)
    v.box(1,F,2,30,F,2,M['yellow'])
    v.entry=[13,F,0];v.levels=[F,10]
    v.path((1,3,30,4),F,'public frontage');v.path((7,5,19,14),F,'inspection court')
    v.path((2,18,21,20),10,'wall gallery');v.path((23,18,28,20),10,'upper room')
    v.zone('四跨展示墙',[5,16,21,19]);v.zone('值班营业屋',[22,6,30,21]);v.zone('墙前观察区',[6,5,20,14])
    v.reserve('主信息柜',[23,6,8,24,8,10]);v.reserve('查询终端',[28,6,9,29,8,11])
    return v.finish()

def assembly(jar):
    v=V(32,30,jar,'building_02','预制工事装配场');base(v)
    rail(v,(0,0,31,29),6,lambda x,z:z==0 and 13<=x<=18)
    ring(v,(0,0,31,29),5,M['stone'],lambda x,z:z==0 and 13<=x<=18)
    for x in [0,31]:
        for z in [0,10,20,29]:v.put(x,6,z,wall());lamp(v,x,7,z)
    # Enterable bunker sample with a stepped armored roof and slit window.
    hazard(v,(2,4,12,14))
    shell(v,(3,5,11,13),5,8,M['white'])
    for x in [3,11]:
        for z in [5,13]:column(v,x,z,5,9,M['edge'])
    v.box(4,6,5,7,6,5,M['glass']);v.box(4,7,4,7,7,4,slab('stone_brick','top'))
    v.box(9,5,5,10,7,5,'air')
    v.put(8,8,4,slab('stone_brick','top'))
    lamp(v,8,7,4,True)
    v.box(3,9,5,11,9,13,M['trim'])
    v.box(4,10,6,10,10,12,M['white'])
    ring(v,(3,5,11,13),10,slab('stone_brick'))
    v.box(5,11,7,9,11,11,slab('stone_brick'));v.box(6,11,8,8,11,10,'iron_bars')
    # Three free-standing sample panels, aligned along depth on the right.
    hazard(v,(22,6,28,20))
    for a in [7,11,15]:
        v.box(25,5,a,26,9,a+4,M['white'])
        v.box(24,6,a+1,24,8,a+3,M['blue'])
        v.box(24,5,a,27,5,a,M['trim']);v.box(25,6,a,26,10,a,M['trim'])
        v.box(24,10,a,27,10,a,slab('stone_brick'))
    for z in [8,12,16]:v.box(24,6,z,24,8,z,'iron_bars')
    # Three-bay canopy, short bays scaled by a normal-height doorway.
    for x in [3,11,20,28]:
        for z in [23,28]:column(v,x,z,5,11)
    for x in range(2,30):
        for z in range(22,30):
            y=12+(z-22)//4
            s=M['blue'] if x not in [2,3,11,12,20,21,28,29] else M['white']
            v.put(x,y,z,slab('smooth_quartz') if s==M['white'] else s)
    v.box(2,11,22,29,11,22,M['trim'])
    for x in [3,11,20,28]:
        v.box(x,11,23,x,12,28,M['dark']);lamp(v,x,10,23,True)
    v.box(3,5,29,28,8,29,M['panel'])
    for x in [4,12,21]:hazard(v,(x,23,x+6,27))
    # Gantry crane: yellow girder, thin upper rail, actual hanging empty hook.
    for x in [1,30]:
        v.box(x,5,17,x,17,18,M['dark'])
        v.box(max(0,x-1),5,16,min(31,x+1),6,19,M['trim'])
        v.box(x,7,16,x,16,16,'iron_bars')
        v.put(x,18,17,M['trim']);lamp(v,x,19,17)
    v.box(2,16,17,29,17,18,M['yellow'])
    v.box(2,18,17,29,18,17,'iron_bars')
    for x in range(3,30,4):v.put(x,18,18,wall('deepslate_brick'))
    v.box(22,15,17,24,15,18,M['edge'])
    v.box(23,11,17,23,14,17,'chain[axis=y,waterlogged=false]')
    v.put(23,10,17,wall('deepslate_brick'));v.put(24,10,17,stair('deepslate_brick','west'))
    hazard(v,(13,0,18,0));v.entry=[15,F,0]
    v.path((14,0,18,22),F,'central inspection lane')
    v.path((4,19,21,21),F,'rear cross lane')
    v.zone('掩体空壳样件',[3,5,11,13]);v.zone('三段预制墙',[24,7,27,19]);v.zone('三跨后棚',[3,23,28,28])
    v.reserve('后棚构件位',[5,5,24,9,8,27]);v.reserve('空作业位',[22,5,24,26,8,27])
    return v.finish()

def berth(jar):
    v=V(25,32,jar,'building_03','巡逻艇检修泊位');base(v)
    zs=[2,7,12,17,22,28]
    # Roof slopes across width, five narrow bays along depth.
    roof=lambda x:18-(x-1)//5
    v.box(2,5,2,2,16,28,M['panel'])
    v.box(2,10,3,2,12,27,M['blue'])
    for z in zs[:-1]:window(v,'x',2,z+2,z+4,14,15)
    v.box(2,5,28,22,13,28,M['panel'])
    v.box(3,10,28,21,11,28,M['blue'])
    window(v,'z',28,5,18,12,13)
    v.box(19,5,28,21,8,28,'air')
    for z in zs:
        for x in [2,22]:
            v.box(x,5,z,x,roof(x),z+1,M['dark'])
            v.box(x-1,4,z-1,x+1,5,z+1,M['trim'])
            v.box(x,6,z,x,roof(x)-1,z,M['rib'])
        for x in range(1,24):
            y=roof(x);v.put(x,y-1,z,M['dark'])
            v.put(x,y,z,M['edge']);v.put(x,y+1,z,slab('stone_brick'))
        for x in [2,22]:v.put(x,roof(x)+1,z,M['blue']);lamp(v,x,roof(x)-2,z,True)
    for x in range(1,24):
        y=roof(x)
        for z in range(1,30):
            if z not in zs:v.put(x,y,z,M['blue'] if 4<=x<=20 else M['trim'])
        for z in [0,30]:v.put(x,y,z,slab('smooth_quartz','top'))
    for z in zs[:-1]:
        for n in range(1,5):
            y=12-n;v.put(22,y,z+n,M['dark']);v.put(22,y-1,z+n,stair('deepslate_brick','north','top'))
    # Raised left catwalk, four ordinary steps including the starting tread.
    v.box(4,7,7,6,7,27,'smooth_stone')
    rail(v,(3,7,7,27),8,lambda x,z:z==7 and 4<=x<=6 or z==27)
    for z in [8,17,26]:
        v.box(4,5,z,4,6,z,M['edge']);v.box(6,5,z,6,6,z,M['edge']);lamp(v,3,9,z)
    flight(v,4,6,3,4,7,'left catwalk steps')
    v.box(4,7,27,20,7,27,'smooth_stone')
    # Back crossover remains at ground; the raised side walkway ends safely.
    rail(v,(4,27,20,27),8,lambda x,z:4<=x<=6)
    for x in [10,17]:
        v.box(x,5,8,x,5,26,M['edge'])
        v.box(x,6,8,x,6,26,slab('stone_brick'))
        for z in [9,14,19,24]:
            v.box(x-1,5,z,x+1,5,z+1,M['trim']);v.put(x,6,z,M['dark'])
            v.put(x,7,z,M['blue']);v.put(x,8,z,slab('deepslate_brick'))
    for x in [8,20]:v.box(x,F,1,x,F,26,M['yellow'])
    v.box(19,5,28,21,8,31,'air')
    v.entry=[12,F,0];v.levels=[F,7]
    v.path((12,0,15,26),F,'central hull lane');v.path((4,8,6,26),7,'left catwalk')
    v.path((19,29,21,31),F,'rear service exit')
    v.zone('升高检修廊',[4,7,6,27]);v.zone('空艇架',[9,8,18,26]);v.zone('右侧维护带',[19,4,21,26])
    v.reserve('艇体上方空间',[9,9,8,18,13,25]);v.reserve('维护设备位',[19,5,18,21,7,21])
    return v.finish()

def returns(jar):
    v=V(29,27,jar,'building_04','污染材料返运间');base(v)
    shell(v,(2,6,18,24),5,11,M['panel'])
    shell(v,(19,6,26,24),5,9,M['panel'])
    # Full separation wall, clean annex has its own exterior entry.
    v.box(18,5,6,19,11,24,M['panel'])
    for z in [6,24]:
        for a,b in [(3,6),(8,11),(13,17)]:
            window(v,'z',z,a,b,9,9)
            v.box(a,11,z,b,11,z,M['blue'])
        v.box(3,5,z,17,5,z,M['yellow'])
    for x in [2,26]:
        for a,b in [(8,11),(15,18),(21,23)]:window(v,'x',x,a,b,7,8)
        v.box(x,5,7,x,5,23,M['yellow'])
    for z in [6,12,18,24]:
        for x in [2,18,26]:
            top=11 if x!=26 else 9
            column(v,x,z,5,top,M['dark'])
            v.box(x-1,4,z-1,x+1,5,z+1,M['trim'])
    for z in [6,24]:
        for x in [2,10,18]:column(v,x,z,5,14,M['dark'])
    # Two widthwise sawtooth sections, long clerestory faces run in depth.
    for start,end in [(2,9),(10,18)]:
        for x in range(start,end+1):
            y=15-(x-start)//3
            v.box(x,y,6,x,y,24,'polished_andesite')
            for z in [5,25]:v.put(x,y,z,slab('stone_brick','top'))
        v.box(start,12,7,start,14,23,M['glass'])
        for z in range(7,24,4):v.box(start,12,z,start,14,z,'iron_bars')
        v.box(start,16,6,start,16,24,slab('stone_brick'))
        for z in [6,24]:v.box(start,12,z,start,15,z,M['dark'])
    # Lower annex roof and a small static louver built from ordinary blocks.
    v.box(19,10,5,27,10,25,M['trim']);v.box(20,11,6,26,11,24,'smooth_stone')
    ring(v,(20,6,26,24),12,slab('stone_brick'))
    v.box(22,12,19,23,13,20,M['edge'])
    v.box(22,12,18,23,13,18,'iron_bars');v.box(22,14,19,23,14,20,slab('stone_brick'))
    door(v,'z',6,23,F,1);lamp(v,24,8,5,True);v.put(24,9,5,slab('stone_brick','top'))
    # Screened entrance porch and separate vestibule inside the main chamber.
    for x in [9,15]:
        for z in [2,6]:column(v,x,z,5,8,M['white'])
        v.box(x,5,3,x,7,5,'iron_bars')
    v.box(8,8,1,16,8,6,slab('stone_brick','top'))
    v.box(9,9,2,15,9,5,'smooth_stone')
    for x in [10,14]:lamp(v,x,7,1,True)
    v.box(11,5,6,13,8,6,'air')
    v.box(3,5,10,17,7,10,'iron_bars');v.box(11,5,10,13,8,10,'air')
    v.box(10,F,1,14,F,1,M['yellow'])
    v.entry=[12,F,0]
    v.path((11,0,13,20),F,'vestibule and contaminated room lane')
    v.zone('格栅前室',[9,2,15,10]);v.zone('污染材料仓',[3,11,17,23]);v.zone('独立清洁器材间',[20,7,25,23])
    v.reserve('污染材料位',[4,5,13,9,8,21]);v.reserve('清洁器材位',[21,5,13,24,8,21])
    return v.finish()

def platform(jar):
    v=V(32,32,jar,'cargo_platform','共用收发货平台');base(v)
    # Full 25x25 flat operational area; all outlines and structures sit outside it.
    v.box(1,F,2,25,F,26,'stone')
    hazard(v,(0,1,26,27))
    for x in [8,17]:v.box(x,F,9,x+1,F,20,'white_concrete')
    v.box(10,F,14,16,F,15,'white_concrete')
    for x in [0,31]:
        v.box(x,5,0,x,5,31,slab('stone_brick'));v.box(x,6,0,x,6,31,'iron_bars')
    v.box(0,5,31,26,5,31,slab('stone_brick'));v.box(0,6,31,26,6,31,'iron_bars')
    # Flight approach at -Z is open. Edge lamps never intrude into the operational square.
    for x,z in [(0,0),(0,15),(0,30),(26,0),(26,30),(31,0),(31,30)]:
        v.put(x,5,z,M['trim']);v.put(x,6,z,wall());lamp(v,x,7,z)
    # Two roofed equipment recesses opening toward the pad, with a clear walk between.
    v.box(27,F,0,31,F,31,'smooth_stone')
    v.box(27,5,5,27,10,24,'air')
    for z0 in [5,18]:
        v.box(31,5,z0,31,10,z0+6,M['panel'])
        for z in [z0,z0+6]:
            v.box(28,5,z,31,8,z,M['white'])
            v.put(28,6,z,M['blue']);v.put(28,7,z,M['blue'])
        v.box(31,8,z0+1,31,8,z0+5,M['glass'])
        for x in range(27,32):
            y=10+(x-27)//3
            v.box(x,y,z0-1,x,y,z0+7,slab('deepslate_tile'))
        for z in [z0,z0+6]:
            v.box(28,9,z,31,9,z,M['trim'])
            v.box(30,10,z,31,10,z,M['trim'])
            lamp(v,28,8,z,True)
        v.reserve('装载设备位' if z0==5 else '卸载设备位',[28,5,z0+1,30,8,z0+5])
    # Five-wide rear connection, no projecting bridge or staircase outside 32x32.
    v.box(27,F,28,31,F,31,'smooth_stone')
    v.box(27,5,28,31,9,31,'air')
    v.entry=[29,F,31]
    v.path((26,1,27,29),F,'equipment frontage route')
    v.path((1,28,30,29),F,'rear pedestrian cross lane')
    assert not np.any(v.a[F+1:,2:27,1:26]),'cargo operating area must remain open'
    v.zone('25×25 共用作业面',[1,2,25,26]);v.zone('设备条带',[27,4,31,25]);v.zone('后侧人员接口',[27,28,31,31])
    v.reserve('共用货柜初始范围',[3,5,4,22,24,23])
    return v.finish()

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');args=p.parse_args()
    # Assemble all models and check authored routes before any existing file is replaced.
    modules=[f(args.jar) for f in [display,assembly,berth,returns,platform]]
    for v in modules:
        if (args.output/(v.name+'.nbt')).exists() and not args.overwrite:raise SystemExit('Explicit --overwrite required for '+v.name)
    report=[v.save(args.output) for v in modules]
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in report],ensure_ascii=False))

if __name__=='__main__':main()
