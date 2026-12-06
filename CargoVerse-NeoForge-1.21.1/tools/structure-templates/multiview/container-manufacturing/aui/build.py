"""AUI twin sawtooth accessory yard; shared site interface, independently authored shell."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from blocks import V,slab,stair

F=1
WHITE='smooth_quartz';GRAY='polished_andesite';CYAN='cyan_concrete'
GLASS='light_blue_stained_glass';PANE='light_blue_stained_glass_pane'

def build(jar):
    v=V(31,31,jar,'open_yard_01','AUI 双锯齿顶货柜制造场 01')
    v.box(0,0,0,30,0,30,'stone_bricks')
    v.box(0,1,0,30,1,30,'smooth_stone')
    v.box(1,1,1,29,1,29,GRAY)
    # Neutral slab with flush registration marks and narrow white/CYAN edge identifiers.
    for x in range(3,29):
        for z in (0,25):v.put(x,1,z,'white_concrete')
    for z in range(26):
        for x in (3,28):v.put(x,1,z,'white_concrete')
    for x,z,dx,dz in ((5,2,1,1),(26,2,-1,1),(5,23,1,-1),(26,23,-1,-1)):
        for n in range(3):
            v.put(x+dx*n,1,z,'white_concrete');v.put(x,1,z+dz*n,'white_concrete')
        v.put(x-dx,1,z-dz,'yellow_concrete')
    for z in (5,6,17,18):
        for x in (3,28):v.put(x,1,z,CYAN)
    # Edge screens are continuous glass, without iron bars standing in for seams.
    for x in range(31):
        for z in (0,30):
            if z==0 and 13<=x<=18:continue
            if z==30 and 3<=x<=9:continue
            v.put(x,2,z,PANE)
    for z in range(1,30):
        for x in (0,30):
            if x==0 and 13<=z<=16:continue
            v.put(x,2,z,PANE)
    for x in (0,30):
        for z in (0,5,10,20,25,30):
            v.box(x,2,z,x,3,z,WHITE);v.put(x,4,z,slab('smooth_quartz'))
    # Clear front connection and side personnel threshold fit within the 31-square base.
    v.box(13,1,0,18,1,0,'smooth_stone')
    v.box(0,1,13,0,1,16,stair('stone_brick','east'))
    for x in (12,19):
        v.box(x,2,0,x,4,0,WHITE);v.put(x,3,0,CYAN);v.put(x,5,0,slab('smooth_quartz'))
    # Two one-direction roof pitches, each twelve blocks wide, only over the rear strip.
    # Main clear volume ends at Z=24, no part of these roofs crosses that interface.
    for lo in (0,12):
        for x in range(lo,lo+12):
            y=12-(x-lo)//3
            for z in range(25,31):
                trim=z in (25,30)
                mat=WHITE if trim else 'smooth_stone'
                v.put(x,y-1,z,mat)
                v.put(x,y,z,slab('smooth_quartz' if trim else 'smooth_stone'))
            for z in (25,30):
                v.box(x,9,z,x,y-1,z,GLASS)
                v.put(x,8,z,CYAN)
        # Vertical white edge owns the tall return of each sawtooth volume.
        for z in range(25,31):
            v.box(lo,7,z,lo,12,z,WHITE)
            v.put(lo,13,z,slab('smooth_quartz'))
    for x,top in ((0,12),(12,12),(23,9)):
        for z in (25,30):
            v.box(x,2,z,x,top,z,WHITE);v.put(x,2,z,GRAY)
    for z in (25,30):
        v.box(0,7,z,23,7,z,WHITE)
        for x in (0,12,23):
            for dx in (-1,1):
                if 0<=x+dx<=23:
                    v.put(x+dx,6,z,stair('smooth_quartz','east' if dx>0 else 'west','top'))
    # Sheltered operator alcove, while the left machinery bay remains fully open behind.
    v.box(13,2,30,22,6,30,GLASS)
    v.box(23,2,26,23,6,29,GLASS)
    v.box(18,2,30,18,6,30,WHITE)
    v.box(13,2,30,22,2,30,'quartz_bricks')
    v.box(23,2,26,23,2,29,'quartz_bricks')
    # Side utility sign wall: a solid cyan inset, not a functional terminal.
    v.box(25,2,29,29,6,29,'quartz_bricks')
    v.box(26,3,29,28,5,29,CYAN)
    for x in (25,29):v.box(x,2,29,x,7,29,WHITE)
    v.box(25,7,29,29,7,29,WHITE)
    v.box(25,8,29,29,8,29,slab('smooth_quartz'))
    # Small modern lights cap their own supports; none is inside a roof-bearing column.
    for x,z in ((0,0),(30,0),(0,10),(30,10),(0,20),(30,20),(30,30)):
        v.box(x,2,z,x,4,z,WHITE)
        v.put(x,4,z,CYAN)
        v.put(x,5,z,'sea_lantern')
        v.put(x,6,z,slab('smooth_quartz'))
    # Underside lamps sit in air under two supported soffit cells, outside the machine slot.
    for x in (2,17):
        assert v.get(x,7,27)=='air',('soffit collision',x)
        v.put(x,7,27,'sea_lantern')
        for y in range(8,12-(x%12)//3):v.put(x,y,27,WHITE)
    for y,z,x in np.argwhere(v.a==v.ids[PANE]):
        props=[]
        for side,dx,dz in [('north',0,-1),('east',1,0),('south',0,1),('west',-1,0)]:
            props.append(f'{side}={str(v.get(x+dx,y,z+dz)!="air").lower()}')
        v.put(int(x),int(y),int(z),PANE+'['+','.join(props)+',waterlogged=false]')
    # Only functional build-time contracts; no export/reload repair loop.
    assert not np.any(v.a[2:22,1:25,4:28]),'24×20×24 production volume'
    assert not np.any(v.a[2:6,25:31,4:9]),'5×4×6 manufacturing equipment slot'
    assert not np.any(v.a[2:6,26:29,14:22]),'operator alcove'
    v.path((1,1,3,24),F,'三格侧通道')
    v.path((14,26,21,28),F,'操作空间')
    v.reserve('货柜生成净空',[4,2,1,27,21,24]);v.reserve('制造台设备位',[4,2,25,8,5,30])
    v.reserve('操作空间',[14,2,26,21,5,28])
    v.zone('露天生产面',[4,1,27,24]);v.zone('双锯齿棚',[0,25,23,30])
    v.levels=[1];v.entry=[15,1,0];v.finish()
    physical_height=v.h;v.h=22
    return v,physical_height

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    v,physical_height=build(args.jar);row=v.save(args.world)
    row['physical_height']=physical_height;row['manufacturer']='aui'
    row['loading_id']='cargoverse:common/container_manufacturing/aui/open_yard_01'
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'size':row['size'],'physical_height':physical_height,'loading_id':row['loading_id']},ensure_ascii=False))

if __name__=='__main__':main()
