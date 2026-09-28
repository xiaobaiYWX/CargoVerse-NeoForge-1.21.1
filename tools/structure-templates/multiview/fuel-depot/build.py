"""HEC fuel depot: image-derived brick hall, horizontal tanks and one H apron."""
import argparse, json
from pathlib import Path
from blocks import *

W,D=61,55
BRICK='bricks'; FRAME='polished_andesite'; EDGE='stone_bricks'
COPPER='waxed_oxidized_cut_copper'; STRAP='waxed_exposed_cut_copper'
ROOF='deepslate_tiles'; GLASS='gray_stained_glass'


def foundation(v):
    mask=np.ones((D,W),bool);mask[:5,:26]=False
    for z,x in np.argwhere(mask):
        x,z=int(x),int(z)
        border=any(not(0<=x+dx<W and 0<=z+dz<D) or not mask[z+dz,x+dx] for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)])
        v.put(x,3,z,EDGE)
        v.put(x,F,z,'smooth_stone' if border else FRAME)
        if border:v.put(x,2,z,EDGE)
    # Open underside: deck, cross beams and piers rather than a solid stone island.
    for x in [1,12,25,38,49,59]:
        low=5 if x<26 else 0
        v.box(x,2,low,x,2,D-1,'polished_deepslate')
        for z in [low+1,21,39,53]:
            v.box(max(0,x-1),0,z-1,min(W-1,x+1),3,min(D-1,z+1),EDGE)
            v.box(max(0,x-1),0,z-1,min(W-1,x+1),0,min(D-1,z+1),'polished_deepslate')
    for z in [6,21,39,53]:v.box(0,2,z,W-1,2,z,EDGE)
    # Low perimeter protection, outside the entire cargo working square.
    rail(v,(0,5,25,54),5,lambda x,z:x==25 or z==5 and 11<=x<=16)
    rail(v,(26,0,60,54),5,lambda x,z:x==26)
    for x,z in [(0,5),(0,21),(0,39),(0,54),(12,54),(25,54),(26,0),(40,0),(60,0),(60,16),(60,32),(60,54),(45,54)]:
        v.put(x,5,z,EDGE);lamp(v,x,6,z)
    # Front porch rise from external deck Y4 to indoor Y6.
    for n in range(3):
        z=4+n;y=4+n
        v.box(11,3,z,16,y-1,z,EDGE)
        v.box(11,y,z,16,y,z,stair('stone_brick','south'))
        for x in [10,17]:v.put(x,y,z,EDGE);v.put(x,y+1,z,'iron_bars')
        v.path((11,z,16,z),y,'main porch step '+str(n))


def framed_window(v,axis,k,a,b,low=8,high=9):
    if axis=='x':
        v.box(k,low,a,k,high,b,GLASS)
        v.box(k,low-1,a,k,low-1,b,FRAME)
        for z in [a-1,b+1]:v.box(k,low,z,k,high,z,'stripped_spruce_log[axis=y]')
        v.box(k,high+1,a-1,k,high+1,b+1,'spruce_log[axis=z]')
    else:
        v.box(a,low,k,b,high,k,GLASS)
        v.box(a,low-1,k,b,low-1,k,FRAME)
        for x in [a-1,b+1]:v.box(x,low,k,x,high,k,'stripped_spruce_log[axis=y]')
        v.box(a-1,high+1,k,b+1,high+1,k,'spruce_log[axis=x]')


