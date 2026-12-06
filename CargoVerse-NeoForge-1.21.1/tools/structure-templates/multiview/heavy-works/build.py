"""DMC grounded heavy works authored from one reference board; export once."""
import argparse,json,math
from pathlib import Path
import numpy as np
from blocks import V,ring,rail,slab,stair,lamp,wall

W,D=76,64
BRICK='bricks'
STONE='stone_bricks'
TRIM='polished_andesite'
DARK='polished_deepslate'
BLACK='polished_blackstone'
GLASS='light_gray_stained_glass'
YELLOW='yellow_terracotta'

def doors(v,x,z,floor=3,face='north'):
    v.box(x,floor+1,z,x+1,floor+3,z,'air')
    for n in range(2):
        for dy,half in [(1,'lower'),(2,'upper')]:
            v.put(x+n,floor+dy,z,f'dark_oak_door[facing={face},half={half},hinge={"left" if n==0 else "right"},open=false,powered=false]')
        v.put(x+n,floor+3,z,GLASS)

def window(v,axis,k,a,b,lo,hi):
    # Continuous glazing. Seams in the reference are NOT metal mullions.
    if axis=='z':
        v.box(a,lo,k,b,hi,k,GLASS)
        v.box(a,lo-1,k,b,lo-1,k,TRIM)
        v.box(a,hi+1,k,b,hi+1,k,slab('polished_andesite'))
    else:
        v.box(k,lo,a,k,hi,b,GLASS)
        v.box(k,lo-1,a,k,lo-1,b,TRIM)
        v.box(k,hi+1,a,k,hi+1,b,slab('polished_andesite'))

def warning(v,rect,y):
    x1,z1,x2,z2=rect
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            if x in [x1,x2] or z in [z1,z2]:v.put(x,y,z,YELLOW if (x+z)%4<2 else BLACK)

def foundation(v):
    # Grounded, shallow slab, with service edging rather than a floating-island underside.
    v.box(0,0,0,75,0,63,'tuff_bricks')
    v.box(0,1,0,75,1,63,STONE)
    for x in range(W):
        for z in range(D):
            v.put(x,2,z,'andesite' if (x*17+z*31)%19<2 else 'smooth_stone')
    ring(v,(0,0,75,63),2,TRIM)
    for x in [2,36,74]:v.box(x,2,1,x,2,62,TRIM)
    for z in [4,31,62]:v.box(1,2,z,74,2,z,TRIM)
    for x,z in [(2,5),(2,30),(2,61),(12,5),(31,5),(34,31),(48,32),(74,33),(74,61),(47,62)]:
        v.put(x,3,z,STONE);v.put(x,4,z,slab('stone_brick'));lamp(v,x,5,z)
    # Public approach remains open at the south-facing scene edge.
    for rect in [(3,5,13,6),(25,5,33,6),(1,10,2,25)]:ring(v,rect,3,slab('stone_brick'))

def barrel_height(z):
    inset=min(z-32,60-z)
    rise=[0,1,2,3,4,4.5,5,5.5,6,6,6.5,7,7,7,7][inset]
    return 15+int(rise),('top' if rise%1 else 'bottom')

