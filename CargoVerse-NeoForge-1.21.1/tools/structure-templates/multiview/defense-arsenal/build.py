"""Single-board BDS arsenal: plan, frame, envelope and access, then one export."""
import argparse, json
from pathlib import Path
import numpy as np
from blocks import V, ring, rail, shell, slab, stair, lamp

W,D=74,59
STONE='stone_bricks'
TRIM='polished_andesite'
DARK='polished_deepslate'
GREEN='green_terracotta'
GLASS='gray_stained_glass'

def inside(x,z):
    return 0<=x<W and 0<=z<D and not (x<14 and z<18) and not (x<37 and z<2)

def doors(v,x,z,y=5,face='north'):
    v.box(x,y+1,z,x+1,y+3,z,'air')
    for n in range(2):
        for dy,half in [(1,'lower'),(2,'upper')]:
            v.put(x+n,y+dy,z,f'spruce_door[facing={face},half={half},hinge={"left" if n==0 else "right"},open=false,powered=false]')
        v.put(x+n,y+3,z,GLASS)

def foundation(v):
    boundary=[]
    for x in range(W):
        for z in range(D):
            if not inside(x,z):continue
            v.box(x,3,z,x,4,z,STONE)
            edge=any(not inside(x+dx,z+dz) for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)])
            v.put(x,5,z,TRIM if edge else ('andesite' if (x*17+z*31)%13==0 else 'smooth_stone'))
            if x%8==2 or z%8==2:v.put(x,2,z,DARK)
            if edge:boundary.append((x,z))
    for x,z in boundary:
        v.put(x,6,z,'iron_bars')
        if (x%8==2 and z in [0,2,18,58]) or (z%8==2 and x in [0,14,37,73]):
            for dx in [-1,0,1]:
                for dz in [-1,0,1]:
                    if inside(x+dx,z+dz):v.box(x+dx,1,z+dz,x+dx,2,z+dz,STONE)
            v.put(x,0,z,TRIM);v.put(x,6,z,STONE);v.put(x,7,z,slab('stone_brick'));lamp(v,x,8,z)
            # Short under-deck brackets follow the perimeter, rather than solid terrain.
            for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)]:
                if inside(x+2*dx,z+2*dz):
                    v.put(x+dx,1,z+dz,STONE);v.put(x+2*dx,2,z+2*dz,STONE)
    for x,z in [(0,18),(14,2),(37,0),(73,0),(73,58),(0,58)]:
        v.put(x,6,z,STONE);lamp(v,x,7,z)
    for x,z in [(18,2),(42,0),(66,0),(0,26),(0,50),(73,26),(73,50),(26,58),(50,58)]:lamp(v,x,0,z,True)
    for z in [3,30,57]:
        for x in range(W):
            if inside(x,z):v.put(x,5,z,'andesite')
    for x in [15,36,70]:
        for z in range(3,57):
            if inside(x,z):v.put(x,5,z,'andesite')

def vault(v):
    v.box(4,5,25,25,5,55,'polished_andesite')
    shell(v,(4,25,25,55),6,14,'tuff_bricks')
    for z in range(25,56,6):
        for x in [4,25]:
            v.box(x,5,z,x,14,z,STONE)
            ox=x-1 if x==4 else x+1
            v.box(ox,5,z,ox,14,z,STONE)
            v.put(ox,15,z,slab('stone_brick'))
        # West-side sloping buttresses, tied back to the continuous wall piers.
        v.box(1,5,z,2,6,z,STONE)
        v.put(1,7,z,stair('stone_brick','east'))
        v.put(2,8,z,stair('stone_brick','east'))
        v.put(3,9,z,stair('stone_brick','east'))
    for z in [28,34,40,46,52]:
        for x in [4,25]:
            v.box(x,8,z,x,10,z,GLASS)
            v.put(x,7,z,slab('polished_andesite','top'))
            v.box(x,13,z-1,x,13,z+1,GLASS)
            v.box(x,14,z-1,x,14,z+1,TRIM)
        lamp(v,3,10,z,True)
    for x in [4,25]:v.box(x,12,25,x,12,55,STONE)
    # Low pitched slate roof with restrained stone transverse ribs.
    for x in range(3,27):
        inset=min(x-3,26-x);y=15+inset//2
        v.box(x,y,24,x,y,56,slab('deepslate_tile','bottom' if inset%2==0 else 'top'))
        for z in range(25,56,6):v.put(x,y,z,slab('stone_brick','bottom' if inset%2==0 else 'top'))
        if 4<x<25:
            for z in [25,55]:v.box(x,15,z,x,y-1,z,STONE)
    for x in [14,15]:v.box(x,21,24,x,21,56,slab('deepslate_brick'))
    # One rear enclosed ammunition room; the remaining room is a long side-bay hall.
    v.box(5,6,47,24,13,47,STONE);doors(v,14,47)
    doors(v,9,25)
    v.box(8,9,24,12,9,24,slab('stone_brick','top'))
    v.path((12,26,14,46),5,'vault central aisle')
    v.path((14,48,16,54),5,'rear closed store aisle')
    v.path((9,26,15,28),5,'vault front cross route')
    v.reserve('护甲与制式装备侧带',[6,6,31,10,10,43])
    v.reserve('弩机与器材侧带',[19,6,36,23,10,43])
    v.reserve('独立弹药陈列间',[18,6,49,23,10,53])
    v.zone('扶壁制式装备库',[4,25,25,55])

