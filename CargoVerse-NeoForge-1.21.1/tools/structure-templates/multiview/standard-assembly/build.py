"""AUI integrated assembly port, authored from the adopted multi-view drawings."""
import argparse
import json
from pathlib import Path
from blocks import *

M.update(blue='blue_concrete', panel='smooth_quartz', white='quartz_bricks', trim='polished_andesite')
W,D=78,48


def footing(v):
    mask=np.zeros((D,W),bool)
    mask[:,:50]=True
    mask[13:47,44:]=True
    for z,x in np.argwhere(mask):
        x,z=int(x),int(z)
        edge=any(not(0<=x+dx<W and 0<=z+dz<D) or not mask[z+dz,x+dx] for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)])
        v.box(x,0,z,x,2,z,'stone_bricks' if edge else 'stone')
        v.put(x,F,z,'smooth_stone' if edge or (x+2*z)%9==0 else 'polished_andesite')
        if edge and not (7<=x<=14 and z==0):
            v.put(x,4,z,'iron_bars')
    # Three front steps are inset into the plinth and included in the save bounds.
    for z in range(3):
        v.box(7,z+1,z,14,5,z,'air')
        v.box(7,z+1,z,14,z+1,z,stair())
    for x,z in [(0,0),(0,12),(0,24),(0,36),(0,47),(16,0),(32,0),(43,0),
                (43,12),(53,13),(65,13),(77,13),(77,27),(77,46),(63,46),(49,46),(32,47),(16,47)]:
        v.put(x,4,z,'stone_bricks');v.put(x,5,z,wall());lamp(v,x,6,z)
    # Flush pedestrian paving, wrapping west of the landing area.
    for r in [(5,14,42,18),(40,14,42,44),(1,44,42,46),(1,2,1,43)]:
        x1,z1,x2,z2=r;v.box(x1,F,z1,x2,F,z2,'smooth_stone')


def reception(v):
    shell(v,(6,4,15,13),4,13,'blue_concrete')
    v.box(6,8,4,15,8,13,'smooth_stone')
    for x in [6,15]:
        for z in [4,13]:v.box(x,4,z,x,13,z,'quartz_bricks')
    for y in [7,9]:
        ring(v,(6,4,15,13),y,'smooth_quartz')
    for x in [6,15]:
        v.box(x,10,5,x,12,12,'light_gray_stained_glass')
        for z in [8,11]:v.box(x,10,z,x,12,z,'iron_bars')
    for z in [4,13]:
        v.box(7,10,z,14,12,z,'light_gray_stained_glass')
        for x in [9,12]:v.box(x,10,z,x,12,z,'iron_bars')
    for x in [6,15]:
        for z in [4,13]:v.box(x,9,z,x,13,z,'smooth_quartz')
    for z in [6,10]:v.box(15,5,z,15,6,z+1,'light_gray_stained_glass')
    door(v,'z',4,10,F,2)
    v.box(9,7,3,12,7,3,slab('smooth_quartz','top'))
    for x in [9,12]:lamp(v,x,6,3,True)
    # Two ordinary levels, upper access from an exterior three-wide straight stair.
    flight(v,2,4,6,F,8,'reception stairs')
    v.box(2,8,12,6,8,14,'smooth_stone')
    rail(v,(1,12,6,14),9,lambda x,z:(z==12 and 2<=x<=4) or (x==6 and z<=13))
    v.box(6,9,11,6,11,12,'air')
    v.box(5,8,11,7,8,13,'smooth_stone')
    v.box(5,14,3,16,14,14,'smooth_quartz')
    v.box(6,15,4,15,15,13,'smooth_stone')
    ring(v,(6,4,15,13),16,slab('smooth_quartz'))
    for x,z in [(6,4),(15,13)]:lamp(v,x,17,z)
    v.path((7,9,13,12),8,'upper office floor')
    v.zone('营业登记楼',[6,4,15,13])
    v.reserve('唯一主信息柜',[7,4,6,8,6,8])
    v.reserve('登记及查询终端',[12,4,8,14,6,10])


def material_yard(v):
    # Two structural bays; four empty stock recesses below a shallow glass canopy.
    for x in [18,26,34]:
        for z in [4,12]:
            v.box(x,4,z,x,4,z,'stone_bricks')
            v.box(x,5,z,x,8,z,'stripped_spruce_log[axis=y]')
            v.put(x,9,z,'stripped_spruce_log[axis=x]')
            lamp(v,x,7,z-1,True)
    for z in [4,12]:v.box(18,9,z,34,9,z,'stripped_spruce_log[axis=x]')
    for x in [18,26,34]:v.box(x,9,4,x,9,12,'stripped_spruce_log[axis=z]')
    v.box(18,10,3,34,10,13,'light_gray_stained_glass')
    ring(v,(17,3,35,13),10,slab('stone_brick'))
    for z in [4,8,12]:v.box(18,10,z,34,10,z,slab('stone_brick'))
    for x in [18,26,34]:v.box(x,10,3,x,10,13,'smooth_stone')
    for z in [5,11]:v.box(19,9,z,33,9,z,'blue_concrete')
    for x1,x2 in [(19,23),(29,33)]:
        for z1,z2 in [(5,7),(9,11)]:
            v.box(x1,F,z1,x2,F,z2,'smooth_stone')
            v.box(x1,4,z2,x2,4,z2,slab('stone_brick'))
            v.put(x1,4,z1,slab('stone_brick'));v.put(x2,4,z1,slab('stone_brick'))
    v.path((24,4,25,13),F,'canopy centre aisle')
    v.zone('四处空材料位与双跨棚',[17,3,35,13])
    for i,(x,z) in enumerate([(20,5),(30,5),(20,9),(30,9)]):v.reserve(f'材料位 {i+1}',[x,4,z,x+2,6,z+1])


