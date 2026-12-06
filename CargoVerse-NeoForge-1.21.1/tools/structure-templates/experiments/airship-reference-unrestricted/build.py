"""Single-image fidelity experiment. Independent of the standard template policies."""
import argparse, gzip, json, math, struct, zipfile
from pathlib import Path
import numpy as np

W,D,H=53,83,35
FLOOR,GALLERY=2,14
STATIONS=[13,21,29,37,45,53,61,69,75]
STAIRS=[(49,51,1,'right flight'),(12,14,17,'left flight')]
NAME='building_01_reference_experiment'
M=dict(dark='deepslate_bricks',rib='polished_basalt[axis=y]',edge='polished_deepslate',
       pale='smooth_quartz',wall='quartz_bricks',stone='stone_bricks',trim='polished_andesite',
       blue='cyan_concrete',blue_dark='dark_prismarine',glass='gray_stained_glass')

def state(s):
    n,_,p=s.partition('[')
    return {'Name':'minecraft:'+n,**({'Properties':dict(x.split('=') for x in p.rstrip(']').split(','))} if p else {})}
def slab(n='stone_brick',kind='bottom'):return f'{n}_slab[type={kind},waterlogged=false]'
def stair(n='stone_brick',f='south',half='bottom'):return f'{n}_stairs[facing={f},half={half},shape=straight,waterlogged=false]'

class Volume:
    def __init__(self,jar):
        self.a=np.zeros((H,D,W),np.uint16);self.names=['air'];self.ids={'air':0};self.routes=[]
        with zipfile.ZipFile(jar) as z:self.known={Path(n).stem for n in z.namelist() if n.startswith('assets/minecraft/blockstates/')}
    def sid(self,s):
        if s not in self.ids:
            assert s.split('[')[0] in self.known,s
            self.ids[s]=len(self.names);self.names.append(s)
        return self.ids[s]
    def box(self,x1,y1,z1,x2,y2,z2,s):
        if x2<x1 or y2<y1 or z2<z1:return
        assert 0<=x1<=x2<W and 0<=y1<=y2<H and 0<=z1<=z2<D,(x1,y1,z1,x2,y2,z2)
        self.a[y1:y2+1,z1:z2+1,x1:x2+1]=self.sid(s)
    def put(self,x,y,z,s):self.box(x,y,z,x,y,z,s)
    def get(self,x,y,z):return self.names[int(self.a[y,z,x])] if 0<=x<W and 0<=y<H and 0<=z<D else 'air'
    def path(self,r,y,label):self.routes.append((r,y,label))
    def check_routes(self):
        for (x1,z1,x2,z2),y,label in self.routes:
            assert np.all(self.a[y,z1:z2+1,x1:x2+1]!=0),('missing floor',label)
            assert not np.any(self.a[y+1:y+3,z1:z2+1,x1:x2+1]),('blocked route',label)

def ring(v,r,y,s,gap=lambda x,z:False):
    a,c,b,d=r
    for x in range(a,b+1):
        for z in range(c,d+1):
            if (x in (a,b) or z in (c,d)) and not gap(x,z):v.put(x,y,z,s)

def rail(v,r,y,gap=lambda x,z:False):
    ring(v,r,y,'iron_bars',gap)

def lantern(v,x,y,z,hanging=False):
    v.put(x,y,z,f'lantern[hanging={str(hanging).lower()},waterlogged=false]')

def window(v,axis,fixed,a,b,y1,y2):
    # Stone reveals, pale sill/head, glass with individual vertical mullions.
    if axis=='z':
        v.box(a,y1,fixed,b,y2,fixed,M['glass'])
        v.box(a-1,y1-1,fixed,b+1,y1-1,fixed,M['trim']);v.box(a-1,y2+1,fixed,b+1,y2+1,fixed,slab('smooth_quartz'))
        for x in range(a+2,b,3):v.box(x,y1,fixed,x,y2,fixed,'iron_bars')
        for y in range(y1+4,y2,5):v.box(a,y,fixed,b,y,fixed,'iron_bars')
    else:
        v.box(fixed,y1,a,fixed,y2,b,M['glass'])
        v.box(fixed,y1-1,a-1,fixed,y1-1,b+1,M['trim']);v.box(fixed,y2+1,a-1,fixed,y2+1,b+1,slab('smooth_quartz'))
        for z in range(a+2,b,3):v.box(fixed,y1,z,fixed,y2,z,'iron_bars')
        for y in range(y1+4,y2,5):v.box(fixed,y,a,fixed,y,b,'iron_bars')

