"""Image-derived ground waterworks. Export once; previews are presentation only."""
import argparse,json
from pathlib import Path
from blocks import *

W,D=64,55
STONE='stone_bricks'; GREY='polished_andesite'; PALE='smooth_quartz'
COPPER='waxed_oxidized_cut_copper'; JOINT='waxed_exposed_cut_copper'
GLASS='gray_stained_glass'; ROOF='deepslate_tiles'


def foundation(v):
    # Low earth-supported slab, not the deep floating platform used by other sites.
    v.box(0,0,0,63,0,54,'stone')
    v.box(0,1,0,63,1,54,'tuff_bricks')
    v.box(0,2,0,63,2,54,'smooth_stone')
    ring(v,(0,0,63,54),2,slab('stone_brick','top'))
    # Narrow service/drain strips articulate circulation without high obstacles.
    for x in [2,25,61]:
        v.box(x,2,2,x,2,52,GREY)
        for z in range(4,52,7):v.put(x,2,z,'waxed_exposed_copper_grate[waterlogged=false]')
    v.box(2,2,52,61,2,52,GREY)
    for x,z in [(1,1),(1,27),(1,53),(25,53),(62,53),(62,30),(62,1)]:
        v.put(x,3,z,STONE);lamp(v,x,4,z)


def basin(v,z0,z1,reverse=False):
    # Raised retaining walls with a dry tiled floor; no liquid or simulated water.
    v.box(4,1,z0,23,1,z1,'tuff_bricks')
    v.box(4,2,z0,23,2,z1,'prismarine_bricks')
    shell(v,(4,z0,23,z1),3,5,STONE)
    # Inward-facing tile lining is distinct from the exterior retaining masonry.
    for y in [3,4]:
        ring(v,(5,z0+1,22,z1-1),y,'prismarine_bricks')
    ring(v,(4,z0,23,z1),6,'smooth_stone')
    rail(v,(4,z0,23,z1),7,lambda x,z:z in [z0,z1] and 12<=x<=14)
    for x,z in [(4,z0),(23,z0),(4,z1),(23,z1)]:
        v.put(x,6,z,STONE);v.put(x,7,z,slab('stone_brick'));lamp(v,x,8,z)
    # Outside pilasters support the low wall and break its long flat face.
    for z in [z0+4,z1-4]:
        v.box(3,2,z,3,4,z,GREY);v.put(3,5,z,slab('stone_brick'))
        v.box(24,2,z,24,4,z,GREY);v.put(24,5,z,slab('stone_brick'))
    for x in [8,19]:
        for z in [z0,z1]:v.box(x,2,z,x,4,z,GREY)
    # Inner steps are counted individually and meet a full rim-block landing.
    for i in range(5):
        y=2+i;z=z0+5-i if reverse else z1-5+i
        v.box(12,2,z,14,y-1,z,'prismarine_bricks')
        v.box(12,y,z,14,y,z,stair('prismarine_brick','north' if reverse else 'south'))
        v.box(12,y+1,z,14,y+2,z,'air')
        v.path((12,z,14,z),y,'dry basin inner stair')
    # Short supported elbows, entirely outside circulation and flight envelope.
    for z in [z0+5,z1-5]:
        v.put(2,3,z,GREY);v.put(2,4,z,COPPER)
        v.put(3,4,z,JOINT);v.put(3,5,z,COPPER);v.put(4,5,z,COPPER)
    v.zone('前处理池' if not reverse else '后处理池',[4,z0,23,z1])


def basins(v):
    basin(v,6,24);basin(v,29,47,True)
    # Shared elevated short bridge and continuous three-wide descent into pools.
    v.box(12,6,24,14,6,29,'smooth_stone')
    for x in [11,15]:
        v.box(x,6,24,x,6,29,slab('stone_brick','top'))
        v.box(x,7,24,x,7,29,'iron_bars')
    for z in [25,28]:
        for x in [12,14]:v.box(x,3,z,x,5,z,GREY)
    for i in range(5):
        y=2+i;z=1+i
        v.box(12,1,z,14,y-1,z,STONE)
        v.box(12,y,z,14,y,z,stair('stone_brick','south'))
        for x in [11,15]:v.put(x,y,z,GREY);v.put(x,y+1,z,'iron_bars')
        v.path((12,z,14,z),y,'front pool access')
    # Keep the rear end closed; only the defined bridge and stair openings exist.
    v.box(12,7,47,14,7,47,'iron_bars')
    v.path((12,24,14,29),6,'shared inspection bridge')
    v.path((12,6,14,6),6,'front pool landing')
    v.path((16,9,20,20),2,'front dry basin floor')
    v.path((16,33,20,43),2,'rear dry basin floor')
    v.reserve('前池设备空间',[7,3,10,10,5,20])
    v.reserve('后池设备空间',[17,3,35,20,5,43])


def window(v,axis,k,a,b,lo=6,hi=8):
    if axis=='x':
        v.box(k,lo,a,k,hi,b,GLASS)
        v.box(k,lo-1,a,k,lo-1,b,GREY)
        for z in range(a+2,b,3):v.box(k,lo,z,k,hi,z,'iron_bars')
    else:
        v.box(a,lo,k,b,hi,k,GLASS)
        v.box(a,lo-1,k,b,lo-1,k,GREY)
        for x in range(a+2,b,3):v.box(x,lo,k,x,hi,k,'iron_bars')