def assembly_hall(v):
    v.box(4,2,33,46,2,59,STONE)
    v.box(4,3,33,46,3,59,'smooth_stone')
    for rect in [(4,33,46,33),(4,59,46,59),(4,34,4,58),(46,34,46,58)]:
        a,c,b,d=rect;v.box(a,4,c,b,15,d,BRICK)
    axes=[4,11,18,25,32,39,46]
    for x in axes:
        for z in [33,59]:
            # The front post at 39 is replaced by the broad equipment-door lintel.
            if z==33 and x==39:continue
            v.box(x,3,z,x,15,z,TRIM)
            v.box(x,3,z-1,x,5,z-1,STONE)
            v.put(x,16,z,slab('polished_deepslate'))
    for z in [33,46,59]:
        for x in [4,46]:v.box(x,3,z,x,15,z,TRIM)
    # Long clerestory bands and separate large ground-level openings remain pure glass.
    for a,b in [(6,9),(13,16),(20,23),(27,30)]:
        window(v,'z',33,a,b,5,9)
    for a,b in [(6,9),(13,16),(20,23),(27,30),(34,37),(41,44)]:
        window(v,'z',59,a,b,5,9)
        window(v,'z',59,a,b,12,14)
        if a<34:window(v,'z',33,a,b,12,14)
    for z1,z2 in [(35,39),(41,44),(49,53),(55,57)]:window(v,'x',4,z1,z2,5,9)
    for z in [33,59]:v.box(5,11,z,45,11,z,TRIM)
    # Step-segmented barrel roof spans Z. Transverse ribs sit on the seven X axes.
    for z in range(32,61):
        y,half=barrel_height(z)
        v.box(3,y,z,47,y,z,slab('deepslate_tile',half))
        for x in axes:v.put(x,y,z,DARK)
        if 33<z<59:
            for x in [4,46]:v.box(x,16,z,x,y-1,z,BRICK)
    for x in [4,46]:window(v,'x',x,39,53,15,17)
    # The principal front door, and two side openings towards the servicing slab.
    v.box(35,4,33,43,11,33,'air')
    v.box(34,3,32,34,12,33,TRIM);v.box(44,3,32,44,12,33,TRIM)
    v.box(34,12,32,44,12,33,TRIM)
    v.box(34,13,32,44,14,32,BLACK)
    for x in [34,44]:
        for y in range(4,8):v.put(x,y,32,YELLOW if (x+y)%4<2 else BLACK)
        lamp(v,x,11,31,True)
    v.box(35,3,32,43,3,32,stair('stone_brick','south'))
    for z1,z2 in [(37,42),(50,55)]:
        v.box(46,4,z1,46,10,z2,'air')
        v.box(46,11,z1,46,11,z2,TRIM)
        v.box(47,3,z1,47,3,z2,stair('stone_brick','west'))
        warning(v,(48,z1,49,z2),2)
    # Structural tie lines below the roof are supported by the same column axes.
    for x in axes:
        v.box(x,14,34,x,14,58,DARK)
        for z in [34,58]:
            v.put(x,15,z,DARK)
            v.put(x,16,z+(1 if z==34 else -1),DARK)
    # Restore gable glazing after tie lines; bars never replace glass joints.
    for x in [4,46]:window(v,'x',x,39,53,15,17)
    for x in [8,15,22,29]:
        lamp(v,x,10,32,True);lamp(v,x,10,58,True)
    v.path((6,44,45,48),3,'assembly five-wide longitudinal aisle')
    v.path((35,34,42,43),3,'main equipment door approach')
    v.path((35,32,43,32),3,'equipment threshold step')
    v.path((47,37,47,42),3,'east front service threshold')
    v.path((47,50,47,55),3,'east rear service threshold')
    v.reserve('破碎机展示空位',[7,4,51,16,10,56])
    v.reserve('矿用运输车展示空位',[22,4,51,32,10,56])
    v.zone('分段拱顶矿机总装厅',[4,33,46,59])

def wing_mask(x,z):return 4<=x<=34 and 8<=z<=23 or 4<=x<=24 and 24<=z<=30

