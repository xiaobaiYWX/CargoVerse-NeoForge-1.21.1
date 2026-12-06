"""SPL loading/unloading annexes: ground cargo pads, elevated operating galleries."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from blocks import V,slab,stair

DARK='polished_deepslate';BEAM='deepslate_bricks';ORANGE='orange_concrete';WHITE='smooth_quartz'

def ring(v,x1,z1,x2,z2,y,s):
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            if x in (x1,x2) or z in (z1,z2):v.put(x,y,z,s)

def cargo_prop(v,z,color):
    """A 4x6x4 static block-built shipping box, without entities or inventories."""
    body,rib={'orange':('orange_terracotta',ORANGE),'white':('light_gray_terracotta','quartz_bricks'),
              'gray':('gray_terracotta','polished_deepslate')}[color]
    v.box(27,2,z,30,5,z+5,body)
    v.box(28,3,z+1,29,4,z+4,'air')
    for x in (27,30):
        for zz in range(z,z+6):
            if (zz-z)%2==0:v.box(x,3,zz,x,4,zz,rib)
        for zz in (z,z+5):v.box(x,2,zz,x,5,zz,DARK)
    for zz in range(z,z+6):v.box(28,5,zz,29,5,zz,rib if (zz-z)%2==0 else body)
    v.box(28,3,z,29,4,z,rib)
    v.box(28,3,z-1,29,4,z-1,'iron_bars')  # Door locking rods, never a glass mullion.

def shelter(v,z1,z2):
    for x in (26,31):
        for z in (z1,z2):v.box(x,8,z,x,12,z,WHITE)
    v.box(26,12,z1,31,12,z2,'smooth_stone')
    ring(v,26,z1,31,z2,12,ORANGE)
    v.box(26,13,z1,31,13,z2,slab('smooth_stone'))
    # Recessed skylight has full-block glazing and a supported rim, not a half-block gap.
    if z2-z1>=4:
        v.box(28,12,z1+1,29,12,z2-1,'glass')
        v.box(28,13,z1+1,29,13,z2-1,'air')
    v.box(31,8,z1+1,31,8,z2-1,WHITE)
    v.box(31,9,z1+1,31,11,z2-1,'glass')
    v.box(27,8,z1,30,8,z1,WHITE)
    v.box(27,9,z1,30,11,z1,'glass')
    v.box(27,8,z2,30,8,z2,WHITE)
    v.box(27,9,z2,30,11,z2,'glass')

def make_yard(jar,unloading=False):
    name='unloading_yard_01' if unloading else 'loading_yard_01'
    v=V(32,28,jar,name,'SPL '+('卸载场' if unloading else '装载场')+' 01')
    v.box(0,0,0,31,0,27,'deepslate_bricks')
    v.box(0,1,0,31,1,27,'polished_andesite')
    ring(v,0,0,31,27,1,'stone_bricks')
    # 16x16 ground pad, all perimeter and center markings are flush.
    v.box(3,1,4,18,1,19,'andesite')
    ring(v,2,3,19,20,1,'white_concrete')
    for x in range(2,20):
        if ((x-2)//2)%2==0:
            for z in (3,20):v.put(x,1,z,ORANGE)
    for z in range(3,21):
        if ((z-3)//2)%2==0:
            for x in (2,19):v.put(x,1,z,ORANGE)
    for x in range(7,15):
        for z in range(8,16):
            marked=(x in (7,8,13,14) or z in (8,9,14,15)) if unloading else (x in (10,11) or z in (11,12))
            if marked:v.put(x,1,z,'white_concrete')
    for x,z in ((2,3),(19,3),(2,20),(19,20),(10,3),(10,20)):
        v.put(x,1,z,'sea_lantern')
    # Ground approach and rear road interface remain free of elevated structure.
    v.box(8,1,0,13,1,0,stair('stone_brick','south'))
    v.box(8,1,27,13,1,27,'smooth_stone')
    arrow={22:(10,11),23:(9,12),24:(8,13),25:(10,11),26:(10,11)}
    for z,(x1,x2) in arrow.items():v.box(x1,1,48-z if unloading else z,x2,1,48-z if unloading else z,'white_concrete')
    for x,z in ((0,0),(31,0),(0,27),(31,27)):
        v.put(x,2,z,slab('polished_deepslate'))
    # Continuous side frame: six piers and crossing beams support the Y7 gallery.
    for x in (22,31):
        for z in (8,16,25):
            v.box(x,2,z,x,6,z,DARK)
            v.put(x,2,z,ORANGE);v.put(x,4,z,WHITE)
        v.box(x,6,8,x,6,25,BEAM)
    for z in (8,16,25):v.box(22,6,z,31,6,z,BEAM)
    v.box(22,7,8,31,7,25,'smooth_stone')
    ring(v,22,8,31,25,7,BEAM)
    for z in (9,10,17,18,23,24):v.put(22,7,z,ORANGE)
    for x in range(22,32):
        if not 27<=x<=29:v.put(x,8,8,'iron_bars')
        v.put(x,8,25,'iron_bars')
    for z in range(8,26):
        v.put(22,8,z,'iron_bars');v.put(31,8,z,'iron_bars')
    for x in (22,31):
        for z in (8,16,25):v.put(x,8,z,DARK);v.put(x,9,z,ORANGE)
    # Three-wide six-step stair faces +Z, with a complete landing and open headroom.
    for n in range(6):
        z=2+n;y=2+n
        v.box(27,2,z,29,y-1,z,BEAM)
        v.box(27,y,z,29,y,z,stair('polished_deepslate','south'))
        for x in (26,30):
            v.box(x,2,z,x,y,z,DARK);v.put(x,y+1,z,'iron_bars')
        v.path((27,z,29,z),y,f'侧梯第{n+1}级')
    # Partial roof and windscreen are exclusively above the side gallery.
    for z1,z2 in ([(10,16),(19,24)] if unloading else [(10,24)]):shelter(v,z1,z2)
    cargo_prop(v,10,'gray' if unloading else 'orange')
    cargo_prop(v,18,'orange' if unloading else 'white')
    # Lamps use projecting beam brackets, away from continuous piers and machine slots.
    for z in (12,21):
        v.put(21,7,z,DARK)
        v.put(21,6,z,'lantern[hanging=true,waterlogged=false]')
    for x,z in ((23,8),(23,25)):
        v.put(x,8,z,WHITE);v.put(x,9,z,'lantern[hanging=false,waterlogged=false]')
    for z in (11,21):
        v.put(30,11,z,'lantern[hanging=true,waterlogged=false]')
    # Small pallets behind the working pad remain separate from pedestrian routes.
    for x,z in ((3,23),(5,23)):
        v.box(x,2,z,x+1,2,z+1,slab('spruce'))
    # Author the unloading layout as a reflected sibling before joining rail states.
    transform=lambda x:31-x if unloading else x
    if unloading:v.a=v.a[:,:,::-1].copy()
    def rect(x1,z1,x2,z2):return (min(transform(x1),transform(x2)),z1,max(transform(x1),transform(x2)),z2)
    def box(x1,y1,z1,x2,y2,z2):
        a,b,c,d=rect(x1,z1,x2,z2);return [a,y1,b,c,y2,d]
    if unloading:v.routes=[(rect(*r),y,label) for r,y,label in v.routes]
    for label,b in [('露天作业空腔',box(3,2,4,18,21,19)),
                    ('二层设备位',box(27,8,11,29,10,15)),('二层操作位',box(23,8,11,25,10,15))]:
        x1,y1,z1,x2,y2,z2=b
        assert not np.any(v.a[y1:y2+1,z1:z2+1,x1:x2+1]),label
        v.reserve(label,b)
    for r,y,label in [((23,1,25,26),1,'首层货箱前人员通道'),((1,1,1,26),1,'外侧通路'),
                       ((6,26,25,27),1,'后侧横向通路'),((8,27,13,27),1,'后侧道路接口'),
                       ((8,0,13,2),1,'正面接入'),((23,1,29,1),1,'楼梯下口连接'),
                       ((27,8,29,8),7,'梯顶入口'),((23,9,29,9),7,'梯顶横向平台'),((23,9,25,24),7,'二层操作通道')]:
        v.path(rect(*r),y,label)
    for label,r in [('16x16首层作业面',(3,4,18,19)),('二层设备位',(27,11,29,15)),
                    ('二层操作位',(23,11,25,15)),('外梯',(26,2,30,7)),('首层货箱',(27,10,30,23))]:
        v.zone(label,rect(*r))
    v.entry=[transform(10),1,27];v.levels=[1,7];v.finish()
    physical_height=v.h;v.h=22
    return v,physical_height

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    args.work.mkdir(parents=True,exist_ok=True)
    for unloading in (False,True):
        v,height=make_yard(args.jar,unloading);row=v.save(args.world)
        row.update(manufacturer='spl',physical_height=height,loading_id=f'cargoverse:common/cargo_yards/spl/{v.name}')
        (args.work/(v.name+'.json')).write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
        print(json.dumps({k:row[k] for k in ('size','physical_height','loading_id')},ensure_ascii=False))

if __name__=='__main__':main()
