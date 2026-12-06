"""Reference-specific SPL suspended freight port. One export, presentation afterwards."""
import argparse,json
from pathlib import Path
import numpy as np
from blocks import V,ring,rail,shell,slab,stair,lamp

W,D=76,66
STONE='stone_bricks'
TUFF='tuff_bricks'
TRIM='polished_andesite'
WHITE='white_concrete'
PALE='light_gray_concrete'
DARK='polished_deepslate'
ORANGE='orange_concrete'
GLASS='light_gray_stained_glass'

def inside(x,z):
    return 0<=x<W and 0<=z<D and (z>=30 or 16<=x<=62) and not (z<3 and (x<19 or x>59))

def foundation(v):
    edges=[]
    for x in range(W):
        for z in range(D):
            if not inside(x,z):continue
            border=any(not inside(x+dx,z+dz) for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)])
            v.box(x,3,z,x,4,z,STONE)
            v.put(x,5,z,TRIM if border else ('andesite' if (x*17+z*31)%23<2 else 'smooth_stone'))
            if x%8==3 or z%8==3:v.put(x,2,z,DARK)
            if border:edges.append((x,z))
    for x,z in edges:
        v.put(x,6,z,'iron_bars')
        if (x%8==3 and z in [0,2,30,65]) or (z%8==3 and x in [0,16,62,75]):
            v.box(x,0,z,x,2,z,TUFF)
            for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)]:
                if inside(x+dx,z+dz):
                    v.box(x+dx,1,z+dz,x+dx,2,z+dz,STONE)
                    if inside(x+dx*2,z+dz*2):v.put(x+dx*2,2,z+dz*2,STONE)
            v.put(x,6,z,STONE);v.put(x,7,z,slab('polished_andesite'));lamp(v,x,8,z)
        if (x%9 in [2,3] and z in [0,30,65]) or (z%9 in [2,3] and x in [0,16,62,75]):
            v.box(x,3,z,x,4,z,ORANGE)
        if (x%9==4 and z in [0,30,65]) or (z%9==4 and x in [0,16,62,75]):v.put(x,4,z,WHITE)
    # Aircraft deck is level with the operating court; these bands define pedestrian edges.
    for x in [22,24,54,56]:v.box(x,5,3,x,5,33,TRIM)
    for z in [32,34,63]:v.box(2,5,z,73,5,z,TRIM)
    for x,z in [(22,32),(56,32),(35,35),(48,35),(35,62),(48,62)]:
        v.put(x,6,z,TRIM);lamp(v,x,7,z)

def column(v,x,z,lo,hi):
    v.box(x,lo,z,x,hi,z,TRIM)
    v.put(x,lo,z,TUFF);v.put(x,hi,z,DARK)

def window(v,axis,k,a,b,lo=7,hi=10):
    if axis=='x':
        v.box(k,lo,a,k,hi,b,GLASS)
        v.box(k,lo-1,a,k,lo-1,b,TRIM)
        v.box(k,hi+1,a,k,hi+1,b,DARK)
    else:
        v.box(a,lo,k,b,hi,k,GLASS)
        v.box(a,lo-1,k,b,lo-1,k,TRIM)
        v.box(a,hi+1,k,b,hi+1,k,DARK)

def door(v,axis,k,a,y=5,face=None):
    face=face or ('north' if axis=='z' else 'west')
    for n in range(2):
        x,z=(a+n,k) if axis=='z' else (k,a+n)
        for dy,half in [(1,'lower'),(2,'upper')]:
            v.put(x,y+dy,z,f'dark_oak_door[facing={face},half={half},hinge={"left" if n==0 else "right"},open=false,powered=false]')
        v.put(x,y+3,z,GLASS)

def low_roof(v,r,y):
    x1,z1,x2,z2=r
    v.box(x1,y,z1,x2,y,z2,'smooth_stone')
    ring(v,r,y,DARK);ring(v,r,y+1,slab('polished_deepslate'))
    for x,z in [(x1,z1),(x2,z1),(x1,z2),(x2,z2)]:lamp(v,x,y+2,z)

