"""DMC image-led mineral complex: low sheds, open hopper tower, short transfer bridge.

Geometry is fixed before export. Presentation rendering does not alter the NBT.
"""
import argparse,json
from pathlib import Path
from blocks import *

W,D=68,53
STONE='stone_bricks'; FRAME='polished_andesite'; DARK='polished_deepslate'
COPPER='waxed_cut_copper'; GLASS='gray_stained_glass'; BRICK='bricks'


def foundation(v):
    v.box(0,0,0,67,0,52,'stone')
    v.box(0,1,0,67,1,52,'tuff_bricks')
    v.box(0,2,0,67,2,52,'andesite')
    ring(v,(0,0,67,52),2,slab('stone_brick','top'))
    # Pedestrian surfaces link the three groups around the single H working square.
    v.box(1,2,5,36,2,8,'smooth_stone')
    v.box(24,2,19,32,2,28,'smooth_stone')
    v.box(38,2,30,66,2,32,'smooth_stone')
    for x,z in [(1,1),(1,26),(1,51),(37,51),(66,51),(66,31),(66,1)]:
        v.put(x,3,z,STONE);lamp(v,x,4,z)


def warning(v,x1,x2,z,y):
    for x in range(x1,x2+1):v.put(x,y,z,'yellow_terracotta' if x%4<2 else 'polished_blackstone')


def framed_window(v,axis,k,a,b,lo=5,hi=7):
    if axis=='z':
        v.box(a,lo,k,b,hi,k,GLASS);v.box(a,lo-1,k,b,lo-1,k,FRAME)
        for x in range(a+2,b,3):v.box(x,lo,k,x,hi,k,'iron_bars')
    else:
        v.box(k,lo,a,k,hi,b,GLASS);v.box(k,lo-1,a,k,lo-1,b,FRAME)
        for z in range(a+2,b,3):v.box(k,lo,z,k,hi,z,'iron_bars')


def doors(v,x,z,floor=3):
    v.box(x,floor+1,z,x+1,floor+3,z,'air')
    for n in range(2):
        for y,half in [(floor+1,'lower'),(floor+2,'upper')]:
            v.put(x+n,y,z,f'dark_oak_door[facing=north,half={half},hinge={"left" if n==0 else "right"},open=false,powered=false]')
        v.put(x+n,floor+3,z,GLASS)