def pier(v,x,z,top,side):
    xa,xb=sorted((x,x+side))
    v.box(x-1,2,z-1,x+1,3,z+1,M['stone'])
    v.box(xa,4,z,xb,top,z+1,M['dark']);v.box(x,4,z,x,top,z+1,M['rib'])
    v.box(xa,top,z,xb,top,z+1,M['trim'])

def doors(v,x,z,floor=2):
    v.box(x,floor+1,z,x+1,floor+3,z,'air')
    for xx in [x,x+1]:
        for half in ['lower','upper']:
            v.put(xx,floor+1+(half=='upper'),z,f'dark_oak_door[facing=north,half={half},hinge={"left" if xx==x else "right"},open=false,powered=false]')
    v.box(x,floor+3,z,x+1,floor+3,z,M['glass'])
    for xx in [x-1,x+2]:v.box(xx,floor+1,z,xx,floor+3,z,M['trim'])
    v.box(x-1,floor+4,z-1,x+2,floor+4,z-1,slab('stone_brick'))

def stair_run(v,x1,x2,z0,lo,hi,label):
    for n in range(hi-lo+1):
        z=z0+n;y=lo+n
        v.box(x1,max(0,y-1),z,x2,y-1,z,M['stone']);v.box(x1,y,z,x2,y,z,stair('stone_brick'))
        for x in [x1-1,x2+1]:
            v.put(x,y,z,M['trim']);v.put(x,y+1,z,'iron_bars')
            if n%6==0:lantern(v,x,y+2,z)
        v.path((x1,z,x2,z),y,label+str(n))
    # Sparse real columns support the flights, leaving an open space beneath.
    for n in range(4,hi-lo+1,6):
        for x in [x1,x2]:v.box(x,0,z0+n,x,lo+n-3,z0+n,M['stone'])

def truss(v,x):
    # Rebuilt on an eight-block bay: retain thin parts instead of voxel resampling.
    top=lambda z:22+round((z-13)*8/62)
    side=1 if x<25 else -1
    xa,xb=sorted((x,x+side))
    for z in STATIONS:
        y=top(z)
        v.box(xa,14,z,xb,y,z+1,M['dark'])
        v.box(x,16,z,x,y-1,z+1,M['rib'])
        v.box(xa,14,z-1,xb,14,z+2,M['trim'])
        v.box(xa,y+1,z,xb,y+1,z+1,M['dark'])
        v.put(x,y+2,z,'deepslate_brick_wall[east=none,north=none,south=none,west=none,up=true,waterlogged=false]')
    nodes=[(5,16)]+[(z,top(z)) for z in STATIONS]
    for (a,ya),(b,yb) in zip(nodes,nodes[1:]):
        for z in range(a,b+1):
            y=round(ya+(yb-ya)*(z-a)/(b-a))
            v.box(xa,y,z,xb,y,z,M['dark'])
            if z<b and round(ya+(yb-ya)*(z+1-a)/(b-a))>y:
                v.box(xa,y+1,z,xb,y+1,z,stair('deepslate_brick','south'))
    v.box(xa,15,5,xb,15,75,M['dark'])
    for a,b in zip(STATIONS,STATIONS[1:]):
        ya,yb=top(a)-2,16
        for z in range(a+1,b):
            t=(z-a-1)/max(1,b-a-2)
            y=round(ya+(yb-ya)*t)
            prev=round(ya+(yb-ya)*max(0,(z-a-2)/max(1,b-a-2)))
            v.box(x,y,z,x,max(y,prev),z,M['dark'])
            v.put(x,y-1,z,stair('deepslate_brick','north','top'))


