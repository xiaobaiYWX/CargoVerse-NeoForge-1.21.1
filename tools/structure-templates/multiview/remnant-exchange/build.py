"""Image-led REX remnant exchange: repaired hall, timber veranda, lifting court."""
import argparse
import json
import math
from collections import deque
from pathlib import Path
import numpy as np
from blocks import V, slab, stair, state

W,D,F,B=70,65,3,5
STONE='stone_bricks'
TRIM='polished_andesite'
DARK='deepslate_bricks'
RIB='polished_deepslate'
WOOD='stripped_spruce_log[axis=y]'
BX='stripped_spruce_log[axis=x]'
BZ='stripped_spruce_log[axis=z]'
GLASS='gray_stained_glass'
COPPER='waxed_weathered_cut_copper'
RUST='waxed_exposed_cut_copper'
OXIDE='waxed_oxidized_cut_copper'
AIR='air'


def rect(x1,z1,x2,z2):
    return {(x,z) for x in range(x1,x2+1) for z in range(z1,z2+1)}


def border(mask):
    return {(x,z) for x,z in mask if any((x+dx,z+dz) not in mask for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)))}


def stone(x,y,z):
    n=(x*31+y*17+z*43)%47
    if y<8 and n<5:return 'mossy_stone_bricks'
    if n in (7,13,23):return 'cracked_stone_bricks'
    if n==34:return 'tuff_bricks'
    return STONE


class Model(V):
    def __init__(self,*args):
        super().__init__(*args);self.lights=[]

    def masonry(self,x1,y1,z1,x2,y2,z2):
        for y in range(y1,y2+1):
            for x in range(x1,x2+1):
                for z in range(z1,z2+1):self.put(x,y,z,stone(x,y,z))

    def detail(self,x,y,z,s):
        assert self.get(x,y,z)==AIR,('detail collision',x,y,z,self.get(x,y,z))
        self.put(x,y,z,s)

    def light(self,x,y,z,anchor=None):
        self.lights.append((x,y,z,anchor))

    def finish_lights(self):
        for x,y,z,anchor in self.lights:
            if anchor is None:
                assert self.get(x,y-1,z)!=AIR,('lamp base',x,y,z)
            else:
                assert self.get(x,anchor,z)!=AIR,('lamp anchor',x,anchor,z)
                for yy in range(y+1,anchor):self.detail(x,yy,z,'chain[axis=y,waterlogged=false]')
            self.detail(x,y,z,f'lantern[hanging={str(anchor is not None).lower()},waterlogged=false]')


def perimeter(v,r,y,s,gap=lambda x,z:False):
    for x,z in border(rect(*r)):
        if not gap(x,z):v.put(x,y,z,s)


def footing(v):
    main=rect(0,12,69,63)|rect(33,3,69,11)|rect(12,8,24,11)
    main|=rect(36,0,66,2)
    # Small corner cuts leave a readable silhouette without a large landscape slab.
    main-={(x,z) for x in range(3) for z in range(12,15) if x+z<15}
    e=border(main)
    for x,z in main:
        v.box(x,1,z,x,2,z,stone(x,2,z))
        v.put(x,F,z,'andesite' if (x*19+z*7)%41<4 else 'smooth_stone')
        if (x,z) in e:v.box(x,0,z,x,F,z,stone(x,F,z))
        elif x%7==0 or z%7==0:v.put(x,0,z,RIB)
    # Raised, solid building plinth, and repaired cobbled edges.
    v.masonry(1,3,12,32,4,62)
    v.box(1,B,12,32,B,62,'spruce_planks')
    for x in (1,32):v.box(x,4,12,x,B,62,TRIM)
    for z in (12,62):v.box(1,4,z,32,B,z,TRIM)
    # Formal footpath stays clear of ruin fragments and hoist work positions.
    v.box(33,F,31,69,F,36,STONE)
    v.box(34,F,34,39,F,62,STONE)
    for x in range(33,70,6):v.put(x,F,33,'mossy_stone_bricks')


def arch(v,axis,k,center,half,lo,hi,depth=1,fill=GLASS):
    """Locally symmetric stepped arch opening; existing masonry stays around it."""
    for u in range(center-half,center+half+1):
        drop=max(0,abs(u-center)-(half-2))
        cap=hi-drop
        for kk in range(k,k+depth):
            if axis=='x':v.box(kk,lo,u,kk,cap,u,fill)
            else:v.box(u,lo,kk,u,cap,kk,fill)