def exhibition(v):
    v.box(37,4,4,48,4,11,'stone_bricks')
    # Three side-by-side connector exhibits behind a three-wide viewing strip.
    for i,a in enumerate([38,42,46]):
        for x in [a,a+2]:v.box(x,5,9,x,7,9,'blue_concrete' if i!=1 else 'smooth_quartz')
        v.box(a,8,9,a+2,8,9,'smooth_quartz' if i!=1 else 'blue_concrete')
        v.put(a,5,8,slab('stone_brick'));lamp(v,a,6,8)
        if i==2:v.put(a+1,5,9,'stripped_oak_log[axis=x]')
    v.box(37,4,3,48,4,3,stair())
    v.box(37,4,12,48,4,12,stair('stone_brick','north'))
    v.path((37,4,48,6),4,'interface exhibit promenade')
    v.zone('标准接口展廊',[37,3,48,12])


def hall(v):
    # Ridge along X. Six portal frames delimit five ordinary six-block bays.
    columns=[4,10,16,22,28,34]
    roof=lambda z:14+min(z-21,45-z)//2
    v.box(4,4,44,35,13,44,'blue_concrete')
    for x in [4,35]:
        v.box(x,4,22,x,13,44,'blue_concrete')
        v.box(x,10,24,x,12,42,'light_gray_stained_glass')
        for z in [22,28,34,40,44]:v.box(x,4,z,x,14,z,'smooth_quartz')
        v.box(x,8,23,x,8,43,'smooth_quartz')
    for z in [22,44]:
        v.box(4,13,z,35,13,z,'polished_andesite')
        for x in columns:
            v.box(x,4,z,x+1,14,z,'smooth_quartz')
            v.box(x,4,z-1,x+1,4,z+1,'stone_bricks')
            if z==44:
                if x<34:v.box(x+2,10,z,x+5,12,z,'light_gray_stained_glass')
            else:
                lamp(v,x,9,21,True)
    # Gable ends express the same roof slope, with white step-edged perimeter.
    for z in range(21,46):
        y=roof(z)
        for x in [3,36]:
            v.box(x,13,z,x,y,z,'blue_concrete')
            v.put(x,y+1,z,slab('smooth_quartz'))
        for x in range(4,36):v.put(x,y,z,'lapis_block')
        for x in columns:
            v.box(x,y,z,x+1,y,z,'smooth_quartz')
            v.put(x,y-1,z,'polished_andesite')
        for x in [8,20,32]:v.put(x,y+1,z,slab('stone_brick'))
    for z in [21,45]:v.box(3,14,z,36,14,z,'smooth_quartz')
    for x in [3,36]:
        for z in [22,26,33,40,44]:
            v.box(x,4,z,x,roof(z),z,'smooth_quartz')
            v.put(x,roof(z)+1,z,slab('smooth_quartz'))
    for x in columns:
        v.box(x,12,23,x,12,43,'polished_andesite')
        for z in range(25,42,4):
            y=roof(z)-2
            v.box(x,13,z,x,y,z,'iron_bars')
        for z in [27,39]:lamp(v,x,11,z,True)
    # Raised glazed monitor; its central throat actually opens into the hall.
    v.box(7,20,32,32,22,34,'air')
    for z in [31,35]:
        v.box(7,20,z,32,22,z,'light_gray_stained_glass')
        v.box(6,20,z,33,20,z,'polished_andesite')
        for x in [6,10,16,22,28,33]:v.box(x,20,z,x,22,z,'iron_bars')
    for x in [6,33]:v.box(x,20,31,x,22,35,'light_gray_stained_glass')
    v.box(6,23,30,33,23,36,slab('smooth_quartz'))
    # Reachable personnel openings through the enclosed rear and side walls.
    v.box(30,4,44,32,7,44,'air')
    v.box(35,4,28,36,7,30,'air')
    # Empty cabin frame sits off the through-route, on the ground floor.
    for x in [8,17]:
        for z in [29,39]:v.box(x,4,z,x,8,z,'smooth_quartz')
    for y in [4,9]:ring(v,(8,29,17,39),y,'smooth_quartz')
    for x in [8,17]:v.box(x,6,30,x,6,38,'blue_concrete')
    v.box(12,4,29,14,6,29,'air')
    v.path((24,19,27,42),F,'hall main aisle')
    v.path((30,40,32,46),F,'hall rear exit')
    v.zone('五跨模块装配厅',[4,22,35,44])
    v.reserve('舱段空框内部',[9,5,30,16,8,38])