def build(v):
    v.box(0,0,0,W-1,1,D-1,M['stone'])
    for z in range(D):
        for x in range(W):
            h=(x*73856093 ^ z*19349663)&255
            v.put(x,2,z,'andesite' if h<30 else 'polished_andesite' if h<36 else 'stone')
    for a,b in [(0,2),(11,12),(37,39),(48,52)]:v.box(a,2,0,b,2,80,'smooth_stone')
    for x in [14,36]:
        v.box(x,2,0,x,2,72,'yellow_terracotta')
        v.box(x+1,2,0,x+1,2,72,'polished_andesite')
    for x in [20,30]:v.box(x,2,18,x,2,66,'deepslate_tiles')
    for x in [21,29]:v.box(x,2,18,x,2,66,'yellow_terracotta')

    # Wing depth and height follow the front pavilion's nine-block face.
    for left in [True,False]:
        outer,inner=(3,10) if left else (46,39)
        lo,hi=sorted((outer,inner))
        side=1 if left else -1
        decklo,deckhi=(1,11) if left else (38,48)
        v.box(lo,3,13,hi,12,75,M['wall'])
        v.box(lo+1,3,14,hi-1,12,74,'air')
        for a in STATIONS[:-1]:
            for face in [outer,inner]:
                window(v,'x',face,a+3,a+5,8,11)
                v.box(face,6,a+3,face,6,a+5,M['blue'])
            v.box(inner,3,a+3,inner,5,a+5,'air')
            lantern(v,inner+side,6,a+2,True)
        for z in [5]+STATIONS:
            pier(v,outer,z,12,side);pier(v,inner,z,12,-side)
            v.box(lo,12,z,hi,13,z+1,M['edge'])
        v.box(decklo,13,4,deckhi,13,77,M['trim'])
        v.box(decklo,14,4,deckhi,14,77,'smooth_stone')
        for edge in [decklo,deckhi]:v.box(edge,14,4,edge,14,77,slab('stone_brick','top'))
        rail(v,(decklo,4,deckhi,77),15,
             lambda x,z:left and x==deckhi and 30<=z<=33 or not left and x==deckhi and 14<=z<=17)
        for z in [5]+STATIONS:
            for x in [decklo,deckhi]:
                if left and x==deckhi and 30<=z<=33:continue
                if not left and x==deckhi and 14<=z<=17:continue
                v.put(x,15,z,'stone_brick_wall[east=none,north=none,south=none,west=none,up=true,waterlogged=false]')
                lantern(v,x,16,z)
        truss(v,outer)

    # Door height is always two blocks. Two entrance steps rise from Y=2 to Y=4.
    for a,b in [(2,10),(39,47)]:
        mid=(a+b)//2
        v.box(a,3,5,b,13,14,M['pale'])
        v.box(a+1,5,6,b-1,12,13,'air')
        v.box(a,4,5,b,4,14,'polished_andesite')
        v.box(a,3,5,b,3,5,M['stone'])
        for x in [a,b]:v.box(x,4,5,x,12,5,M['rib'])
        v.box(mid-1,8,5,mid+1,13,5,M['blue'])
        v.box(mid,8,5,mid,13,5,'cyan_terracotta')
        for x in [a+2,b-2]:window(v,'z',5,x,x,8,11)
        doors(v,mid-1,5,4)
        for x in [mid-2,mid+2]:lantern(v,x,6,4,True)
        for x in [a,b]:
            v.box(x-1,2,4,x+1,3,6,M['stone'])
            v.put(x,4,4,slab('stone_brick'))
        for n in range(2):v.box(mid-1,3+n,3+n,mid+1,3+n,3+n,stair('stone_brick'))
        v.box(mid-1,3,14,mid+1,7,14,'air')
        for n in range(3):v.box(mid-1,4-n,14+n,mid+1,4-n,14+n,stair('stone_brick','north'))
        v.box(a-1,13,4,b+1,13,14,M['trim'])
        v.box(a-1,14,4,b+1,14,14,'smooth_stone')
        v.box(a-1,14,3,b+1,14,3,slab('stone_brick','top'))
        rail(v,(a-1,3,b+1,14),15,lambda x,z:z==14)
        for x in [a-1,b+1]:lantern(v,x,16,3)

    # Exact three-block flights, redrawn with one-block rises and usable landings.
    v.box(48,12,10,48,17,13,'air')
    v.box(47,14,14,52,14,17,'smooth_stone')
    rail(v,(47,14,52,17),15,lambda x,z:x==47 or z==14 and 49<=x<=51)
    v.box(10,14,30,15,14,33,'smooth_stone')
    rail(v,(10,30,15,33),15,lambda x,z:x==10 or z==30 and 12<=x<=14)
    for z in [30,33]:v.box(15,2,z,15,13,z,M['dark'])
    for x1,x2,z0,label in STAIRS:stair_run(v,x1,x2,z0,FLOOR,GALLERY,label)
    v.box(11,15,30,11,17,32,'air')
    v.box(48,15,14,48,17,16,'air')
    # A three-wide clear opening at the top of the right flight.
    v.box(49,15,14,51,17,14,'air')

    # Transverse rear workshop with two tall glazed groups and a shallow mezzanine.
    v.box(3,2,73,46,24,80,M['wall'])
    v.box(4,3,75,45,23,79,'air')
    v.box(3,3,73,46,6,74,M['stone'])
    v.box(3,7,72,46,8,73,M['trim'])
    v.box(3,21,72,46,21,73,M['pale'])
    v.box(3,24,72,46,24,73,M['trim'])
    v.box(2,25,72,47,25,81,'smooth_stone')
    ring(v,(2,72,47,81),26,slab('stone_brick'))
    v.box(4,14,74,45,14,79,'smooth_stone')
    for x in [3,10,21,29,39,46]:
        v.box(x-1,2,72,x+1,3,74,M['stone'])
        v.box(x,4,72,x,24,74,M['dark'])
        v.box(x,4,71,x,24,71,M['rib'])
        v.box(x-1,25,71,x+1,25,74,slab('stone_brick'))
        lantern(v,x,26,72)
    for a,b in [(13,19),(31,37)]:
        window(v,'z',73,a,b,9,20)
        v.box(a,3,74,b,6,74,'air');window(v,'z',73,a,b,3,6)
    for a,b in [(5,7),(42,44)]:window(v,'z',73,a,b,9,19)
    v.box(23,6,73,27,22,73,M['blue'])
    v.box(25,8,72,25,19,72,'cyan_terracotta')
    window(v,'z',73,24,26,21,23)
    v.box(23,3,72,27,6,74,'air')
    v.box(23,7,72,27,7,72,M['trim'])
    for x in [5,8,14,17,19,32,35,37,42,44]:
        v.box(x,22,73,x,23,73,M['glass']);v.put(x,22,74,'sea_lantern')
    for a,b in [(5,8),(41,44)]:
        v.box(a,15,72,b,18,75,'air')
        v.box(a,14,72,b,14,75,'smooth_stone')
    for x in range(7,46,8):lantern(v,x,27,80)

    # Five slender paired trestles; their caps and rail thickness are not scaled away.
    for x in [22,28]:
        v.box(x,4,19,x,4,65,M['edge'])
        v.box(x,5,19,x,5,65,'waxed_weathered_cut_copper_slab[type=bottom,waterlogged=false]')
    for z in [20,31,42,53,64]:
        for x in [22,28]:
            v.box(x-1,3,z-1,x+1,3,z+1,M['trim'])
            v.box(x,4,z,x,6,z,M['dark'])
            v.put(x,5,z-1,M['blue_dark'])
            v.put(x,7,z,slab('deepslate_brick'))
            v.put(x-1,6,z,stair('deepslate_brick','west'))
            v.put(x+1,6,z,stair('deepslate_brick','east'))
        v.box(23,4,z,27,4,z,M['trim'])
        v.box(23,5,z,27,5,z,slab('polished_andesite'))

    # Resolve all iron-bar states after redrawing geometry at the calibrated scale.
    iron=v.ids.get('iron_bars')
    if iron:
        for y,z,x in np.argwhere(v.a==iron):
            props=[]
            for side,dx,dz in [('north',0,-1),('east',1,0),('south',0,1),('west',-1,0)]:
                props.append(f'{side}={str(v.get(x+dx,y,z+dz)!="air").lower()}')
            v.put(int(x),int(y),int(z),'iron_bars['+','.join(props)+',waterlogged=false]')
    v.path((16,2,19,70),2,'left ground lane');v.path((32,2,35,70),2,'right ground lane')
    v.path((6,16,8,75),14,'left gallery');v.path((41,18,44,75),14,'right gallery')
    v.path((6,76,44,78),14,'rear gallery link')
    v.path((12,31,14,32),14,'left landing');v.path((49,15,51,16),14,'right landing')
    v.check_routes()
    return v