def raw_ore(v):
    # Twin open front bays, rear hopper pockets and small attached office.
    v.box(3,3,10,22,3,30,'smooth_stone')
    v.box(3,4,10,3,9,30,STONE);v.box(22,4,10,22,9,30,BRICK)
    v.box(4,4,30,21,9,30,BRICK)
    for x in [3,12,22]:
        for z in [10,20,30]:
            v.box(x,3,z,x,9,z,FRAME);v.put(x,3,z,STONE)
    for x1,x2 in [(4,11),(13,21)]:
        v.box(x1,8,10,x2,9,10,'spruce_log[axis=x]')
        v.box(x1,3,9,x2,3,9,stair('stone_brick','south'))
        warning(v,x1,x2,11,3)
        lamp(v,(x1+x2)//2,7,10,True)
    for z in [10,20,30]:v.box(4,9,z,21,9,z,'spruce_log[axis=x]')
    for x in range(2,24):
        d=min(x-2,23-x);y=10+d//2
        v.box(x,y,9,x,y,31,slab('waxed_cut_copper','bottom' if d%2==0 else 'top'))
        for z in [10,30]:
            if y>10:v.box(x,10,z,x,y-1,z,BRICK)
    for x in [2,23]:v.box(x,9,9,x,9,31,'spruce_log[axis=z]')
    # Two small rooflights, flush with the existing slope rather than extra towers.
    for x in [6,18]:v.box(x,12,12,x+1,12,15,GLASS)
    for cx in [7,17]:
        # Static rear hopper shell tapering into a narrow dry outlet.
        v.box(cx-3,9,24,cx+3,16,30,'air')
        for y in range(5,16):
            r=1 if y<8 else 2 if y<11 else 3
            ring(v,(cx-r,27-r,cx+r,27+r),y,FRAME if y in [8,11,15] else STONE)
        for x in [cx-3,cx+3]:
            for z in [24,30]:v.box(x,4,z,x,14,z,FRAME)
        ring(v,(cx-3,24,cx+3,30),16,slab('stone_brick'))
    # Office floor coincides with shed; interior side opening connects them.
    v.box(22,3,9,31,3,18,'smooth_stone')
    shell(v,(22,9,31,18),4,8,BRICK)
    for x in [22,31]:
        for z in [9,18]:v.box(x,3,z,x,8,z,FRAME)
    framed_window(v,'z',9,23,24,4,6);framed_window(v,'z',9,29,30,4,6)
    framed_window(v,'x',31,12,15,4,6)
    doors(v,26,9)
    v.box(22,4,13,22,6,15,'air')
    v.box(21,9,8,32,9,19,COPPER)
    ring(v,(21,8,32,19),10,slab('waxed_cut_copper'))
    v.box(24,7,8,29,8,8,'polished_blackstone')
    warning(v,24,29,7,7)
    for x in [24,29]:v.put(x,6,8,slab('stone_brick','top'));lamp(v,x,5,8,True)
    v.box(25,3,8,28,3,8,stair('stone_brick','south'))
    v.path((25,8,28,8),3,'office entry tread')
    v.path((26,10,28,17),3,'office center')
    v.path((19,13,24,15),3,'office to receiving shed')
    v.path((5,12,10,22),3,'raw bay west')
    v.path((14,12,20,22),3,'raw bay east')
    v.reserve('唯一主信息柜',[23,4,16,25,6,17])
    v.reserve('仓库查询终端',[29,4,12,30,6,14])
    v.reserve('原矿设备预留',[5,4,17,9,6,21])
    v.zone('原矿双开口棚',[3,10,22,30]);v.zone('营业登记小厅',[22,9,31,18])


def frame_tower(v):
    # Four two-block posts with visible masonry footings.
    for x in [20,32]:
        for z in [31,45]:
            v.box(x-1,1,z-1,x+2,3,z+2,STONE)
            v.box(x,4,z,x+1,27,z+1,DARK)
    for y in [10,17,24,27]:
        v.box(20,y,31,33,y,32,DARK);v.box(20,y,45,33,y,46,DARK)
        v.box(20,y,32,21,y,45,DARK);v.box(32,y,32,33,y,45,DARK)
    # Deliberate diagonal members on side and rear elevations, outside hopper shell.
    for base_y,span in [(4,6),(11,6),(18,6)]:
        for i in range(span):
            v.put(20,base_y+i,33+i,DARK);v.put(33,base_y+i,44-i,DARK)
            v.put(22+i,base_y+i,46,DARK)
    # Lower inspection ring: support is under its corners and edges.
    v.box(19,10,29,35,10,33,'smooth_stone')
    v.box(19,10,34,22,10,47,'smooth_stone')
    v.box(31,10,34,35,10,47,'smooth_stone')
    v.box(23,10,45,30,10,47,'smooth_stone')
    rail(v,(19,29,35,47),11,lambda x,z:(z==29 and 34<=x<=35) or (x==35 and 38<=z<=41))
    v.box(23,11,34,30,11,34,'iron_bars')
    v.box(23,11,34,23,11,44,'iron_bars')
    v.box(30,11,34,30,11,44,'iron_bars')
    warning(v,20,32,28,10)
    # Stepped central cone below the top gallery: closed lower mouth, hollow shell.
    for y in range(13,25):
        r=min(4,1+(y-13)//3)
        ring(v,(26-r,39-r,27+r,40+r),y,'smooth_stone' if y%3 else STONE)
    v.box(25,12,38,28,12,41,'waxed_exposed_cut_copper')
    # High gallery with a real ladder; equipment framing above is not a new room.
    v.box(19,24,30,34,24,47,'smooth_stone')
    v.box(23,24,35,30,24,44,'air')
    rail(v,(19,30,34,47),25)
    for y in range(11,25):v.put(21,y,33,'ladder[facing=south,waterlogged=false]')
    # Ladder backed by the main post at Z32; open floor at its exit.
    for x in [19,34]:
        for z in [30,47]:v.put(x,25,z,STONE);lamp(v,x,26,z)
    # Copper hip cap with modest stepped rise and a small top vent.
    for x in range(18,36):
        for z in range(29,49):
            inset=min(x-18,35-x,z-29,48-z)
            y=28+min(2,inset//2)
            v.put(x,y,z,slab('waxed_cut_copper','bottom' if inset%2==0 else 'top'))
    v.box(25,30,37,28,30,40,STONE)
    v.box(25,31,37,28,31,40,slab('stone_brick'))
    for x,z in [(19,29),(35,29),(19,47),(35,47)]:
        v.box(x,3,z,x,9,z,FRAME)
        lamp(v,x,9,z,True)
    v.path((24,30,30,30),10,'tower front inspection walk')
    v.path((34,31,34,44),10,'tower east inspection walk')
    v.zone('开放分选塔与静态大料斗',[19,29,35,47])


def tower_stair(v):
    for i in range(9):
        z=19+i;y=2+i
        v.box(34,max(2,y-1),z,36,y-1,z,STONE)
        v.box(34,y,z,36,y,z,stair('stone_brick','south'))
        for x in [33,37]:v.put(x,y,z,FRAME);v.put(x,y+1,z,'iron_bars')
        v.path((34,z,36,z),y,'inspection stair '+str(i))
    v.box(34,10,28,36,10,30,'smooth_stone')
    v.box(36,11,28,36,11,30,'iron_bars')
    v.box(34,11,29,35,12,30,'air')
    for x in [34,36]:v.box(x,3,28,x,9,28,FRAME)
    v.path((34,28,35,30),10,'inspection stair landing')


def warehouse(v):
    v.box(41,3,34,65,3,49,STONE)
    v.box(41,4,34,65,4,49,'smooth_stone')
    shell(v,(41,34,65,49),5,10,BRICK)
    for x in [41,47,53,59,65]:
        for z in [34,49]:v.box(x,4,z,x,10,z,FRAME)
    for z in [34,41,49]:
        for x in [41,65]:v.box(x,4,z,x,10,z,FRAME)
        v.box(42,10,z,64,10,z,'spruce_log[axis=x]')
    for x in [47,53]:
        v.box(x,5,35,x,9,48,STONE)
        v.box(x,5,36,x,7,38,'air')
    for x in [43,49,55]:
        doors(v,x,34,4)
        v.box(x-1,8,33,x+2,8,33,slab('waxed_cut_copper','top'))
        for z,y in [(32,3),(33,4)]:
            v.box(x-1,2,z,x+2,y-1,z,STONE)
            v.box(x-1,y,z,x+2,y,z,stair('stone_brick','south'))
            v.path((x-1,z,x+2,z),y,'concentrate door step')
        lamp(v,x-1,7,33,True)
    for a,b in [(43,45),(49,51),(55,57)]:framed_window(v,'z',49,a,b,7,9)
    # Long low copper gable; slope runs across Z and leaves the two stores legible.
    for z in range(33,51):
        edge=min(z-33,50-z);y=11+edge//2
        v.box(40,y,z,59,y,z,slab('waxed_cut_copper','bottom' if edge%2==0 else 'top'))
        for x in [41,59]:
            if y>11:v.box(x,11,z,x,y-1,z,BRICK)
    for x in [44,50,56]:v.box(x,12,36,x+1,12,38,GLASS)
    # Narrow end bay is a truly separate closed filter-residue room.
    shell(v,(59,34,65,49),5,10,STONE)
    v.box(59,11,33,66,11,50,'deepslate_tiles')
    ring(v,(59,33,66,50),12,slab('stone_brick'))
    v.box(60,5,40,64,9,40,STONE);doors(v,61,40,4);doors(v,61,34,4)
    for z,y in [(32,3),(33,4)]:
        v.box(60,2,z,63,y-1,z,STONE)
        v.box(60,y,z,63,y,z,stair('stone_brick','south'))
        v.path((60,z,63,z),y,'residue entry step')
    warning(v,59,65,33,5)
    # Keep the residue entrance open through the accent stripe.
    v.box(60,5,33,63,6,33,'air')
    v.path((42,36,57,38),4,'concentrate transverse corridor')
    v.path((61,35,63,39),4,'residue vestibule')
    v.path((61,41,62,47),4,'residue rear access')
    v.reserve('铁精矿仓位',[42,5,41,46,8,47])
    v.reserve('铜精矿仓位',[48,5,41,52,8,47])
    v.reserve('精矿包装空位',[54,5,41,58,8,47])
    v.reserve('滤渣设备预留',[63,5,43,64,8,47])
    v.zone('精矿成品仓',[41,34,58,49]);v.zone('封闭滤渣暂存间',[59,34,65,49])


def transfer_bridge(v):
    # Short horizontal static channel, fully behind the aerial working area.
    v.box(35,10,38,42,10,41,FRAME)
    v.box(35,11,39,42,11,40,slab('polished_deepslate'))
    for z in [38,41]:
        v.box(35,11,z,42,11,z,'iron_bars')
        v.box(35,14,z,42,14,z,FRAME)
        for x in [35,38,41]:
            v.box(x,11,z,x,13,z,DARK)
            v.put(x+1,12,z,DARK)
    v.box(35,15,37,42,15,42,slab('waxed_cut_copper'))
    for x in [38,41]:
        for z in [38,41]:v.box(x,3,z,x,9,z,FRAME)
    # The warehouse high-level opening receives the architectural channel.
    v.box(41,11,39,41,13,40,'air')
    v.zone('短输送廊',[35,38,42,41])


def apron(v):
    v.box(38,2,5,62,2,29,'light_gray_concrete')
    ring(v,(38,5,62,29),2,'yellow_concrete')
    for x in [44,54]:v.box(x,2,11,x+1,2,23,'white_concrete')
    v.box(46,2,16,53,2,18,'white_concrete')
    for x,z in [(38,5),(62,5),(38,29),(62,29)]:v.put(x,2,z,'sea_lantern')
    for x,label in [(38,'装载设备位'),(62,'卸载设备位')]:
        ring(v,(x,1,x+3,3),2,'yellow_terracotta')
        v.reserve(label,[x,3,1,x+3,6,3])
    v.path((33,4,65,4),2,'apron front bypass')
    v.path((38,30,65,31),2,'apron rear bypass')
    v.path((63,5,65,29),2,'apron east bypass')
    v.path((24,5,36,6),2,'office public approach')
    v.reserve('共用货柜作业面',[38,3,5,62,22,29])
    v.zone('25×25 共用H平台',[38,5,62,29])
    assert not np.any(v.a[3:,5:30,38:63]),'H working surface remains unobstructed'


def create(jar):
    v=V(W,D,jar,'station','矿物分选精炼站 · DMC 地表一体式')
    foundation(v);raw_ore(v);frame_tower(v);tower_stair(v);warehouse(v);transfer_bridge(v);apron(v)
    v.levels=[2,3,4,10,24];v.entry=[26,2,7]
    return v.finish()


def platform(v,jar):
    p=V(30,31,jar,'cargo_platform','矿物分选精炼站 · 平台编辑组件')
    p.a=v.a[:,:31,38:68].copy();p.names=list(v.names);p.ids=dict(v.ids)
    p.levels=[2];p.entry=[0,2,30]
    p.zone('25×25 共用H平台',[0,5,24,29])
    for r in v.reserves:
        if r['label'] in ['装载设备位','卸载设备位','共用货柜作业面']:
            b=r['box'];p.reserve(r['label'],[b[0]-38,b[1],b[2],b[3]-38,b[4],b[5]])
    return p.finish()


def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');a=p.parse_args()
    v=create(a.jar);pad=platform(v,a.jar)
    for obj in [v,pad]:
        if (a.output/(obj.name+'.nbt')).exists() and not a.overwrite:raise SystemExit('Explicit --overwrite required')
    rows=[v.save(a.output),pad.save(a.output)];rows[0]['pad_origin']=[38,0,0]
    a.work.mkdir(parents=True,exist_ok=True)
    (a.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in rows],ensure_ascii=False))


if __name__=='__main__':main()
