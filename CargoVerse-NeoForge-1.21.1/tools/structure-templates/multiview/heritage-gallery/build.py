"""REX timber merchant gallery and sunken cellar, drawn from one master board."""
import argparse,json
from pathlib import Path
import numpy as np
from blocks import V,ring,rail,shell,slab,stair,lamp

W,D=70,58
STONE='stone_bricks'
TRIM='polished_andesite'
PALE='calcite'
WOOD='dark_oak_log[axis=y]'
BEAMX='stripped_dark_oak_log[axis=x]'
BEAMZ='stripped_dark_oak_log[axis=z]'
GLASS='light_gray_stained_glass'
DARK='deepslate_tiles'
COPPER='waxed_oxidized_cut_copper'

def timber(v,x,z,lo,hi):
    v.box(x,lo,z,x,hi,z,WOOD)
    v.put(x,lo,z,STONE)

def door(v,axis,k,a,y=6,face=None):
    face=face or ('north' if axis=='z' else 'west')
    for n in range(2):
        x,z=(a+n,k) if axis=='z' else (k,a+n)
        for dy,half in [(1,'lower'),(2,'upper')]:
            v.put(x,y+dy,z,f'dark_oak_door[facing={face},half={half},hinge={"left" if n==0 else "right"},open=false,powered=false]')
        v.put(x,y+3,z,GLASS)

def window(v,axis,k,a,b,lo,hi):
    if axis=='x':
        v.box(k,lo,a,k,hi,b,GLASS)
        v.box(k,lo-1,a,k,lo-1,b,TRIM)
        v.box(k,hi+1,a,k,hi+1,b,BEAMZ)
    else:
        v.box(a,lo,k,b,hi,k,GLASS)
        v.box(a,lo-1,k,b,lo-1,k,TRIM)
        v.box(a,hi+1,k,b,hi+1,k,BEAMX)

def foundation(v):
    # The Y=0..4 part belongs below local ground; no floating pylons or island.
    v.box(0,3,0,W-1,4,D-1,STONE)
    for x in range(W):
        for z in range(D):
            v.put(x,5,z,'andesite' if (x*17+z*31)%19<3 else 'smooth_stone')
    ring(v,(0,0,W-1,D-1),5,TRIM)
    for r in [(4,16,28,51),(29,37,65,53)]:
        x1,z1,x2,z2=r
        v.box(x1,0,z1,x2,5,z2,STONE)
    # Low street edge opens onto the main public approach and rear access.
    ring(v,(0,0,W-1,D-1),6,slab('stone_brick'),lambda x,z:z==0 and 12<=x<=19 or z==57 and 31<=x<=34)
    for x,z in [(1,1),(31,1),(68,1),(68,35),(68,56),(1,56),(1,27)]:
        v.put(x,6,z,STONE);v.put(x,7,z,slab('polished_andesite'));lamp(v,x,8,z)
    for x in [31,34,63]:v.box(x,5,3,x,5,35,TRIM)
    for z in [3,34]:v.box(31,5,z,68,5,z,TRIM)

