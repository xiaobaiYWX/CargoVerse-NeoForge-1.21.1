"""DMC mine handling courts: explicit shape materials, low raised operating decks."""
import argparse,json,sys
from pathlib import Path
import numpy as np
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from blocks import V,slab,stair,wall,state

STONE='tuff_bricks';DARK='polished_blackstone_bricks'
COPPER='waxed_weathered_cut_copper';GRATE='waxed_weathered_copper_grate[waterlogged=false]'
BULB='waxed_oxidized_copper_bulb[lit=true,powered=false]'

def ring(v,r,y,material):
    x1,z1,x2,z2=r
    for x in range(x1,x2+1):
        for z in range(z1,z2+1):
            if x in (x1,x2) or z in (z1,z2):v.put(x,y,z,material)

def wall_run(v,axis,fixed,start,end,y,full_ends=False):
    # These runs have known endpoints, so connections are explicit, not inferred
    # by treating every adjacent non-air block as a solid attachment.
    for n in range(start,end+1):
        props={}
        if axis=='x':
            props.update(west='low' if n>start or full_ends else 'none',east='low' if n<end or full_ends else 'none')
            x,z=n,fixed
        else:
            props.update(north='low' if n>start or full_ends else 'none',south='low' if n<end or full_ends else 'none')
            x,z=fixed,n
        v.put(x,y,z,wall('tuff_brick',up=(n in (start,end) or (n-start)%4==0),**props))

def mast(v,x,z,floor):
    v.put(x,floor+1,z,STONE)
    v.put(x,floor+2,z,wall('polished_blackstone'))
    v.put(x,floor+3,z,wall('polished_blackstone'))
    v.put(x,floor+4,z,'ochre_froglight[axis=y]')
    v.put(x,floor+5,z,slab('polished_blackstone'))

def canopy(v,z1,z2,y):
    v.box(26,y,z1,31,y,z2,COPPER)
    ring(v,(26,z1,31,z2),y,DARK)
    v.box(26,y+1,z1,31,y+1,z2,slab('waxed_weathered_cut_copper'))
    for x in (26,31):
        for z in (z for z in (11,20) if z1<=z<=z2):
            v.box(x,4,z,x,y-1,z,'polished_basalt[axis=y]')
            v.put(x,4,z,DARK)
        v.box(x,y-1,z1, x,y-1,z2,DARK)

def mirror_x(v):
    """Reflect geometry and facing/connection states together."""
    reflected=v.a[:,:,::-1].copy()
    mapping=[]
    for s in list(v.names):
        st=state(s);p=dict(st.get('Properties',{}))
        if 'east' in p or 'west' in p:p['east'],p['west']=p['west'],p['east']
        if p.get('facing') in ('east','west'):p['facing']='west' if p['facing']=='east' else 'east'
        new=st['Name'].removeprefix('minecraft:')
        if p:new+='['+','.join(f'{k}={val}' for k,val in p.items())+']'
        mapping.append(v.sid(new))
    v.a=np.asarray(mapping,dtype=np.uint16)[reflected]

