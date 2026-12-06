"""SPL civic supply depot, horizontal clerestory and connected public annex."""
import argparse,json
from pathlib import Path
import numpy as np
from blocks import V,ring,rail,shell,slab,stair,lamp

W,D=66,58
STONE='stone_bricks'
TRIM='polished_andesite'
DARK='polished_deepslate'
PALE='smooth_sandstone'
WOOD='stripped_spruce_log[axis=y]'
BX='stripped_spruce_log[axis=x]'
BZ='stripped_spruce_log[axis=z]'
COPPER='waxed_oxidized_cut_copper'
AGED='waxed_weathered_cut_copper'
GLASS='light_gray_stained_glass'
ORANGE='orange_concrete'
WHITE='white_concrete'

def column(v,x,z,lo,hi,wood=True):
    v.box(x,lo,z,x,hi,z,WOOD if wood else TRIM)
    v.box(x,lo,z,x,lo+1,z,STONE)
    v.put(x,hi,z,BX if wood else DARK)

def door(v,axis,k,a,y=5,face=None):
    face=face or ('north' if axis=='z' else 'west')
    for n in range(2):
        x,z=(a+n,k) if axis=='z' else (k,a+n)
        for dy,half in [(1,'lower'),(2,'upper')]:
            v.put(x,y+dy,z,f'spruce_door[facing={face},half={half},hinge={"left" if n==0 else "right"},open=false,powered=false]')
        v.put(x,y+3,z,GLASS)

def window(v,axis,k,a,b,lo=7,hi=10):
    if axis=='z':
        v.box(a,lo,k,b,hi,k,GLASS)
        v.box(a,lo-1,k,b,lo-1,k,TRIM)
        v.box(a,hi+1,k,b,hi+1,k,BX)
    else:
        v.box(k,lo,a,k,hi,b,GLASS)
        v.box(k,lo-1,a,k,lo-1,b,TRIM)
        v.box(k,hi+1,a,k,hi+1,b,BZ)

def foundation(v):
    v.box(0,3,0,W-1,4,D-1,STONE)
    for x in range(W):
        for z in range(D):
            v.put(x,5,z,'andesite' if (x*17+z*31)%23<2 else 'smooth_stone')
            if x%8==3 or z%8==3:v.put(x,2,z,DARK)
    ring(v,(0,0,W-1,D-1),5,TRIM)
    rail(v,(0,0,W-1,D-1),6)
    for x in range(3,W-1,8):
        for z in [0,D-1]:
            v.box(x,0,z,x,2,z,STONE)
            for xx in [x-1,x+1]:v.box(xx,1,z,xx,2,z,STONE)
    for z in range(3,D-1,8):
        for x in [0,W-1]:
            v.box(x,0,z,x,2,z,STONE)
            for zz in [z-1,z+1]:v.box(x,1,zz,x,2,zz,STONE)
    for x in [6,18,30,42,62]:
        for z in [0,D-1]:v.box(x,3,z,x+1,4,z,ORANGE);v.put(x+2,4,z,WHITE)
    for x,z in [(0,3),(0,28),(0,56),(35,0),(65,3),(65,28),(65,56)]:
        v.put(x,6,z,STONE);v.put(x,7,z,slab('stone_brick'));lamp(v,x,8,z)
    for x in [3,31,34]:v.box(x,5,2,x,5,34,TRIM)
    v.box(2,5,33,63,5,34,TRIM)

