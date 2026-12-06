"""Small vanilla structure authoring primitives; layouts belong to each design."""
import gzip, json, struct, zipfile
from pathlib import Path
import numpy as np

F=2
BAN={'iron_block','gold_block','diamond_block','netherite_block','emerald_block','beacon'}
M=dict(dark='deepslate_bricks',edge='polished_deepslate',rib='polished_basalt[axis=y]',
       white='smooth_quartz',panel='quartz_bricks',stone='stone_bricks',trim='polished_andesite',
       blue='cyan_concrete',glass='gray_stained_glass',yellow='yellow_terracotta')
def slab(s='stone_brick',half='bottom'):return f'{s}_slab[type={half},waterlogged=false]'
def stair(s='stone_brick',face='south',half='bottom'):return f'{s}_stairs[facing={face},half={half},shape=straight,waterlogged=false]'
def wall(s='stone_brick',*,east='none',north='none',south='none',west='none',up=True,waterlogged=False):
    """Explicit wall geometry for designed joins; does not infer neighbor connections.

    Keep the no-argument isolated post compatible with older designs. For a run,
    corner or high connection, supply the intended arms after layout/rotation.
    Example: wall('polished_deepslate',north='low',south='low',up=False).
    """
    arms=dict(east=east,north=north,south=south,west=west)
    if any(v not in {'none','low','tall'} for v in arms.values()):
        raise ValueError('Wall connections must be none, low or tall')
    if not isinstance(up,bool) or not isinstance(waterlogged,bool):
        raise TypeError('Wall up and waterlogged must be booleans')
    props=','.join(f'{k}={v}' for k,v in arms.items())
    return f'{s}_wall[{props},up={str(up).lower()},waterlogged={str(waterlogged).lower()}]'
def state(s):
    n,_,p=s.partition('[')
    return {'Name':'minecraft:'+n,**({'Properties':dict(x.split('=') for x in p.rstrip(']').split(','))} if p else {})}

class V:
    def __init__(self,w,d,jar,name,title):
        assert w>=1 and d>=1
        self.a=np.zeros((32,d,w),np.uint16);self.w=w;self.d=d
        self.names=['air'];self.ids={'air':0};self.routes=[];self.zones=[];self.reserves=[]
        self.name=name;self.title=title;self.levels=[F];self.entry=None
        with zipfile.ZipFile(jar) as z:self.known={Path(n).stem for n in z.namelist() if n.startswith('assets/minecraft/blockstates/')}
    def sid(self,s):
        if s not in self.ids:
            name=s.split('[')[0]
            assert name in self.known and name not in BAN,s
            self.ids[s]=len(self.names);self.names.append(s)
        return self.ids[s]
    def box(self,x1,y1,z1,x2,y2,z2,s):
        if x2<x1 or y2<y1 or z2<z1:return
        assert 0<=x1<=x2<self.w and 0<=y1<=y2<32 and 0<=z1<=z2<self.d,(self.name,x1,y1,z1,x2,y2,z2)
        self.a[y1:y2+1,z1:z2+1,x1:x2+1]=self.sid(s)
    def put(self,x,y,z,s):self.box(x,y,z,x,y,z,s)
    def get(self,x,y,z):
        return self.names[int(self.a[y,z,x])] if 0<=x<self.w and 0<=y<32 and 0<=z<self.d else 'air'
    def path(self,r,y=F,label='route'):self.routes.append((r,y,label))
    def zone(self,label,r):self.zones.append({'label':label,'rect':r})
    def reserve(self,label,r):self.reserves.append({'label':label,'box':r})
    def finish(self):
        for y,z,x in np.argwhere(self.a==self.ids.get('iron_bars',65535)):
            props=[]
            for side,dx,dz in [('north',0,-1),('east',1,0),('south',0,1),('west',-1,0)]:
                props.append(f'{side}={str(self.get(x+dx,y,z+dz)!="air").lower()}')
            self.put(int(x),int(y),int(z),'iron_bars['+','.join(props)+',waterlogged=false]')
        for (x1,z1,x2,z2),y,label in self.routes:
            assert np.all(self.a[y,z1:z2+1,x1:x2+1]!=0),(self.name,'floor',label)
            assert not np.any(self.a[y+1:y+3,z1:z2+1,x1:x2+1]),(self.name,'headroom',label)
        self.h=int(np.flatnonzero(np.any(self.a,axis=(1,2)))[-1])+1
        assert self.h<=self.a.shape[0]
        return self
    def save(self,out):
        out=Path(out)/(self.name+'.nbt');pal=[]
        for s in self.names:
            st=state(s);b=tag(8,'Name',nstr(st['Name']))
            if st.get('Properties'):b+=tag(10,'Properties',b''.join(tag(8,k,nstr(x)) for k,x in st['Properties'].items())+b'\0')
            pal.append(b+b'\0')
        out.parent.mkdir(parents=True,exist_ok=True)
        with out.open('wb') as f,gzip.GzipFile(fileobj=f,mode='wb',mtime=0) as g:
            g.write(b'\x0a\0\0'+tag(3,'DataVersion',struct.pack('>i',3955)))
            g.write(tag(9,'size',b'\x03'+struct.pack('>iiii',3,self.w,self.h,self.d)))
            g.write(tag(9,'palette',b'\x0a'+struct.pack('>i',len(pal))+b''.join(pal)))
            g.write(b'\x09'+nstr('blocks')+b'\x0a'+struct.pack('>i',self.w*self.h*self.d))
            pos=b'\x09'+nstr('pos')+b'\x03'+struct.pack('>i',3)
            states=[tag(3,'state',struct.pack('>i',i))+b'\0' for i in range(len(pal))]
            for y in range(self.h):
                buf=bytearray()
                for z in range(self.d):
                    for x in range(self.w):buf+=pos+struct.pack('>iii',x,y,z)+states[int(self.a[y,z,x])]
                g.write(buf)
            g.write(tag(9,'entities',b'\x0a\0\0\0\0')+b'\0')
        return {'file':out.name,'name':self.title,'size':[self.w,self.h,self.d],
                'solid_blocks':int(np.count_nonzero(self.a)),'levels':self.levels,'entry':self.entry,
                'zones':self.zones,'reserves':self.reserves,'routes':self.routes,
                'materials':sorted({s.split('[')[0] for s in self.names if s!='air'})}