def make_yard(jar,unloading=False):
    name='unloading_yard_01' if unloading else 'loading_yard_01'
    v=V(32,28,jar,name,'DMC '+('卸载场' if unloading else '装载场')+' 01')
    v.box(0,0,0,31,0,27,STONE)
    v.box(0,1,0,31,1,27,'polished_tuff')
    ring(v,(0,0,31,27),1,'tuff_bricks')
    v.box(3,1,4,18,1,19,'andesite')
    ring(v,(2,3,19,20),1,'polished_andesite')
    for x in range(2,20):
        for z in (3,20):v.put(x,1,z,'yellow_concrete' if (x-2)//2%2==0 else 'black_concrete')
    for x in range(7,15):
        for z in range(8,16):
            marked=(x in (7,8,13,14) or z in (8,9,14,15)) if unloading else (x in (10,11) or z in (11,12))
            if marked:v.put(x,1,z,'white_concrete')
    v.box(8,1,0,13,1,0,stair('polished_andesite','south'))
    v.box(8,1,27,13,1,27,'polished_andesite')
    for z,(x1,x2) in {22:(10,11),23:(9,12),24:(8,13),25:(10,11),26:(10,11)}.items():
        v.box(x1,1,48-z if unloading else z,x2,1,48-z if unloading else z,'white_concrete')
    # Side deck is two blocks higher, completely outside the open cargo volume.
    v.box(23,2,4,31,2,25,STONE)
    v.box(23,3,4,31,3,25,'polished_andesite')
    ring(v,(23,4,31,25),3,'chiseled_tuff_bricks')
    for z in range(5,25):v.put(30,3,z,GRATE)
    for n in range(2):
        y=2+n;z=2+n
        v.box(26,2,z,28,y-1,z,STONE)
        v.box(26,y,z,28,y,z,stair('tuff_brick','south'))
        for x in (25,29):
            v.box(x,2,z,x,y,z,'polished_tuff')
            v.put(x,y+1,z,wall('tuff_brick'))
        v.path((26,z,28,z),y,f'操作台第{n+1}级')
    # Perimeter uses actual thin stone walls, with explicit low arms and end posts.
    wall_run(v,'z',0,3,25,2)
    wall_run(v,'x',27,0,6,2);wall_run(v,'x',27,15,22,2)
    # End lamps connect to the slim railing through full-block plinths.
    for x,z in ((0,3),(0,25)):mast(v,x,z,1)
    for x in (7,14):
        v.box(x,2,27,x,3,27,STONE)
        v.put(x,4,27,BULB);v.put(x,5,27,slab('tuff_brick'))
    wall_run(v,'z',23,6,24,4,full_ends=True)
    wall_run(v,'z',31,5,8,4)
    wall_run(v,'x',4,23,25,4);wall_run(v,'x',4,29,31,4)
    wall_run(v,'x',25,24,30,4,full_ends=True)
    v.put(31,4,25,wall('tuff_brick',north='low',west='low'))
    v.box(31,4,10,31,4,24,GRATE)
    mast(v,23,5,3);mast(v,23,25,3)
    # Short rear shelter with a clear 3x5 machine slot and 3-wide operator aisle.
    if not unloading:
        canopy(v,10,21,9)
    else:
        canopy(v,10,15,8);canopy(v,16,21,9)
        # Supported riser and squat duct behind the reserved machine, no roof gaps.
        v.box(26,9,16,31,9,16,DARK)
        v.box(28,10,19,29,10,20,'waxed_exposed_cut_copper')
        v.box(28,11,19,29,11,20,slab('waxed_exposed_cut_copper'))
        v.put(29,10,19,GRATE)
    v.box(27,4,21,30,4,21,'chiseled_tuff_bricks')
    v.box(27,5,21,30,6,21,GRATE)
    if unloading:
        v.box(31,4,6,31,6,9,GRATE)
        for z in (6,9):v.box(31,4,z,31,6,z,COPPER)
    for z in (12,18):
        y=7 if unloading and z<16 else 8
        assert v.get(30,y,z)=='air'
        v.put(30,y,z,'end_rod[facing=down]')
    # Sparse outdoor maintenance fixtures; their vanilla interactions are retained.
    if unloading:
        v.put(27,4,24,'cauldron')
        v.put(29,4,24,'stonecutter[facing=north]')
    else:
        v.box(27,4,22,29,4,24,STONE)
        v.put(28,4,23,'gravel')
        ring(v,(27,22,29,24),5,slab('tuff_brick'))
        v.put(30,4,23,'grindstone[face=floor,facing=north]')
    transform=lambda x:31-x if unloading else x
    def rect(x1,z1,x2,z2):return min(transform(x1),transform(x2)),z1,max(transform(x1),transform(x2)),z2
    def box(x1,y1,z1,x2,y2,z2):
        a,b,c,d=rect(x1,z1,x2,z2);return [a,y1,b,c,y2,d]
    if unloading:
        mirror_x(v);v.routes=[(rect(*r),y,label) for r,y,label in v.routes]
    for label,b in [('露天作业空腔',box(3,2,4,18,21,19)),('设备位',box(27,4,13,29,6,17)),
                    ('操作位',box(24,4,13,26,6,17))]:
        x1,y1,z1,x2,y2,z2=b
        assert not np.any(v.a[y1:y2+1,z1:z2+1,x1:x2+1]),label
        v.reserve(label,b)
    for r,y,label in [((20,1,22,26),1,'三格地面通路'),((1,3,1,26),1,'外侧步道'),
                       ((1,26,30,26),1,'后侧通路'),((8,27,13,27),1,'六格道路接口'),
                       ((8,0,13,2),1,'正面作业接入'),((20,1,29,1),1,'台阶下口连接'),
                       ((26,4,28,4),3,'台阶上口'),((24,5,28,5),3,'台阶横向连接'),
                       ((24,6,25,24),3,'台上持续通路'),((26,13,26,17),3,'面板操作进深')]:v.path(rect(*r),y,label)
    for label,r in [('16x16露天作业面',(3,4,18,19)),('设备位',(27,13,29,17)),
                    ('操作位',(24,13,26,17)),('两级外梯',(26,2,28,3)),('后侧道路接口',(8,27,13,27))]:v.zone(label,rect(*r))
    v.entry=[transform(10),1,27];v.levels=[1,3];v.finish()
    height=v.h;v.h=22
    return v,height

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('world',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    args.work.mkdir(parents=True,exist_ok=True)
    for unloading in (False,True):
        v,height=make_yard(args.jar,unloading);row=v.save(args.world)
        row.update(manufacturer='dmc',physical_height=height,loading_id=f'cargoverse:common/cargo_yards/dmc/{v.name}')
        (args.work/(v.name+'.json')).write_text(json.dumps(row,ensure_ascii=False,indent=2),encoding='utf-8')
        print(json.dumps({k:row[k] for k in ('size','physical_height','loading_id')},ensure_ascii=False))

if __name__=='__main__':main()