def administration(v):
    v.box(3,5,35,18,5,62,'smooth_stone')
    shell(v,(3,35,18,62),6,7,STONE)
    shell(v,(3,35,18,62),8,12,WHITE)
    for z in [35,42,49,56,62]:
        for x in [3,18]:column(v,x,z,5,12)
    for a,b in [(37,40),(44,47),(51,54),(58,60)]:
        for x in [3,18]:window(v,'x',x,a,b)
    for a,b in [(5,7),(12,16)]:window(v,'z',35,a,b)
    door(v,'z',35,9)
    for x in [4,17]:v.box(x,8,34,x,11,34,ORANGE)
    v.box(4,11,34,17,12,34,WHITE)
    v.box(5,11,33,8,12,33,ORANGE)
    v.box(9,11,33,16,11,33,DARK)
    # The public entry is sheltered on the west side of the H work area.
    for x in [5,17]:column(v,x,32,5,9)
    v.box(4,10,31,18,10,34,slab('polished_andesite'))
    for x in [7,14]:lamp(v,x,9,34,True)
    low_roof(v,(2,34,19,63),13)
    # A rear service/records room surrounds the tower's independent structural core.
    v.box(4,6,49,17,12,49,PALE)
    v.box(14,6,49,16,9,49,'air')
    for z in [39,46,59]:lamp(v,10,12,z,True)
    v.path((9,32,11,34),5,'sheltered public entrance')
    v.path((9,36,11,47),5,'public office approach')
    v.path((14,37,16,60),5,'office records circulation')
    v.reserve('唯一主信息柜',[4,6,37,7,8,39])
    v.reserve('接货记录与查询设备',[5,6,43,8,9,46])
    v.reserve('后部港务记录空位',[4,6,58,10,9,60])
    v.zone('接货营业与港务管理',[3,35,18,62])

def material_bays(v):
    v.box(19,5,36,33,5,48,'smooth_stone')
    shell(v,(19,36,33,48),6,11,PALE)
    v.box(26,6,37,26,11,47,STONE)
    for x in [19,26,33]:
        for z in [36,48]:column(v,x,z,5,12)
    for a,b in [(21,24),(28,31)]:v.box(a,6,36,b,10,36,'air')
    v.box(19,11,35,33,12,35,WHITE)
    for x in [20,27]:
        v.box(x,10,35,x+1,11,35,ORANGE)
        lamp(v,x+2,11,36,True)
    low_roof(v,(19,35,34,49),13)
    # Internal staff connection, cleared only where the two shells meet.
    v.box(18,6,42,19,9,44,'air')
    v.box(18,5,42,19,5,44,'smooth_stone')
    v.path((14,42,24,44),5,'office to construction material bays')
    for a in [21,28]:v.path((a,37,a+2,46),5,'construction bay aisle')
    v.reserve('建设物资西仓空位',[20,6,45,24,9,47])
    v.reserve('建设物资东仓空位',[28,6,43,32,10,47])
    v.zone('两格建设物资空仓',[19,36,33,48])

def tower(v):
    # Stout core rises from the existing foundation, with no phantom lift or false floor.
    v.box(7,5,50,13,20,56,DARK)
    for x in [7,13]:
        for z in [50,56]:v.box(x,5,z,x,20,z,TRIM)
    v.box(8,14,49,12,19,49,WHITE)
    v.box(9,15,48,10,17,48,ORANGE)
    v.box(5,21,46,19,21,59,'smooth_stone')
    shell(v,(5,46,19,59),22,25,GLASS)
    for x in [5,19]:
        for z in [46,59]:column(v,x,z,21,26)
    for z in [46,59]:v.box(5,26,z,19,26,z,DARK)
    for x in [5,19]:v.box(x,26,46,x,26,59,DARK)
    v.box(4,27,45,20,27,60,'smooth_stone')
    ring(v,(4,45,20,60),27,slab('polished_andesite','top'))
    v.box(7,28,48,17,28,57,slab('polished_deepslate'))
    # The tower's colour is restricted to opaque corner plates, not inserted window bars.
    v.box(4,22,47,4,25,48,ORANGE)
    v.box(20,22,57,20,25,58,ORANGE)
    for x,z in [(7,48),(17,48),(7,57),(17,57)]:lamp(v,x,26,z,True)
    door(v,'x',19,50,21,'east')
    v.path((7,50,18,52),21,'tower control room arrival')
    v.reserve('塔台调度席留空',[7,22,54,16,24,57])
    v.zone('偏置玻璃塔台',[5,46,19,59])

