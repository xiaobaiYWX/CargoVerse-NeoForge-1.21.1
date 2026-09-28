"""Compact HEC chemical terminal: three exterior masses, shared interior functions."""
import argparse,json
from pathlib import Path
from blocks import *

M.update(dark='polished_blackstone_bricks',edge='polished_deepslate',stone='stone_bricks',
         trim='polished_andesite',panel='red_terracotta',white='stone_bricks',blue='red_nether_bricks')
DARK='polished_blackstone_bricks'; RED='red_terracotta'; BRICK='red_nether_bricks'


def foundation(v):
    mask=np.zeros((46,66),bool);mask[8:,:31]=True;mask[:,31:]=True
    for z,x in np.argwhere(mask):
        x,z=int(x),int(z)
        border=any(not(0<=x+dx<66 and 0<=z+dz<46) or not mask[z+dz,x+dx] for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)])
        v.box(x,0,z,x,1,z,'stone_bricks' if border else 'stone')
        v.put(x,F,z,'smooth_stone' if border or (x+z)%7==0 else 'polished_andesite')
    # Thin marked perimeter, low edge lamps, a recessed entrance to the ground plinth.
    for r in [(1,9,29,44),(32,1,64,44)]:ring(v,r,F,'yellow_terracotta')
    for x,z in [(0,8),(0,24),(0,45),(15,45),(30,45),(31,0),(48,0),(65,0),(65,15),(65,30),(65,45),(48,45),(30,8)]:
        v.put(x,3,z,'stone_bricks');lamp(v,x,4,z)
    for z,y in [(8,1),(9,2)]:
        v.box(13,y,z,16,2,z,'air');v.box(13,y,z,16,y,z,stair())


def framed_window(v,axis,k,a,b,y1=7,y2=8):
    if axis=='z':
        v.box(a,y1,k,b,y2,k,'gray_stained_glass')
        v.box(a,y1-1,k,b,y1-1,k,'polished_andesite')
        v.box(a-1,y2+1,k,b+1,y2+1,k,slab('polished_blackstone_brick'))
    else:
        v.box(k,y1,a,k,y2,b,'gray_stained_glass')
        v.box(k,y1-1,a,k,y1-1,b,'polished_andesite')
        v.box(k,y2+1,a-1,k,y2+1,b+1,slab('polished_blackstone_brick'))