def nstr(s):
    b=s.encode('utf-8');return struct.pack('>H',len(b))+b
def tag(t,name,b):return bytes([t])+nstr(name)+b
def ring(v,r,y,s,gap=lambda x,z:False):
    a,c,b,d=r
    for x in range(a,b+1):
        for z in range(c,d+1):
            if (x in (a,b) or z in (c,d)) and not gap(x,z):v.put(x,y,z,s)
def lamp(v,x,y,z,hanging=False):v.put(x,y,z,f'lantern[hanging={str(hanging).lower()},waterlogged=false]')
def rail(v,r,y,gap=lambda x,z:False):ring(v,r,y,'iron_bars',gap)
def base(v):
    v.box(0,3,0,v.w-1,3,v.d-1,M['stone'])
    for x in range(v.w):
        for z in range(v.d):
            n=(x*73856093 ^ z*19349663)&255
            v.put(x,F,z,'andesite' if n<22 else 'stone')
    ring(v,(0,0,v.w-1,v.d-1),F,'smooth_stone')
    for x in sorted(set([1,v.w-2]+list(range(3,v.w-2,7)))):
        v.box(x,2,1,x,2,v.d-2,M['edge'])
        for z in [1,v.d-2]:v.box(max(0,x-1),0,z-1,min(v.w-1,x+1),2,min(v.d-1,z+1),M['stone'])
    for z in [1,v.d-2]:v.box(1,2,z,v.w-2,2,z,M['edge'])
def shell(v,r,bottom,top,mat=None):
    a,c,b,d=r
    v.box(a,bottom,c,b,top,d,mat or M['panel'])
    v.box(a+1,bottom,c+1,b-1,top,d-1,'air')
def column(v,x,z,y1,y2,mat=None):
    v.box(x,y1,z,x,y2,z,mat or M['rib'])
    v.put(x,y1,z,M['trim']);v.put(x,y2,z,M['trim'])
def window(v,axis,k,a,b,y1,y2):
    if axis=='z':
        v.box(a,y1,k,b,y2,k,M['glass']);v.box(a,y1-1,k,b,y1-1,k,M['trim'])
        v.box(a-1,y2+1,k,b+1,y2+1,k,slab('smooth_quartz'))
    else:
        v.box(k,y1,a,k,y2,b,M['glass']);v.box(k,y1-1,a,k,y1-1,b,M['trim'])
        v.box(k,y2+1,a-1,k,y2+1,b+1,slab('smooth_quartz'))
def door(v,axis,k,a,floor=F,width=2):
    if axis=='z':v.box(a,floor+1,k,a+width-1,floor+3,k,'air')
    else:v.box(k,floor+1,a,k,floor+3,a+width-1,'air')
    face='north' if axis=='z' else 'west'
    for n in range(width):
        x,z=(a+n,k) if axis=='z' else (k,a+n)
        for j,half in enumerate(['lower','upper']):v.put(x,floor+1+j,z,f'dark_oak_door[facing={face},half={half},hinge={"left" if n==0 else "right"},open=false,powered=false]')
        v.put(x,floor+3,z,M['glass'])
def flight(v,x1,x2,z0,lo,hi,label):
    for n in range(hi-lo+1):
        y,z=lo+n,z0+n
        v.box(x1,max(0,y-1),z,x2,y-1,z,M['stone'])
        v.box(x1,y,z,x2,y,z,stair())
        for x in [x1-1,x2+1]:
            v.put(x,y,z,M['trim']);v.put(x,y+1,z,'iron_bars')
        v.path((x1,z,x2,z),y,label+str(n))
    for n in range(3,hi-lo+1,5):
        for x in [x1,x2]:v.box(x,F,z0+n,x,lo+n-2,z0+n,M['edge'])
def hazard(v,r,y=F):
    a,c,b,d=r
    for x in range(a,b+1):
        for z in range(c,d+1):
            if x in (a,b) or z in (c,d):v.put(x,y,z,M['yellow'] if (x+z)%4<2 else M['edge'])