def gallery(v):
    v.box(4,6,16,28,6,51,'spruce_planks')
    shell(v,(4,16,28,51),7,9,STONE)
    shell(v,(4,16,28,51),10,15,PALE)
    # Five seven-block structural bays on each long elevation.
    for z in [16,23,30,37,44,51]:
        for x in [4,28]:
            timber(v,x,z,6,16)
            v.box(x-1,6,z-1,x+1,7,z+1,STONE)
            v.put(x,8,z,TRIM)
        for x in [9,22]:timber(v,x,z,6,18)
        v.box(4,16,z,28,16,z,BEAMX)
        # Timber braces belong to roof structure, not glazing.
        for i in range(3):
            v.put(9+i,17+i,z,BEAMX)
            v.put(22-i,17+i,z,BEAMX)
        if z not in [16,51]:
            lamp(v,9,15,z,True);lamp(v,22,15,z,True)
    for a in [18,25,32,39,46]:
        for x in [4,28]:window(v,'x',x,a,a+3,9,14)
    for x in [4,28]:v.box(x,15,17,x,15,50,BEAMZ)
    for x in [9,22]:v.box(x,18,16,x,18,51,BEAMZ)
    # Local stone and brick repairs retain a coherent wall, not a ruined floor.
    for x,z in [(4,21),(28,34),(4,42),(28,49)]:
        v.put(x,8,z,'mossy_stone_bricks');v.put(x,7,z,'cracked_stone_bricks')
    # Gable faces follow the actual roof slope; the tall centre is a single volume.
    for x in range(4,29):
        top=15+min(x-3,29-x)
        for z in [16,51]:v.box(x,16,z,x,top,z,PALE)
    for z in [16,51]:
        for a,b,lo,hi in [(6,8,9,14),(11,13,10,19),(15,17,12,24),(19,21,10,19),(24,26,9,14)]:
            window(v,'z',z,a,b,lo,hi)
        for x in [10,14,18,22]:timber(v,x,z,7,15+min(x-3,29-x))
        v.box(5,16,z,27,16,z,BEAMX)
        v.box(11,21,z,21,21,z,BEAMX)
        for i in range(5):
            v.put(10+i,22+i,z,BEAMX);v.put(22-i,22+i,z,BEAMX)
    # Steep slate roof with actual stair blocks and a raised wooden verge.
    for x in range(3,30):
        y=16+min(x-3,29-x)
        material=stair('deepslate_tile','east' if x<16 else 'west') if x!=16 else 'deepslate_tiles'
        v.box(x,y,14,x,y,53,material)
        for z in [14,53]:
            v.put(x,y,z,'dark_oak_planks' if x==16 else stair('dark_oak','east' if x<16 else 'west'))
        for z in [15,30,44,52]:
            v.put(x,y,z,stair('polished_deepslate','east' if x<16 else 'west') if x!=16 else 'polished_deepslate')
    v.box(16,30,14,16,30,53,slab('deepslate_tile'))
    for z in [14,53]:v.put(16,30,z,'dark_oak_planks');lamp(v,16,31,z)
    for x in [3,29]:
        v.box(x,15,14,x,15,53,BEAMZ)
        for z in [17,24,31,38,45,51]:lamp(v,x,14,z,True)
    # Back negotiation room; no fictitious upper floor or fitted exhibition furniture.
    v.box(5,7,44,27,10,44,PALE)
    v.box(5,11,44,27,11,44,BEAMX)
    v.box(15,7,44,17,10,44,'air')
    v.box(15,12,44,17,15,44,GLASS)
    v.path((15,17,17,49),6,'gallery main aisle')
    v.path((10,40,22,42),6,'gallery cross aisle')
    v.reserve('唯一主信息柜／入口接待',[11,7,18,13,9,20])
    v.reserve('西侧珍品展示空位',[5,7,25,8,10,35])
    v.reserve('东侧珍品展示空位',[24,7,35,27,10,39])
    v.reserve('后部洽谈空位',[11,7,46,14,10,49])
    v.zone('通高珍品展厅及后洽谈间',[4,16,28,51])

def porch(v):
    v.box(11,5,10,21,6,16,STONE)
    v.box(12,6,11,20,6,15,'smooth_stone')
    for x in [11,21]:
        timber(v,x,11,6,11)
        v.box(x,6,10,x,7,11,STONE)
        lamp(v,x,10,10,True)
    v.box(11,11,11,21,11,11,BEAMX)
    for x in [11,21]:v.box(x,11,11,x,11,16,BEAMZ)
    for x in range(10,23):
        y=11+min(x-10,22-x)//2
        mat=slab('deepslate_tile','bottom' if x%2==0 else 'top')
        v.box(x,y,9,x,y,16,mat)
        v.put(x,y,9,slab('dark_oak','bottom' if x%2==0 else 'top'))
    v.box(14,11,10,18,12,10,'dark_oak_planks')
    v.box(14,11,9,18,11,9,'stripped_oak_log[axis=x]')
    lamp(v,16,13,9)
    door(v,'z',16,15)
    for x in range(13,20):v.put(x,5,9,slab('stone_brick','top'));v.put(x,6,10,stair('stone_brick','south'))
    for x in [12,20]:
        v.box(x,6,10,x,6,14,STONE)
        v.box(x,7,10,x,7,14,'dark_oak_fence[north=true,south=true,east=false,west=false,waterlogged=false]')
    v.path((14,11,18,15),6,'gallery front porch')
    v.path((13,2,19,8),5,'gallery street approach')

