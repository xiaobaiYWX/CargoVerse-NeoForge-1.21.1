"""BDS suspended garrison. One formal export, then presentation only."""
import argparse,json
from pathlib import Path
import numpy as np
from blocks import V,ring,rail,shell,slab,stair,lamp

W,D=70,64
F=5
STONE='stone_bricks'
TUFF='tuff_bricks'
TRIM='polished_andesite'
DARK='deepslate_bricks'
EDGE='polished_deepslate'
GREEN='green_concrete'
WHITE='white_concrete'
GLASS='light_gray_stained_glass'

def inside(x,z):
    return 0<=x<W and 0<=z<D and (z>=25 or 19<=x<=51 or 11<=x<=59 and z>=9)

def foundation(v):
    edges=[]
    for x in range(W):
        for z in range(D):
            if not inside(x,z):continue
            border=any(not inside(x+dx,z+dz) for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)])
            v.box(x,3,z,x,4,z,STONE)
            v.put(x,5,z,TRIM if border else ('andesite' if (x*17+z*31)%23==0 else 'smooth_stone'))
            if x%8==3 or z%8==3:v.put(x,2,z,DARK)
            if border:edges.append((x,z))
    for x,z in edges:
        v.put(x,6,z,'iron_bars')
        # Shallow tapered ribs beneath the projecting outer deck.
        if x%8==3 or z%8==3:
            v.box(x,0,z,x,2,z,STONE)
            for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)]:
                if inside(x+dx,z+dz):
                    v.box(x+dx,1,z+dz,x+dx,2,z+dz,STONE)
                    if inside(x+2*dx,z+2*dz):v.put(x+2*dx,2,z+2*dz,TUFF)
        if (z in [0,9,27,63] and x%8 in [2,3,4]) or (x in [0,11,59,69] and z%9 in [2,3,4]):
            v.box(x,3,z,x,4,z,GREEN)
            if x%8==3 or z%9==3:v.put(x,4,z,WHITE)
        if (z in [0,9,27,63] and x%8==7) or (x in [0,11,59,69] and z%10==6):
            v.put(x,6,z,STONE);v.put(x,7,z,slab('stone_brick'));lamp(v,x,8,z)
    # The front deck has two stout corner caps, outside the H and both bypass lanes.
    for x in [20,48]:
        v.box(x,1,0,x+2,7,1,STONE)
        v.box(x,8,0,x+2,8,1,slab('polished_andesite'))
        v.box(x+1,3,0,x+1,7,0,GREEN)
        v.put(x+1,6,0,WHITE)
        lamp(v,x+1,9,1)
    # Edge paving separates the raised administrative approach from the flat court.
    for x in [26,43]:v.box(x,5,29,x,5,44,TRIM)
    for x,z in [(21,5),(49,5),(21,25),(49,25),(26,31),(43,31),(26,44),(43,44)]:v.put(x,5,z,'sea_lantern')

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
        v.box(a,hi+1,k,b,hi+1,k,slab('polished_andesite','top'))
    else:
        v.box(k,lo,a,k,hi,b,GLASS)
        v.box(k,lo-1,a,k,lo-1,b,TRIM)
        v.box(k,hi+1,a,k,hi+1,b,slab('polished_andesite','top'))

def roof(v,r,y,gap=lambda x,z:False):
    x1,z1,x2,z2=r
    v.box(x1,y,z1,x2,y,z2,'smooth_stone')
    ring(v,r,y,TRIM)
    ring(v,r,y+1,slab('stone_brick'))
    rail(v,r,y+2,gap)
    for x,z in [(x1,z1),(x2,z1),(x1,z2),(x2,z2)]:
        v.put(x,y+1,z,STONE);v.put(x,y+2,z,slab('polished_andesite'));lamp(v,x,y+3,z)
    # Openings through parapets include their stone curb, not just the bars.
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            if (x in [x1,x2] or z in [z1,z2]) and gap(x,z):v.box(x,y+1,z,x,y+2,z,'air')

def pilaster(v,x,z,y1,y2,brand=False):
    v.box(x,y1,z,x,y2,z,TRIM)
    v.put(x,y1,z,STONE);v.put(x,y2,z,STONE)
    if brand:v.box(x,y1+2,z,x,y2-1,z,GREEN)

