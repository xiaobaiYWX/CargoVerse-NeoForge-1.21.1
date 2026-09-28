"""Read-only structure NBT inventory; output analysis outside the source directory."""
import argparse, gzip, json, re, struct
from collections import Counter
from pathlib import Path

class NBTReader:
    def __init__(self, data): self.data, self.pos = data, 0
    def take(self, n):
        if n < 0 or self.pos+n > len(self.data): raise ValueError('Truncated NBT')
        out=self.data[self.pos:self.pos+n]; self.pos+=n; return out
    def num(self, fmt): return struct.unpack('>'+fmt,self.take(struct.calcsize('>'+fmt)))[0]
    def string(self): return self.take(self.num('H')).decode('utf-8', errors='replace')
    def payload(self,t):
        if t in (1,2,3,4,5,6): return self.num({1:'b',2:'h',3:'i',4:'q',5:'f',6:'d'}[t])
        if t==7: return list(self.take(self.num('i')))
        if t==8: return self.string()
        if t==9:
            child,n=self.num('B'),self.num('i')
            if n<0 or n>len(self.data): raise ValueError('Invalid NBT list')
            return [self.payload(child) for _ in range(n)]
        if t==10:
            result={}
            while True:
                child=self.num('B')
                if child==0: return result
                key=self.string(); result[key]=self.payload(child)
        if t in (11,12):
            n=self.num('i'); fmt='i' if t==11 else 'q'
            return [self.num(fmt) for _ in range(n)]
        raise ValueError('Unknown NBT tag '+str(t))

def read_nbt(file):
    raw=Path(file).read_bytes(); data=gzip.decompress(raw) if raw[:2]==b'\x1f\x8b' else raw
    r=NBTReader(data); tag=r.num('B'); r.string(); root=r.payload(tag)
    if r.pos!=len(data): raise ValueError('Trailing data')
    return root

AIR={'minecraft:air','minecraft:cave_air','minecraft:void_air','minecraft:structure_void'}
def blocks(root):
    palette=root.get('palette') or root['palettes'][0]
    return [(tuple(b['pos']),palette[b['state']],b.get('nbt')) for b in root['blocks'] if palette[b['state']]['Name'] not in AIR]
def normalize(rows,turn=0):
    pairs=[]
    for (x,y,z),state,_ in rows:
        for _ in range(turn): x,z=-z,x
        pairs.append(((x,y,z),state['Name']))
    mins=[min(p[i] for p,_ in pairs) for i in range(3)]
    return {tuple(p[i]-mins[i] for i in range(3)):name for p,name in pairs}

def describe(file,root):
    rows=blocks(root); names=Counter(s['Name'] for _,s,_ in rows)
    nonvanilla={k:v for k,v in names.items() if not k.startswith('minecraft:')}
    vanilla={k:v for k,v in names.items() if k.startswith('minecraft:')}
    detail={suffix:sum(n for k,n in vanilla.items() if k.endswith(suffix)) for suffix in ('_stairs','_slab','_trapdoor','_fence','_fence_gate','_wall','_door','_pane')}
    layers=[]
    for y in sorted({p[1] for p,_,_ in rows}):
        layer=[(p,s) for p,s,_ in rows if p[1]==y]
        layers.append({'y':y,'count':len(layer),'x':[min(p[0] for p,s in layer),max(p[0] for p,s in layer)],'z':[min(p[2] for p,s in layer),max(p[2] for p,s in layer)],'top':Counter(s['Name'] for p,s in layer).most_common(5)})
    vanilla_rows=[r for r in rows if r[1]['Name'].startswith('minecraft:')]
    return {'file':file.name,'data_version':root.get('DataVersion'),'size':root['size'],'solid_blocks':len(rows),'vanilla_blocks':sum(vanilla.values()),'vanilla_types':len(vanilla),'mod_blocks':nonvanilla,'mod_share_pct':round(sum(nonvanilla.values())/len(rows)*100,2),'top_blocks':names.most_common(25),'vanilla_counts':vanilla,'detail_blocks':detail,'detail_share_pct':round(sum(detail.values())/sum(vanilla.values())*100,2),'block_entity_types':dict(Counter(n.get('id','unknown') for p,s,n in rows if n)),'entities':dict(Counter(e.get('nbt',{}).get('id','unknown') for e in root.get('entities',[]))),'layers':layers,'bounds':[[min(p[i] for p,s,n in rows),max(p[i] for p,s,n in rows)] for i in range(3)],'vanilla_bounds':[[min(p[i] for p,s,n in vanilla_rows),max(p[i] for p,s,n in vanilla_rows)] for i in range(3)]}

def main():
    p=argparse.ArgumentParser();p.add_argument('source',type=Path);p.add_argument('output',type=Path);args=p.parse_args()
    groups={};inventory=[];roots={}
    for f in sorted(args.source.glob('*.nbt')):
        root=read_nbt(f);roots[f.name]=root;item=describe(f,root);inventory.append(item)
        key=re.sub(r'_(north|south|east|west)$','',f.stem);groups.setdefault(key,[]).append(f.name)
    rotation=[]
    for key,files in groups.items():
        ref=next((f for f in files if f.endswith('_north.nbt')),files[0]);a=normalize(blocks(roots[ref]))
        for name in files:
            options=[]
            for turn in range(4):
                b=normalize(blocks(roots[name]),turn);union=set(a)|set(b);same=sum(a.get(k)==b.get(k) for k in union);options.append((same/len(union),turn,same,len(union)))
            best=max(options)
            mirrored_rows=[((-pos[0],pos[1],pos[2]),state,n) for pos,state,n in blocks(roots[name])]
            mirrors=[]
            for turn in range(4):
                b=normalize(mirrored_rows,turn);union=set(a)|set(b);same=sum(a.get(k)==b.get(k) for k in union);mirrors.append((same/len(union),turn,len(union)-same))
            mirror=max(mirrors)
            rotation.append({'family':key,'file':name,'reference':ref,'rotate_quarter_turns_to_reference':best[1],'position_and_name_agreement_pct':round(best[0]*100,3),'different_positions':best[3]-best[2],'mirror_x_then_rotate_best_pct':round(mirror[0]*100,3),'mirror_quarter_turns':mirror[1]})
    args.output.mkdir(parents=True,exist_ok=True)
    report={'source':str(args.source),'group_count':len(groups),'file_count':len(inventory),'groups':groups,'inventory':inventory,'rotation_comparison':rotation,'comparison_note':'Compares normalized occupied coordinates and block names after horizontal rotation; properties, block entity contents and entities are not compared.'}
    (args.output/'analysis.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    for item in inventory:
        if item['file'].endswith('_north.nbt'):
            print(json.dumps({k:item[k] for k in ('file','size','solid_blocks','vanilla_blocks','vanilla_types','mod_blocks','mod_share_pct','detail_blocks','detail_share_pct','entities','top_blocks')},ensure_ascii=False))
    print(json.dumps({'rotations':rotation},ensure_ascii=False))

if __name__=='__main__':main()
