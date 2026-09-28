"""Author the single-reference VBS conservatory station; export once, no readback."""
import argparse, json, math
from pathlib import Path
import numpy as np
from blocks import V, ring, rail, shell, slab, stair, lamp

W,D=72,55
WHITE='smooth_quartz'
STONE='stone_bricks'
TRIM='polished_andesite'
GLASS='glass'
WOOD='stripped_dark_oak_log[axis=y]'

def pane(axis):
    return 'glass_pane['+('north=false,east=true,south=false,west=true' if axis=='z' else 'north=true,east=false,south=true,west=false')+',waterlogged=false]'

def doors(v,x,z,floor=5,face='north'):
    v.box(x,floor+1,z,x+1,floor+3,z,'air')
    for n in range(2):
        for y,half in [(floor+1,'lower'),(floor+2,'upper')]:
            v.put(x+n,y,z,f'dark_oak_door[facing={face},half={half},hinge={"left" if n==0 else "right"},open=false,powered=false]')
        v.put(x+n,floor+3,z,GLASS)

def suspended_deck(v):
    # Thin inhabited deck on a visible crossed beam grid and shallow brackets.
    v.box(0,3,2,71,3,53,STONE)
    v.box(0,4,2,71,4,53,'smooth_stone')
    v.box(38,3,0,71,4,1,STONE)
    v.box(21,3,0,31,4,1,STONE)
    for x in [2,10,18,26,34,42,50,58,66,70]:
        v.box(x,2,3,x,2,52,'polished_deepslate')
    for z in [3,11,23,35,47,52]:
        v.box(1,2,z,70,2,z,'polished_deepslate')
    # Perimeter supports carry beams; lamps are inset into their ends.
    support=[]
    for x in [2,10,18,26,34,42,50,58,66,70]:
        support.extend([(x,3),(x,52)])
    for z in [11,23,35,47]:support.extend([(1,z),(70,z)])
    for x,z in support:
        v.box(max(0,x-1),1,max(0,z-1),min(71,x+1),2,min(54,z+1),STONE)
        v.put(x,0,z,TRIM)
        v.put(x,1,z,'chiseled_stone_bricks')
    for z in range(2,54):
        for x in range(W):
            if x in [0,71] or z in [2,53]:v.put(x,4,z,TRIM)
    # The front vestibule approach projects two blocks from the deck edge.
    v.box(22,4,0,30,4,4,'smooth_stone')
    rail(v,(0,2,71,53),5,lambda x,z:z==2 and (22<=x<=30 or x>=38))
    rail(v,(38,0,71,2),5,lambda x,z:z==2)
    for x,z in [(0,2),(0,11),(0,23),(0,35),(0,47),(0,53),(18,2),(34,2),
                (38,0),(50,0),(62,0),(71,0),(71,12),(71,26),(71,39),(71,53),(18,53),(36,53),(54,53)]:
        v.put(x,5,z,STONE);v.put(x,6,z,slab('stone_brick'));lamp(v,x,7,z)
    for x,z in [(2,3),(18,3),(34,3),(50,3),(66,3),(1,23),(1,47),(70,23),(70,47),(18,52),(50,52)]:
        lamp(v,x,0,z,True)
    # Paving joints and flush path lighting do not become obstacles.
    for x in [2,35,37,68]:v.box(x,4,3,x,4,52,'andesite')
    for z in [3,8,31,51]:v.box(2,4,z,69,4,z,'andesite')
    for x,z in [(21,4),(31,4),(35,12),(35,20),(35,29),(40,31),(49,31),(58,31),(68,32),(68,43)]:
        v.put(x,4,z,'sea_lantern')