def low_wings(v):
    # Rear single-storey arms connect the forward supply rooms to the administration.
    for x1,x2 in [(3,21),(48,66)]:
        shell(v,(x1,30,x2,60),6,12,TUFF)
        v.box(x1,5,30,x2,5,60,'smooth_stone')
        ring(v,(x1,30,x2,60),6,STONE)
        for z in [30,37,44,52,60]:
            for x in [x1,x2]:pilaster(v,x,z,5,12)
        for a,b in [(33,35),(39,41),(46,49),(54,57)]:
            for x in [x1,x2]:window(v,'x',x,a,b)
        roof(v,(x1-1,29,x2+1,61),13,
             lambda x,z: x in [22,47] and (41<=z<=44 or 51<=z<=54))
        # Transverse bearing wall separates the front rooms from a shared rear passage.
        v.box(x1+1,6,42,x2-1,12,42,STONE)
        v.box(x1+1,6,46,x2-1,12,46,STONE)
        for a in ([7,16] if x1==3 else [50,56,62]):
            v.box(a,6,42,a+1,8,42,'air')
        v.box(x1+7,6,46,x1+9,9,46,'air')
        for z in [44,53]:
            for x in [x1+3,x2-3]:lamp(v,x,12,z,True)
    # Medical and rations are separate rooms, not furnished interiors.
    v.box(12,6,31,12,12,41,STONE)
    v.box(4,6,30,11,12,30,'light_gray_concrete')
    for x in [3,12,21]:pilaster(v,x,29,5,12,True)
    door(v,'z',30,7);door(v,'z',30,16)
    v.box(6,9,29,10,11,29,GREEN)
    v.box(8,9,29,8,11,29,WHITE);v.box(7,10,29,9,10,29,WHITE)
    v.box(14,9,29,19,10,29,'stripped_spruce_wood[axis=x]')
    v.box(14,11,29,19,11,29,GREEN)
    for x in [6,10,15,19]:lamp(v,x,8,29,True)
    for x in [4,20]:v.box(x,6,30,x,8,30,'stripped_spruce_log[axis=y]')
    # Three six-block structural spans and three independently accessible reserves bays.
    for x in [54,60]:v.box(x,6,31,x,12,41,STONE)
    for x in [48,54,60,66]:pilaster(v,x,29,5,12,True)
    for x in [50,56,62]:
        door(v,'z',30,x)
        v.box(x-1,10,29,x+2,11,29,GREEN)
        for xx in [x-1,x+2]:lamp(v,xx,8,29,True)
    # Window-free rear wall panels carry manufacturer accents at real corner piers.
    for x in [4,20,49,65]:
        v.box(x,7,61,x,11,61,GREEN)
        v.put(x,12,61,TRIM)
    # Court-side access to each passage.
    for x in [21,48]:v.box(x,6,43,x,9,45,'air')
    v.path((4,43,20,45),5,'west ground cross passage')
    v.path((49,43,65,45),5,'east ground cross passage')
    for x in [7,16,50,56,62]:v.path((x,31,x+1,41),5,'front supply room access')
    v.reserve('医疗用品与急救工作位',[4,6,34,6,9,40])
    v.reserve('长效口粮储备空位',[18,6,34,20,9,40])
    for i,x in enumerate([49,55,61]):v.reserve(f'防务储备仓 {i+1}',[x,6,34,x+3,10,40])
    v.reserve('后侧补给整备空位',[50,6,49,63,10,57])
    v.zone('医疗与口粮翼',[3,30,21,46]);v.zone('三仓储备与后侧补给翼',[48,30,66,60])

def administration(v):
    v.box(22,5,48,47,7,60,STONE)
    shell(v,(22,48,47,60),8,19,TUFF)
    v.box(23,7,49,46,7,59,'smooth_stone')
    v.box(22,13,48,47,13,60,'smooth_stone')
    for x in [22,31,38,47]:
        for z in [48,60]:pilaster(v,x,z,7,19)
    for z in [48,54,60]:
        for x in [22,47]:pilaster(v,x,z,7,19)
    for z in [48,60]:
        for a,b in [(25,29),(40,44)]:
            window(v,'z',z,a,b,9,11);window(v,'z',z,a,b,15,18)
        v.box(23,13,z,46,13,z,TRIM)
        v.box(23,19,z,46,19,z,TRIM)
    for x in [23,46]:
        v.box(x,8,47,x,18,47,GREEN)
        v.put(x,12,47,WHITE);v.put(x,19,47,TRIM)
    door(v,'z',48,33,7)
    v.box(31,11,47,38,11,47,GREEN)
    v.box(31,12,46,38,12,47,slab('polished_andesite'))
    v.box(33,15,48,36,16,48,GLASS)
    v.box(32,17,47,37,19,47,GREEN)
    # Architectural emblem plate; textual signs are left to later editing.
    v.box(33,18,46,36,18,46,WHITE)
    for x in [30,39]:lamp(v,x,10,47,True)
    roof(v,(21,47,48,61),20)
    for x in [22,47]:
        # Same-level access between upper administration and the low roof patrol circuit.
        door(v,'x',x,52,13,'west' if x==22 else 'east')
        # Raised ground floor reached through three-wide side approaches.
        v.box(x,8,49,x,10,51,'air')
    v.box(23,8,56,40,12,56,STONE)
    v.box(33,8,56,35,10,56,'air')
    # Two short, separate internal stair flights avoid a full-height atrium.
    interior_stair(v,41,43,50,7,13,'administration upper floor')
    interior_stair(v,26,28,50,13,20,'administration roof')
    for x in [25,44]:
        for z in [50,58]:lamp(v,x,12,z,True)
    v.path((33,49,35,59),7,'administration public and records aisle')
    v.path((30,49,39,55),13,'administration upper cross aisle')
    v.path((29,58,45,59),20,'administration roof landing')
    v.reserve('唯一贸易点信息柜',[25,8,50,29,10,52])
    v.reserve('值班与登记设备位',[37,8,50,39,10,53])
    v.reserve('后部记录留空',[24,8,58,30,10,59])
    v.reserve('二层驻防调度留空',[31,14,56,38,17,59])
    v.zone('两层驻防管理楼',[22,48,47,60])