def hall(v):
    # Wall grid: 4 x 5-block bays across, 5 x 6-block bays along the hall.
    v.box(3,5,13,23,5,43,EDGE);v.box(3,6,13,23,6,43,'smooth_stone')
    shell(v,(3,13,23,43),7,12,BRICK)
    for y in [7,12]:ring(v,(3,13,23,43),y,EDGE)
    for z in [13,19,25,31,37,43]:
        for x in [3,23]:
            v.box(x,6,z,x,12,z,FRAME)
            v.put(x,6,z,EDGE);v.put(x,12,z,EDGE)
            v.put(x-1 if x==3 else x+1,6,z,slab('stone_brick'))
        v.box(4,12,z,22,12,z,'spruce_log[axis=x]')
        for x in [6,10,16,20]:v.put(x,13,z,'spruce_log[axis=x]')
    for x in [3,8,13,18,23]:
        for z in [13,43]:v.box(x,7,z,x,12,z,FRAME)
    for z in [15,21,27,33]:
        framed_window(v,'x',3,z,z+2)
        framed_window(v,'x',23,z,z+2)
    # Rear sealed room has no glass; east rear bay has a service exit.
    framed_window(v,'z',13,4,6);framed_window(v,'z',13,20,22)
    framed_window(v,'z',43,16,20)
    door(v,'x',23,39,6,2)
    # Override the generic door orientation on the east face.
    for z in [39,40]:
        for y,half in [(7,'lower'),(8,'upper')]:
            v.put(23,y,z,f'dark_oak_door[facing=east,half={half},hinge={"left" if z==39 else "right"},open=false,powered=false]')
    for x,y in [(24,6),(25,5)]:
        v.box(x,4,38,x,y-1,41,EDGE)
        v.box(x,y,38,x,y,41,stair('stone_brick','west'))
        v.path((x,38,x,41),y,'rear exit step')
    # Gentle half-block roof courses, not a vertically stretched full-block slope.
    for x in range(2,25):
        dist=min(x-2,24-x);step=dist//2;y=13+step//2
        half='bottom' if step%2==0 else 'top'
        v.box(x,y,12,x,y,44,slab('deepslate_tile',half))
        for z in [13,43]:
            if y>13:v.box(x,13,z,x,y-1,z,BRICK)
            v.put(x,y-1,z,'spruce_log[axis=x]')
    for x in [2,24]:v.box(x,12,12,x,12,44,'spruce_log[axis=z]')
    # True glazed roof monitor, open to hall below, with weathered copper hood.
    v.box(10,15,20,16,17,36,'air')
    v.box(10,15,20,16,15,36,COPPER)
    v.box(11,15,21,15,15,35,'air')
    for x in [10,16]:
        v.box(x,16,20,x,17,36,GLASS)
        for z in [20,24,28,32,36]:v.box(x,16,z,x,17,z,'stripped_spruce_log[axis=y]')
    for z in [20,36]:v.box(11,16,z,15,17,z,GLASS)
    v.box(9,18,19,17,18,37,slab('waxed_oxidized_cut_copper'))
    for x in [9,17]:v.box(x,17,19,x,17,37,slab('waxed_oxidized_cut_copper','top'))
    # Attached dispatch office and entrance porch are a projection of the hall.
    v.box(8,5,7,18,5,13,EDGE);v.box(8,6,7,18,6,13,'smooth_stone')
    shell(v,(8,7,18,13),7,11,BRICK)
    for x in [8,18]:v.box(x,6,7,x,11,7,FRAME)
    framed_window(v,'z',7,9,10,8,9);framed_window(v,'z',7,16,17,8,9)
    framed_window(v,'x',8,9,11,8,9);framed_window(v,'x',18,9,11,8,9)
    v.box(9,7,13,17,11,13,'air')
    door(v,'z',7,13,6,2)
    v.box(7,12,6,19,12,12,ROOF)
    ring(v,(7,6,19,12),13,slab('waxed_oxidized_cut_copper'))
    # Small sign backing: red line and black field, no giant brand-colored wall.
    v.box(11,13,6,15,14,6,'polished_blackstone')
    v.box(11,13,5,15,13,5,'red_terracotta')
    for x in [11,16]:v.put(x,10,6,stair('stone_brick','south','top'));lamp(v,x,9,6,True)
    # Front registration room, central store, rear isolated dog-leg room.
    v.box(4,7,19,22,11,19,BRICK);v.box(12,7,19,15,10,19,'air')
    v.box(4,7,34,11,12,34,EDGE);v.box(11,7,35,11,12,42,EDGE)
    v.box(4,12,34,11,12,42,EDGE)
    door(v,'z',34,8,6,2)
    v.box(7,7,36,10,10,36,EDGE);v.box(7,7,36,7,10,39,EDGE)
    # Low storage bay outlines keep the floor empty for later furnishings.
    for r in [(5,22,9,31),(17,22,21,31)]:ring(v,r,6,'tuff_bricks')
    v.path((12,14,15,41),6,'central indoor route')
    v.path((8,35,10,35),6,'return room vestibule')
    v.path((5,35,6,41),6,'return room dog-leg')
    v.path((16,39,22,40),6,'rear exit approach')
    v.reserve('唯一信息柜',[9,7,14,10,9,16]);v.reserve('登记与查询终端',[19,7,14,21,9,16])
    v.reserve('固体燃料陈列空位',[5,7,22,9,9,31]);v.reserve('储能设备空位',[17,7,22,21,10,31])
    v.reserve('返运封存空位',[8,7,40,10,9,42])
    v.zone('营业与登记',[8,7,22,18]);v.zone('固体燃料与储能库',[3,19,23,33])
    v.zone('封闭返运隔间',[4,34,11,42])
    for x in [3,23]:
        for z in [19,31,43]:
            xx=x-1 if x==3 else x+1
            v.put(xx,11,z,stair('stone_brick','east' if x==3 else 'west','top'))
            lamp(v,xx,10,z,True)


