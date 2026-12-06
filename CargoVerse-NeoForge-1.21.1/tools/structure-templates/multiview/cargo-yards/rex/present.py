"""Read each exported REX yard once for the documentation exterior and plan."""
import argparse,json,sys
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from presentation import render,FONT

def plan(a,pal,meta,out,unloading):
    h,d,w=a.shape;s=24;ox=58;oy=115
    im=Image.new('RGB',(w*s+116,d*s+278),'#f1f2ef');dr=ImageDraw.Draw(im)
    f=ImageFont.truetype(FONT,19);title=ImageFont.truetype(FONT,25);sm=ImageFont.truetype(FONT,15)
    dr.text((25,18),'REX '+('卸载场' if unloading else '装载场')+' · 地坪与接口',font=title,fill='#695642')
    dr.text((25,61),'前方 / -Z ↑    地坪 Y=1；一小格 = 一个方块',font=f,fill='#655956')
    for z in range(d):
        for x in range(w):
            name=pal[int(a[1,z,x])]['Name'];c='#b0b8b8'
            if name.endswith(':andesite'):c='#858f8c'
            if 'white_concrete' in name:c='white'
            if 'copper' in name:c='#75948a' if ('oxidized' in name or 'weathered' in name) else '#b87a52'
            if 'planks' in name:c='#9f8052'
            if 'cracked' in name:c='#828782'
            if 'redstone_lamp' in name:c='#eebf68'
            if a[2,z,x]:c='#454343'
            dr.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s-1,oy+(z+1)*s-1),fill=c)
    for zone in meta['zones']:
        x1,z1,x2,z2=zone['rect'];label=zone['label'];col='#8c7455'
        if label=='设备位':col='#ad7742'
        if label=='操作位':col='#786197'
        if label=='后侧道路接口':label='道路接口'
        r=ox+x1*s,oy+z1*s,ox+(x2+1)*s,oy+(z2+1)*s
        dr.rectangle(r,outline=col,width=3)
        dr.text((r[0]+3,r[1]+3),label,font=sm,fill=col,stroke_width=1,stroke_fill='white')
    for n in range(0,w,4):dr.text((ox+n*s,oy-24),str(n),font=sm,fill='#66514c')
    for n in range(0,d,4):dr.text((ox-29,oy+n*s),str(n),font=sm,fill='#66514c')
    lines=['16×16 露天作业面；作业空气从 Y=2 到 Y=21，共 20 格。',
           ('卸载：空心方框标识，货柜 → 贸易点。' if unloading else '装载：十字标识，贸易点 → 货柜。'),
           '后部设备位与操作位均留空；深色格为首层构件。']
    for i,line in enumerate(lines):dr.text((25,oy+d*s+26+32*i),line,font=f,fill='#694d46')
    im.save(out)

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    for unloading in (False,True):
        name='unloading_yard_01' if unloading else 'loading_yard_01'
        target=args.assets/name;target.mkdir(parents=True,exist_ok=True)
        a,pal=render.load(args.world/(name+'.nbt'))
        render.view(a,pal,render.Textures(args.jar),target/'actual.png','REX '+('卸载场' if unloading else '装载场')+' 01')
        meta=json.loads((args.work/(name+'.json')).read_text(encoding='utf-8'))
        plan(a,pal,meta,target/'plan.png',unloading)
    print('Saved REX exterior and interface plans; NBT files unchanged.')

if __name__=='__main__':main()