def cellar(v):
    v.box(4,0,16,28,1,33,STONE)
    v.box(5,2,17,27,5,32,'air')
    v.box(5,1,17,27,1,32,'polished_andesite')
    for z in [18,25,32]:
        # Shallow stone-rib ceiling with a four-block centre clearance.
        for x in range(5,28):
            y=3 if x in [5,27] else 4 if x in [6,26] else 5
            v.put(x,y,z,slab('tuff_brick','top'))
        for x in [5,27]:v.box(x,2,z,x,3,z,'tuff_bricks')
    for z in [20,29]:
        for x in [7,25]:lamp(v,x,5,z,True)
    # Open-front lightwell is right of the main porch in the adopted main view.
    v.box(22,1,7,26,5,16,'air')
    v.box(22,0,7,26,0,16,STONE)
    for x in [21,27]:
        v.box(x,1,7,x,6,16,STONE)
        v.box(x,7,7,x,7,15,'dark_oak_fence[north=true,south=true,east=false,west=false,waterlogged=false]')
    for i in range(5):
        y,z=5-i,8+i
        v.box(23,1,z,25,y-1,z,STONE)
        v.box(23,y,z,25,y,z,stair('stone_brick','north'))
        v.path((23,z,25,z),y,'cellar exterior descending stairs')
    v.box(22,1,13,26,1,15,TRIM)
    v.box(23,2,16,25,4,16,'air')
    door(v,'z',16,23,1)
    for x in [21,27]:lamp(v,x,8,8)
    lamp(v,26,4,15,True)
    v.path((23,13,25,15),1,'cellar lightwell landing')
    v.path((14,19,17,31),1,'cellar centre aisle')
    v.path((14,21,24,23),1,'cellar entry cross aisle')
    # A second real access rises indoors to the gallery. Clear the floor only over the flight.
    for i in range(6):
        y,z=1+i,26+i
        v.box(23,y+1,z,25,y+3,z,'air')
        v.box(23,1,z,25,y-1,z,STONE)
        v.box(23,y,z,25,y,z,stair('stone_brick','south'))
        for x in [22,26]:v.put(x,y+1,z,'iron_bars')
        v.path((23,z,25,z),y,'cellar to gallery internal stairs')
    v.box(23,6,32,25,6,33,'spruce_planks')
    v.box(23,7,32,25,8,33,'air')
    v.path((23,32,25,33),6,'cellar upper landing')
    # Guard the opening at gallery level without sealing either end.
    for x in [22,26]:v.box(x,7,26,x,7,31,'iron_bars')
    v.box(23,7,25,25,7,25,'iron_bars')
    v.reserve('酒藏西侧空位',[7,2,20,11,4,30])
    v.reserve('成品暂存空位',[19,2,18,22,4,20])
    v.zone('下沉酒藏及前部采光井',[4,7,28,33])

def service_wing(v):
    v.box(29,6,37,65,6,53,'spruce_planks')
    shell(v,(29,37,65,53),7,8,STONE)
    shell(v,(29,37,65,53),9,12,PALE)
    for x in [29,35,41,47,53,59,65]:
        for z in [37,53]:
            timber(v,x,z,6,13)
            v.put(x,7,z,TRIM)
        v.box(x,13,37,x,13,53,BEAMZ)
    for x in [29,65]:
        for z in [37,45,53]:timber(v,x,z,6,13)
    for a,b in [(30,32),(37,39),(44,45),(49,51),(56,57),(61,63)]:
        for z in [37,53]:window(v,'z',z,a,b,9,11)
    for a in [39,47]:window(v,'x',65,a,a+3,9,11)
    # Acceptance room and rear secure alcove are separated from restoration/packing.
    v.box(41,7,38,41,12,52,PALE)
    v.box(41,7,43,41,10,45,'air')
    v.box(30,7,49,36,12,49,PALE)
    v.box(36,7,50,36,12,52,PALE)
    v.box(34,7,49,35,9,49,'air')
    for a in [33,46,58]:door(v,'z',37,a)
    # Modest copper gable roof across the long wing, five blocks above eaves.
    for z in range(36,55):
        y=13+min(z-36,54-z)//2
        mat=slab(COPPER,'bottom' if z%2==0 else 'top')
        v.box(29,y,z,66,y,z,mat)
        for x in [29,41,53,66]:v.put(x,y,z,slab('dark_oak','bottom' if z%2==0 else 'top'))
        for x in [29,65]:v.box(x,13,z if 37<=z<=53 else max(37,min(53,z)),x,y-1,z if 37<=z<=53 else max(37,min(53,z)),PALE)
    v.box(29,18,45,66,18,45,slab('waxed_weathered_cut_copper'))
    for x in [29,65]:v.box(x,14,45,x,17,45,WOOD)
    # Two roof lights replace copper over their footprint; panes are uninterrupted glass.
    for a,b in [(44,49),(56,61)]:
        for z in range(39,44):
            y=13+(z-36)//2
            v.box(a,y, z,b,y+1,z,GLASS)
            v.put(a,y+1,z,slab('dark_oak','top'))
            v.put(b,y+1,z,slab('dark_oak','top'))
        for z in [38,44]:
            y=14+(z-36)//2
            v.box(a,y,z,b,y,z,slab('dark_oak'))
    # Shallow court-side canopy supported at real bay posts.
    for x in [29,35,41,53,65]:timber(v,x,34,6,10)
    v.box(29,10,34,65,10,34,BEAMX)
    for z in [34,35,36]:
        y=11 if z<36 else 12
        v.box(28,y,z,66,y,z,slab('deepslate_tile','bottom' if z%2==0 else 'top'))
    v.box(29,6,34,65,6,36,'smooth_stone')
    for x in [30,39,44,51,56,63]:lamp(v,x,10,36,True)
    for x in [33,46,58]:
        v.box(x,6,33,x+1,6,33,stair('stone_brick','south'))
        v.path((x,34,x+1,36),6,'service door porch')
    # The shared passage punches through the gallery wall and its low side roof zone.
    v.box(28,6,42,29,6,45,'spruce_planks')
    v.box(26,7,42,30,10,45,'air')
    v.box(28,11,42,29,11,45,BEAMZ)
    v.path((26,42,40,43),6,'gallery to acceptance')
    v.path((38,43,63,45),6,'service wing shared passage')
    v.path((33,38,34,47),6,'acceptance room approach')
    v.path((46,38,47,51),6,'restoration room approach')
    v.path((58,38,59,51),6,'packing room approach')
    v.reserve('宝石验收工作空位',[30,7,40,32,10,44])
    v.reserve('鉴定间后角储藏',[30,7,50,35,10,52])
    v.reserve('修复工作空位',[43,7,47,49,10,51])
    v.reserve('封装工作空位',[54,7,47,57,10,51])
    v.zone('宝石验收与独立储藏间',[29,37,41,53])
    v.zone('铜顶修复封装翼',[42,37,65,53])