def warehouse(v):
    # Width25 derived from normal door/column scale, not a labelled overall size.
    v.box(3,2,12,27,3,39,'stone_bricks');v.box(3,4,12,27,4,39,'smooth_stone')
    shell(v,(3,12,27,39),5,10,RED)
    for y in [5,9]:ring(v,(3,12,27,39),y,BRICK)
    for x in [3,12,18,23,27]:
        for z in [12,39]:
            v.box(x,4,z,x,10,z,DARK);v.put(x,4,z,'polished_andesite')
    for z in [12,19,25,32,39]:
        for x in [3,27]:
            v.box(x,4,z,x,10,z,DARK);v.put(x,4,z,'polished_andesite')
        v.box(4,10,z,26,10,z,'polished_deepslate')
    for x in [3,27]:
        for a,b in [(14,17),(21,23),(27,30),(34,37)]:framed_window(v,'x',x,a,b,8,9)
    for a,b in [(5,9),(14,16),(20,22),(24,26)]:framed_window(v,'z',39,a,b,8,9)
    # Two facade shutter panels; actual rear and reception doors provide circulation.
    for a,b in [(19,21),(24,26)]:
        v.box(a,5,12,b,7,12,'polished_deepslate')
        for y in [5,7]:v.box(a,y,11,b,y,11,slab('deepslate_tile','top'))
        framed_window(v,'z',12,a,b,9,9)
    for x in [18,23,27]:
        v.put(x,8,11,DARK);lamp(v,x,7,11,True)
    # Low flat roof with three actual glazed strips and restrained vent caps.
    v.box(2,11,11,28,11,40,'deepslate_tiles')
    ring(v,(2,11,28,40),12,slab('deepslate_tile'))
    for a in [7,15,23]:
        v.box(a,11,21,a+1,11,28,'light_gray_stained_glass')
        for x in [a-1,a+2]:v.box(x,12,20,x,12,29,slab('deepslate_tile'))
    for x in [7,15,23]:
        v.box(x,12,34,x+1,12,35,DARK);v.box(x,13,34,x+1,13,35,slab('deepslate_tile'))
    # Reception remains a projection of the same building, not a separate office.
    v.box(3,2,9,11,3,15,'stone_bricks');v.box(3,4,9,11,4,15,'smooth_stone')
    shell(v,(3,9,11,15),5,8,RED)
    v.box(4,5,12,10,8,15,'air')
    for x in [3,11]:v.box(x,4,9,x,8,9,DARK)
    framed_window(v,'z',9,5,9,6,7)
    v.box(2,9,8,12,9,11,'deepslate_tiles')
    ring(v,(2,8,12,11),10,slab('deepslate_tile'))
    door(v,'z',12,14,4,2)
    for x in [12,17]:
        v.box(x,3,10,x,8,10,DARK);v.put(x,3,10,'polished_andesite')
        v.put(x,8,9,'chain[axis=y,waterlogged=false]');lamp(v,x,7,9,True)
    v.box(12,9,9,17,9,12,'deepslate_tiles')
    v.box(13,3,10,16,3,10,stair());v.box(13,4,11,16,4,11,stair())
    # Internally combined functions: front reception, goods store, two rear rooms.
    v.box(4,5,17,12,8,17,RED);v.box(8,5,17,10,7,17,'air')
    v.box(12,5,26,12,9,38,RED);v.box(19,5,26,19,9,38,RED)
    v.box(4,5,26,11,9,26,RED);v.box(20,5,26,26,9,26,RED)
    v.box(7,5,26,9,7,26,'air');v.box(22,5,26,24,7,26,'air')
    # Empty waste-acid bund; a paired step crosses its near curb.
    ring(v,(21,30,25,36),5,'stone_bricks')
    v.box(22,5,29,24,5,29,stair());v.box(22,5,31,24,5,31,stair('stone_brick','north'))
    # Rear exit and two descending treads, all included inside the low base.
    door(v,'z',39,15,4,2)
    v.box(14,4,40,17,4,40,stair('stone_brick','north'))
    v.box(14,3,41,17,3,41,stair('stone_brick','north'))
    v.path((14,13,17,38),4,'main warehouse spine')
    v.path((7,27,9,37),4,'special materials access')
    v.path((22,27,24,28),4,'waste room vestibule')
    v.path((13,10,16,10),3,'front entrance step lower')
    v.path((13,11,16,11),4,'front entrance step upper')
    v.zone('合并营业与成品仓主体',[3,9,27,39])
    v.zone('特殊材料隔间',[4,27,11,38]);v.zone('废酸空围堰隔间',[20,27,26,38])
    v.reserve('唯一主信息柜',[5,5,13,7,7,15]);v.reserve('查询终端',[9,5,13,10,7,15])
    v.reserve('成品货物空位',[5,5,20,10,8,24]);v.reserve('特殊材料空位',[5,5,31,10,8,36])
    v.reserve('空围堰内部',[22,5,32,24,7,35])


def tank(v,cx,cz,r,top):
    cells={(x,z) for x in range(cx-r,cx+r+1) for z in range(cz-r,cz+r+1) if abs(x-cx)+abs(z-cz)<=min(r+2,2*r-1)}
    rim={(x,z) for x,z in cells if any((x+dx,z+dz) not in cells for dx,dz in [(1,0),(-1,0),(0,1),(0,-1)])}
    for x,z in cells:
        v.put(x,3,z,'stone_bricks')
        v.put(x,top,z,'deepslate_tiles')
    for x,z in rim:
        v.box(x,4,z,x,top-2,z,RED)
        v.put(x,4,z,BRICK);v.put(x,top-1,z,DARK)
        if (x in [cx-r,cx+r] and abs(z-cz)<=1) or (z in [cz-r,cz+r] and abs(x-cx)<=1):
            if x!=cx and z!=cz:v.box(x,4,z,x,top-1,z,DARK)
        if not(z==cz+r and abs(x-cx)<=1):v.put(x,top+1,z,'iron_bars')
    for x,z in [(cx-r,cz),(cx+r,cz),(cx,cz-r),(cx,cz+r)]:
        v.box(x,3,z,x,4,z,'polished_andesite')
    # A supported rear ladder reaches the roof through a railing gap.
    for y in range(3,top+1):v.put(cx,y,cz+r+1,'ladder[facing=south,waterlogged=false]')
    v.put(cx,top+1,cz,DARK);lamp(v,cx,top+2,cz)


