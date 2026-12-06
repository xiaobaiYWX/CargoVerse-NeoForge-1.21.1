"""SPL civilian market: two stall rows, three real shop-houses and one cargo court."""
import argparse,json
from pathlib import Path
import numpy as np
from blocks import V,ring,shell,slab,stair,lamp

W,D=74,66
STONE='stone_bricks'
TRIM='polished_andesite'
WOOD='stripped_spruce_log[axis=y]'
BX='stripped_spruce_log[axis=x]'
BZ='stripped_spruce_log[axis=z]'
PALE='calcite'
GLASS='light_gray_stained_glass'
ORANGE='orange_concrete'
WHITE='white_concrete'
DARK='gray_concrete'

def fence(axis):
    return 'spruce_fence[north='+str(axis=='z').lower()+',south='+str(axis=='z').lower()+',east='+str(axis=='x').lower()+',west='+str(axis=='x').lower()+',waterlogged=false]'

def post(v,x,z,y1,y2):
    v.box(x,y1,z,x,y2,z,WOOD);v.put(x,y1,z,STONE)

def door(v,axis,k,a,y=3,face=None):
    face=face or ('north' if axis=='z' else 'west')
    for n in range(2):
        x,z=(a+n,k) if axis=='z' else (k,a+n)
        for dy,half in [(1,'lower'),(2,'upper')]:
            v.put(x,y+dy,z,f'spruce_door[facing={face},half={half},hinge={"left" if n==0 else "right"},open=false,powered=false]')
        v.put(x,y+3,z,GLASS)

def window(v,axis,k,a,b,lo,hi):
    if axis=='z':
        v.box(a,lo,k,b,hi,k,GLASS)
        v.box(a,lo-1,k,b,lo-1,k,TRIM)
        v.box(a,hi+1,k,b,hi+1,k,BX)
    else:
        v.box(k,lo,a,k,hi,b,GLASS)
        v.box(k,lo-1,a,k,lo-1,b,TRIM)
        v.box(k,hi+1,a,k,hi+1,b,BZ)

def foundation(v):
    v.box(0,0,0,W-1,1,D-1,STONE)
    for x in range(W):
        for z in range(D):v.put(x,2,z,'andesite' if (x*17+z*31)%23<3 else 'stone_bricks')
    ring(v,(0,0,W-1,D-1),2,'smooth_stone')
    ring(v,(0,0,W-1,D-1),3,slab('stone_brick'),lambda x,z:(z==0 and (14<=x<=20 or 36<=x<=39)) or (z==65 and 4<=x<=7))
    # Pedestrian paving bands stop outside the aircraft working area.
    for x in [13,21,35,38,66]:v.box(x,2,2,x,2,40,'smooth_sandstone')
    for z in [3,38,41]:v.box(1,2,z,72,2,z,'smooth_sandstone')
    for x,z in [(1,1),(32,1),(72,1),(1,39),(33,37),(70,39),(72,64),(1,64)]:
        v.put(x,3,z,STONE);v.put(x,4,z,slab('stone_brick'));lamp(v,x,5,z)

