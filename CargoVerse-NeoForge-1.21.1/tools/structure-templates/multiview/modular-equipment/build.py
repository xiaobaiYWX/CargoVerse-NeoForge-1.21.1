"""Reference-specific AUI machinery works; one formal export, presentation afterwards."""
import argparse,json
from pathlib import Path
import numpy as np
from blocks import V,ring,rail,shell,slab,stair,lamp

W,D=74,61
STONE='stone_bricks'
TRIM='polished_andesite'
PALE='light_gray_concrete'
WHITE='white_concrete'
CYAN='cyan_concrete'
DARK='polished_deepslate'
GLASS='light_gray_stained_glass'

def inside(x,z):return 0<=x<W and 0<=z<D and (x>=35 or z>=15)
def level(x,z):return 5 if z<15 or x>=41 and z<32 else 7

def doors(v,x,z,y=7,face='north'):
    v.box(x,y+1,z,x+1,y+3,z,'air')
    for n in range(2):
        for dy,half in [(1,'lower'),(2,'upper')]:
            v.put(x+n,y+dy,z,f'spruce_door[facing={face},half={half},hinge={"left" if n==0 else "right"},open=false,powered=false]')
        v.put(x+n,y+3,z,GLASS)

def foundation(v):
    edges=[]
    for x in range(W):
        for z in range(D):
            if not inside(x,z):continue
            f=level(x,z)
            border=any(not inside(x+dx,z+dz) for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)])
            v.box(x,f-2,z,x,f-1,z,STONE)
            v.put(x,f,z,TRIM if border else ('andesite' if (x*17+z*31)%17==0 else 'smooth_stone'))
            if x%8==2 or z%8==2:v.put(x,f-3,z,DARK)
            if border:edges.append((x,z,f))
    for x,z,f in edges:
        v.put(x,f+1,z,'iron_bars')
        # Repeated cyan/white fascia inserts are a deliberate part of this design.
        if (x%8 in [2,3] and z in [0,15,60]) or (z%8 in [2,3] and x in [0,35,73]):
            v.box(x,f-2,z,x,f-1,z,CYAN)
        if (x%8==6 and z in [0,15,60]) or (z%8==6 and x in [0,35,73]):v.put(x,f-1,z,'sea_lantern')
        if (x%8==2 and z in [0,15,60]) or (z%8==2 and x in [0,35,73]):
            for y in range(max(0,f-6),f-2):v.put(x,y,z,STONE)
            for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)]:
                if inside(x+dx,z+dz):
                    v.box(x+dx,max(0,f-5),z+dz,x+dx,f-3,z+dz,STONE)
                    if inside(x+2*dx,z+2*dz):v.put(x+2*dx,f-3,z+2*dz,STONE)
            v.put(x,f+1,z,STONE);v.put(x,f+2,z,slab('stone_brick'));lamp(v,x,f+3,z)
    # Short wall and guard along the change in deck level.
    v.box(40,5,16,40,6,31,STONE)
    v.box(40,8,16,40,8,20,'iron_bars')
    v.box(35,8,15,40,8,15,'iron_bars')
    for x in [36,37,38,39]:v.put(x,8,15,'air')
    for z in [3,16,19,30,59]:
        for x in range(W):
            if inside(x,z):v.put(x,level(x,z),z,'andesite')
    for x,z in [(37,4),(69,4),(69,28),(38,18),(12,18),(44,30),(59,30),(71,42),(71,54)]:
        v.put(x,level(x,z),z,'sea_lantern')