def glass_aisle(v):
    # A low glass lean-to attaches to the workshop, including a rear/front opening.
    v.box(37,4,24,42,4,39,'stone_bricks')
    for x in [37,42]:
        v.box(x,5,24,x,9,39,'light_gray_stained_glass')
        for z in [24,29,34,39]:v.box(x,5,z,x,10,z,'smooth_quartz')
    for x in range(36,44):
        y=12-(x-36)//3
        v.box(x,y,23,x,y,40,'light_gray_stained_glass')
        for z in [24,29,34,39]:v.put(x,y,z,'smooth_quartz')
    for z in [24,39]:
        v.box(37,5,z,42,9,z,'light_gray_stained_glass')
        v.box(39,4,z,40,7,z,'air')
    # Entrance floor is ground level, not a raised lip across the doorway.
    v.box(39,4,24,40,4,39,'air')
    v.box(37,4,28,38,7,30,'air')
    v.box(38,4,26,38,7,27,'stripped_oak_log[axis=y]')
    v.box(38,4,35,38,7,36,'stripped_oak_log[axis=y]')
    v.path((39,20,40,43),F,'glazed aisle through-route')
    v.zone('温室骨架与玻璃侧跨',[36,23,43,40])


def cargo(v):
    # A 25x25 operational square and one H; all structures lie outside that square.
    v.box(45,F,16,69,F,40,'stone')
    hazard(v,(44,15,70,41))
    for x in [52,60]:v.box(x,F,22,x+1,F,34,'white_concrete')
    v.box(54,F,27,59,F,29,'white_concrete')
    for z0 in [18,32]:
        v.box(77,4,z0,77,9,z0+8,'smooth_quartz')
        for z in [z0,z0+8]:
            v.box(73,4,z,77,8,z,'smooth_quartz')
            v.box(73,5,z,73,7,z,'blue_concrete')
            v.box(72,9,z,77,9,z,'smooth_quartz')
            lamp(v,73,7,z-1,True)
        for x in range(72,78):
            y=10+(x-72)//3
            v.box(x,y,z0-1,x,y,z0+9,'lapis_block')
        v.box(75,10,z0,77,10,z0+8,'smooth_quartz')
        v.box(74,9,z0+1,76,9,z0+7,'air')
        v.reserve('装载设备位' if z0==18 else '卸载设备位',[74,4,z0+1,76,7,z0+7])
    v.path((71,16,72,44),F,'cargo equipment frontage')
    v.path((44,42,76,44),F,'cargo personnel rear cross-route')
    assert not np.any(v.a[4:,16:41,45:70]),'landing area must have unobstructed sky'
    v.zone('共用航空收发平台',[44,13,77,46])
    v.reserve('共用货柜作业范围',[45,4,16,69,23,40])


def station(jar):
    v=V(W,D,jar,'station','标准建材装配港 · AUI 整体模板')
    footing(v);reception(v);material_yard(v);exhibition(v);hall(v);glass_aisle(v);cargo(v)
    v.path((6,15,41,18),F,'shared public promenade')
    v.path((41,14,42,22),F,'north connection to platform')
    v.path((41,41,43,44),F,'south connection to platform')
    v.levels=[F,8];v.entry=[10,F,2]
    return v.finish()


def pad_component(v,jar):
    p=V(34,34,jar,'cargo_platform','标准建材装配港 · 共用平台编辑组件')
    p.a=v.a[:,13:47,44:78].copy();p.names=list(v.names);p.ids=dict(v.ids)
    p.entry=[0,F,30]
    p.zone('25×25 共用作业面',[1,3,25,27]);p.levels=[F]
    for r in v.reserves:
        if r['label'] in ['装载设备位','卸载设备位','共用货柜作业范围']:
            b=r['box'];p.reserve(r['label'],[b[0]-44,b[1],b[2]-13,b[3]-44,b[4],b[5]-13])
    p.path((0,29,32,31),F,'shared pad rear route')
    return p.finish()


def main():
    parser=argparse.ArgumentParser();parser.add_argument('jar',type=Path);parser.add_argument('output',type=Path);parser.add_argument('work',type=Path);parser.add_argument('--overwrite',action='store_true');args=parser.parse_args()
    v=station(args.jar);p=pad_component(v,args.jar)
    for obj in [v,p]:
        if (args.output/(obj.name+'.nbt')).exists() and not args.overwrite:raise SystemExit('Explicit --overwrite required')
    report=[v.save(args.output),p.save(args.output)]
    report[0]['pad_origin']=[44,0,13]
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in report],ensure_ascii=False))


if __name__=='__main__':main()