def row_houses(v):
    bays=[(9,22,'deepslate_tile'),(22,35,'spruce'),(35,50,'deepslate_tile')]
    for i,(a,b,roofmat) in enumerate(bays):
        v.box(a,3,47,b,3,62,'spruce_planks')
        shell(v,(a,47,b,62),4,8,PALE)
        v.box(a,9,47,b,9,62,'spruce_planks')
        shell(v,(a,47,b,62),10,14,PALE)
        # Each shop-house is separately partitioned on both actual floors.
        for x in [a,b]:
            for z in [47,54,62]:post(v,x,z,3,15)
        for z in [47,62]:
            v.box(a,8,z,b,8,z,BX);v.box(a,15,z,b,15,z,BX)
            v.box(a,3,z,b,3,z,STONE)
        mid=(a+b)//2
        door(v,'z',47,mid,3);door(v,'z',47,mid,9)
        for l,r in [(a+2,mid-2),(mid+3,b-2)]:
            window(v,'z',47,l,r,4,7)
            window(v,'z',47,l,r,10,12)
            window(v,'z',62,l,r,5,7)
            window(v,'z',62,l,r,10,12)
        # The gable triangle contains structure and a small attic light, not a third storey.
        for x in range(a,b+1):
            y=15+min(x-(a-1),(b+1)-x)
            for z in [47,62]:v.box(x,16,z,x,y-1,z,PALE)
        v.box(mid,16,47,mid,20 if i<2 else 21,47,WOOD)
        v.box(mid,17,47,mid,18,47,GLASS)
        for x in range(a-1,b+2):
            y=15+min(x-(a-1),(b+1)-x)
            face='east' if x<=(a+b)//2 else 'west'
            v.box(x,y,45,x,y,64,stair(roofmat,face))
            v.put(x,y,45,stair('spruce',face))
            v.put(x,y,64,stair('spruce',face))
            for z in [46,63]:v.put(x,y,z,stair('polished_deepslate' if roofmat=='deepslate_tile' else 'dark_oak',face))
        ridge=15+min(mid-(a-1),(b+1)-mid)
        v.box(mid,ridge+1,45,mid,ridge+1,64,slab(roofmat))
        # Shallow masonry repairs and shop fascia are intentional, limited surface accents.
        for x,z in [(a+2,47),(b-2,62)]:v.put(x,14,z,'bricks')
        v.box(a+2,7,43,b-2,8,43,DARK)
        v.box(a+3,8,42,b-2,8,42,WHITE)
        v.box(a+2,7,42,a+3,8,42,ORANGE)
        for x in [a+1,b-1]:lamp(v,x,7,46,True);lamp(v,x,13,46,True)
        v.path((mid,48,mid+1,60),3,'shop '+str(i+1)+' floor aisle')
        v.path((mid,48,mid+1,60),9,'residence '+str(i+1)+' floor aisle')
        v.reserve(['生活用品店留空','酒饮礼品店留空','珍品门店留空'][i],[a+2,4,53,mid-1,7,59])
        v.reserve('住宅 '+str(i+1)+' 内部留空',[a+2,10,51,b-2,13,60])
    # Side wall windows stay continuous and independent of balcony railings.
    for x in [9,50]:
        for a,b in [(49,52),(56,59)]:
            window(v,'x',x,a,b,5,7);window(v,'x',x,a,b,10,12)
    v.zone('三户生活与珍品门店',[9,47,50,62])
    v.zone('同楼二层住宅与共用廊道',[4,42,50,62])

def upper_gallery(v):
    v.box(4,9,43,50,9,46,'spruce_planks')
    v.box(8,9,42,50,9,42,BX)
    v.box(8,10,42,50,10,42,fence('x'))
    v.box(4,10,43,4,10,46,fence('z'))
    for x in [9,22,35,50]:
        post(v,x,43,3,9)
        v.put(x,10,42,WOOD)
        lamp(v,x,11,42)
    for x in [9,50]:v.box(x,3,43,x,4,43,STONE)
    v.box(9,3,43,50,3,46,'smooth_stone')
    for a in [15,28,42]:
        v.box(a,3,42,a+1,3,42,stair('stone_brick','south'))
    # Actual three-wide stair begins at shop level and has a broad gallery landing.
    for i in range(7):
        y,z=3+i,38+i
        v.box(5,2,z,7,y-1,z,STONE)
        v.box(5,y,z,7,y,z,stair('stone_brick','south'))
        v.box(5,y+1,z,7,y+2,z,'air')
        for x in [4,8]:
            v.put(x,y,z,STONE)
            if not (i==6 and x==8):v.put(x,y+1,z,fence('z'))
        v.path((5,z,7,z),y,'upper residential stair')
    v.box(5,3,37,7,3,37,stair('stone_brick','south'))
    v.path((5,45,7,46),9,'upper stair landing')
    v.path((5,44,49,46),9,'shared residential gallery')
    for a in [15,28,42]:v.path((a,43,a+1,46),3,'shop sheltered entrance')