def grid_window(v,axis,k,a,b,lo=11,hi=16):
    if axis=='x':
        v.box(k,lo,a,k,hi,b,GLASS)
        v.box(k,lo-1,a,k,lo-1,b,TRIM)
        for z in range(a+2,b,3):v.box(k,lo,z,k,hi,z,'iron_bars')
        v.box(k,(lo+hi)//2,a,k,(lo+hi)//2,b,'iron_bars')
    else:
        v.box(a,lo,k,b,hi,k,GLASS)
        v.box(a,lo-1,k,b,lo-1,k,TRIM)
        for x in range(a+2,b,3):v.box(x,lo,k,x,hi,k,'iron_bars')
        v.box(a,(lo+hi)//2,k,b,(lo+hi)//2,k,'iron_bars')

def production_hall(v):
    v.box(5,7,21,40,7,57,'smooth_stone')
    shell(v,(5,21,40,57),8,10,'bricks')
    shell(v,(5,21,40,57),11,18,WHITE)
    for z in range(21,58,6):
        for x in [5,40]:
            v.box(x,7,z,x,18,z,TRIM)
            v.put(x,7,z,STONE)
        v.box(5,18,z,40,18,z,TRIM)
    for z in range(23,57,6):
        for x in [5,40]:grid_window(v,'x',x,z,z+3)
    for x in [5,15,33,40]:v.box(x,7,21,x,18,21,TRIM)
    grid_window(v,'z',21,7,13);grid_window(v,'z',21,35,38)
    v.box(17,8,21,31,17,21,'air')
    for x in [16,32]:v.box(x,8,20,x,18,21,CYAN)
    v.box(16,18,20,32,18,21,CYAN)
    v.box(16,19,20,32,20,20,WHITE)
    for x in [8,37]:v.box(x,14,20,x,18,20,CYAN);lamp(v,x,13,20,True)
    for z in [23,35,47,56]:
        v.box(4,14,z,4,18,z,CYAN)
        v.put(4,19,z,WHITE);lamp(v,4,13,z,True)
    for z in [24,36,48]:
        v.box(41,14,z,41,18,z,CYAN);lamp(v,41,13,z,True)
    # Internal roof posts follow the roof valleys and leave the principal movement aisle clear.
    for x in [16,33]:
        for z in [27,39,51]:
            v.box(x,7,z,x,18,z,TRIM)
            v.put(x,8,z,DARK)
    # Three parallel sawtooth units. Each clerestory is vertical, followed by a half-step slope.
    for start in [5,17,29]:
        v.box(start,19,21,start,23,57,GLASS)
        for z in range(21,58,6):v.box(start,19,z,start,24,z,TRIM)
        v.box(start,24,20,start,24,58,CYAN)
        v.box(start,22,22,start,22,56,'iron_bars')
        for i in range(12):
            x=start+i;y=23-i//2
            roof=slab('smooth_quartz','top' if i%2==0 else 'bottom')
            v.box(x,y,20,x,y,58,roof)
            for z in [21,33,45,57]:v.put(x,y,z,slab('polished_andesite','top' if i%2==0 else 'bottom'))
            for z in [21,57]:
                if i:v.box(x,19,z,x,y-1,z,PALE)
        v.box(start+11,18,20,start+11,18,58,TRIM)
    # Perimeter fascia makes the industrial roof readable beyond the signature color.
    for z in [20,58]:v.box(4,18,z,41,18,z,slab('polished_andesite','top'))
    # Static crane bridge: supported rails stay within the production hall.
    for x in [16,33]:v.box(x,15,24,x,15,55,DARK)
    v.box(16,15,30,33,15,31,DARK)
    v.box(17,14,30,32,14,30,'polished_blackstone')
    for x in [17,32]:v.put(x,14,30,'yellow_terracotta')
    for y in [12,13,14]:v.put(24,y,30,'chain[axis=y,waterlogged=false]')
    for z in [25,37,49]:
        for x in [9,36]:lamp(v,x,17,z,True)
    v.path((17,22,19,55),7,'west machinery aisle')
    v.path((29,22,31,55),7,'east machinery aisle')
    v.path((7,54,38,56),7,'rear hall cross aisle')
    v.reserve('整机展示西侧空位',[7,8,32,13,12,49])
    v.reserve('整机展示东侧空位',[35,8,24,38,12,31])
    v.zone('三组锯齿采光顶车间',[5,21,40,57])

def testing_pit(v):
    v.box(20,4,25,27,7,36,STONE)
    v.box(21,5,26,26,8,35,'air')
    v.box(21,4,26,26,4,35,'smooth_stone')
    for x in range(20,28):
        for z in range(25,37):
            if x in [20,27] or z in [25,36]:v.put(x,7,z,'yellow_terracotta' if (x+z)%4<2 else 'polished_blackstone')
    rail(v,(20,25,27,36),8,lambda x,z:z==36 and 22<=x<=24)
    for i in range(4):
        y,z=7-i,36-i
        v.box(22,4,z,24,y-1,z,STONE)
        v.box(22,y,z,24,y,z,stair('stone_brick','south'))
        v.box(22,y+1,z,24,y+2,z,'air')
        v.path((22,z,24,z),y,'service pit stair')
    v.path((22,28,24,32),4,'service pit lower path')
    v.path((21,37,27,40),7,'service pit upper approach')
    for x,z in [(20,28),(27,28),(20,34),(27,34)]:v.put(x,5,z,'sea_lantern')
    v.reserve('调试设备空位',[21,8,42,26,12,49])
    v.zone('下沉检修坑与后侧调试带',[20,25,27,49])

def maintenance_stair(v):
    for i in range(13):
        y,z=7+i,23+i
        v.box(1,y-1,z,3,y-1,z,TRIM)
        v.box(1,y,z,3,y,z,stair('polished_andesite','south'))
        v.put(0,y,z,TRIM);v.put(0,y+1,z,'iron_bars')
        v.put(4,y+1,z,'iron_bars')
        v.path((1,z,3,z),y,'west clerestory access stair')
    v.box(1,19,36,3,19,55,'smooth_stone')
    rail(v,(0,36,4,55),20,lambda x,z:z==36)
    # Guard bases close the exposed landing edges.
    ring(v,(0,36,4,55),19,TRIM)
    for z in [36,43,50,55]:
        for x in [1,3]:v.box(x,7,z,x,18,z,DARK)
    v.path((1,36,3,54),19,'clerestory maintenance gallery')

def parts_warehouse(v):
    v.box(44,7,41,68,7,57,'smooth_stone')
    shell(v,(44,41,68,57),8,23,PALE)
    for x in [44,50,56,62,68]:
        for z in [41,57]:v.box(x,7,z,x,23,z,TRIM)
    for z in [41,49,57]:v.box(68,7,z,68,23,z,TRIM)
    for a,b in [(46,48),(64,66)]:
        grid_window(v,'z',41,a,b,9,22)
        grid_window(v,'z',57,a,b,9,22)
    for a,b in [(43,46),(51,54)]:grid_window(v,'x',68,a,b,9,22)
    for x in [51,60]:
        v.box(x,8,40,x+1,23,40,CYAN)
        v.box(x,8,58,x+1,23,58,CYAN)
        lamp(v,x,15,39,True)
    v.box(69,8,48,69,23,49,CYAN)
    # A white central panel creates space for the future AUI sign without encoding custom text.
    v.box(54,16,40,58,22,40,WHITE)
    v.box(44,24,41,68,24,57,'smooth_stone')
    ring(v,(43,40,69,58),24,TRIM)
    ring(v,(43,40,69,58),25,slab('smooth_quartz'))
    for r in [(49,48,52,50),(61,52,64,54)]:
        ring(v,r,25,'polished_andesite');ring(v,r,26,slab('polished_andesite'))
    # Narrow mezzanine on four sides leaves a large open centre over the parts floor.
    v.box(45,14,42,48,14,56,'smooth_stone')
    v.box(64,14,42,67,14,56,'smooth_stone')
    v.box(49,14,42,63,14,44,'smooth_stone')
    v.box(49,14,53,63,14,56,'smooth_stone')
    for x in [48,64]:
        for z in [44,53]:v.box(x,7,z,x,14,z,TRIM)
    rail(v,(48,44,64,53),15,lambda x,z:z==53 and 60<=x<=62)
    doors(v,53,41)
    v.path((53,42,55,56),7,'parts floor central route')
    v.path((45,45,47,52),14,'parts west mezzanine')
    v.path((65,45,67,52),14,'parts east mezzanine')
    v.path((49,42,63,43),14,'parts front mezzanine')
    v.path((49,54,63,56),14,'parts rear mezzanine')
    v.reserve('齿轮轴承货架空位',[45,8,46,48,12,51])
    v.reserve('液压缸与接口总成空位',[64,8,46,67,12,51])
    v.reserve('后侧部件仓位',[50,8,54,52,12,56])
    v.zone('部件立体仓与窄夹层',[44,41,68,57])

def warehouse_stair(v):
    for i in range(8):
        y,z=7+i,44+i
        v.box(60,max(7,y-1),z,62,y-1,z,TRIM)
        v.box(60,y,z,62,y,z,stair('polished_andesite','south'))
        v.box(60,y+1,z,62,y+2,z,'air')
        v.put(59,y,z,TRIM);v.put(59,y+1,z,'iron_bars')
        v.put(63,y,z,TRIM);v.put(63,y+1,z,'iron_bars')
        v.path((60,z,62,z),y,'parts mezzanine stair')
    v.box(60,14,52,62,14,54,'smooth_stone')
    v.box(60,15,52,62,16,54,'air')
    v.path((60,52,62,54),14,'parts mezzanine landing')
    # Ground-floor short link from main hall to parts warehouse.
    v.box(40,7,44,44,7,50,'smooth_stone')
    shell(v,(40,44,44,50),8,12,WHITE)
    for z in [44,50]:v.box(41,9,z,43,11,z,GLASS)
    v.box(40,13,44,44,13,50,'smooth_stone')
    for x in [40,44]:v.box(x,8,46,x,11,48,'air')
    v.path((38,46,46,48),7,'hall to parts warehouse')

def office(v):
    v.box(41,7,32,68,7,42,'smooth_stone')
    shell(v,(41,32,68,42),8,12,WHITE)
    # Shallow chamfer follows the glazed corner in the master view.
    v.box(41,8,32,43,12,34,'air')
    for x,z in [(41,35),(42,34),(43,33),(44,32)]:
        v.put(x,8,z,TRIM);v.box(x,9,z,x,11,z,GLASS);v.put(x,12,z,WHITE)
    for a,b in [(45,50),(56,60),(63,66)]:grid_window(v,'z',32,a,b,8,11)
    grid_window(v,'x',41,36,40,8,11);grid_window(v,'x',68,34,39,8,11)
    for x in [44,51,55,61,67]:
        v.box(x,7,32,x,12,32,TRIM)
        if x in [51,55,67]:lamp(v,x,11,31,True)
    doors(v,53,32)
    # One subdued staff room is separated from the public trade hall.
    v.box(62,8,33,62,12,41,WHITE)
    v.box(62,8,36,62,10,38,'air')
    v.box(40,13,31,69,13,43,'smooth_stone')
    ring(v,(40,31,69,43),14,slab('smooth_quartz'))
    v.box(43,12,31,69,12,31,CYAN)
    v.box(40,12,34,40,12,42,CYAN)
    v.box(69,12,32,69,12,42,CYAN)
    v.box(50,13,30,58,14,30,WHITE)
    v.box(50,12,30,58,12,30,CYAN)
    # Connections cleared after envelopes; the showroom is accessible without going through the pad.
    for x in [40,41]:v.box(x,8,36,x,11,38,'air')
    v.box(53,8,42,55,11,42,'air')
    # Restore the actual parts-warehouse entry through the shared facade.
    doors(v,53,41)
    v.path((44,35,60,38),7,'public office route')
    v.path((53,33,55,40),7,'office front to warehouse')
    v.path((38,36,44,38),7,'office to machinery hall')
    v.path((63,35,66,40),7,'staff room route')
    v.reserve('唯一主信息柜',[45,8,34,48,10,35])
    v.reserve('仓库查询终端',[57,8,34,59,10,35])
    v.reserve('值班室设备空位',[64,8,39,66,10,40])
    v.zone('玻璃营业前厅与值班间',[41,32,68,42])

def exterior_access(v):
    # Pad is two blocks below the factory; both normal public approaches have full-width treads.
    for i in range(3):
        y,z=5+i,29+i
        v.box(51,5,z,56,y-1,z,STONE)
        v.box(51,y,z,56,y,z,stair('polished_andesite','south'))
        for x in [50,57]:v.put(x,y,z,TRIM);v.put(x,y+1,z,'iron_bars')
        v.path((51,z,56,z),y,'office entry steps')
    for i in range(3):
        y,z=5+i,13+i
        v.box(36,5,z,39,y-1,z,STONE)
        v.box(36,y,z,39,y,z,stair('stone_brick','south'))
        v.box(36,y+1,z,39,y+2,z,'air')
        v.put(35,y,z,TRIM);v.put(35,y+1,z,'iron_bars')
        v.path((36,z,39,z),y,'main deck approach steps')
    v.path((36,4,39,12),5,'lower deck west bypass')
    v.path((36,16,38,19),7,'factory entry landing')
    v.path((6,17,38,19),7,'factory public forecourt')

def apron(v):
    v.box(42,5,4,66,5,28,'gray_concrete')
    ring(v,(42,4,66,28),5,'white_concrete')
    for x in [49,58]:v.box(x,5,10,x+1,5,22,'white_concrete')
    v.box(51,5,15,57,5,17,'white_concrete')
    for x,z in [(42,4),(66,4),(42,28),(66,28)]:v.put(x,5,z,'sea_lantern')
    for z,label in [(7,'装载设备位'),(21,'卸载设备位')]:
        for x in range(70,73):
            for zz in range(z,z+5):
                if x in [70,72] or zz in [z,z+4]:v.put(x,5,zz,'yellow_terracotta' if (x+zz)%4<2 else 'polished_blackstone')
        v.reserve(label,[70,6,z,72,9,z+4])
    for x in [43,51,59,67]:
        v.box(x,3,0,x+1,4,0,CYAN)
        v.put(x,5,0,WHITE)
    v.path((36,2,71,3),5,'front public bypass')
    v.path((67,4,69,30),5,'pad equipment side bypass')
    v.path((58,29,69,31),5,'office east approach')
    v.path((42,29,49,31),5,'office west approach')
    v.zone('共用H收发平台',[42,4,66,28])
    v.reserve('25×25共用货柜作业面',[42,6,4,66,29,28])
    assert not np.any(v.a[6:,4:29,42:67]),'H platform requires clear airspace'

def create(jar):
    v=V(W,D,jar,'station','通用机电装备厂 · AUI 悬空一体式')
    foundation(v);production_hall(v);testing_pit(v);maintenance_stair(v)
    parts_warehouse(v);warehouse_stair(v);office(v);exterior_access(v);apron(v)
    v.levels=[4,5,7,14,19];v.entry=[54,5,29]
    return v.finish()

def platform(v,jar):
    p=V(33,32,jar,'cargo_platform','通用机电装备厂 · 平台编辑组件')
    p.a=v.a[:,:32,41:74].copy();p.names=list(v.names);p.ids=dict(v.ids)
    # Exact bounded crop Y=0..9 keeps platform and entry steps, excluding the office canopy.
    p.a[10:]=0
    p.levels=[5];p.entry=[12,5,29]
    p.zone('25×25 共用H平台',[1,4,25,28])
    for r in v.reserves:
        if r['label'] in ['装载设备位','卸载设备位','25×25共用货柜作业面']:
            b=r['box'];p.reserve(r['label'],[b[0]-41,b[1],b[2],b[3]-41,b[4],b[5]])
    return p.finish()

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');a=p.parse_args()
    v=create(a.jar);pad=platform(v,a.jar)
    for obj in [v,pad]:
        if (a.output/(obj.name+'.nbt')).exists() and not a.overwrite:raise SystemExit('Explicit --overwrite required')
    rows=[v.save(a.output),pad.save(a.output)];rows[0]['pad_origin']=[41,0,0]
    a.work.mkdir(parents=True,exist_ok=True)
    (a.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in rows],ensure_ascii=False))

if __name__=='__main__':main()