def registration(v):
    # Raised base corresponds to the four-block front entry rise in the master view.
    v.box(17,5,13,31,8,26,STONE)
    v.box(17,9,13,31,9,26,'smooth_stone')
    shell(v,(17,13,31,26),10,14,STONE)
    for x in [17,31]:
        for z in [13,26]:
            v.box(x,9,z,x,14,z,TRIM)
            v.box(x-1,5,z-1,x+1,8,z+1,STONE)
    for x in [19,29]:
        v.box(x,10,13,x,12,13,GLASS)
    for z in [17,22]:v.box(17,10,z,17,12,z,GLASS)
    doors(v,23,13,9);doors(v,21,26,9,'south')
    for x in [21,26]:
        v.box(x,9,12,x,12,12,TRIM);v.put(x,13,12,slab('stone_brick','top'))
    v.box(22,13,12,25,13,12,TRIM)
    for x in [18,29]:
        v.box(x,11,12,x+1,14,12,GREEN)
        v.box(x,15,12,x+1,15,12,slab('polished_deepslate'))
    for x in [22,25]:lamp(v,x,12,12,True)
    # The lower public terrace projects in front and wraps around to the external stair.
    v.box(16,8,11,34,8,12,STONE);v.box(16,9,11,34,9,12,'smooth_stone')
    v.box(32,9,13,34,9,18,'smooth_stone')
    rail(v,(16,11,34,18),10,lambda x,z:(z==11 and 22<=x<=27) or z==18 or x==16 and z>=13)
    # Trim away terrace rails where they would be embedded in the actual building.
    v.box(17,10,18,31,10,18,'air')
    # Restore side walls at the crossing row; public rooms remain closed.
    for x in [17,31]:v.put(x,10,18,STONE)
    for n in range(5):
        y,z=5+n,6+n
        v.box(22,5,z,27,y-1,z,STONE)
        v.box(22,y,z,27,y,z,stair('stone_brick','south'))
        for x in [21,28]:
            v.box(x,5,z,x,y,z,STONE);v.put(x,y+1,z,'iron_bars')
        v.path((22,z,27,z),y,'public entrance stair')
    for x in [21,28]:lamp(v,x,7,6)
    v.path((22,11,27,11),9,'front stair landing')
    v.path((23,14,25,24),9,'registration center')
    v.reserve('唯一主信息柜',[18,10,15,20,12,17])
    v.reserve('仓库查询终端',[28,10,15,30,12,17])
    v.reserve('防务注册终端',[18,10,21,20,12,23])
    # Thin roof terrace and a compact upper duty room; not another large tower.
    v.box(16,15,12,32,15,27,'stone_bricks')
    rail(v,(16,12,32,27),16,lambda x,z:x==32 and z>=23)
    for x,z in [(16,12),(32,12),(16,27),(32,27)]:v.put(x,16,z,STONE);lamp(v,x,17,z)
    v.box(20,15,19,28,15,25,'smooth_stone')
    shell(v,(20,19,28,25),16,19,STONE)
    doors(v,24,19,15)
    v.box(21,17,19,22,18,19,GLASS);v.box(27,17,19,28,18,19,GLASS)
    v.box(20,17,21,20,18,23,GLASS);v.box(28,17,21,28,18,23,GLASS)
    v.box(19,20,18,30,20,26,'stone_bricks')
    ring(v,(19,18,30,26),21,slab('stone_brick'))
    for y in range(21,26):v.put(24,y,23,'lightning_rod[facing=up,waterlogged=false]')
    lamp(v,24,20,18,True)
    v.zone('登记营业堡及屋顶值守室',[17,13,31,26])

