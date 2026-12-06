"""Separate AUI yards: a loading cross and an unloading hollow square, on 16x16 pads."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from blocks import V,slab,stair

WHITE='smooth_quartz';CYAN='cyan_concrete';GRAY='polished_andesite'

def ring(v,x1,z1,x2,z2,y,state):
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            if x in (x1,x2) or z in (z1,z2):v.put(x,y,z,state)

def roof(v,rect,y):
    x1,z1,x2,z2=rect
    v.box(x1,y,z1,x2,y,z2,'smooth_stone')
    ring(v,x1,z1,x2,z2,y,CYAN)
    v.box(x1,y+1,z1,x2,y+1,z2,slab('smooth_stone'))
    ring(v,x1,z1,x2,z2,y+1,slab('smooth_quartz'))

def make_yard(jar,unloading=False):
    name='unloading_yard_01' if unloading else 'loading_yard_01'
    v=V(28,24,jar,name,'AUI '+('卸载场' if unloading else '装载场')+' 01')
    v.box(0,0,0,27,0,23,'deepslate_bricks')
    v.box(0,1,0,27,1,23,GRAY)
    ring(v,0,0,27,23,1,'stone_bricks')
    # Main 16x16 surface; marker and lighting blocks remain flush at Y=1.
    v.box(4,1,2,19,1,17,'andesite')
    ring(v,3,1,20,18,1,'white_concrete')
    for x,z,dx,dz in ((3,1,1,1),(20,1,-1,1),(3,18,1,-1),(20,18,-1,-1)):
        for n in range(4):v.put(x+dx*n,1,z,CYAN);v.put(x,1,z+dz*n,CYAN)
    # Center both symbols on the half-block center of the even 16x16 surface.
    # Loading: 8x8 plus with two-block strokes. Unloading: 8x8 hollow square,
    # two-block border and a clear 4x4 center. H is reserved for landing pads.
    for x in range(8,16):
        for z in range(6,14):
            marked=(x in (8,9,14,15) or z in (6,7,12,13)) if unloading else (x in (11,12) or z in (9,10))
            if marked:v.put(x,1,z,'white_concrete')
    for x,z in ((4,2),(19,2),(4,17),(19,17)):v.put(x,1,z,'sea_lantern')
    # Aircraft approach remains open; only side/rear edges have low guardrails.
    for z in range(24):
        v.put(0,2,z,'iron_bars')
        if z<4 or z>17:v.put(27,2,z,'iron_bars')
    for x in range(28):
        if not 4<=x<=19:v.put(x,2,0,'iron_bars')
        if not 9<=x<=14:v.put(x,2,23,'iron_bars')
    v.box(9,1,0,14,1,0,stair('stone_brick','south'))
    v.box(9,1,23,14,1,23,'smooth_stone')
    for x,z in ((0,0),(0,10),(0,20),(0,23),(8,23),(15,23),(27,23),(27,0)):
        v.put(x,2,z,WHITE);v.put(x,3,z,CYAN)
        v.put(x,4,z,'sea_lantern');v.put(x,5,z,slab('smooth_quartz'))
    # Opposite ground arrows distinguish station-to-container and container-to-station flow.
    arrow={19:(11,12),20:(10,13),21:(9,14),22:(11,12),23:(11,12)}
    for z,(x1,x2) in arrow.items():v.box(x1,1,42-z if unloading else z,x2,1,42-z if unloading else z,CYAN)
    for x1,x2 in ((3,5),(17,19)):ring(v,x1,20,x2,22,1,CYAN)
    # A five-wide side installation bay with open access from the three-wide aisle.
    if not unloading:
        for z,y in ((4,6),(9,6),(10,7),(15,7)):
            for x in (23,27):
                v.box(x,2,z,x,y,z,WHITE);v.put(x,2,z,GRAY)
        roof(v,(23,4,27,9),6);roof(v,(23,10,27,15),7)
        # Supported riser between roof levels, intentionally outside pad and machine space.
        v.box(23,7,10,27,7,10,WHITE)
        v.box(27,2,5,27,4,8,'quartz_bricks')
        v.box(27,2,11,27,4,14,'quartz_bricks')
        for z in (6,7,12,13):v.put(27,4,z,CYAN)
    else:
        for x in (23,27):
            for z in (4,13,17):
                v.box(x,2,z,x,6,z,WHITE);v.put(x,2,z,GRAY)
        roof(v,(23,4,27,17),6)
        # A two-block cantilever creates the L canopy without putting piers in the aisle.
        roof(v,(21,14,22,17),6)
        v.box(27,2,5,27,4,12,'stone_bricks')
        v.box(24,2,17,26,2,17,'quartz_bricks')
        v.box(24,3,17,26,5,17,'glass')
        v.box(24,6,17,26,6,17,WHITE)
        v.box(27,3,6,27,3,8,CYAN)
    # Compact external identity panel; not an installed business terminal.
    v.box(24,2,4,26,4,4,'quartz_bricks')
    v.box(24,3,3,26,4,3,CYAN)
    # Lamps occupy air under their own roof, never columns, screens or equipment reserve.
    for x,z,y in ((25,6,5),(25,14,5)):
        assert v.get(x,y,z)=='air'
        v.put(x,y,z,'lantern[hanging=true,waterlogged=false]')
        roof_bottom=6 if unloading or z<10 else 7
        for yy in range(y+1,roof_bottom):v.put(x,yy,z,'chain[axis=y,waterlogged=false]')
    # All geometry authored above; mirror unloading as its own module before connection states.
    transform=lambda x:27-x if unloading else x
    if unloading:v.a=v.a[:,:,::-1].copy()
    def rect(x1,z1,x2,z2):return (min(transform(x1),transform(x2)),z1,max(transform(x1),transform(x2)),z2)
    def box(x1,y1,z1,x2,y2,z2):
        a,b,c,d=rect(x1,z1,x2,z2);return [a,y1,b,c,y2,d]
    pad=box(4,2,2,19,21,17);machine=box(24,2,8,26,4,12);operator=box(20,2,8,22,4,12)
    for label,(x1,y1,z1,x2,y2,z2) in [('作业空腔',pad),('设备位',machine),('操作位',operator)]:
        assert not np.any(v.a[y1:y2+1,z1:z2+1,x1:x2+1]),label
        v.reserve(label,[x1,y1,z1,x2,y2,z2])
    for r,label in [((1,1,2,22),'外侧通路'),((20,2,22,22),'设备侧三格通路'),
                    ((1,19,26,22),'后侧通路'),((9,23,14,23),'六格后接口'),((9,0,14,0),'正面台阶')]:
        v.path(rect(*r),1,label)
    v.zone('16x16露天平台',rect(4,2,19,17));v.zone('设备位',rect(24,8,26,12))
    v.zone('操作位',rect(20,8,22,12));v.zone('后侧连接口',rect(9,23,14,23))
    v.entry=[transform(11),1,23];v.levels=[1];v.finish()
    physical_height=v.h;v.h=22
    return v,physical_height

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    args.work.mkdir(parents=True,exist_ok=True)
    for unloading in (False,True):
        v,height=make_yard(args.jar,unloading);row=v.save(args.world)
        row.update(manufacturer='aui',physical_height=height,loading_id=f'cargoverse:common/cargo_yards/aui/{v.name}')
        (args.work/(v.name+'.json')).write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
        print(json.dumps({k:row[k] for k in ('size','physical_height','loading_id')},ensure_ascii=False))

if __name__=='__main__':main()