def greenhouse(v,x1,x2,eave,label):
    z1,z2=11,47
    v.box(x1,5,z1,x2,5,z2,'smooth_stone')
    shell(v,(x1,z1,x2,z2),6,6,'dark_oak_planks')
    for x in [x1,x2]:
        v.box(x,7,z1+1,x,eave-1,z2-1,pane('x'))
    for z in [z1,z2]:v.box(x1+1,7,z,x2-1,eave-1,z,pane('z'))
    # Six clear longitudinal bays. One-block ribs, intermediate thin mullions.
    for z in range(z1,z2+1,6):
        for x in [x1,x2]:
            v.box(x,5,z,x,eave,z,WHITE)
            v.put(x,5,z,TRIM)
    for z in range(z1+3,z2,6):
        for x in [x1,x2]:v.box(x,7,z,x,eave-1,z,'iron_bars')
    for x in [x1,x2]:
        v.box(x,eave,10,x,eave,48,TRIM)
        v.box(x,6,11,x,6,47,WOOD)
        for z in range(14,47,6):lamp(v,x,9,z,True)
    # Roof rise 3/4 per block avoids enlarging the whole nave for roof detail.
    for x in range(x1-1,x2+2):
        inset=min(x-(x1-1),(x2+1)-x)
        y=eave+1+math.ceil(inset*.75)
        v.box(x,y,10,x,y,48,GLASS)
        for z in range(11,48,6):v.put(x,y,z,WHITE)
        for z in [10,48]:v.put(x,y,z,WHITE)
        if x1<x<x2:
            for z in [11,47]:v.box(x,eave,z,x,y-1,z,pane('z'))
    center=(x1+x2)//2;ridge=eave+7
    v.box(center,ridge+1,10,center,ridge+1,48,slab('stone_brick'))
    for z in [11,23,35,47]:
        v.put(center,ridge+1,z,TRIM)
        v.put(center,ridge+2,z,'end_rod[facing=up]')
    for x in range(x1+3,x2,3):
        top=eave+math.ceil(min(x-x1+1,x2+1-x)*.75)
        for z in [11,47]:v.box(x,7,z,x,top,z,'iron_bars')
    for z in [11,47]:
        v.box(x1+1,9,z,x2-1,9,z,'iron_bars')
        v.box(x1+1,12,z,x2-1,12,z,'iron_bars')
    # Empty built-in basin borders, not planted or furnished cultivation devices.
    for bx1,bx2 in [(x1+2,x1+4),(x2-4,x2-2)]:
        for bz1,bz2 in [(17,26),(32,42)]:
            ring(v,(bx1,bz1,bx2,bz2),6,slab('smooth_quartz'))
            v.box(bx1+1,5,bz1+1,bx2-1,5,bz2-1,'dirt')
    v.path((center-1,12,center+1,46),5,label+' central aisle')
    v.reserve(label+'西侧空床',[x1+2,7,17,x1+4,10,26])
    v.reserve(label+'东侧空床',[x2-4,7,32,x2-2,10,42])
    v.zone(label,[x1,11,x2,47])

def greenhouse_links(v):
    # Shared wall remains a real structural line; three lateral doors join the halls.
    for z in [13,28,44]:
        v.box(18,6,z,18,9,z+2,'air')
        v.path((16,z,20,z+2),5,'inter-nave cross aisle')
    # The ecology hall and laboratory can be entered through one front lobby.
    v.box(20,5,5,30,5,13,'smooth_stone')
    shell(v,(22,6,29,12),6,8,WHITE)
    for x in [22,29]:
        v.box(x,6,8,x,9,10,pane('x'))
        for z in [6,12]:v.box(x,5,z,x,10,z,WHITE)
    doors(v,25,6)
    for x in [23,28]:v.box(x,7,5,x,9,5,'lime_terracotta')
    v.box(24,9,5,27,9,5,WHITE)
    v.box(23,10,5,28,10,6,slab('smooth_quartz'))
    for x in range(21,31):
        y=10+min(x-21,30-x)//2
        v.box(x,y,6,x,y,13,GLASS)
        for z in [6,12]:v.put(x,y,z,WHITE)
    v.box(24,6,11,27,9,12,'air')
    v.box(24,5,5,27,5,5,stair('smooth_quartz','south'))
    v.box(31,5,6,31,5,8,stair('smooth_quartz','west'))
    for x in [22,29]:lamp(v,x,8,5,True)
    v.path((25,7,26,16),5,'lobby to eastern nave')
    v.path((24,5,27,5),5,'lobby entry steps')
    v.path((31,6,31,8),5,'lobby side step')
    v.reserve('唯一主信息柜',[23,6,8,24,8,9])
    v.reserve('仓库查询终端',[27,6,8,28,8,9])
    v.zone('营业入口玻璃前室',[22,6,29,12])
    # Ground-floor connector joins the east nave to the clean service wing.
    v.box(32,5,40,41,5,47,'smooth_stone')
    shell(v,(32,40,41,47),6,10,WHITE)
    for z in [40,47]:v.box(34,7,z,39,9,z,pane('z'))
    v.box(31,11,39,42,11,48,'stone_bricks')
    ring(v,(31,39,42,48),12,slab('smooth_quartz'))
    for x in [32,41]:v.box(x,6,42,x,9,44,'air')
    v.path((31,42,44,44),5,'greenhouse to service wing')

def ribbon(v,axis,k,a,b):
    if axis=='z':
        v.box(a,8,k,b,9,k,'light_gray_stained_glass')
        v.box(a,7,k,b,7,k,slab('polished_andesite','top'))
        for x in range(a+3,b,4):v.box(x,8,k,x,9,k,WHITE)
    else:
        v.box(k,8,a,k,9,b,'light_gray_stained_glass')
        v.box(k,7,a,k,7,b,slab('polished_andesite','top'))
        for z in range(a+3,b,4):v.box(k,8,z,k,9,z,WHITE)