def hall(v):
    # Tall nave and lower west aisle are one connected reused building.
    v.masonry(11,B+1,26,31,17,26)
    v.masonry(11,B+1,61,31,17,61)
    for x in (11,31):v.masonry(x,B+1,27,x,17,60)
    # Four seven-block bay axes, with five-block clear arched windows.
    axes=(27,34,41,48,55,61)
    for a,b in zip(axes[:-1],axes[1:]):
        c=(a+b)//2
        arch(v,'x',31,c,2,8,14)
        v.box(31,7,c-2,31,7,c+2,TRIM)
    for z in axes:
        for x in (10,32):
            v.masonry(x,4,z,x,14,z)
            v.box(x,5,z-1,x,7,z+1,STONE)
            v.put(x,15,z,stair('stone_brick','east' if x==10 else 'west'))
            v.put(x,8,z,'chiseled_stone_bricks')
    # West nave wall arches link the sheltered low aisle.
    for z in (31,38,45,52,58):arch(v,'x',11,z,1,6,10,fill=AIR)
    v.masonry(3,6,30,3,11,60)
    v.masonry(3,6,60,10,11,60)
    v.masonry(3,6,30,10,11,30)
    arch(v,'z',30,6,1,6,10,fill=AIR)
    for z in (34,41,48,55):
        arch(v,'x',3,z,1,8,10)
        v.masonry(2,4,z-3,2,10,z-3)
    for x in range(2,12):
        yy=12+(x-2)//2
        for z in range(29,62):
            mat=COPPER if z<42 or z>54 else 'deepslate_tiles'
            v.put(x,yy,z,mat)
            v.put(x,yy+1,z,stair('waxed_weathered_cut_copper' if mat==COPPER else 'deepslate_tile','east'))
        for z in (30,60):v.masonry(x,11,z,x,yy-1,z)
    # Front gable and paired door. The arch above is separate from the door leaf.
    for x in range(11,32):
        roof_y=17+min(x-10,32-x)
        for z in (26,61):v.masonry(x,18,z,x,roof_y,z)
    arch(v,'z',26,21,3,14,22)
    v.box(17,13,26,25,13,26,TRIM)
    for x in (20,21):
        for n,half in enumerate(('lower','upper')):
            v.put(x,6+n,26,f'spruce_door[facing=north,half={half},hinge={"left" if x==20 else "right"},open=false,powered=false]')
        v.put(x,8,26,GLASS)
    v.box(19,9,26,22,9,26,'chiseled_stone_bricks')
    # Rectangular patch sheets follow real roof slopes, preserving the high nave.
    for x in range(10,33):
        yy=17+min(x-10,32-x)
        for z in range(25,63):
            left=x<=21
            if left:
                roof='waxed_weathered_cut_copper' if z<44 else 'deepslate_tile'
                if 34<=z<=39 and x<=16:roof='waxed_exposed_cut_copper'
                if z>=52 and x>=16:roof='waxed_weathered_cut_copper'
            else:
                roof='waxed_weathered_cut_copper' if z>=43 else 'deepslate_tile'
                if 43<=z<=47 or 52<=z<=57 and x>=27:roof='waxed_exposed_cut_copper'
            block=roof if 'copper' in roof else 'deepslate_tiles'
            v.put(x,yy,z,block)
            if x==21:
                v.put(x,yy+1,z,slab('stone_brick'))
            else:
                v.put(x,yy+1,z,stair(roof,'east' if x<21 else 'west'))
        # Full gable backing and stone coping support each staircase profile.
        for z in (25,62):
            v.put(x,yy,z,STONE)
            v.put(x,yy+1,z,stair('stone_brick','east' if x<21 else 'west') if x!=21 else slab('stone_brick'))
    for z in (25,62):
        v.put(21,29,z,STONE)
        v.put(21,30,z,'stone_brick_wall[east=none,north=none,south=none,west=none,up=true,waterlogged=false]')
    # Timbers span between the masonry side walls, with empty aisles below.
    for z in (29,36,43,50,57):v.box(12,15,z,30,15,z,BX)
    # Three low custody alcoves share an aisle; no furnishings or locked gameplay doors.
    for z in (36,44,52):
        v.box(13,6,z,16,10,z,'spruce_planks')
        v.box(16,6,z+1,16,10,z+3,'spruce_planks')
        v.box(16,6,z+4,16,8,z+5,AIR)
    v.path((18,27,24,60),B,'nave central aisle')
    v.path((5,32,9,58),B,'low west aisle')
    v.reserve('遗物保管与研究空厅',[19,6,35,28,11,56])
    for z in (37,45,53):v.reserve('侧面遗物保管龛',[13,6,z,15,9,z+3])
    v.zone('修补礼堂与低侧廊',[2,25,33,63])