def interior_stair(v,x1,x2,z0,lo,hi,label):
    # Remove only the flight's openings through intermediate floor and ceiling.
    for i in range(hi-lo+1):
        y,z=lo+i,z0+i
        v.box(x1,y+1,z,x2,y+3,z,'air')
        v.box(x1,y-1,z,x2,y-1,z,TRIM)
        v.box(x1,y,z,x2,y,z,stair('polished_andesite','south'))
        for x in [x1-1,x2+1]:v.put(x,y+1,z,'iron_bars')
        v.path((x1,z,x2,z),y,label+' flight')
    z=z0+hi-lo+1
    v.box(x1,hi,z,x2,hi,z+1,'smooth_stone')
    v.box(x1,hi+1,z,x2,hi+2,z+1,'air')
    v.path((x1,z,x2,z+1),hi,label+' landing')

def court_stairs(v):
    for x1,x2 in [(23,25),(44,46)]:
        for i in range(9):
            y,z=5+i,32+i
            v.box(x1,5,z,x2,y-1,z,STONE)
            v.box(x1,y,z,x2,y,z,stair('stone_brick','south'))
            v.box(x1,y+1,z,x2,y+2,z,'air')
            for x in [x1-1,x2+1]:v.put(x,y,z,TRIM);v.put(x,y+1,z,'iron_bars')
            v.path((x1,z,x2,z),y,'courtyard to wing roof')
        a,b=(19,25) if x1==23 else (44,50)
        v.box(a,13,41,b,13,44,'smooth_stone')
        v.box(a,14,41,b,15,44,'air')
        # Guard the projection into the court; leave the wing-side passage open.
        edge=26 if x1==23 else 43
        v.box(edge,13,41,edge,13,44,TRIM)
        v.box(edge,14,41,edge,14,44,'iron_bars')
        v.box(a,14,45,b,14,45,'iron_bars')
        v.path((a+1 if x1==23 else a,41,b,42 if x1==23 else 43),13,'wing roof stair landing')
    for i in range(3):
        y,z=5+i,45+i
        v.box(32,5,z,36,y-1,z,STONE)
        v.box(32,y,z,36,y,z,stair('polished_andesite','south'))
        for x in [31,37]:v.put(x,y,z,TRIM);v.put(x,y+1,z,'iron_bars')
        v.path((32,z,36,z),y,'management entrance steps')
    # Side approaches rise two blocks from the shared passages into the ground floor.
    for i in range(3):
        for x,face in [(19+i,'east'),(50-i,'west')]:
            y=5+i
            v.box(x,5,49,x,y-1,51,STONE)
            v.box(x,y,49,x,y,51,stair('stone_brick',face))
            v.box(x,y+1,49,x,y+2,51,'air')
            v.path((x,49,x,51),y,'side administration approach')
    v.path((27,29,42,44),5,'open inner court')
    v.path((2,26,22,28),5,'medical entry porch')
    v.path((48,26,67,28),5,'reserves entry porch')
    # Keep a clear loop across the two low roofs through the administration second floor.
    for r in [(19,46,20,58),(49,46,51,58)]:v.path(r,13,'low roof patrol route')
    for x in [21,48]:v.path((x,52,x,53),13,'upper floor exterior threshold')
    v.zone('开放内院与双侧屋顶梯',[22,30,47,47])