def tower_stairs(v):
    # First flight rises south. Landing wraps across both flights at the rear edge.
    for i in range(9):
        y,z=5+i,52+i
        v.box(24,5,z,26,y-1,z,STONE)
        v.box(24,y,z,26,y,z,stair('polished_andesite','south'))
        for x in [23,27]:v.put(x,y,z,TRIM);v.put(x,y+1,z,'iron_bars')
        v.path((24,z,26,z),y,'tower first flight')
    v.box(19,12,61,28,12,64,STONE)
    v.box(19,13,61,28,13,64,'smooth_stone')
    rail(v,(19,61,28,64),14,lambda x,z:z==61)
    for x in [19,28]:v.box(x,5,63,x,12,63,DARK)
    v.path((20,61,26,63),13,'switchback intermediate landing')
    # Second flight reverses north. Column supports are outside clear three-block treads.
    for i in range(9):
        y,z=13+i,60-i
        v.box(20,y-1,z,22,y-1,z,STONE)
        v.box(20,y,z,22,y,z,stair('polished_andesite','north'))
        for x in [19,23]:
            v.put(x,y,z,TRIM)
            if not (i==8 and x==19):v.put(x,y+1,z,'iron_bars')
        if i in [2,6]:v.box(21,5,z,21,y-2,z,DARK)
        v.path((20,z,22,z),y,'tower second flight')
    v.box(20,21,49,23,21,51,'smooth_stone')
    v.box(20,20,49,23,20,51,STONE)
    v.box(20,22,48,23,22,48,'iron_bars')
    v.box(23,22,49,23,22,51,'iron_bars')
    v.path((20,49,22,51),21,'tower upper side landing')
    v.path((23,50,30,51),5,'tower ground approach')

def hangar(v):
    v.box(51,5,36,72,5,60,'smooth_stone')
    shell(v,(51,36,72,60),6,8,TUFF)
    shell(v,(51,36,72,60),9,15,WHITE)
    v.box(61,6,37,62,15,59,PALE)
    for x in [51,61,62,72]:
        for z in [36,60]:column(v,x,z,5,15)
    for z in [36,44,52,60]:
        for x in [51,72]:column(v,x,z,5,15)
    for a,b in [(53,60),(63,70)]:
        v.box(a,6,36,b,11,36,'air')
        window(v,'z',36,a,b,13,14)
        v.box(a,12,35,b,12,35,WHITE)
        v.box(a,12,34,a+1,12,34,ORANGE)
        v.box(a,5,35,b,5,35,'yellow_terracotta')
        lamp(v,a+3,11,37,True)
    for k in [51,72]:
        for a,b in [(38,42),(46,50),(54,58)]:window(v,'x',k,a,b,12,14)
    # Side-facing SPL plate and repeated shorter headers leave the warehouse shell pale.
    v.box(73,8,47,73,11,51,WHITE)
    v.box(73,8,49,73,10,50,ORANGE)
    v.box(73,11,47,73,11,51,DARK)
    low_roof(v,(50,35,73,61),16)
    # Rear staff connection links the two maintenance bays without entering the aviation pad.
    v.box(61,6,55,62,9,57,'air')
    for x in [55,66]:
        v.path((x,37,x+2,58),5,'maintenance bay main aisle')
        v.reserve('航修库空位' if x==55 else '地勤库空位',[x-2,6,45,x+4,10,51])
    v.path((54,55,69,57),5,'maintenance rear cross passage')
    v.zone('双开口航修与地勤库',[51,36,72,60])