def sorting_hall(v):
    v.box(4,5,35,35,5,54,'smooth_stone')
    shell(v,(4,35,35,54),6,7,STONE)
    shell(v,(4,35,35,54),8,13,PALE)
    axes=[4,11,19,27,35]
    for x in axes:
        for z in [35,54]:column(v,x,z,5,14)
        for z in [41,48]:column(v,x,z,5,17)
        v.box(x,14,35,x,14,54,BZ)
        v.box(x,17,41,x,17,48,BZ)
    for z in [35,54]:v.box(4,13,z,35,13,z,BX)
    for z in [41,48]:v.box(4,17,z,35,17,z,BX)
    # The first front span is the ordinary public door; three others are cargo openings.
    door(v,'z',35,6)
    for a,b in [(13,17),(21,25),(29,33)]:
        v.box(a,6,35,b,10,35,'air')
        v.box(a,11,34,b,11,34,PALE)
        lamp(v,(a+b)//2,11,35,True)
    v.box(5,10,34,9,12,34,WHITE)
    v.box(5,12,33,9,12,33,ORANGE)
    v.box(5,10,33,8,10,33,DARK)
    for x in [11,27,35]:v.put(x,8,34,ORANGE);v.put(x,9,34,WHITE)
    for a,b in [(37,39),(50,52)]:
        window(v,'x',4,a,b,8,11)
    for a,b in [(6,9),(13,17),(22,25),(29,33)]:window(v,'z',54,a,b,8,11)
    door(v,'z',54,20,5,'south')
    # Low front/back lean-to roofs rise into the clerestory. A central floor is not added.
    for z in list(range(34,41))+list(range(49,56)):
        distance=z-34 if z<=40 else 55-z
        y=14+distance//2
        v.box(3,y,z,36,y,z,slab(COPPER,'bottom' if distance%2==0 else 'top'))
        for x in axes:v.put(x,y,z,slab(AGED,'bottom' if distance%2==0 else 'top'))
        for x in [4,35]:v.box(x,14,z if 35<=z<=54 else max(35,min(54,z)),x,y-1,z if 35<=z<=54 else max(35,min(54,z)),PALE)
    # Raised monitor: uninterrupted glass segments bounded only by the real primary posts.
    for z in [41,48]:
        v.box(4,18,z,35,20,z,GLASS)
        for x in axes:v.box(x,18,z,x,20,z,WOOD)
    for x in [4,35]:
        v.box(x,18,42,x,20,47,PALE)
    v.box(3,21,40,36,21,49,slab(COPPER,'top'))
    ring(v,(3,40,36,49),21,slab(AGED,'top'))
    v.box(5,22,43,34,22,46,slab(COPPER))
    for x in [11,19,27]:
        for z in [41,48]:lamp(v,x,16,z,True)
    v.path((6,36,8,43),5,'sorting public entry')
    v.path((5,43,34,47),5,'five-wide sorting cross aisle')
    for a in [14,22,30]:v.path((a,36,a+2,42),5,'sorting front bay approach')
    v.path((20,48,22,53),5,'sorting rear doorway approach')
    v.reserve('唯一主信息柜',[5,6,37,8,8,39])
    v.reserve('入口值班与仓库查询空位',[9,6,37,10,8,40])
    v.reserve('分拣北侧设备带',[12,6,37,17,10,40])
    v.reserve('分拣南侧设备带',[6,6,50,17,10,52])
    v.reserve('包装补给暂存空位',[28,6,49,33,10,52])
    v.zone('高侧窗民生分拣厅',[4,35,35,54])

def supply_bays(v):
    v.box(36,5,35,60,5,54,'smooth_stone')
    shell(v,(36,35,60,54),6,7,STONE)
    shell(v,(36,35,60,54),8,11,PALE)
    for x in [36,44,52,60]:
        for z in [35,54]:column(v,x,z,5,12)
    for x in [44,52]:v.box(x,6,36,x,11,53,PALE)
    for i,a in enumerate([38,46,54]):
        v.box(a,6,35,a+3,9,35,'air')
        v.box(a-1,10,34,a+4,11,34,WHITE)
        v.put(a-1,10,33,ORANGE);v.put(a-1,11,33,ORANGE)
        v.box(a,11,33,a+2,11,33,DARK)
        lamp(v,a+1,10,35,True)
        window(v,'z',54,a,a+3,8,10)
        v.path((a,36,a+2,51),5,'supply room '+str(i+1)+' aisle')
        v.reserve(['口粮仓留空','工装仓留空','灯具仓留空'][i],[a,6,47,a+4,9,52])
    for z in range(34,56):
        n=min(z-34,55-z);y=12+n//3
        v.box(36,y,z,61,y,z,slab(COPPER,'top' if n%3==2 else 'bottom'))
        for x in [36,44,52,60]:v.put(x,y,z,slab(AGED,'top' if n%3==2 else 'bottom'))
        for x in [36,60]:v.box(x,12,max(35,min(54,z)),x,y-1,max(35,min(54,z)),PALE)
    v.box(36,16,44,61,16,45,slab(COPPER))
    # Internal connection from sorting to the first warehouse; other rooms have their own doors.
    v.box(35,5,43,36,5,45,'smooth_stone')
    v.box(35,6,43,36,9,45,'air')
    v.path((32,43,40,45),5,'sorting to supply room link')
    v.zone('三格成品补给仓',[36,35,60,54])

def annex(v):
    v.box(43,5,10,62,5,25,'smooth_stone')
    shell(v,(43,10,62,25),6,7,STONE)
    shell(v,(43,10,62,25),8,11,WHITE)
    for x in [43,50,54,62]:
        for z in [10,25]:column(v,x,z,5,11,False)
    for z in [10,18,25]:
        for x in [43,62]:column(v,x,z,5,11,False)
    for a,b in [(45,49),(55,60)]:window(v,'z',10,a,b,6,9)
    for a,b in [(12,16),(20,23)]:
        for x in [43,62]:window(v,'x',x,a,b,7,9)
    door(v,'z',10,51)
    v.box(44,6,20,61,10,20,PALE)
    v.box(51,6,20,53,9,20,'air')
    # Auxiliary registration and manual-inspection support room share this low annex.
    door(v,'x',43,22,5,'west')
    v.box(42,12,9,63,12,26,slab(COPPER,'top'))
    v.box(44,13,12,61,13,23,slab(COPPER))
    v.box(44,10,9,61,11,9,WHITE)
    v.box(44,10,8,49,11,8,ORANGE)
    v.box(45,11,7,47,11,7,WHITE)
    v.box(51,11,8,60,11,8,DARK)
    v.box(49,9,7,55,9,9,slab('polished_andesite'))
    for x in [49,55]:lamp(v,x,8,9,True)
    for x,z in [(45,14),(60,14),(48,23),(58,23)]:lamp(v,x,11,z,True)
    v.path((51,11,53,24),5,'registration hall to rear office')
    v.path((44,22,53,24),5,'inspection support room aisle')
    v.reserve('已有注册模块终端预留',[45,6,13,48,8,16])
    v.reserve('候办与辅助登记空位',[56,6,13,60,8,17])
    v.reserve('室内检验设备空位',[45,6,21,48,8,21])
    v.reserve('后间办公空位',[56,6,22,60,8,24])
    v.zone('玻璃登记前厅与检验后间',[43,10,62,25])

def inspection_loggia(v):
    # L-shaped canopy connects the annex, public circulation and warehouse frontage.
    v.box(35,11,23,42,11,34,slab(COPPER,'top'))
    v.box(35,11,31,61,11,34,slab(COPPER,'top'))
    for x,z in [(35,23),(42,26),(35,29),(42,29),(35,34),(44,32),(52,32),(60,32)]:
        column(v,x,z,5,10)
    v.box(35,10,23,35,10,34,BZ)
    v.box(35,10,31,61,10,31,BX)
    for x in [36,45,53]:
        v.box(x,10,30,x+2,10,30,ORANGE)
        v.put(x+3,10,30,WHITE)
    for x,z in [(35,25),(42,25),(45,31),(53,31),(60,33)]:lamp(v,x,9,z,True)
    v.box(42,11,22,43,11,25,slab(COPPER,'top'))
    v.path((37,23,40,33),5,'covered inspection corridor')
    v.path((36,33,59,34),5,'warehouse front covered route')
    v.path((40,22,42,24),5,'annex side entry approach')
    v.reserve('人工验收廊设备空位',[36,6,25,36,8,28])
    v.reserve('人工验收长廊留空',[46,6,32,50,8,32])
    v.zone('L形开放验收廊',[35,23,61,34])

def entry_steps(v):
    # Turn the picture's downward front steps into a supported landing with a real floor.
    v.box(47,0,0,56,1,2,STONE)
    v.box(47,2,0,56,2,2,TRIM)
    v.box(47,3,0,56,8,2,'air')
    rail(v,(47,0,56,2),3,lambda x,z:z==2 and 50<=x<=52)
    for i in range(4):
        y,z=2+i,3+i
        v.box(50,0,z,52,y-1,z,STONE)
        v.box(50,y,z,52,y,z,stair('stone_brick','south'))
        v.box(50,y+1,z,52,8,z,'air')
        for x in [49,53]:
            v.box(x,0,z,x,y,z,STONE)
            v.box(x,y+1,z,x,6,z,'air')
            v.put(x,y+1,z,'iron_bars')
        v.path((50,z,52,z),y,'front public boarding stairs')
    for x in [46,57]:v.box(x,6,0,x,6,5,'iron_bars')
    v.path((48,1,55,1),2,'lower boarding landing')
    v.path((50,7,53,9),5,'front annex landing')
    v.zone('前侧登临平台与短梯',[47,0,56,6])

def apron(v):
    v.box(5,5,4,29,5,28,'gray_concrete')
    ring(v,(5,4,29,28),5,WHITE)
    for x in [12,21]:v.box(x,5,10,x+1,5,22,WHITE)
    v.box(14,5,15,20,5,17,WHITE)
    for x,z in [(5,4),(29,4),(5,28),(29,28)]:v.put(x,5,z,'sea_lantern')
    for x,z in [(6,5),(28,5),(6,27),(28,27)]:v.put(x,5,z,ORANGE)
    for a,b,label in [(7,14,'装载设备空位'),(20,27,'卸载设备空位')]:
        for x in range(a,b+1):
            for z in range(30,33):
                if x in [a,b] or z in [30,32]:v.put(x,5,z,'yellow_terracotta' if (x+z)%4<2 else DARK)
        v.reserve(label,[a,6,30,b,9,32])
    v.path((1,3,3,34),5,'H west public bypass')
    v.path((30,3,33,34),5,'H east public bypass')
    v.path((4,1,44,3),5,'front public cross path')
    v.path((4,33,34,34),5,'depot public forecourt')
    v.reserve('25×25 共用航空作业面',[5,6,4,29,31,28])
    v.zone('共用 H 民生货运甲板',[5,4,29,28])
    assert not np.any(v.a[6:,4:29,5:30]),'H airspace stays open'

def create(jar):
    v=V(W,D,jar,'station','云港民生集配站 · SPL 悬空一体式')
    foundation(v);sorting_hall(v);supply_bays(v);annex(v);inspection_loggia(v);entry_steps(v);apron(v)
    v.levels=[2,5];v.entry=[6,5,34]
    return v.finish()

def platform(v,jar):
    p=V(35,35,jar,'cargo_platform','云港民生集配站 · 共用甲板编辑组件')
    p.a=v.a[:,:35,:35].copy();p.a[10:]=0
    p.names=list(v.names);p.ids=dict(v.ids);p.levels=[5];p.entry=[31,5,33]
    p.zone('25×25 共用 H 平台',[5,4,29,28])
    for r in v.reserves:
        if r['label'] in ['装载设备空位','卸载设备空位','25×25 共用航空作业面']:p.reserve(r['label'],r['box'])
    return p.finish()

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');a=p.parse_args()
    v=create(a.jar);pad=platform(v,a.jar)
    for obj in [v,pad]:
        if (a.output/(obj.name+'.nbt')).exists() and not a.overwrite:raise SystemExit('Explicit --overwrite required')
    rows=[v.save(a.output),pad.save(a.output)];rows[0]['pad_origin']=[0,0,0]
    a.work.mkdir(parents=True,exist_ok=True)
    (a.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in rows],ensure_ascii=False))

if __name__=='__main__':main()