def process_area(v):
    tank(v,40,38,3,14);tank(v,54,39,2,12)
    # Short gallery and independent supports; no part projects over the H square.
    v.box(28,6,30,31,6,34,'smooth_stone')
    v.box(32,6,31,58,6,34,'smooth_stone')
    v.box(50,6,35,56,6,36,'smooth_stone')
    rail(v,(28,30,32,34),7,lambda x,z:(z==30 and 29<=x<=31) or (x==32 and 32<=z<=33))
    rail(v,(32,31,58,34),7,lambda x,z:(x==32 and 32<=z<=33) or (z==34 and 50<=x<=56))
    rail(v,(50,34,56,36),7,lambda x,z:z==34)
    for x,z in [(33,33),(46,33),(58,33),(51,36),(56,36)]:
        v.box(x,3,z,x,5,z,DARK);v.put(x,3,z,'polished_andesite')
    flight(v,29,31,25,F,6,'process gallery stair')
    for x in range(28,59):v.put(x,5,34,'yellow_terracotta' if x%4==0 else 'polished_blackstone')
    for x in [31,47,58]:
        v.box(x,3,34,x,4,34,DARK);v.put(x,3,34,'polished_andesite')
    for x,z in [(40,35),(54,37)]:v.box(x,5,34,x,5,z,'polished_blackstone')
    v.box(28,5,32,28,5,34,'polished_blackstone');v.put(27,5,32,'polished_blackstone')
    v.path((33,32,57,33),6,'process gallery')
    v.path((29,30,31,33),6,'stair landing')
    v.zone('双罐与短检修廊',[28,25,58,43])


def apron(v):
    v.box(34,F,3,58,F,27,'stone')
    ring(v,(33,2,59,28),F,'yellow_terracotta')
    for x in [41,50]:v.box(x,F,9,x+1,F,21,'white_concrete')
    v.box(43,F,14,49,F,16,'white_concrete')
    for i,z in enumerate([7,19]):
        ring(v,(61,z,63,z+6),F,'yellow_terracotta')
        v.reserve('装载设备位' if not i else '卸载设备位',[61,3,z+1,63,6,z+5])
    v.path((60,2,60,29),F,'equipment front route')
    v.path((33,29,64,30),F,'cargo rear pedestrian strip')
    v.path((32,1,64,1),F,'cargo front pedestrian strip')
    assert not np.any(v.a[F+1:,3:28,34:59]),'H area must remain clear'
    v.zone('共用H航空作业面',[34,3,58,27])
    v.reserve('共用货柜范围',[34,3,3,58,22,27])


def create(jar):
    v=V(66,46,jar,'station','工业化学品供应站 · HEC 整站')
    foundation(v);warehouse(v);process_area(v);apron(v)
    v.levels=[2,4,6];v.entry=[14,2,9]
    return v.finish()


def pad_component(v,jar):
    p=V(33,31,jar,'cargo_platform','工业化学品供应站 · 平台编辑组件')
    p.a=v.a[:,:31,33:66].copy();p.names=list(v.names);p.ids=dict(v.ids)
    p.entry=[0,2,29];p.levels=[2]
    p.zone('25×25 共用作业面',[1,3,25,27])
    for item in v.reserves:
        if item['label'] in ['装载设备位','卸载设备位','共用货柜范围']:
            b=item['box'];p.reserve(item['label'],[b[0]-33,b[1],b[2],b[3]-33,b[4],b[5]])
    return p.finish()


def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');args=p.parse_args()
    v=create(args.jar);pad=pad_component(v,args.jar)
    for obj in [v,pad]:
        if (args.output/(obj.name+'.nbt')).exists() and not args.overwrite:raise SystemExit('Explicit --overwrite required')
    report=[v.save(args.output),pad.save(args.output)];report[0]['pad_origin']=[33,0,0]
    args.work.mkdir(parents=True,exist_ok=True)
    (args.work/'report.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in report],ensure_ascii=False))


if __name__=='__main__':main()