def gate_tower(v):
    # The tower is a roofless retained ruin; its ground-level passage is usable.
    for x in (2,10):v.masonry(x,6,20,x,24,29)
    for z in (20,29):v.masonry(3,6,z,9,24,z)
    for x in (2,10):
        for z in (20,29):v.masonry(x,4,z,x,26,z)
    for y in (11,18,24):
        perimeter(v,(1,19,11,30),y,STONE)
        perimeter(v,(1,19,11,30),y+1,slab('stone_brick'))
    arch(v,'z',20,6,2,6,10,fill=AIR)
    arch(v,'z',29,6,1,6,10,fill=AIR)
    for x in (2,10):arch(v,'x',x,25,1,14,17)
    arch(v,'z',20,6,1,14,17)
    arch(v,'z',20,6,1,20,22,fill=AIR)
    arch(v,'z',29,6,1,20,22,fill=AIR)
    # Intentional broken crest, not random holes through the bearing shafts.
    for x in range(2,11):
        for z in (20,29):
            extra={2:3,3:2,4:0,5:1,6:0,7:0,8:2,9:3,10:1}[x]
            v.masonry(x,25,z,x,25+extra,z)
    for z in range(21,29):
        for x in (2,10):
            extra=2 if z in (22,23,27) else 0
            v.masonry(x,25,z,x,25+extra,z)
    v.path((5,21,7,28),B,'old gate ground passage')
    v.zone('旧门楼遗存',[1,19,11,30])


def veranda(v):
    # New lightweight addition wraps in front of the older stonework.
    v.box(1,B,12,32,B,25,'spruce_planks')
    for x in (2,8,14,20,26,32):
        for z in (13,24):
            if x<=11 and z>=19:continue
            if x==20:continue
            v.box(x,6,z,x,10,z,WOOD)
            v.put(x,6,z,STONE)
    for z in (13,24):
        v.box(1,11,z,32,11,z,BX)
    # Back beam skirts the tower instead of cutting through it.
    v.box(1,11,24,11,11,24,AIR)
    for x in (2,8,14,20,26,32):
        if x<=11:
            v.box(x,11,13,x,11,18,BZ)
        else:v.box(x,11,13,x,11,25,BZ)
    # Registration room uses the central back strip, with continuous front veranda.
    v.box(12,6,21,31,10,21,'spruce_planks')
    v.box(12,6,21,12,10,25,'spruce_planks')
    v.box(31,6,21,31,10,25,'spruce_planks')
    for a,b in ((13,16),(23,26),(28,30)):
        v.box(a,7,21,b,9,21,GLASS)
        v.box(a,6,21,b,6,21,'dark_oak_planks')
    for x in (19,20):
        for n,half in enumerate(('lower','upper')):
            v.put(x,6+n,21,f'spruce_door[facing=north,half={half},hinge={"left" if x==19 else "right"},open=false,powered=false]')
        v.put(x,8,21,GLASS)
    for x in range(1,34):
        for z in range(12,26):
            if x<=11 and z>=19:continue
            yy=11+(z-12)//5
            tile='waxed_weathered_cut_copper' if x<12 or x>24 else 'spruce'
            if 15<=x<=19:tile='waxed_exposed_cut_copper'
            material=tile if 'copper' in tile else 'spruce_planks'
            v.put(x,yy,z,material)
            v.put(x,yy+1,z,slab(tile))
    # Projecting central entrance is visible at the veranda edge, as in the reference.
    v.box(17,6,13,22,10,13,'dark_oak_planks')
    for x in (17,22):v.box(x,6,13,x,10,13,WOOD)
    for x in (19,20):
        for n,half in enumerate(('lower','upper')):
            v.put(x,6+n,13,f'spruce_door[facing=north,half={half},hinge={"left" if x==19 else "right"},open=false,powered=false]')
        v.put(x,8,13,GLASS)
    # Small striped awning is supported at both ends above the entry landing.
    for x in range(17,23):
        for z in range(10,13):
            yy=10+(z-10)//2
            mat='white_terracotta' if (x-17)//2%2==0 else 'brown_terracotta'
            v.put(x,yy,z,mat)
    for x in (16,23):
        v.box(x,6,12,x,10,12,WOOD)
        v.put(x,6,12,STONE)
    # Braces and lamps occupy the middle of bays, separate from the posts.
    for x in (5,11,17,23,29):
        v.put(x,10,13,stair('spruce','south',half='top'))
    for x in (5,11,29):v.light(x,8,14,11)
    v.light(14,8,20,11)
    v.light(25,8,20,12)
    # Four step courses from the front low approach reach the B=5 porch.
    for z,y in ((8,2),(9,3),(10,4),(11,5)):
        v.box(17,0,z,22,y-1,z,STONE)
        v.box(17,y,z,22,y,z,stair('stone_brick','south'))
        for x in (16,23):
            v.box(x,0,z,x,y,z,STONE)
            v.put(x,y+1,z,'stone_brick_wall[east=none,north=none,south=none,west=none,up=true,waterlogged=false]')
    # East entrance links the platform's bypass to the protected veranda.
    for x,y in ((34,4),(33,5)):
        v.box(x,1,16,x,y-1,19,STONE)
        v.box(x,y,16,x,y,19,stair('stone_brick','west'))
        v.path((x,16,x,19),y,'east porch stair')
    v.path((18,14,21,16),B,'main porch arrival behind paired doors')
    v.path((3,15,31,16),B,'veranda front circulation')
    v.path((18,22,22,25),B,'registration to relic hall')
    v.reserve('唯一主信息柜与协会登记',[13,6,22,16,8,24])
    v.reserve('仓库查询与服务终端',[26,6,22,29,8,24])
    v.zone('木构营业廊与加建登记室',[1,8,34,25])