def tank(v,cx):
    cy=11
    sections={}
    for z in range(33,52):
        radius=2 if z in [33,51] else 3 if z in [34,50] else 4
        sections[z]={(cx+dx,cy+dy) for dx in range(-radius,radius+1) for dy in range(-radius,radius+1)
                     if dx*dx+dy*dy<=(radius+.25)**2}
    volume={(x,y,z) for z,cells in sections.items() for x,y in cells}
    # Closed, hollow capsule: only the actual boundary cells are placed.
    for x,y,z in sorted(volume):
        if any((x+dx,y+dy,z+dz) not in volume for dx,dy,dz in [(1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)]):
            material=STRAP if z in [36,48] else ('quartz_pillar[axis=z]' if abs(x-cx)<=2 and y>=14 else 'smooth_quartz')
            v.put(x,y,z,material)
    # Two transverse masonry saddles support the lower circular shell.
    for z in [37,47]:
        v.box(cx-3,5,z-1,cx+3,6,z+1,EDGE)
        v.box(cx-4,5,z-1,cx-3,8,z+1,FRAME)
        v.box(cx+3,5,z-1,cx+4,8,z+1,FRAME)
        for x in [cx-4,cx+4]:v.put(x,9,z,slab('stone_brick'))
    # Short static pipe under each tank, physically resting on low plinths.
    for z in [36,48]:
        v.box(cx,5,z,cx,7,z,STRAP)
        v.box(cx-1,5,z,cx+1,5,z,EDGE)
    v.put(cx,15,41,STRAP);v.put(cx,16,41,slab('waxed_exposed_cut_copper'))