def medical_wing(v):
    v.box(40,5,34,67,5,49,'smooth_stone')
    shell(v,(40,34,67,49),6,11,WHITE)
    # Raised rear corner makes the L return leg visible above the connector.
    shell(v,(40,40,47,49),12,13,WHITE)
    for x in [40,47,54,60,67]:
        for z in [34,49]:
            v.box(x,5,z,x,11,z,'quartz_pillar[axis=y]')
            v.put(x,5,z,TRIM)
    for z in [34,41,49]:
        v.box(67,5,z,67,11,z,'quartz_pillar[axis=y]')
    ribbon(v,'z',34,42,48);ribbon(v,'z',34,57,59);ribbon(v,'z',34,63,65)
    ribbon(v,'z',49,49,58);ribbon(v,'x',67,36,39);ribbon(v,'x',67,43,47)
    for a,b in [(43,46),(57,59),(63,65)]:v.box(a,7,34,b,7,34,'lime_terracotta')
    # Medical storage rooms and separate sample reception share a front passage.
    v.box(48,6,40,48,11,48,WHITE)
    v.box(54,6,40,54,11,48,WHITE)
    for x in [48,54]:v.box(x,6,41,x,8,43,'air')
    v.box(60,6,35,60,11,48,WHITE)
    v.box(60,6,36,60,8,38,'air')
    v.box(61,6,41,66,11,41,WHITE)
    doors(v,63,41)
    doors(v,51,34);doors(v,63,34)
    for x in [51,63]:
        v.box(x-1,5,33,x+2,5,33,stair('smooth_quartz','south'))
        v.box(x-1,9,33,x+2,9,33,slab('smooth_quartz'))
        for dx in [-1,2]:lamp(v,x+dx,8,33,True)
    # Close the raised-corner rear roof; its leading face has a narrow rooflight.
    v.box(39,12,33,68,12,50,'stone_bricks')
    ring(v,(39,33,68,50),13,slab('stone_brick'))
    v.box(41,12,41,46,12,48,'air')
    v.box(39,14,39,48,14,50,'stone_bricks')
    ring(v,(39,39,48,50),15,slab('stone_brick'))
    v.box(41,13,40,46,13,40,'light_gray_stained_glass')
    # Front/back fascias and discreet corner piers articulate the low long wing.
    for x in range(39,69):
        for z in [33,50]:v.put(x,11,z,slab('smooth_quartz','top'))
    for x,z in [(39,33),(68,33),(68,50),(54,50)]:
        v.put(x,13,z,TRIM);v.put(x,14,z,slab('stone_brick'))
    # Access from laboratory into the shared connector, cleared after wing walls.
    v.box(40,6,42,40,9,44,'air')
    v.path((41,35,59,38),5,'medical front corridor')
    v.path((61,35,65,38),5,'sample reception')
    v.path((63,42,64,48),5,'separated sample inner room')
    v.path((41,42,58,43),5,'medical rear transverse route')
    v.zone('医疗制剂与洁净仓翼',[40,34,59,49])
    v.zone('样本与种群接收区',[60,34,67,49])
    v.reserve('普通药品空位',[50,6,45,53,9,48])
    v.reserve('避光制剂空位',[56,6,45,58,9,48])
    v.reserve('样本接收设备空位',[62,6,36,64,8,38])
    v.reserve('种群与样本分隔空位',[65,6,43,66,9,48])

def roof_access(v):
    # Stair is inside the medical wing, rearward ascent from the shared corridor.
    # It occupies the narrow eastern edge of the medicine zone, keeping rear doors free.
    for n in range(8):
        y,z=5+n,36+n
        v.box(56,max(5,y-1),z,58,y-1,z,STONE)
        v.box(56,y,z,58,y,z,stair('stone_brick','south'))
        v.box(56,y+1,z,58,y+2,z,'air')
        if n>1:
            v.put(55,y,z,TRIM);v.put(55,y+1,z,'iron_bars')
            v.put(59,y,z,TRIM);v.put(59,y+1,z,'iron_bars')
        v.path((56,z,58,z),y,'internal roof stair')
    v.box(55,12,44,59,12,47,'stone_bricks')
    v.box(55,13,44,59,14,47,'air')
    rail(v,(55,40,59,47),13,lambda x,z:z in [40,47])
    # Maintain open headroom for the final stair steps through the flat roof.
    v.box(56,12,40,58,12,42,'air')
    v.box(56,13,40,58,14,44,'air')
    v.path((56,44,58,47),12,'roof exit landing')
    # A short external stair on the main roof reaches the two-block-higher corner.
    for n in range(3):
        y,z=12+n,37+n
        v.box(43,12,z,45,y,z,STONE)
        v.box(43,y,z,45,y,z,stair('stone_brick','south'))
        for x in [42,46]:v.put(x,y,z,TRIM);v.put(x,y+1,z,'iron_bars')
        v.path((43,z,45,z),y,'roof corner stair')
    v.box(43,15,39,45,16,41,'air')
    v.path((43,40,45,43),14,'raised roof landing')
    v.levels=[4,5,12,14]