def registration_access(v):
    # Three-wide exterior stair ascends behind the east-side terrace.
    for n in range(7):
        y,z=9+n,18+n
        v.box(32,y-1,z,34,y-1,z,STONE)
        v.box(32,y,z,34,y,z,stair('stone_brick','south'))
        v.box(32,y+1,z,34,y+2,z,'air')
        v.put(35,y,z,TRIM);v.put(35,y+1,z,'iron_bars')
        v.path((32,z,34,z),y,'bastion exterior roof stair')
    v.box(30,15,25,34,15,28,'stone_bricks')
    v.box(30,16,25,34,17,28,'air')
    rail(v,(30,25,34,28),16,lambda x,z:x==30 or z==25)
    for x in [32,34]:v.box(x,5,26,x,14,26,TRIM)
    v.path((30,25,33,26),15,'bastion roof landing')
    v.path((30,17,31,26),15,'bastion east roof walk')
    v.path((23,16,30,17),15,'bastion front roof walk')
    v.path((24,20,25,24),15,'upper duty room')
    # The lower rear door descends internally into the main equipment store.
    v.box(20,9,27,23,9,27,'smooth_stone')
    v.box(20,10,27,23,12,27,'air')
    for n in range(5):
        y,z=9-n,28+n
        v.box(20,5,z,22,y-1,z,STONE)
        v.box(20,y,z,22,y,z,stair('stone_brick','north'))
        v.box(20,y+1,z,22,y+2,z,'air')
        for x in [19,23]:v.put(x,y,z,TRIM);v.put(x,y+1,z,'iron_bars')
        v.path((20,z,22,z),y,'registration to store stair')
    v.path((20,33,22,35),5,'store rear stair foot')
    # Exterior maintenance ladder reaches the duty-room roof, backed by its east wall.
    for y in range(16,22):v.put(29,y,24,'ladder[facing=east,waterlogged=false]')