def tanks_and_gallery(v):
    # Tank axes follow the adopted plan view (-Z/+Z), not the prompt's guess.
    for cx in [35,48]:tank(v,cx)
    ring(v,(29,32,54,53),5,EDGE,lambda x,z:z==32 and 39<=x<=43)
    # Front gallery never overhangs the H square, whose rear edge is Z27.
    v.box(24,10,31,55,10,32,'smooth_stone')
    v.box(24,11,31,27,12,32,'air')
    for z in [30,33]:
        for x in range(24,56):
            if z==30 and 24<=x<=26:continue
            v.put(x,10,z,slab('stone_brick','top'));v.put(x,11,z,'iron_bars')
    for x in [28,39,43,55]:
        v.box(x,5,31,x,9,31,FRAME);v.put(x,5,31,EDGE)
        v.box(x,11,31,x,12,31,EDGE);lamp(v,x,13,31)
    v.box(55,11,31,55,11,32,'iron_bars')
    for n in range(7):
        z=24+n;y=4+n
        v.box(24,y+1,z,26,y+2,z,'air')
        v.box(24,y-1,z,26,y-1,z,EDGE)
        v.box(24,y,z,26,y,z,stair('stone_brick','south'))
        v.put(27,y,z,FRAME);v.put(27,y+1,z,'iron_bars')
        # Warehouse wall protects west side; no railing cuts into the roof.
        v.path((24,z,26,z),y,'tank gallery stair '+str(n))
    v.box(24,8,29,24,9,29,FRAME);v.box(26,5,29,26,8,29,FRAME)
    v.path((24,31,27,32),10,'gallery landing')
    v.path((28,32,54,32),10,'front inspection gallery')
    # Narrow central aisle connects rear access to the front inspection gallery.
    v.box(40,10,33,43,10,52,'smooth_stone')
    for x in [40,43]:v.box(x,11,34,x,11,52,'iron_bars')
    v.box(40,11,52,43,11,52,'iron_bars')
    for z in [38,45,52]:
        for x in [40,43]:v.box(x,5,z,x,9,z,FRAME)
    v.box(41,11,33,42,11,33,'air')
    v.path((41,33,42,51),10,'between tanks gallery')
    for x in [31,52]:v.box(x,6,32,x,6,33,STRAP)
    v.zone('卧式双罐与检修廊',[24,24,55,53])


def apron(v):
    v.box(28,F,3,52,F,27,'light_gray_concrete')
    ring(v,(28,3,52,27),F,'yellow_concrete')
    for x in [34,44]:v.box(x,F,9,x+1,F,21,'white_concrete')
    v.box(36,F,14,43,F,16,'white_concrete')
    for x,z in [(28,3),(52,3),(28,27),(52,27)]:v.put(x,F,z,'sea_lantern')
    for z,label in [(7,'装载设备位'),(20,'卸载设备位')]:
        ring(v,(55,z,58,z+5),F,'yellow_terracotta')
        v.reserve(label,[55,5,z+1,58,8,z+4])
    # No invented devices or fuel drums: two small edged empty pads only.
    v.path((54,2,54,29),F,'equipment frontage')
    v.path((28,29,59,29),F,'apron rear bypass')
    v.path((28,1,59,1),F,'apron front bypass')
    v.path((20,7,26,10),F,'office to apron public route')
    v.path((25,11,26,22),F,'side public path')
    v.reserve('共用货柜作业范围',[28,5,3,52,24,27])
    v.zone('25×25 共用H平台',[28,3,52,27])
    assert not np.any(v.a[5:,3:28,28:53]),'H square must be completely clear overhead'


def create(jar):
    v=V(W,D,jar,'station','赫利俄斯燃料供应站 · 一体式')
    foundation(v);hall(v);tanks_and_gallery(v);apron(v)
    v.entry=[13,4,4];v.levels=[4,6,10]
    return v.finish()


def platform(v,jar):
    p=V(33,30,jar,'cargo_platform','赫利俄斯燃料供应站 · 平台编辑组件')
    p.a=v.a[:,:30,28:61].copy();p.names=list(v.names);p.ids=dict(v.ids)
    p.levels=[4];p.entry=[0,4,29]
    p.zone('25×25 共用H平台',[0,3,24,27])
    for r in v.reserves:
        if r['label'] in ['共用货柜作业范围','装载设备位','卸载设备位']:
            b=r['box'];p.reserve(r['label'],[b[0]-28,b[1],b[2],b[3]-28,b[4],b[5]])
    return p.finish()


def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');args=p.parse_args()
    v=create(args.jar);pad=platform(v,args.jar)
    for obj in [v,pad]:
        if (args.output/(obj.name+'.nbt')).exists() and not args.overwrite:raise SystemExit('Explicit --overwrite required')
    report=[v.save(args.output),pad.save(args.output)];report[0]['pad_origin']=[28,0,0]
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in report],ensure_ascii=False))


if __name__=='__main__':main()