def pair_door(v,x,z,floor=4):
    v.box(x,floor+1,z,x+1,floor+3,z,'air')
    for n in range(2):
        for y,half in [(floor+1,'lower'),(floor+2,'upper')]:
            v.put(x+n,y,z,f'dark_oak_door[facing=north,half={half},hinge={"left" if n==0 else "right"},open=false,powered=false]')
        v.put(x+n,floor+3,z,GLASS)


def frontage_steps(v,x,z=37):
    for zz,y in [(z-2,3),(z-1,4)]:
        v.box(x-1,2,zz,x+2,y-1,zz,STONE)
        v.box(x-1,y,zz,x+2,y,zz,stair('stone_brick','south'))
        v.path((x-1,zz,x+2,zz),y,'receiving entrance step')


def process_hall(v):
    v.box(27,3,37,59,3,51,STONE);v.box(27,4,37,59,4,51,'smooth_stone')
    shell(v,(27,37,59,51),5,10,'bricks')
    for y in [9,10]:ring(v,(27,37,59,51),y,PALE)
    for x in [27,35,43,51,59]:
        for z in [37,51]:v.box(x,4,z,x,10,z,GREY)
    for z in [37,44,51]:
        for x in [27,59]:v.box(x,4,z,x,10,z,GREY)
        v.box(28,10,z,58,10,z,GREY)
    for a,b in [(37,41),(45,49)]:window(v,'z',37,a,b)
    for a,b in [(29,33),(37,41),(45,49)]:window(v,'z',51,a,b,8,9)
    window(v,'x',27,40,42);window(v,'x',27,46,49)
    # Three sawtooth roofs: a consistent half-block slope from high west to low east.
    for a in [27,35,43]:
        for dx in range(8):
            x=a+dx;y=14-(dx+1)//2;half='bottom' if dx%2==0 else 'top'
            v.box(x,y,36,x,y,52,slab('deepslate_tile',half))
            for z in [37,51]:
                v.box(x,11,z,x,y-1,z,PALE)
        # Glazed high side is visible as a vertical northlight strip, no extra floor.
        v.box(a,11,38,a,13,50,GLASS)
        for z in [37,41,45,49,51]:v.box(a,11,z,a,13,z,GREY)
        v.box(a,14,36,a,14,52,'deepslate_tiles')
        v.box(a,15,36,a,15,52,slab('deepslate_tile'))
    # Clean pump bay and two separate waste cells, aligned with roof bearing walls.
    for x in [35,43,51]:v.box(x,5,38,x,10,50,PALE)
    for a,x in [(36,38),(44,46)]:
        v.box(a,5,43,a+6,10,43,PALE)
        pair_door(v,x,37);pair_door(v,x,43)
        frontage_steps(v,x)
        # Dry low containment curb; a clear entrance buffer remains in front.
        ring(v,(a+1,45,a+5,49),5,STONE)
        v.box(a+2,5,44,a+4,5,44,stair('stone_brick','south'))
        v.box(a+2,5,46,a+4,5,46,stair('stone_brick','north'))
        v.reserve('废物接收设备空位',[a+2,5,47,a+4,8,48])
    # Clean bay opening from the small front reception.
    v.box(30,5,37,32,8,37,'air')
    v.path((30,38,32,49),4,'clean pump aisle')
    v.path((37,38,41,42),4,'waste cell west vestibule')
    v.path((45,38,49,42),4,'waste cell east vestibule')
    v.reserve('清洁泵设备空位',[28,5,45,29,8,49])
    v.reserve('净水补给空位',[33,5,45,34,8,49])
    v.zone('清洁泵间',[27,37,35,51])
    v.zone('危废接收双格室',[36,37,50,51])
    for x in [27,35,43,51]:
        v.put(x,8,36,stair('stone_brick','south','top'));lamp(v,x,7,36,True)


def isolation(v):
    # Last bay deliberately lacks glazing; double-layer side/back enclosure.
    shell(v,(51,37,59,51),5,10,STONE)
    v.box(52,5,38,52,10,50,STONE)
    v.box(58,5,38,58,10,50,STONE)
    v.box(52,5,50,58,10,50,STONE)
    v.box(51,11,36,60,11,52,'deepslate_tiles')
    ring(v,(51,36,60,52),12,slab('stone_brick'))
    pair_door(v,54,37);frontage_steps(v,54)
    # Offset baffle creates a dog-leg before the second door and back room.
    v.box(55,5,41,58,8,41,STONE)
    v.box(53,5,44,57,10,44,STONE)
    pair_door(v,53,44)
    v.path((53,38,54,40),4,'isolation vestibule')
    v.path((53,41,54,43),4,'isolation dog-leg')
    v.path((53,45,54,49),4,'isolation rear room')
    v.reserve('同位素隔离设备空位',[55,5,46,57,8,49])
    # Closed ventilation cap and supported outdoor pipes; no actual process blocks.
    v.box(54,12,47,56,12,49,GREY)
    v.box(54,13,47,56,13,49,slab('stone_brick'))
    for z in [42,48]:
        v.box(60,3,z,60,9,z,COPPER)
        for y in [3,6,9]:v.put(60,y,z,JOINT)
        v.put(59,9,z,COPPER);v.put(60,2,z,STONE)
    v.zone('厚壁同位素隔离间',[51,37,59,51])