def stores_wing(v):
    for x in range(4,35):
        for z in range(8,31):
            if not wing_mask(x,z):continue
            v.put(x,3,z,'smooth_stone')
            if any(not wing_mask(x+dx,z+dz) for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)]):
                v.box(x,4,z,x,9,z,BRICK)
    for x,z in [(4,8),(14,8),(24,8),(34,8),(34,23),(24,23),(24,30),(4,30),(4,19)]:
        v.box(x,3,z,x,9,z,TRIM);v.put(x,3,z,STONE)
    for a,b in [(6,12),(26,32)]:window(v,'z',8,a,b,4,7)
    for a,b in [(11,16),(21,27)]:window(v,'x',4,a,b,5,8)
    window(v,'x',34,11,17,4,7)
    window(v,'z',23,26,32,5,8)
    # Attached rear wing has a raised low roof, giving the L-plan a visible step.
    v.box(3,10,7,35,10,24,'stone_bricks')
    ring(v,(3,7,35,24),11,slab('stone_brick'))
    for y in [10,11]:ring(v,(4,23,24,30),y,BRICK)
    v.box(3,12,22,25,12,31,'stone_bricks')
    ring(v,(3,22,25,31),13,slab('stone_brick'))
    for rect in [(7,13,10,15),(27,17,30,19)]:
        ring(v,rect,11,TRIM);ring(v,rect,12,slab('polished_andesite'))
    # Separate public reception, metal storage and secured mineral room inside the wing.
    v.box(14,4,9,14,9,29,STONE)
    v.box(14,4,12,14,6,14,'air')
    v.box(24,4,9,24,9,22,STONE)
    v.box(24,4,15,24,6,17,'air')
    v.box(15,4,22,23,9,22,STONE)
    doors(v,20,22);doors(v,21,30,3,'south');doors(v,18,8)
    v.box(17,3,7,21,3,7,stair('stone_brick','south'))
    v.box(15,8,7,22,9,7,BLACK)
    v.box(15,7,7,22,7,7,'yellow_concrete')
    for x in [16,21]:lamp(v,x,6,7,True)
    for x,z in [(4,7),(24,7),(34,7),(35,23),(25,30)]:lamp(v,x,8,z,True)
    # Pure-glass display room; all merchandise and cabinets stay absent.
    v.path((18,9,21,20),3,'public reception spine')
    v.path((8,12,23,14),3,'reception to metals warehouse')
    v.path((8,15,10,28),3,'metals storage aisle')
    v.path((22,15,30,17),3,'mineral room passage')
    v.path((26,10,30,21),3,'mineral room clear centre')
    v.path((20,23,22,29),3,'rear staff passage')
    v.path((17,7,21,7),3,'reception entry step')
    v.reserve('唯一主信息柜',[15,4,10,16,6,11])
    v.reserve('仓库查询终端',[22,4,10,23,6,11])
    v.reserve('结构钢与到货材料仓位',[5,4,16,7,8,27])
    v.reserve('铜线与手工具仓位',[11,4,16,13,8,27])
    v.reserve('特殊矿产品封闭陈列空位',[31,4,12,33,7,21])
    v.zone('金属成品库与营业前厅',[4,8,24,30])
    v.zone('封闭特殊矿产品柜面',[24,8,34,23])
    # Short covered passage to the high hall; it does not add another exterior mass.
    v.box(20,3,31,23,3,33,'smooth_stone')
    for x in [20,23]:v.box(x,4,31,x,8,32,STONE)
    v.box(20,9,31,23,9,33,'stone_bricks')
    doors(v,21,33)
    v.path((21,31,22,32),3,'store to assembly passage')
    v.path((20,34,23,43),3,'rear link to hall aisle')

def service_yard(v):
    v.box(50,2,35,74,2,60,'polished_andesite')
    warning(v,(50,35,74,60),2)
    # Four grounded twin piers carry the two runway beams.
    for x in [51,69]:
        for z in [38,56]:
            v.box(x-1,3,z-1,x+2,3,z+2,STONE)
            v.box(x,4,z,x+1,19,z+1,BLACK)
            for y in [4,5,6]:
                v.put(x,y,z-1,YELLOW if y%2==0 else BLACK)
            for i in range(4):
                dz=1 if z==38 else -1
                v.box(x,15+i,z+dz*(i+1),x+1,15+i,z+dz*(i+1),DARK)
    for x in [51,69]:v.box(x,19,38,x+1,19,58,DARK)
    # One overhead crossbeam with distinct diagonal warning strips.
    v.box(51,18,41,70,19,42,BLACK)
    for x in range(51,71):
        for y in [18,19]:v.put(x,y,40,'yellow_concrete' if (x-y)%6<3 else BLACK)
    v.box(50,20,40,71,20,43,'smooth_stone')
    rail(v,(50,40,71,43),21,lambda x,z:(x==71 and z>=42) or (z==43 and x>=69))
    # Narrow side walk connects to the top of the outside stair.
    v.box(69,20,43,71,20,59,'smooth_stone')
    v.box(68,21,44,68,21,59,'iron_bars')
    v.box(68,20,44,68,20,59,TRIM)
    for y in range(11,18):v.put(61,y,42,'chain[axis=y,waterlogged=false]')
    v.put(61,10,42,wall('polished_blackstone'))
    for x,z in [(50,40),(71,40),(75,60)]:lamp(v,x,22,z)
    # Long three-wide service stair stays at the east edge, clear of the load slab.
    for n in range(19):
        y,z=2+n,36+n
        v.box(72,max(2,y-1),z,74,y-1,z,TRIM)
        v.box(72,y,z,74,y,z,stair('polished_andesite','south'))
        for x in [71,75]:v.put(x,y,z,TRIM);v.put(x,y+1,z,'iron_bars')
        v.path((72,z,74,z),y,'gantry access stair')
    for z in [42,48,54]:v.box(73,3,z,73,z-36,z,DARK)
    v.box(69,20,55,75,20,60,'smooth_stone')
    rail(v,(68,55,75,60),21,lambda x,z:z==55 or x==68 and z<=58)
    v.box(72,21,54,74,22,55,'air')
    v.path((72,55,74,58),20,'gantry stair landing')
    v.path((69,44,70,58),20,'gantry side maintenance walk')
    v.path((51,41,70,42),20,'gantry crossbeam walk')
    v.path((55,36,66,55),2,'service slab central working space')
    v.reserve('零部件检修空位',[55,3,46,65,8,53])
    v.zone('开放龙门吊零部件检修场',[50,35,74,60])