def relic_arches(v):
    # Existing rear wall: three structurally connected stepped arches.
    v.masonry(36,4,62,67,14,63)
    for cx in (41,51,61):
        arch(v,'z',62,cx,3,4,12,depth=2,fill=AIR)
        for x in (cx-5,cx+5):
            v.masonry(x,3,61,x,13,63)
    for x in range(36,68):
        high=16 if x in (36,37,45,46,55,56,65,66) else 15 if x%5==0 else 14
        v.masonry(x,14,62,x,high,63)
    # A short returned remnant lies behind the maintenance stair landing.
    v.masonry(68,4,57,69,12,63)
    arch(v,'x',68,60,1,4,10,depth=2,fill=AIR)
    # Fallen rib shell rests on actual masonry saddles in a back corner.
    for x in range(57,68):
        for y in range(4,16):
            dist=math.hypot(x-62,y-8)
            if 4.2<=dist<=5.8 and not (x<60 and y>10):
                for z in range(57,61):
                    material=OXIDE if z in (57,60) else RUST
                    v.put(x,y,z,material)
    for x in (58,65):
        v.masonry(x-1,3,56,x+1,5,61)
    # Low recovered fragments sit outside walkways, not across usable room floors.
    for x,z,h in ((37,55,2),(39,58,1),(56,60,2)):
        v.masonry(x,4,z,x+1,3+h,z+1)
    v.zone('残存拱墙与落地机械壳体',[35,55,69,64])