def landscaping_frames(v):
    # Architectural empty troughs match the reference; plants are left for furnishing.
    for rect in [(3,7,19,9),(2,14,3,44),(33,15,34,28),(33,34,34,38)]:
        ring(v,rect,5,slab('stone_brick'))
    for rect in [(21,3,23,4),(29,3,31,4)]:ring(v,rect,5,slab('smooth_quartz'))
    v.path((22,2,30,2),4,'front public deck')
    v.path((24,3,28,4),4,'vestibule approach')
    v.path((35,4,37,38),4,'main public walk outside greenhouse')
    v.path((32,7,37,7),4,'lobby to public walk')
    v.path((36,30,68,32),4,'pad to medical wing bypass')

def apron(v):
    v.box(39,4,4,63,4,28,'gray_concrete')
    ring(v,(39,4,63,28),4,'white_concrete')
    for x in [46,55]:v.box(x,4,10,x+1,4,22,'white_concrete')
    v.box(48,4,15,54,4,17,'white_concrete')
    for x,z in [(39,4),(63,4),(39,28),(63,28)]:v.put(x,4,z,'sea_lantern')
    # Equipment patches are outside the pad; no duplicated working surface.
    for z,label in [(7,'装载设备位'),(20,'卸载设备位')]:
        ring(v,(66,z,69,z+4),4,'yellow_terracotta')
        v.reserve(label,[66,5,z,69,8,z+4])
    v.path((64,3,65,30),4,'platform equipment-side bypass')
    v.reserve('25×25共用货柜作业面',[39,5,4,63,27,28])
    v.zone('共用H收发平台',[39,4,63,28])
    assert not np.any(v.a[5:,4:29,39:64]),'H pad has open airspace'

def create(jar):
    v=V(W,D,jar,'station','绿洲生物工程站 · VBS 悬空一体式')
    suspended_deck(v)
    greenhouse(v,4,18,12,'生态模块玻璃厅')
    greenhouse(v,18,32,11,'培养与检测玻璃厅')
    greenhouse_links(v);medical_wing(v);roof_access(v);landscaping_frames(v);apron(v)
    # Reserve upper room space outside the maintenance stair's footprint.
    v.reserves=[r for r in v.reserves if r['label']!='避光制剂空位']
    v.reserve('避光制剂空位',[55,6,46,58,9,48])
    # The rear cross-route turns around the stair, rather than passing through it.
    v.routes=[r for r in v.routes if r[2] not in ['medical front corridor','medical rear transverse route']]
    v.path((41,35,54,38),5,'medical public passage')
    v.path((41,42,53,43),5,'medical rear cross passage')
    v.path((55,35,59,35),5,'front route across stair entrance')
    v.path((61,35,65,38),5,'east sample front passage')
    v.entry=[25,4,4]
    return v.finish()

def platform(v,jar):
    p=V(34,31,jar,'cargo_platform','绿洲生物工程站 · 平台编辑组件')
    p.a=v.a[:,:31,38:72].copy();p.names=list(v.names);p.ids=dict(v.ids)
    p.levels=[4];p.entry=[0,4,30]
    p.zone('25×25 共用H平台',[1,4,25,28])
    for r in v.reserves:
        if r['label'] in ['装载设备位','卸载设备位','25×25共用货柜作业面']:
            b=r['box'];p.reserve(r['label'],[b[0]-38,b[1],b[2],b[3]-38,b[4],b[5]])
    return p.finish()

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');a=p.parse_args()
    v=create(a.jar);pad=platform(v,a.jar)
    for obj in [v,pad]:
        if (a.output/(obj.name+'.nbt')).exists() and not a.overwrite:raise SystemExit('Explicit --overwrite required')
    rows=[v.save(a.output),pad.save(a.output)];rows[0]['pad_origin']=[38,0,0]
    a.work.mkdir(parents=True,exist_ok=True)
    (a.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in rows],ensure_ascii=False))

if __name__=='__main__':main()