def apron(v):
    v.box(38,2,2,66,2,30,'gray_concrete')
    ring(v,(38,2,66,30),2,'white_concrete')
    for x in [46,56]:v.box(x,2,9,x+1,2,23,'white_concrete')
    v.box(48,2,15,55,2,17,'white_concrete')
    for x,z in [(38,2),(66,2),(38,30),(66,30)]:v.put(x,2,z,'sea_lantern')
    for z,label in [(6,'装载设备位'),(21,'卸载设备位')]:
        warning(v,(70,z,73,z+4),2)
        v.reserve(label,[70,3,z,73,6,z+4])
    # Short outer warning strips identify the platform edge without cluttering its surface.
    for x in range(39,67):
        if x%7<4:v.put(x,2,0,YELLOW if x%4<2 else BLACK)
    for z in [8,16,24]:warning(v,(74,z,75,z+2),2)
    v.path((35,3,37,30),2,'reception and platform west bypass')
    v.path((67,2,69,31),2,'platform east equipment bypass')
    v.path((35,31,73,31),2,'heavy equipment forecourt cross route')
    v.path((14,3,34,4),2,'reception front public route')
    v.path((17,5,21,6),2,'reception front door approach')
    v.path((25,25,34,29),2,'wing rear public passage')
    v.path((48,36,49,60),2,'hall to service yard external path')
    v.reserve('29×29共用货柜作业面',[38,3,2,66,29,30])
    v.zone('29×29共用H平台',[38,2,66,30])
    assert not np.any(v.a[3:,2:31,38:67]),'H pad clear of gantry and roofs'

def create(jar):
    v=V(W,D,jar,'station','重工材料与矿机厂 · DMC 地表一体式')
    foundation(v);assembly_hall(v);stores_wing(v);service_yard(v);apron(v)
    v.levels=[2,3,20];v.entry=[19,2,6]
    return v.finish()

def platform(v,jar):
    p=V(41,32,jar,'cargo_platform','重工材料与矿机厂 · 平台编辑组件')
    p.a=v.a[:,:32,35:76].copy();p.names=list(v.names);p.ids=dict(v.ids)
    # Bounded crop retains the actual work surface and side paths, not hall sign/canopy fragments.
    p.a[7:]=0
    p.levels=[2];p.entry=[0,2,16]
    p.zone('29×29 共用H平台',[3,2,31,30])
    for r in v.reserves:
        if r['label'] in ['装载设备位','卸载设备位','29×29共用货柜作业面']:
            b=r['box'];p.reserve(r['label'],[b[0]-35,b[1],b[2],b[3]-35,b[4],b[5]])
    return p.finish()

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');a=p.parse_args()
    v=create(a.jar);pad=platform(v,a.jar)
    for obj in [v,pad]:
        if (a.output/(obj.name+'.nbt')).exists() and not a.overwrite:raise SystemExit('Explicit --overwrite required')
    rows=[v.save(a.output),pad.save(a.output)];rows[0]['pad_origin']=[35,0,0]
    a.work.mkdir(parents=True,exist_ok=True)
    (a.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in rows],ensure_ascii=False))

if __name__=='__main__':main()