def crane(v):
    # Four grounded piers hold two truss faces and an unobstructed lifting bay.
    for x in (43,63):
        for z in (46,52):
            v.masonry(x-2,3,z-2,x+2,4,z+2)
            v.box(x-1,5,z-1,x+1,6,z+1,RIB)
            v.box(x,7,z,x,26,z,DARK)
            v.box(x-1,7,z,x+1,8,z,STONE)
            for y in (12,18,23):v.put(x,y,z,RUST)
        v.box(x,22,46,x,23,52,RIB)
    # Continuous top/bottom chords, triangulated by shared integer axes.
    for z in (47,51):
        v.box(41,23,z,65,23,z,DARK)
        v.box(41,28,z,65,28,z,DARK)
        for i,a in enumerate(range(43,63,5)):
            for n in range(6):
                yy=round(24+3*n/5) if i%2==0 else round(27-3*n/5)
                v.put(a+n,yy,z,RIB)
        for x in (41,43,48,53,58,63,65):
            v.box(x,24,z,x,27,z,DARK)
            if x in (43,53,63):v.put(x,24,z,RUST)
    for x in (41,43,48,53,58,63,65):
        v.box(x,23,47,x,23,51,RIB)
        v.box(x,28,47,x,28,51,RIB)
    for x in (43,63):
        v.box(x,24,46,x,29,46,DARK)
        v.box(x,24,52,x,29,52,DARK)
    # Static trolley, hanging chain, and three-sided hook: all actually connected.
    v.box(52,22,48,54,23,50,RIB)
    for y in range(13,22):v.put(53,y,49,'chain[axis=y,waterlogged=false]')
    v.box(53,10,49,53,12,49,DARK)
    v.box(53,9,49,55,9,49,RIB)
    v.put(55,10,49,RIB)
    # Real three-wide outer stair climbs from y=3 to the low maintenance deck at 22.
    for n in range(1,20):
        z=33+n;y=F+n
        v.box(66,1,z,68,y-1,z,STONE)
        v.box(66,y,z,68,y,z,stair('spruce','south'))
        for x in (65,69):
            v.box(x,max(1,y-2),z,x,y,z,STONE)
            v.put(x,y+1,z,'spruce_fence[north=true,south=true,east=false,west=false,waterlogged=false]')
        v.path((66,z,68,z),y,'crane maintenance stair')
    v.box(61,22,53,69,22,56,'spruce_planks')
    for x in (61,69):v.box(x,23,54,x,23,56,'spruce_fence[north=true,south=true,east=false,west=false,waterlogged=false]')
    v.box(61,23,56,69,23,56,'spruce_fence[north=false,south=false,east=true,west=true,waterlogged=false]')
    v.box(61,22,50,63,22,53,'spruce_planks')
    v.path((64,54,68,55),22,'stair landing')
    # Lower lamp pedestals use independent coordinates in front of the four feet.
    for x in (43,63):
        v.box(x,4,43,x,5,43,TRIM);v.light(x,6,43)
    v.reserve('吊装鉴定空场',[47,4,39,59,8,54])
    v.reserve('吊机低检修台',[64,23,54,68,25,55])
    v.zone('桁架吊机、空作业场与实梯',[40,33,69,56])


def platform_deck(v):
    # Same platform in the station and in its editing crop.
    v.box(33,1,0,69,2,32,STONE)
    v.box(33,F,0,69,F,32,'smooth_stone')
    perimeter(v,(33,0,69,32),F,TRIM)
    v.box(38,F,4,62,F,28,'smooth_stone')
    perimeter(v,(37,3,63,29),F,'smooth_sandstone')
    for x in (43,55):v.box(x,F,9,x+1,F,23,'white_concrete')
    v.box(45,F,15,54,F,17,'white_concrete')
    for x in (34,68):
        v.box(x,4,3,x,4,29,'iron_bars')
    for x,z in ((34,1),(68,1),(34,31),(68,31)):
        v.box(x,0,z,x,4,z,STONE)
        v.put(x,5,z,slab('stone_brick'))
        v.light(x,6,z)
    for x in (36,65):
        for z in (7,14,21,27):
            v.put(x,F,z,RUST)
    v.reserve('平台西侧设备带',[35,4,7,37,7,26])
    v.reserve('平台东侧设备带',[64,4,7,66,7,26])
    v.reserve('25×25 H 作业面及净空',[38,4,4,62,23,28])
    v.path((38,30,67,32),F,'platform rear crosswalk')
    v.path((35,4,36,29),F,'platform west bypass')
    v.path((66,4,67,29),F,'platform east bypass')
    v.zone('共用 H 平台与两侧设备带',[33,0,69,32])


