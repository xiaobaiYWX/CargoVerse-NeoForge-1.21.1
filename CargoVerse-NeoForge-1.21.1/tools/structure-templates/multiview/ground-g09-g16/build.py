"""Eight small building compounds derived from the saved individual concept boards.

Only vanilla architectural shells and visible exterior equipment are delivered.
The separate 33x33 operational station layouts remain future integration work.
"""
import argparse
import json
from pathlib import Path

import numpy as np
from primitives import V, slab, stair, wall, ring, log, shell, doors, gable, shed, safe_lantern, post_lamp, tank, preserve_exterior

HERE = Path(__file__).resolve().parent


def base(v, paved=False):
    # A thin, grounded apron; no floating platform or deep slab foundation.
    for z in range(v.d):
        for x in range(v.w):
            edge = x in (0,v.w-1) or z in (0,v.d-1)
            mat = 'stone_bricks' if paved else 'coarse_dirt'
            if not edge:
                mat = ('andesite' if (x//3+z//4)%4==0 else 'stone') if paved else ('coarse_dirt' if (x//4+z//3)%3==0 else 'dirt')
            v.put(x,1,z,mat)
    v.box(1,1,1,v.w-2,1,3,'stone_bricks')


def footings(v,r):
    x1,z1,x2,z2=r
    v.box(x1,0,z1,x2,1,z2,'cobblestone')
    ring(v,r,2,'stone_bricks')


def window_z(v,x1,x2,z,y=4,h=2,trim='spruce',glass='glass'):
    v.box(x1,y,z,x2,y+h-1,z,glass)
    v.box(x1,y+h,z,x2,y+h,z,log(trim,'x'))
    v.box(x1,y-1,z,x2,y-1,z,'stone_bricks')


def window_x(v,x,z1,z2,y=4,h=2,trim='spruce',glass='glass'):
    v.box(x,y,z1,x,y+h-1,z2,glass)
    v.box(x,y+h,z1,x,y+h,z2,log(trim,'z'))
    v.box(x,y-1,z1,x,y-1,z2,'stone_bricks')


def beam(v,x1,z1,x2,z2,y,wood='spruce'):
    v.box(x1,y,z1,x2,y,z2,log(wood,'x' if x1!=x2 else 'z'))


def brace(v,x,z,y,dx,wood='spruce'):
    v.put(x+dx,y-1,z,stair(wood,'west' if dx==1 else 'east','top'))


def leaf(v,x,z,y=2,wood='oak'):
    assert v.get(x,y,z)=='air'
    v.put(x,y,z,f'{wood}_leaves[distance=1,persistent=true,waterlogged=false]')


def bench(v,x,z,w=3,wood='spruce'):
    v.box(x,2,z,x+w-1,2,z,stair(wood,'south'))
    for xx in (x-1,x+w):
        v.put(xx,2,z,f'{wood}_trapdoor[facing={"east" if xx<x else "west"},half=bottom,open=true,powered=false,waterlogged=false]')


def porch(v,x1,x2,z1,z2,post='spruce',roof='spruce',y=6,pillars=None):
    v.box(x1,2,z1,x2,2,z2,'spruce_planks')
    pillars=pillars or [x1,x2]
    for x in pillars:
        v.put(x,2,z1,'cobblestone')
        v.box(x,3,z1,x,y,z1,log(post))
    beam(v,x1,z1,x2,z1,y,post)
    v.box(x1-1,y+1,z1-1,x2+1,y+1,z2,slab(roof,'top'))
    for a,b in zip(pillars,pillars[1:]):
        if b-a>=4:
            safe_lantern(v,(a+b)//2,y-1,z1)
    for x in range((x1+x2)//2-1,(x1+x2)//2+2):
        v.put(x,2,z1-1,stair('stone_brick','south'))


def gable_z(v,r,eave,roof,fill,frame=None):
    x1,z1,x2,z2=r
    mid=(x1+x2)//2
    for x in range(x1,x2+1):
        rise=min(x-x1,x2-x)
        y=eave+rise
        for z in (z1+1,z2-1):
            if rise:v.box(x,eave,z,x,y-1,z,fill)
            if frame and rise>1:v.put(x,y-1,z,frame)
        if x==mid and (x2-x1)%2==0:
            v.box(x,y,z1,x,y,z2,slab(roof))
        else:v.box(x,y,z1,x,y,z2,stair(roof,'east' if x<=mid else 'west'))


def hip(v,r,eave,material='waxed_weathered_cut_copper',pitch=2):
    x1,z1,x2,z2=r
    # Full lower courses support the stepped cap; no unplanned half-height holes.
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            rise=min(x-x1,x2-x,z-z1,z2-z)//pitch
            if rise:v.box(x,eave,z,x,eave+rise-1,z,material)
            v.put(x,eave+rise,z,slab(material,'top'))


def empty_barrel(v,x,y,z):
    v.put(x,y,z,'barrel[facing=up,open=false]')


def chimney(v,x,z,lo,hi):
    v.box(x,lo,z,x,hi-2,z,'cobblestone')
    v.put(x,hi-1,z,wall('cobblestone'))
    v.put(x,hi,z,slab('stone_brick'))


def front_path(v,x1,x2,zend):
    v.box(x1,1,0,x2,1,zend,'stone_bricks')
    v.path((x1,0,x2,min(2,zend)),1,'front approach')


def frame_front(v,xs,z,y1,y2,kind='spruce'):
    for x in xs:
        v.box(x,y1,z,x,y2,z,log(kind))
        v.put(x,2,z,'cobblestone')


def g09(v):
    base(v)
    # Main inn and adjoining lower open shed share the x=14 structural wall.
    footings(v,(2,6,14,17))
    shell(v,(2,6,14,17),2,7,'white_terracotta',log())
    for z in (6,17):frame_front(v,[2,6,10,14],z,3,7)
    for z in (6,17):
        for a,b in ((3,5),(11,13)):window_z(v,a,b,z)
    for x in (2,14):
        for a,b in ((8,10),(13,15)):window_x(v,x,a,b)
    doors(v,8,6,2,width=1)
    doors(v,8,17,2,width=1,facing='north')
    gable(v,(1,5,15,18),7,'brick','white_terracotta',log())
    # Small attic accents sit entirely within the gable triangles.
    for x in (2,14):v.box(x,9,10,x,10,12,'spruce_planks')
    porch(v,2,14,3,5,pillars=[2,6,10,14],y=5)
    v.box(15,2,7,22,2,17,'spruce_planks')
    shed(v,(15,6,23,18),2,6,log(),'brick',step=5)
    for x in (16,22):v.put(x,2,7,'cobblestone')
    # Open sorting rack and its own light, never placed through a post.
    for x in (18,21):
        v.box(x,3,16,x,5,16,log())
    for y in (3,5):v.box(18,y,16,21,y,16,slab('spruce','top'))
    for x in (18,20):empty_barrel(v,x,4,16)
    safe_lantern(v,19,5,7)
    chimney(v,11,14,8,15)
    bench(v,3,1)
    front_path(v,7,9,2)
    for x,z in ((1,6),(1,17),(22,20),(14,20)):leaf(v,x,z)
    v.zone('营业与休息屋',[2,6,14,17]);v.zone('分拣棚',[15,6,23,18])
    return [(2,3,6,14,13,17),(2,3,2,14,5,5),(15,3,6,23,8,18),(6,2,0,10,4,2)]


def g10(v):
    base(v,True)
    footings(v,(2,5,15,17))
    shell(v,(2,5,15,17),2,8,'tuff_bricks',None,'stone_bricks')
    for z in (5,17):beam(v,2,z,15,z,8,'oak')
    for x in (2,15):beam(v,x,5,x,17,8,'oak')
    # Equal garage openings: four wide, four high, two-block central pier.
    for a,b in ((4,7),(10,13)):
        v.box(a,3,5,b,6,5,'air')
        beam(v,a,5,b,5,7,'oak')
        beam(v,a,7,b,7,7,'oak')
        safe_lantern(v,(a+b)//2,6,7)
    for a,b in ((2,3),(8,9),(14,15)):
        v.box(a,3,5,b,7,5,'polished_andesite')
        v.box(a,3,17,b,7,17,'polished_andesite')
    for a,b in ((4,7),(10,13)):window_z(v,a,b,17,trim='oak')
    for a,b in ((8,10),(13,15)):window_x(v,2,a,b,trim='oak')
    gable(v,(1,4,16,18),8,'deepslate_brick','tuff_bricks',log('oak'))
    v.box(16,2,7,22,2,17,'stone_bricks')
    shell(v,(17,10,22,17),2,6,'andesite',log('oak'),'stone_bricks')
    doors(v,19,10,2,'oak',width=1)
    window_x(v,22,12,14,trim='oak')
    shed(v,(16,6,23,18),2,6,log('oak'),'deepslate_brick',step=4)
    for x in (17,22):v.put(x,2,7,'polished_andesite')
    # Under the open front of the low side roof.
    v.put(20,3,7,'grindstone[face=floor,facing=north]')
    v.put(22,3,9,'crafting_table')
    safe_lantern(v,19,6,7)
    v.put(5,3,15,'furnace[facing=north,lit=false]')
    v.put(6,3,15,'smithing_table')
    chimney(v,12,14,9,16)
    front_path(v,4,13,4)
    for x in range(4,14):v.put(x,2,4,stair('stone_brick','south'))
    for x,z in ((1,17),(22,20)):leaf(v,x,z)
    v.zone('双维修开间',[2,5,15,17]);v.zone('备件棚',[16,6,23,18])
    return [(2,3,4,15,12,17),(16,3,6,23,8,18),(3,2,0,14,5,4)]


def g11(v):
    base(v,True)
    footings(v,(2,5,14,18))
    shell(v,(2,5,14,18),2,7,'calcite','polished_andesite','smooth_stone')
    window_z(v,3,7,5,trim='dark_oak')
    doors(v,10,5,2,'dark_oak',width=2)
    window_z(v,4,7,18,trim='dark_oak')
    window_z(v,10,12,18,trim='dark_oak')
    for x in (2,14):
        for a,b in ((8,10),(13,15)):window_x(v,x,a,b,trim='dark_oak')
    gable_z(v,(1,4,15,19),7,'waxed_weathered_cut_copper','calcite',log('dark_oak'))
    # Tank bodies are intentionally much smaller than the image's perspective suggests.
    for z in (7,15):
        tank(v,20,z,2,2,9,'smooth_quartz','polished_andesite')
        for y in (4,7):
            for x in range(18,23):
                for zz in range(z-2,z+3):
                    if v.get(x,y,zz)!='air':v.put(x,y,zz,'polished_andesite')
        v.put(20,10,z,slab('waxed_weathered_cut_copper'))
        v.put(20,11,z,'waxed_weathered_copper_grate[waterlogged=false]')
    # Short pipe remains behind the front approach and connects the tank pair.
    v.box(17,4,7,17,4,15,'waxed_weathered_cut_copper')
    for z in (7,15):v.box(15,4,z,18,4,z,'waxed_weathered_cut_copper')
    v.put(16,4,7,'chiseled_polished_blackstone')
    # Closed well cover, no fluid/source blocks.
    v.box(3,2,1,5,2,3,'stone_bricks')
    v.put(4,3,2,'chiseled_stone_bricks')
    v.put(4,4,2,slab('stone_brick'))
    v.box(9,6,4,12,6,4,slab('dark_oak','top'))
    safe_lantern(v,10,5,4)
    for x in (10,11):v.put(x,2,4,stair('stone_brick','south'))
    front_path(v,9,12,3)
    post_lamp(v,7,2,1,'andesite')
    for x,z in ((1,10),(1,16),(16,19),(23,20)):leaf(v,x,z)
    v.zone('封闭泵房',[2,5,14,18]);v.zone('双缓冲罐',[18,5,22,17])
    return [(2,3,5,14,13,18),(8,2,0,13,5,4),(16,2,3,23,4,20)]


def g12(v):
    base(v)
    v.box(2,1,5,14,1,18,'cobblestone')
    for x in (2,8,14):
        for z in (5,11,17):
            v.box(x,0,z,x,2,z,'cobblestone')
            v.box(x,3,z,x,7,z,log(stripped=False))
        beam(v,x,5,x,17,7)
    for z in (5,11,17):beam(v,2,z,14,z,7)
    for z in (5,17):
        for x in (2,8):brace(v,x,z,7,1)
        for x in (8,14):brace(v,x,z,7,-1)
    gable(v,(1,4,15,18),7,'spruce','spruce_planks',log(stripped=False))
    for x in (2,8,14):
        for z in range(7,16):
            y=7+min(z-4,18-z)-1
            v.put(x,y,z,log('spruce','z',False))
    for x in (5,11):safe_lantern(v,x,6,5)
    footings(v,(16,7,22,17))
    shell(v,(16,7,22,17),2,6,'oak_planks',log(stripped=False))
    doors(v,17,7,2,width=1)
    window_z(v,19,21,7)
    window_x(v,22,10,13)
    window_z(v,18,20,17)
    gable(v,(15,6,23,18),6,'dark_oak','oak_planks',log(stripped=False))
    for x in range(17,20):v.put(x,2,6,stair('stone_brick','south'))
    # A short log rack fits under the actual shed, away from its central passage.
    for z in (9,14):
        v.box(3,2,z,6,2,z,log('spruce','x',False))
    for x in (3,4,5):v.box(x,3,9,x,3,14,log('spruce','z',False))
    v.box(4,4,10,5,4,13,log('spruce','z',False))
    v.box(10,2,12,12,2,13,'spruce_planks')
    v.put(11,3,12,'stonecutter[facing=north]')
    chimney(v,21,14,7,12)
    front_path(v,8,10,5)
    for x,z in ((1,3),(14,20),(22,20)):leaf(v,x,z,'2' if False else 2)
    v.zone('敞开制材棚',[1,4,15,18]);v.zone('干燥料库',[16,7,22,17])
    return [(2,2,4,14,12,18),(16,3,7,22,10,17),(16,3,6,21,5,6),(7,2,0,13,6,5)]


def g13(v):
    base(v)
    footings(v,(2,7,15,18));footings(v,(16,6,22,14))
    shell(v,(2,7,15,18),2,7,'white_terracotta',log('dark_oak'),'birch_planks')
    shell(v,(15,6,22,14),2,6,'white_terracotta',log('dark_oak'),'birch_planks')
    # One shared wall, with a usable internal doorway connecting both wings.
    v.box(15,3,9,15,5,11,'air')
    window_z(v,3,6,7,trim='dark_oak')
    doors(v,10,7,2,'dark_oak',2)
    window_z(v,3,6,18,trim='dark_oak')
    window_z(v,10,13,18,trim='dark_oak')
    for a,b in ((10,12),(14,16)):window_x(v,2,a,b,trim='dark_oak')
    window_x(v,22,8,11,trim='dark_oak')
    doors(v,19,6,2,'dark_oak',1)
    window_z(v,16,17,6,y=4,h=1,trim='dark_oak')
    hip(v,(1,6,16,19),7)
    hip(v,(16,5,23,15),6)
    # Gabled entrance projects forward from the main roof; the canopy owns its joint.
    v.box(8,2,4,14,2,6,'stone_bricks')
    for x in (8,14):v.box(x,3,4,x,6,4,log('dark_oak'))
    beam(v,8,4,14,4,6,'dark_oak')
    gable_z(v,(7,3,15,8),7,'waxed_weathered_cut_copper','white_terracotta',log('dark_oak'))
    v.box(10,7,4,12,9,4,'green_terracotta')
    v.box(11,7,4,11,9,4,'white_concrete')
    v.box(10,8,4,12,8,4,'white_concrete')
    for x in (9,13):safe_lantern(v,x,5,4)
    for x in (10,11,12):v.put(x,2,3,stair('stone_brick','south'))
    front_path(v,10,12,2)
    bench(v,3,4,3,'dark_oak')
    for x,z in ((1,9),(1,18),(17,4),(22,17)):leaf(v,x,z)
    chimney(v,11,15,8,12)
    v.zone('救护观察屋',[2,7,15,18]);v.zone('清洁补给侧翼',[15,6,22,14])
    return [(2,3,7,15,10,18),(15,3,6,22,8,14),(8,3,3,14,5,6),(9,2,0,13,4,2)]


def g14(v):
    base(v)
    footings(v,(2,7,14,18))
    shell(v,(2,7,14,18),2,7,'spruce_planks',log(stripped=False))
    frame_front(v,[2,6,10,14],7,3,7)
    window_z(v,3,5,7)
    doors(v,8,7,2,width=1)
    window_z(v,11,13,7)
    for a,b in ((3,5),(9,12)):window_z(v,a,b,18)
    for a,b in ((10,12),(14,16)):window_x(v,2,a,b)
    gable(v,(1,6,15,19),7,'stone_brick','spruce_planks',log())
    v.box(6,2,4,11,2,6,'spruce_planks')
    for x in (6,11):v.box(x,3,4,x,6,4,log(stripped=False))
    beam(v,6,4,11,4,6)
    gable_z(v,(5,3,12,8),6,'stone_brick','spruce_planks',log())
    for x in (6,11):v.put(x,6,4,'blue_terracotta')
    v.put(10,5,7,'blue_concrete')
    safe_lantern(v,8,5,4)
    for x in (7,8,9):v.put(x,2,3,stair('spruce','south'))
    # Instrument shelter is distinct from the rear mast and the front screen box.
    v.box(16,1,8,22,1,13,'cobblestone')
    shed(v,(15,7,23,14),1,5,log(stripped=False),'spruce',step=5)
    safe_lantern(v,19,4,8)
    for x in (19,21):
        for z in (3,5):v.box(x,2,z,x,3,z,wall('andesite'))
    v.box(19,4,3,21,5,5,'chiseled_quartz_block')
    v.box(19,6,3,21,6,5,slab('smooth_quartz'))
    v.put(20,7,4,'end_rod[facing=up]')
    for x in (19,20,21):
        v.put(x,5,2,'birch_trapdoor[facing=south,half=bottom,open=true,powered=false,waterlogged=false]')
    # Thin 3x3 mast behind the shelter, rather than a full-height room/tower.
    v.box(19,0,16,21,2,18,'cobblestone')
    for x in (19,21):
        for z in (16,18):v.box(x,3,z,x,16,z,log('oak',stripped=False))
    for y in (6,11,16):
        ring(v,(19,16,21,18),y,'polished_andesite')
    v.box(20,3,17,20,18,17,wall('andesite'))
    v.box(20,4,15,20,16,15,'ladder[facing=north,waterlogged=false]')
    # Support ladder backs explicitly; decorative diagonals are not invented.
    v.box(20,3,16,20,16,16,log('oak',stripped=False))
    for x in range(15,20):v.put(x,18,17,'red_wool' if x%2 else 'white_wool')
    v.put(20,19,17,wall('andesite'))
    v.box(19,20,17,21,20,17,'iron_bars')
    v.box(20,20,16,20,20,18,'iron_bars')
    v.put(20,21,17,'lightning_rod[facing=up,powered=false,waterlogged=false]')
    chimney(v,4,15,8,14)
    front_path(v,7,9,2)
    for x,z in ((1,7),(1,17),(15,20)):leaf(v,x,z)
    v.zone('观测值守屋',[2,7,14,18]);v.zone('维护棚与观测设备',[15,2,23,19])
    return [(2,3,7,14,12,18),(6,3,3,11,5,6),(15,2,7,23,6,14),(6,2,0,10,4,2)]


def g15(v):
    base(v,True)
    footings(v,(2,6,14,17))
    shell(v,(2,6,14,17),2,7,'tuff_bricks',log('oak',stripped=False))
    # Deliberate large repairs, not per-block random noise.
    v.box(2,3,9,2,5,12,'stone_bricks')
    v.box(7,3,17,11,5,17,'andesite')
    window_z(v,3,7,6,trim='oak')
    doors(v,10,6,2,'oak',2)
    window_x(v,14,9,12,trim='oak')
    window_x(v,2,8,11,trim='oak')
    window_z(v,4,6,17,trim='oak')
    hip(v,(1,5,15,18),7,'waxed_weathered_cut_copper',pitch=3)
    v.box(16,1,6,23,1,18,'stone_bricks')
    shed(v,(16,5,23,18),1,6,log('oak'),'waxed_weathered_cut_copper',step=6)
    # Change materials of complete roof courses while preserving each slab state.
    roof_ids={i:s for i,s in enumerate(v.names) if 'waxed_weathered_cut_copper' in s}
    for y,z,x in np.argwhere(v.a):
        old=roof_ids.get(int(v.a[y,z,x]))
        if old and y>=6:
            key=(int(x)//4+int(z)//3)%7
            substitute={0:'waxed_cut_copper',2:'waxed_oxidized_cut_copper',5:'spruce'}.get(key)
            if substitute:
                new=old.replace('waxed_weathered_cut_copper',substitute)
                if new=='spruce':new='spruce_planks'
                v.put(int(x),int(y),int(z),new)
    for z in (11,16):
        for x in (18,22):v.box(x,2,z,x,4,z,log('oak'))
        for y in (2,4):v.box(18,y,z,22,y,z,slab('oak','top'))
        for x,mat in ((19,'cobblestone'),(21,'waxed_exposed_cut_copper')):v.put(x,3,z,mat)
    v.put(20,2,7,'grindstone[face=floor,facing=north]')
    safe_lantern(v,20,6,6)
    v.box(9,6,5,12,6,5,slab('oak','top'))
    safe_lantern(v,10,5,5)
    for x in (10,11):v.put(x,2,5,stair('stone_brick','south'))
    chimney(v,5,13,8,12)
    front_path(v,9,12,4)
    for x,z in ((1,6),(1,17),(14,19)):leaf(v,x,z)
    v.zone('旧件检验铺',[2,6,14,17]);v.zone('开放分类棚',[16,5,23,18])
    return [(2,3,6,14,9,17),(16,2,5,23,8,18),(8,2,0,13,5,5)]


def g16(v):
    base(v)
    footings(v,(2,5,13,16))
    shell(v,(2,5,13,16),2,6,'white_terracotta',log('oak'),'oak_planks')
    for z in (5,16):frame_front(v,[2,6,9,13],z,3,6,'oak')
    for a,b in ((3,5),(10,12)):window_z(v,a,b,5,y=4,h=1,trim='oak')
    doors(v,7,5,2,'oak',2)
    for a,b in ((7,9),(12,14)):window_x(v,2,a,b,y=4,h=1,trim='oak')
    window_z(v,4,6,16,y=4,h=1,trim='oak')
    v.box(1,7,4,14,7,17,'polished_deepslate')
    ring(v,(1,4,14,17),8,slab('polished_deepslate'))
    for x in (2,13):
        for z in (5,16):v.put(x,8,z,slab('stone_brick'))
    v.box(6,5,4,9,5,4,slab('oak','top'))
    v.put(3,5,4,slab('oak','top'));safe_lantern(v,3,4,4)
    for x in (7,8):v.put(x,2,4,stair('stone_brick','south'))
    # Three genuine frames, one short sheltered material bay at the rear.
    for x in (16,22):
        for z in (5,11,17):
            v.box(x,0,z,x,2,z,'polished_andesite')
            v.box(x,3,z,x,8,z,log('oak',stripped=False))
        beam(v,x,5,x,17,8,'oak')
    for z in (5,11,17):
        beam(v,16,z,22,z,8,'oak')
        brace(v,16,z,8,1,'oak');brace(v,22,z,8,-1,'oak')
    shed(v,(15,12,23,18),2,8,log('oak',stripped=False),'spruce',step=4)
    safe_lantern(v,19,7,5)
    v.box(18,2,14,20,2,16,'oak_planks')
    v.box(18,3,14,20,3,16,'smooth_sandstone')
    v.box(19,4,14,20,4,16,'smooth_sandstone')
    v.box(17,2,2,21,2,3,'oak_planks')
    for x in (17,21):v.box(x,2,2,x,2,3,log('dark_oak','z'))
    for x in (15,23):
        v.put(x,2,4,wall('andesite'));v.put(x,3,4,'yellow_terracotta')
    front_path(v,6,9,3)
    v.box(14,1,3,21,1,5,'stone_bricks')
    bench(v,10,2,3,'oak')
    for x,z in ((1,6),(1,17),(14,19),(22,20)):leaf(v,x,z)
    v.zone('施工值守屋',[2,5,13,16]);v.zone('材料棚与试装框架',[15,5,23,18])
    return [(2,3,5,13,6,16),(15,3,5,23,9,18),(5,2,0,10,4,4)]


def main():
    p=argparse.ArgumentParser()
    p.add_argument('--jar',type=Path,required=True)
    p.add_argument('--world',type=Path,required=True)
    args=p.parse_args()
    records=[]
    for spec in json.loads((HERE/'designs.json').read_text(encoding='utf8')):
        v=V(24,22,args.jar,'building',spec['title'])
        clear=globals()[spec['id']](v)
        v.finish()
        h=v.h
        preserve_exterior(v,clear)
        v.h=h  # Exterior structure void is not extra height.
        folder=args.world/'trade_points'/spec['cat']/'ground_station'/spec['slug']
        out=folder/'building.nbt'
        if out.exists():raise FileExistsError(f'Refusing to overwrite an existing building: {out}')
        report=v.save(folder)
        report.update(id=spec['id'],title=spec['title'],category=spec['cat'],slug=spec['slug'],
                      structure_id=f'cargoverse:trade_points/{spec["cat"]}/ground_station/{spec["slug"]}/building',
                      relative_file=out.relative_to(args.world).as_posix(),clear_volumes=clear)
        report['solid_blocks']=int(np.count_nonzero((v.a[:h]!=0)&(v.a[:h]!=v.ids['structure_void'])))
        records.append(report)
        print(spec['id'],report['size'],report['solid_blocks'],flush=True)
    (HERE/'work').mkdir(exist_ok=True)
    (HERE/'work/buildings.json').write_text(json.dumps(records,ensure_ascii=False,indent=2),encoding='utf8')


if __name__=='__main__':
    raise SystemExit('Unexported multi-building draft. Use build_single.py for the approved single-building scope.')