def trade_office(v):
    v.box(51,3,46,69,3,62,'smooth_stone')
    shell(v,(51,46,69,62),4,10,'smooth_sandstone')
    for x in [51,60,69]:
        for z in [46,62]:post(v,x,z,3,11)
    for x in [51,69]:
        for z in [46,54,62]:post(v,x,z,3,11)
    for z in [46,62]:v.box(51,10,z,69,10,z,BX)
    door(v,'z',46,55)
    for a,b in [(52,53),(61,64),(66,67)]:window(v,'z',46,a,b,5,7)
    for a,b in [(49,52),(56,59)]:window(v,'x',69,a,b,5,8)
    window(v,'z',62,53,57,5,8);window(v,'z',62,63,67,5,8)
    # A modest rear office/storage room leaves a straightforward public hall.
    v.box(52,4,57,68,9,57,'smooth_sandstone')
    v.box(58,4,57,60,7,57,'air')
    for z in range(45,65):
        y=11+min(z-45,64-z)//2
        v.box(50,y,z,70,y,z,slab('deepslate_tile','bottom' if z%2 else 'top'))
        for x in [51,69]:v.box(x,11,max(46,min(62,z)),x,y-1,max(46,min(62,z)),'smooth_sandstone')
    v.box(50,16,54,70,16,54,slab('deepslate_tile'))
    # Orange/white fascia is a limited sign panel, not the whole office wall.
    v.box(51,9,45,69,10,45,DARK)
    v.box(52,9,44,58,10,44,ORANGE)
    v.box(59,9,44,68,10,44,WHITE)
    v.box(53,10,43,56,10,43,WHITE)
    v.box(59,9,43,60,9,43,DARK)
    for x in [51,60,69]:post(v,x,42,3,8)
    v.box(51,8,42,69,8,42,BX)
    v.box(50,9,41,70,9,43,slab('deepslate_tile'))
    v.box(51,3,42,69,3,45,'smooth_stone')
    v.box(54,3,41,57,3,41,stair('stone_brick','south'))
    for x in [53,58,67]:lamp(v,x,8,45,True)
    v.path((54,42,57,45),3,'public office porch')
    v.path((55,47,59,55),3,'public trade hall')
    v.path((58,54,60,60),3,'office rear staff access')
    v.reserve('唯一主信息柜',[62,4,48,65,6,50])
    v.reserve('公告与便民设备空位',[52,4,49,54,6,52])
    v.reserve('后部值班储藏空位',[63,4,59,67,7,60])
    v.zone('公共营业厅与步行广场',[36,34,69,62])

def stalls(v):
    for row,(a,b,front,back) in enumerate([(4,12,12,4),(22,30,22,30)]):
        v.box(a,3,7,b,3,35,'spruce_planks')
        v.box(back,4,7,back,6,35,'spruce_planks')
        for z in [7,14,21,28,35]:
            v.box(a,4,z,b,5,z,'spruce_planks')
            post(v,front,z,3,7);post(v,back,z,3,8)
            v.box(a,6,z,b,6,z,BX)
            lamp(v,front,6,z+1 if z<35 else z-1,True)
        for i,z in enumerate([7,14,21,28]):
            door(v,'x',back,z+3,3,'west' if row==0 else 'east')
            # Back doors to the staff lanes have real one-block approach steps.
            xx=back-1 if row==0 else back+1
            v.box(xx,3,z+3,xx,3,z+4,stair('stone_brick','east' if row==0 else 'west'))
            # Supported striped roofs: coloured bays stay light and consistent with the master.
            for x in range(a-1,b+2):
                roof_y=8 if abs(x-back)<=4 else 7
                for zz in range(z,z+8):
                    color='orange_wool' if i%2==0 else 'green_terracotta'
                    v.put(x,roof_y,zz,color if (zz-z)%4<2 else 'white_wool')
            # Three-wide front opening with a short threshold, no fitted counter.
            xx=front+1 if row==0 else front-1
            v.box(xx,3,z+2,xx,3,z+5,stair('stone_brick','west' if row==0 else 'east'))
            v.path((a+1,z+2,b-1,z+5),3,'empty fresh stall')
            v.reserve(f'生鲜摊位 {row*4+i+1}',[a+1,4,z+2,b-1,5,z+5])
        # SPL plates on the end screens preserve repeated brand recognition.
        for z in [6,36]:
            v.box(a+1,3,z,b-1,7,z,DARK)
            v.box(a+1,4,z,b-1,4,z,WHITE)
            v.box(a+1,5,z,b-1,5,z,ORANGE)
            v.box(a+3,7,z,b-2,7,z,WHITE)
    v.path((14,4,20,39),2,'seven-wide fresh market street')
    # Back service lanes remain distinct from the public market lane.
    v.path((1,7,2,35),2,'west fresh stall staff path')
    v.path((32,7,34,35),2,'east fresh stall staff path')
    v.zone('两列八摊生鲜街',[3,6,31,36])