def yard(v):
    # Nave east side access and its backed two-step stair.
    arch(v,'x',31,44,1,6,10,fill=AIR)
    for x,y in ((33,4),(32,5)):
        v.box(x,1,43,x,y-1,45,STONE)
        v.box(x,y,43,x,y,45,stair('stone_brick','west'))
    # A small open appraisal bench shelter is physically part of the veranda extension.
    for x in (32,37):
        for z in (26,31):
            v.box(x,4,z,x,8,z,WOOD);v.put(x,4,z,STONE)
    for x in range(32,38):
        yy=10-(x-32)//3
        v.box(x,yy,25,x,yy,32,'spruce_planks')
        v.box(x,yy+1,25,x,yy+1,32,slab('spruce'))
    v.box(32,8,26,37,8,26,BX)
    v.box(32,8,31,37,8,31,BX)
    v.reserve('有顶鉴定设备空位',[34,4,27,35,7,30])
    # Retained side boundary, with no debris along the active station crosswalk.
    for z in range(34,63):
        v.masonry(0,4,z,0,5+(z%7==0),z)
    v.path((35,34,39,53),F,'yard main pedestrian spine')
    v.path((40,35,63,38),F,'lift yard front crosswalk')
    for x,z in ((40,34),(59,34),(38,54)):
        v.put(x,4,z,STONE);v.put(x,5,z,slab('stone_brick'));v.light(x,6,z)


def check_authored_layout(v):
    # Local pre-export checks answer the known lamp, blocked-route and asymmetry failures.
    def standable(x,z):
        if not(0<=x<W and 0<=z<D) or v.get(x,B,z)==AIR:return False
        return all(v.get(x,y,z)==AIR or '_door[' in v.get(x,y,z) for y in (B+1,B+2))
    start=(19,15);seen={start};todo=deque([start])
    while todo:
        x,z=todo.popleft()
        for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
            q=x+dx,z+dz
            if q not in seen and standable(*q):seen.add(q);todo.append(q)
    assert {(20,23),(21,40),(6,40),(6,24)}<=seen,'disconnected trading or custody room'
    assert not np.any(v.a[4:,4:29,38:63]),'platform airspace occupied'
    for z in (30,37,44,51,58):
        # Window geometry is mirrored; intentional masonry weathering is ignored.
        if z==44:continue
        for dz in (1,2):
            for y in range(8,15):
                assert (v.get(31,y,z-dz)==GLASS)==(v.get(31,y,z+dz)==GLASS),('window symmetry',z,y)


def create(jar):
    v=Model(W,D,jar,'station','遗民打捞交换所 · 旧礼堂与吊装庭院')
    footing(v);hall(v);veranda(v);gate_tower(v);relic_arches(v);crane(v);platform_deck(v);yard(v)
    v.finish_lights();check_authored_layout(v)
    v.levels=[3,5,22];v.entry=[19,5,12]
    return v.finish()


def platform(v,jar):
    isolated=Model(W,D,jar,'platform_source','同平台原始构件')
    platform_deck(isolated)
    isolated.finish_lights()
    p=Model(37,33,jar,'cargo_platform','遗民打捞交换所 · 同平台编辑组件')
    # The same construction routine excludes adjacent porch/assessment structures.
    p.a=isolated.a[:,:33,33:70].copy()
    p.names,p.ids=list(isolated.names),dict(isolated.ids)
    p.levels=[3];p.entry=[18,3,32]
    p.zone('同一座平台',[0,0,36,32])
    for row in isolated.reserves:
        b=row['box']
        if row['label'].startswith('平台') or row['label'].startswith('25×25'):
            p.reserve(row['label'],[b[0]-33,b[1],b[2],b[3]-33,b[4],b[5]])
    return p.finish()


def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path)
    p.add_argument('--preview',type=Path);p.add_argument('--export',action='store_true');a=p.parse_args()
    v=create(a.jar);pad=platform(v,a.jar)
    if a.preview:
        from render_v2 import Textures,view
        a.preview.parent.mkdir(parents=True,exist_ok=True)
        view(v.a[:v.h],[state(s) for s in v.names],Textures(a.jar),a.preview,'REX 遗民打捞交换所 · 构建中')
    if a.export:
        rows=[v.save(a.output),pad.save(a.output)];rows[0]['pad_origin']=[33,0,0]
        a.work.mkdir(parents=True,exist_ok=True)
        (a.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':m.name+'.nbt','size':[m.w,m.h,m.d],'solid_blocks':int(np.count_nonzero(m.a))} for m in (v,pad)]))


if __name__=='__main__':main()