def nstr(s):
    b=s.encode('utf-8');return struct.pack('>H',len(b))+b
def tag(t,name,body):return bytes([t])+nstr(name)+body
def itag(name,n):return tag(3,name,struct.pack('>i',n))
def stag(name,s):return tag(8,name,nstr(s))
def write_nbt(v,out):
    ys=np.flatnonzero(np.any(v.a,axis=(1,2)));height=int(ys[-1])+1
    pal=[]
    for s in v.names:
        st=state(s);b=stag('Name',st['Name'])
        if st.get('Properties'):b+=tag(10,'Properties',b''.join(stag(k,x) for k,x in st['Properties'].items())+b'\0')
        pal.append(b+b'\0')
    # Stream the block list, keeping large unrestricted templates out of a huge object tree.
    out.parent.mkdir(parents=True,exist_ok=True)
    with out.open('wb') as file,gzip.GzipFile(fileobj=file,mode='wb',mtime=0,compresslevel=6) as g:
        g.write(b'\x0a\0\0'+itag('DataVersion',3955)+tag(9,'size',b'\x03'+struct.pack('>iiii',3,W,height,D)))
        g.write(tag(9,'palette',b'\x0a'+struct.pack('>i',len(pal))+b''.join(pal)))
        g.write(bytes([9])+nstr('blocks')+b'\x0a'+struct.pack('>i',W*D*height))
        pos=bytes([9])+nstr('pos')+b'\x03'+struct.pack('>i',3)
        states=[itag('state',i)+b'\0' for i in range(len(pal))]
        for y in range(height):
            buf=bytearray()
            for z in range(D):
                for x in range(W):buf+=pos+struct.pack('>iii',x,y,z)+states[int(v.a[y,z,x])]
            g.write(buf)
        g.write(tag(9,'entities',b'\x0a'+struct.pack('>i',0))+b'\0')
    return [W,height,D]

def main():
    p=argparse.ArgumentParser();p.add_argument('jar',type=Path);p.add_argument('output',type=Path);p.add_argument('work',type=Path);p.add_argument('--overwrite',action='store_true');args=p.parse_args()
    out=args.output/(NAME+'.nbt')
    if out.exists() and not args.overwrite:raise SystemExit('Experiment already exists; explicit --overwrite required')
    v=build(Volume(args.jar));size=write_nbt(v,out);args.work.mkdir(parents=True,exist_ok=True)
    np.savez_compressed(args.work/'volume.npz',blocks=v.a[:size[1]],palette=json.dumps([state(s) for s in v.names]))
    report={'file':out.name,'size':size,'solid_blocks':int(np.count_nonzero(v.a)),'palette_states':len(v.names),'floorY':FLOOR,'galleryY':GALLERY,'structureId':'cargoverse:factory/sky_station/airship_yard/'+NAME,'stairs':[[x1,z0,x2,z0+GALLERY-FLOOR,FLOOR,GALLERY] for x1,x2,z0,_ in STAIRS],'paths':v.routes}
    (args.work/'report.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8');print(json.dumps(report,ensure_ascii=False))

if __name__=='__main__':main()
