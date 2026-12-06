"""BDS low protected ground-operation yards, separate loading and unloading."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from blocks import V,slab,stair

DARK='polished_deepslate';RIB='deepslate_bricks';GREEN='green_concrete';WALL='stone_bricks'

def ring(v,x1,z1,x2,z2,y,s):
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            if x in (x1,x2) or z in (z1,z2):v.put(x,y,z,s)

def roof(v,x1,z1,x2,z2,y):
    v.box(x1,y,z1,x2,y,z2,DARK)
    ring(v,x1,z1,x2,z2,y,GREEN)
    v.box(x1,y+1,z1,x2,y+1,z2,slab('deepslate_tile'))
    ring(v,x1,z1,x2,z2,y+1,slab('stone_brick'))

def shelter(v,z1,z2,y):
    # Rear skin and symmetric end screens terminate directly against the solid roof.
    v.box(28,2,z1,28,y-1,z2,WALL)
    for z in (z1,z2):
        v.box(23,2,z,29,y-1,z,WALL)
        v.box(25,4,z,27,4,z,'glass')
        v.box(25,3,z,27,3,z,'polished_andesite')
    supports=[z1,z2]
    if z2-z1>10:supports.insert(1,(z1+z2)//2)
    # Windows occupy wall bays; they never replace the dark rib columns.
    for za,zb in zip(supports,supports[1:]):
        v.box(28,4,za+2,28,4,zb-2,'glass')
        v.box(28,3,za+2,28,3,zb-2,'green_terracotta')
    for z in supports:
        for x in (23,29):
            v.box(x,2,z,x,y,z,RIB)
            v.put(x,2,z,'polished_andesite')
        v.box(28,2,z,29,2,z,WALL)
    roof(v,23,z1-1,29,z2+1,y)

def barrier(v,x1,z1,x2,z2):
    v.box(x1,2,z1,x2,2,z2,WALL)
    v.box(x1,3,z1,x2,3,z2,slab('stone_brick'))
    if x1==x2:
        for z in range(z1+1,z2):v.put(x1,2,z,GREEN)
    else:
        for x in range(x1+1,x2):v.put(x,2,z1,GREEN)
    for x,z in ((x1,z1),(x2,z2)):
        v.put(x,2,z,RIB);v.put(x,3,z,RIB);v.put(x,4,z,slab('stone_brick'))

def lamp(v,x,z):
    # Own full-block plinth and short metal stem, rather than a hole in a wall.
    v.put(x,2,z,RIB);v.put(x,3,z,RIB)
    v.put(x,4,z,'iron_bars');v.put(x,5,z,'sea_lantern');v.put(x,6,z,slab('stone_brick'))

def make_yard(jar,unloading=False):
    name='unloading_yard_01' if unloading else 'loading_yard_01'
    v=V(30,26,jar,name,'BDS '+('卸载场' if unloading else '装载场')+' 01')
    v.box(0,0,0,29,0,25,RIB)
    v.box(0,1,0,29,1,25,'polished_andesite')
    ring(v,0,0,29,25,1,WALL)
    v.box(3,1,4,18,1,19,'andesite')
    ring(v,2,3,19,20,1,'white_concrete')
    for x,z,dx,dz in ((2,3,1,1),(19,3,-1,1),(2,20,1,-1),(19,20,-1,-1)):
        for a in range(2):
            for b in range(2):v.put(x+a*dx,1,z+b*dz,GREEN)
    for x in range(7,15):
        for z in range(8,16):
            marked=(x in (7,8,13,14) or z in (8,9,14,15)) if unloading else (x in (10,11) or z in (11,12))
            if marked:v.put(x,1,z,'white_concrete')
    # Front approach is broad and unobstructed; rear road has a six-block interface.
    v.box(9,1,0,14,1,0,stair('stone_brick','south'))
    v.box(9,1,25,14,1,25,'smooth_stone')
    for z,(x1,x2) in {21:(11,12),22:(10,13),23:(9,14),24:(11,12),25:(11,12)}.items():
        v.box(x1,1,46-z if unloading else z,x2,1,46-z if unloading else z,'white_concrete')
    for z1,z2 in ((1,7),(9,15),(17,23)):barrier(v,0,z1,0,z2)
    for x1,x2 in ((0,7),(16,22),(24,29)):barrier(v,x1,25,x2,25)
    for x,z in ((0,1),(0,9),(0,17),(0,25),(7,25),(16,25),(29,25)):
        lamp(v,x,z)
    # Piers, protected equipment bays and canopy variants all stay on the side strip.
    if unloading:
        shelter(v,2,10,6);shelter(v,12,20,7)
        roof(v,21,18,23,21,7)  # Two-block canopy return, borne by the rear side frame.
        v.box(21,7,20,29,7,20,RIB)
        v.box(21,7,21,29,7,21,GREEN)
    else:
        shelter(v,2,20,6)
        v.box(25,7,10,27,7,12,DARK)
        v.box(25,8,10,27,8,12,slab('deepslate_tile'))
    # Lamps hang in the air beside the machine reserve, under explicit roof support.
    for z in (6,16):
        ry=7 if unloading and z>10 else 6
        assert v.get(27,ry-1,z)=='air'
        v.put(27,ry-1,z,'lantern[hanging=true,waterlogged=false]')
    # All X-reflected block states used here are X-symmetric; connect bars afterwards.
    transform=lambda x:29-x if unloading else x
    if unloading:v.a=v.a[:,:,::-1].copy()
    def rect(x1,z1,x2,z2):return (min(transform(x1),transform(x2)),z1,max(transform(x1),transform(x2)),z2)
    def box(x1,y1,z1,x2,y2,z2):
        a,b,c,d=rect(x1,z1,x2,z2);return [a,y1,b,c,y2,d]
    for label,b in [('露天作业空腔',box(3,2,4,18,21,19)),
                    ('设备位',box(24,2,13,26,4,17)),('操作位',box(20,2,13,22,4,17))]:
        x1,y1,z1,x2,y2,z2=b
        assert not np.any(v.a[y1:y2+1,z1:z2+1,x1:x2+1]),label
        v.reserve(label,b)
    for r,label in [((20,1,22,24),'三格操作通路'),((1,1,1,24),'外侧步道'),
                    ((1,22,28,24),'后侧通路'),((9,25,14,25),'后侧六格接口'),((9,0,14,2),'正面接入'),
                    ((23,13,23,17),'设备面板前接近带')]:v.path(rect(*r),1,label)
    for label,r in [('16x16露天作业面',(3,4,18,19)),('设备位',(24,13,26,17)),
                    ('操作位',(20,13,22,17)),('后侧道路接口',(9,25,14,25))]:v.zone(label,rect(*r))
    v.entry=[transform(11),1,25];v.levels=[1];v.finish()
    physical_height=v.h;v.h=22
    return v,physical_height

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    args.work.mkdir(parents=True,exist_ok=True)
    for unloading in (False,True):
        v,height=make_yard(args.jar,unloading);row=v.save(args.world)
        row.update(manufacturer='bds',physical_height=height,loading_id=f'cargoverse:common/cargo_yards/bds/{v.name}')
        (args.work/(v.name+'.json')).write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
        print(json.dumps({k:row[k] for k in ('size','physical_height','loading_id')},ensure_ascii=False))

if __name__=='__main__':main()