def apron(v):
    v.box(36,5,7,60,5,31,'gray_concrete')
    ring(v,(36,7,60,31),5,'white_concrete')
    for x in [43,52]:v.box(x,5,13,x+1,5,25,'white_concrete')
    v.box(45,5,18,51,5,20,'white_concrete')
    for x,z in [(36,7),(60,7),(36,31),(60,31)]:v.put(x,5,z,'sea_lantern')
    for z,label in [(12,'装载设备空位'),(24,'卸载设备空位')]:
        for x in range(65,68):
            for zz in range(z,z+5):
                if x in [65,67] or zz in [z,z+4]:v.put(x,5,zz,'yellow_terracotta' if (x+zz)%4<2 else 'polished_blackstone')
        v.reserve(label,[65,6,z,67,9,z+4])
    v.path((31,3,34,32),5,'aviation court west public bypass')
    v.path((61,4,63,32),5,'aviation court east public bypass')
    v.path((28,3,67,5),5,'front cross approach')
    v.path((35,32,64,32),5,'service wing outside approach')
    v.reserve('25×25 共用航空作业面',[36,6,7,60,31,31])
    v.zone('共用 H 侧院',[36,7,60,31])
    assert not np.any(v.a[6:,7:32,36:61]),'H needs unobstructed airspace'

def create(jar):
    v=V(W,D,jar,'station','旧世珍品商馆 · REX 地表一体式')
    foundation(v);gallery(v);porch(v);cellar(v);service_wing(v);apron(v)
    v.levels=[1,5,6];v.entry=[15,6,15]
    return v.finish()

def platform(v,jar):
    p=V(40,34,jar,'cargo_platform','旧世珍品商馆 · H 侧院编辑组件')
    p.a=v.a[:,:34,30:70].copy();p.a[10:]=0
    p.names=list(v.names);p.ids=dict(v.ids);p.levels=[5];p.entry=[2,5,3]
    p.zone('25×25 共用 H 平台',[6,7,30,31])
    for r in v.reserves:
        if r['label'] in ['装载设备空位','卸载设备空位','25×25 共用航空作业面']:
            b=r['box'];p.reserve(r['label'],[b[0]-30,b[1],b[2],b[3]-30,b[4],b[5]])
    return p.finish()

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');a=p.parse_args()
    v=create(a.jar);pad=platform(v,a.jar)
    for obj in [v,pad]:
        if (a.output/(obj.name+'.nbt')).exists() and not a.overwrite:raise SystemExit('Explicit --overwrite required')
    rows=[v.save(a.output),pad.save(a.output)];rows[0]['pad_origin']=[30,0,0]
    a.work.mkdir(parents=True,exist_ok=True)
    (a.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in rows],ensure_ascii=False))

if __name__=='__main__':main()