def reception(v):
    v.box(27,3,29,36,3,36,STONE);v.box(27,4,29,36,4,36,'smooth_stone')
    shell(v,(27,29,36,36),5,8,PALE)
    # Room-to-clean-bay connection rather than an isolated freestanding hut.
    v.box(30,5,36,32,8,37,'air')
    for x in [27,36]:
        for z in [29,36]:v.box(x,4,z,x,8,z,GREY)
    window(v,'z',29,33,35,5,7);window(v,'x',36,31,34,5,7)
    window(v,'x',27,31,34,6,7)
    pair_door(v,30,29)
    v.box(26,9,28,37,9,36,'smooth_stone')
    ring(v,(26,28,37,36),10,slab('stone_brick'))
    v.box(28,8,28,34,8,28,'polished_blackstone')
    v.box(28,8,27,30,8,27,'red_terracotta')
    for x in [28,34]:
        v.put(x,7,28,slab('stone_brick','top'));lamp(v,x,6,28,True)
    for z,y in [(27,3),(28,4)]:
        v.box(29,2,z,32,y-1,z,STONE)
        v.box(29,y,z,32,y,z,stair('stone_brick','south'))
        v.path((29,z,32,z),y,'public entry step')
    v.path((30,30,32,35),4,'public reception route')
    v.reserve('唯一主信息柜',[28,5,32,29,7,34])
    v.reserve('仓库查询终端',[34,5,32,35,7,34])
    v.zone('营业与设备登记',[27,29,36,36])


def platform_surface(v):
    # Shifted forward from the reception to keep its canopy outside the cargo area.
    v.box(33,2,1,57,2,25,'light_gray_concrete')
    ring(v,(33,1,57,25),2,'yellow_concrete')
    for x in [39,49]:v.box(x,2,7,x+1,2,19,'white_concrete')
    v.box(41,2,12,48,2,14,'white_concrete')
    for x,z in [(33,1),(57,1),(33,25),(57,25)]:v.put(x,2,z,'sea_lantern')
    # Two low open-front alcoves on the outer edge, as in the main reference.
    for z,label in [(6,'装载设备位'),(18,'卸载设备位')]:
        v.box(60,3,z,60,5,z+4,STONE)
        v.box(61,3,z,62,5,z,STONE);v.box(61,3,z+4,62,5,z+4,STONE)
        v.box(60,6,z,62,6,z+4,slab('stone_brick'))
        # Open on the west to the common cargo area; do not make two more pads.
        v.box(60,3,z+1,60,5,z+3,'air')
        v.box(62,3,z,62,5,z+4,STONE)
        v.reserve(label,[60,3,z+1,61,5,z+3])
        for zz in range(z,z+5):v.put(59,2,zz,'yellow_concrete' if zz%2 else 'polished_blackstone')
    v.path((26,2,28,26),2,'pool and apron separator path')
    v.path((33,26,58,27),2,'apron rear bypass')
    v.path((38,29,58,33),2,'process frontage public route')
    v.path((58,2,58,27),2,'equipment frontage')
    v.reserve('共用货柜作业面',[33,3,1,57,22,25])
    v.zone('25×25 共用H平台',[33,1,57,25])
    assert not np.any(v.a[3:,1:26,33:58]),'H square must remain open overhead'


def create(jar):
    v=V(W,D,jar,'station','净水与环境处理站 · HEC 地表一体式')
    foundation(v);basins(v);process_hall(v);isolation(v);reception(v);platform_surface(v)
    v.levels=[2,4,6];v.entry=[30,2,26]
    return v.finish()


def platform(v,jar):
    p=V(31,27,jar,'cargo_platform','净水与环境处理站 · 平台编辑组件')
    p.a=v.a[:,:27,33:64].copy();p.names=list(v.names);p.ids=dict(v.ids)
    p.levels=[2];p.entry=[0,2,26]
    p.zone('25×25 共用H平台',[0,1,24,25])
    for r in v.reserves:
        if r['label'] in ['装载设备位','卸载设备位','共用货柜作业面']:
            b=r['box'];p.reserve(r['label'],[b[0]-33,b[1],b[2],b[3]-33,b[4],b[5]])
    return p.finish()


def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');a=p.parse_args()
    v=create(a.jar);pad=platform(v,a.jar)
    for obj in [v,pad]:
        if (a.output/(obj.name+'.nbt')).exists() and not a.overwrite:raise SystemExit('Explicit --overwrite required')
    rows=[v.save(a.output),pad.save(a.output)];rows[0]['pad_origin']=[33,0,0]
    a.work.mkdir(parents=True,exist_ok=True)
    (a.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in rows],ensure_ascii=False))


if __name__=='__main__':main()