def portal(v):
    # A single static maintenance portal at the far rear; no hook or moving machinery.
    for x in [34,48]:
        for z in [58,60]:
            v.box(x,5,z,x+1,18,z,DARK)
            v.box(x,5,z,x+1,6,z,TRIM)
        v.box(x,18,58,x+1,18,60,DARK)
    for y in [18,20]:v.box(34,y,58,49,y,59,DARK)
    for x in range(35,49):
        if x%3==0:v.box(x,18,58,x,20,58,TRIM)
        else:v.put(x,19,58,'polished_blackstone')
    for x in [35,47]:v.box(x,18,57,x+1,20,57,ORANGE)
    v.box(40,19,57,44,20,57,WHITE)
    v.box(41,19,56,43,19,56,DARK)
    for x in [35,48]:lamp(v,x,17,59,True)
    for x in [35,48]:
        for z in range(40,57):v.put(x,5,z,'yellow_terracotta')
    v.path((37,36,46,60),5,'open rear maintenance court')
    v.reserve('开放航修场空位',[37,6,44,46,12,54])
    v.zone('开放后院与静态检修门架',[34,36,49,61])

def apron(v):
    v.box(25,5,3,53,5,31,'gray_concrete')
    ring(v,(25,3,53,31),5,WHITE)
    for x in [33,43]:v.box(x,5,10,x+1,5,24,WHITE)
    v.box(35,5,16,42,5,18,WHITE)
    for x,z in [(25,3),(53,3),(25,31),(53,31)]:v.put(x,5,z,'sea_lantern')
    for x,z in [(26,4),(52,4),(26,30),(52,30)]:v.put(x,5,z,ORANGE)
    for a,b,label in [(18,21,'装载设备空位'),(58,61,'卸载设备空位')]:
        for x in range(a,b+1):
            for z in range(13,24):
                if x in [a,b] or z in [13,23]:v.put(x,5,z,'yellow_terracotta' if (x+z)%4<2 else DARK)
        v.reserve(label,[a,6,13,b,10,23])
    v.path((22,3,24,31),5,'H west public bypass')
    v.path((54,3,56,31),5,'H east public bypass')
    v.path((25,1,53,2),5,'H front perimeter path')
    v.path((6,33,49,34),5,'public office forecourt')
    v.path((36,32,54,33),5,'pad to rear court')
    v.path((57,32,70,34),5,'hangar forecourt')
    v.reserve('29×29 共用航空作业面',[25,6,3,53,31,31])
    v.zone('共用 H 航空甲板',[25,3,53,31])
    assert not np.any(v.a[6:,3:32,25:54]),'H clear airspace'

def create(jar):
    v=V(W,D,jar,'station','远航货运枢纽 · SPL 悬空一体式')
    foundation(v);administration(v);material_bays(v);tower(v);tower_stairs(v);hangar(v);portal(v);apron(v)
    v.levels=[5,13,21];v.entry=[9,5,34]
    return v.finish()

def platform(v,jar):
    p=V(47,33,jar,'cargo_platform','远航货运枢纽 · 共用甲板编辑组件')
    p.a=v.a[:,:33,16:63].copy();p.a[10:]=0
    p.names=list(v.names);p.ids=dict(v.ids);p.levels=[5];p.entry=[7,5,31]
    p.zone('29×29 共用 H 平台',[9,3,37,31])
    for r in v.reserves:
        if r['label'] in ['装载设备空位','卸载设备空位','29×29 共用航空作业面']:
            b=r['box'];p.reserve(r['label'],[b[0]-16,b[1],b[2],b[3]-16,b[4],b[5]])
    return p.finish()

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');a=p.parse_args()
    v=create(a.jar);pad=platform(v,a.jar)
    for obj in [v,pad]:
        if (a.output/(obj.name+'.nbt')).exists() and not a.overwrite:raise SystemExit('Explicit --overwrite required')
    rows=[v.save(a.output),pad.save(a.output)];rows[0]['pad_origin']=[16,0,0]
    a.work.mkdir(parents=True,exist_ok=True)
    (a.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in rows],ensure_ascii=False))

if __name__=='__main__':main()