def hangar(v):
    v.box(32,5,33,65,5,55,'polished_andesite')
    v.box(32,6,34,33,16,55,'tuff_bricks')
    v.box(64,6,34,65,16,55,'tuff_bricks')
    v.box(34,6,55,63,16,55,STONE)
    for z in [33,40,47,55]:
        for a,b in [(32,35),(62,65)]:
            v.box(a,5,z,b,17,z+1,TRIM)
            v.box(a,5,z,b,6,z+1,STONE)
        # Exposed roof ties and diagonal braces are carried by the portal columns.
        v.box(35,16,z,62,16,z,DARK)
        for i in range(13):
            v.put(36+i,17+i//2,z,DARK)
            v.put(61-i,17+i//2,z,DARK)
        v.box(48,17,z,49,24,z,TRIM)
    # Open gable truss on the front, including the central king post.
    v.box(32,16,32,65,17,33,STONE)
    for x in range(31,67):
        inset=min(x-31,66-x);y=17+inset//2
        v.box(x,y,32,x,y,57,slab('deepslate_tile','bottom' if inset%2==0 else 'top'))
        for z in [32,40,47,56]:v.put(x,y,z,slab('stone_brick','bottom' if inset%2==0 else 'top'))
        if 33<x<64:v.box(x,17,55,x,y-1,55,STONE)
    v.box(48,26,32,49,26,57,slab('deepslate_brick'))
    # Static crane runway and bridge remain entirely inside the equipment hall.
    for x in [35,62]:v.box(x,14,34,x,14,54,DARK)
    v.box(35,14,38,62,14,39,'polished_blackstone')
    v.box(37,13,38,60,13,38,'yellow_terracotta')
    for x in [37,60]:v.box(x,13,38,x,15,39,DARK)
    for y in [10,11,12]:v.put(48,y,38,'chain[axis=y,waterlogged=false]')
    v.put(48,9,38,'iron_bars')
    for x in [33,63]:
        v.box(x,8,32,x+1,13,32,GREEN)
        for dx in [0,1]:v.put(x+dx,6,32,'yellow_terracotta' if dx==0 else 'polished_blackstone')
    # Rear work rooms and a supported inspection gallery above them.
    v.box(36,6,49,61,10,49,STONE)
    for x in [44,53]:v.box(x,6,50,x,10,54,STONE)
    for x in [39,48,57]:doors(v,x,49)
    v.box(35,11,47,63,11,54,'smooth_stone')
    for x in [36,44,53,61]:v.box(x,5,47,x,10,47,TRIM)
    rail(v,(35,47,63,54),12,lambda x,z:z==47 and x>=59)
    for x in [39,48,57]:lamp(v,x,10,48,True)
    for x in [37,45,54,61]:lamp(v,x,15,54,True)
    v.path((42,34,52,45),5,'open central equipment bay')
    v.path((38,50,42,53),5,'rear inspection room')
    v.path((47,50,51,53),5,'rear packing room')
    v.path((56,50,59,53),5,'rear sealed storage room')
    v.reserve('重型炮组展示空位',[42,6,40,52,10,44])
    v.reserve('检验设备预留',[37,6,51,39,8,53])
    v.reserve('封装工位预留',[46,6,51,49,8,53])
    v.reserve('封存箱陈列预留',[56,6,51,59,8,53])
    v.zone('开放重型装备机库',[32,33,65,48])
    v.zone('后侧检验封装与检修廊',[35,47,63,55])

def hangar_access(v):
    for n in range(7):
        y,z=5+n,39+n
        v.box(59,max(5,y-1),z,61,y-1,z,STONE)
        v.box(59,y,z,61,y,z,stair('stone_brick','south'))
        v.box(59,y+1,z,61,y+2,z,'air')
        v.put(58,y,z,TRIM);v.put(58,y+1,z,'iron_bars')
        v.path((59,z,61,z),y,'hangar gallery stair')
    v.box(59,11,46,62,11,49,'smooth_stone')
    v.box(59,12,46,62,13,49,'air')
    v.path((59,46,61,48),11,'gallery stair landing')
    v.path((36,48,61,48),11,'rear inspection gallery')
    # Short ground-level enclosed link; it never crosses the H pad.
    v.box(25,5,43,34,5,48,'smooth_stone')
    shell(v,(25,43,34,48),6,10,STONE)
    for z in [43,48]:v.box(27,8,z,31,9,z,GLASS)
    v.box(24,11,42,35,11,49,'deepslate_tiles')
    for x in [25,32,33,34]:v.box(x,6,44,x,9,46,'air')
    v.path((24,44,38,46),5,'equipment store to hangar link')

def apron(v):
    v.box(39,5,4,63,5,28,'gray_concrete')
    ring(v,(39,4,63,28),5,'white_concrete')
    for x in [46,55]:v.box(x,5,10,x+1,5,22,'white_concrete')
    v.box(48,5,15,54,5,17,'white_concrete')
    for x,z in [(39,4),(63,4),(39,28),(63,28)]:v.put(x,5,z,'sea_lantern')
    for z,label in [(8,'装载设备位'),(21,'卸载设备位')]:
        for x in range(67,71):
            for zz in range(z,z+5):
                if x in [67,70] or zz in [z,z+4]:v.put(x,5,zz,'yellow_terracotta' if (x+zz)%4<2 else 'polished_blackstone')
        v.reserve(label,[67,6,z,70,9,z+4])
    # Flush threshold stripe at the hangar front, not an extra pad.
    for x in range(36,62):v.put(x,5,32,'yellow_terracotta' if x%4<2 else 'polished_blackstone')
    v.path((22,3,28,5),5,'public stair approach')
    v.path((28,3,70,3),5,'front public bypass')
    v.path((36,4,38,31),5,'bastion and apron separating path')
    v.path((36,29,70,31),5,'hangar forecourt bypass')
    v.path((64,3,66,30),5,'equipment side bypass')
    v.zone('共用H收发平台',[39,4,63,28])
    v.reserve('25×25共用货柜作业面',[39,6,4,63,29,28])
    assert not np.any(v.a[6:,4:29,39:64]),'H work surface requires open sky'

def create(jar):
    v=V(W,D,jar,'station','铁壁防务装备站 · BDS 悬空一体式')
    foundation(v);vault(v);registration(v);registration_access(v);hangar(v);hangar_access(v);apron(v)
    v.levels=[5,9,11,15,20];v.entry=[24,5,5]
    return v.finish()

def platform(v,jar):
    p=V(37,32,jar,'cargo_platform','铁壁防务装备站 · 平台编辑组件')
    p.a=v.a[:,:32,37:74].copy();p.names=list(v.names);p.ids=dict(v.ids)
    p.levels=[5];p.entry=[0,5,30]
    p.zone('25×25 共用H平台',[2,4,26,28])
    for r in v.reserves:
        if r['label'] in ['装载设备位','卸载设备位','25×25共用货柜作业面']:
            b=r['box'];p.reserve(r['label'],[b[0]-37,b[1],b[2],b[3]-37,b[4],b[5]])
    return p.finish()

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');a=p.parse_args()
    v=create(a.jar);pad=platform(v,a.jar)
    for obj in [v,pad]:
        if (a.output/(obj.name+'.nbt')).exists() and not a.overwrite:raise SystemExit('Explicit --overwrite required')
    rows=[v.save(a.output),pad.save(a.output)];rows[0]['pad_origin']=[37,0,0]
    a.work.mkdir(parents=True,exist_ok=True)
    (a.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in rows],ensure_ascii=False))

if __name__=='__main__':main()