def observation(v):
    # Tower stands on the rear-left ground deck; it does not float over the medical roof.
    shell(v,(5,51,13,60),6,21,DARK)
    v.box(5,5,51,13,5,60,'smooth_stone')
    door(v,'z',51,8,5)
    for x in [5,13]:
        for z in [51,60]:pilaster(v,x,z,5,21)
    v.box(7,15,50,11,20,50,GREEN)
    v.box(8,18,49,10,18,49,WHITE)
    v.box(4,22,50,14,22,61,'smooth_stone')
    ring(v,(4,50,14,61),22,TRIM)
    rail(v,(4,50,14,61),23,lambda x,z:x==14 and 54<=z<=56)
    for x in [5,13]:
        for z in [51,60]:
            v.box(x,23,z,x,26,z,TRIM)
            lamp(v,x,25,z-1 if z==51 else z+1,True)
    v.box(4,27,50,14,27,61,EDGE)
    ring(v,(4,50,14,61),27,slab('polished_andesite','top'))
    v.box(6,28,52,12,28,59,slab('deepslate_tile'))
    # Exposed three-block-wide ascent from the medical roof to the observation landing.
    for i in range(10):
        y,z=13+i,43+i
        v.box(16,y-1,z,18,y-1,z,TRIM)
        v.box(16,y,z,18,y,z,stair('stone_brick','south'))
        for x in [15,19]:v.put(x,y,z,STONE);v.put(x,y+1,z,'iron_bars')
        if i in [3,7]:v.box(17,13,z,17,y-2,z,DARK)
        v.path((16,z,18,z),y,'observation stair')
    v.box(14,22,53,19,22,56,'smooth_stone')
    v.box(14,23,54,19,24,56,'air')
    v.box(19,23,53,19,23,57,'iron_bars')
    v.box(14,23,57,18,23,57,'iron_bars')
    v.box(14,23,53,15,23,53,'iron_bars')
    v.path((14,54,18,56),22,'observation top landing')
    v.path((6,54,13,56),22,'covered lookout')
    # Existing low-roof parapet has a full opening at the tower stair approach.
    v.path((16,39,18,42),13,'observation stair lower landing')
    v.reserve('瞭望值班设备空位',[7,23,58,11,25,59])
    v.zone('单座瞭望台及接入外梯',[4,43,19,61])

def apron(v):
    v.box(23,5,3,47,5,27,'gray_concrete')
    ring(v,(23,3,47,27),5,WHITE)
    for x in [30,39]:v.box(x,5,9,x+1,5,21,WHITE)
    v.box(32,5,14,38,5,16,WHITE)
    for x,z in [(23,3),(47,3),(23,27),(47,27)]:v.put(x,5,z,'sea_lantern')
    for x,label in [(13,'装载设备空位'),(53,'卸载设备空位')]:
        v.box(x,5,12,x+4,5,18,EDGE)
        for xx in range(x,x+5):
            for z in range(12,19):
                if xx in [x,x+4] or z in [12,18]:v.put(xx,5,z,'yellow_concrete' if (xx+z)%4<2 else EDGE)
        v.reserve(label,[x,6,12,x+4,9,18])
    v.path((20,3,22,28),5,'H west public bypass')
    v.path((48,3,50,28),5,'H east public bypass')
    v.path((23,1,47,2),5,'H front bypass')
    v.path((12,22,58,25),5,'equipment and porch cross route')
    v.zone('共用 H 航空收发平台',[23,3,47,27])
    v.reserve('25×25 共用货柜作业面',[23,6,3,47,29,27])
    assert not np.any(v.a[6:,3:28,23:48]),'H airspace'

def create(jar):
    v=V(W,D,jar,'station','边境驻防补给港 · BDS 悬空一体式')
    foundation(v);low_wings(v);administration(v);court_stairs(v);observation(v);apron(v)
    v.levels=[5,7,13,20,22];v.entry=[34,5,44]
    return v.finish()

def platform(v,jar):
    p=V(51,29,jar,'cargo_platform','边境驻防补给港 · 共用平台编辑组件')
    p.a=v.a[:,:29,10:61].copy();p.names=list(v.names);p.ids=dict(v.ids)
    p.a[10:]=0
    p.levels=[5];p.entry=[24,5,28]
    p.zone('25×25 共用 H 平台',[13,3,37,27])
    for r in v.reserves:
        if r['label'] in ['装载设备空位','卸载设备空位','25×25 共用货柜作业面']:
            b=r['box'];p.reserve(r['label'],[b[0]-10,b[1],b[2],b[3]-10,b[4],b[5]])
    return p.finish()

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');a=p.parse_args()
    v=create(a.jar);pad=platform(v,a.jar)
    for obj in [v,pad]:
        if (a.output/(obj.name+'.nbt')).exists() and not a.overwrite:raise SystemExit('Explicit --overwrite required')
    rows=[v.save(a.output),pad.save(a.output)];rows[0]['pad_origin']=[10,0,0]
    a.work.mkdir(parents=True,exist_ok=True)
    (a.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in rows],ensure_ascii=False))

if __name__=='__main__':main()