def apron(v):
    v.box(40,2,7,64,2,31,'gray_concrete')
    ring(v,(40,7,64,31),2,WHITE)
    for x in [47,56]:v.box(x,2,13,x+1,2,25,WHITE)
    v.box(49,2,18,55,2,20,WHITE)
    for x,z in [(40,7),(64,7),(40,31),(64,31)]:v.put(x,2,z,'sea_lantern')
    for x,z in [(41,8),(63,8),(41,30),(63,30)]:v.put(x,2,z,ORANGE)
    for z,label in [(12,'装载设备空位'),(24,'卸载设备空位')]:
        for x in range(68,72):
            for zz in range(z,z+5):
                if x in [68,71] or zz in [z,z+4]:v.put(x,2,zz,'yellow_terracotta' if (x+zz)%4<2 else 'polished_blackstone')
        v.reserve(label,[68,3,z,71,6,z+4])
    for x in [41,51,61,71]:
        v.box(x,1,0,min(x+1,73),1,0,ORANGE)
        v.put(x,2,0,WHITE)
    v.path((36,4,39,38),2,'cargo court west public bypass')
    v.path((65,4,67,37),2,'cargo court equipment bypass')
    v.path((36,4,71,6),2,'cargo court front route')
    v.path((9,38,69,40),2,'pedestrian square to trade hall')
    v.reserve('25×25 共用航空作业面',[40,3,7,64,31,31])
    v.zone('共用 H 收发侧院',[40,7,64,31])
    assert not np.any(v.a[3:,7:32,40:65]),'H platform clear airspace'

def create(jar):
    v=V(W,D,jar,'station','天空城综合市场 · SPL 地表一体式')
    foundation(v);row_houses(v);upper_gallery(v);trade_office(v);stalls(v);apron(v)
    v.levels=[2,3,9];v.entry=[55,3,45]
    return v.finish()

def platform(v,jar):
    p=V(38,40,jar,'cargo_platform','天空城综合市场 · H 侧院编辑组件')
    p.a=v.a[:,:40,36:74].copy();p.names=list(v.names);p.ids=dict(v.ids)
    p.levels=[2];p.entry=[1,2,37]
    p.zone('25×25 共用 H 平台',[4,7,28,31])
    for r in v.reserves:
        if r['label'] in ['装载设备空位','卸载设备空位','25×25 共用航空作业面']:
            b=r['box'];p.reserve(r['label'],[b[0]-36,b[1],b[2],b[3]-36,b[4],b[5]])
    return p.finish()

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');a=p.parse_args()
    v=create(a.jar);pad=platform(v,a.jar)
    for obj in [v,pad]:
        if (a.output/(obj.name+'.nbt')).exists() and not a.overwrite:raise SystemExit('Explicit --overwrite required')
    rows=[v.save(a.output),pad.save(a.output)];rows[0]['pad_origin']=[36,0,0]
    a.work.mkdir(parents=True,exist_ok=True)
    (a.work/'report.json').write_text(json.dumps(rows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps([{'file':r['file'],'size':r['size'],'solid_blocks':r['solid_blocks']} for r in rows],ensure_ascii=False))

if __name__=='__main__':main()
