"""Read each delivered HRI yard once for actual exterior and working-level plan."""
import argparse,json,sys
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from presentation import render,FONT

def plan(a,pal,meta,out,unloading):
    h,d,w=a.shape;s=23;ox=58;oy=116
    im=Image.new('RGB',(w*s+116,d*s+296),'#f2f1ed');dr=ImageDraw.Draw(im)
    f=ImageFont.truetype(FONT,18);title=ImageFont.truetype(FONT,25);sm=ImageFont.truetype(FONT,15)
    dr.text((25,18),'HRI '+('卸载场' if unloading else '装载场')+' · 地坪及观察高台',font=title,fill='#3c423b')
    dr.text((25,61),'前方 / -Z ↑   一格 = 一方块；作业面 Y=1，侧台 Y=3',font=f,fill='#65685b')
    for z in range(d):
        for x in range(w):
            y=3 if (x>=1 and z>=21) or (x>=23 and z>=12) else 1
            if 11<=x<=13 and z in (19,20):y=z-17
            if 8<=x<=13 and z in (26,27):y=29-z
            name=pal[int(a[y,z,x])]['Name'];c='#a7aaa2'
            if name.endswith(':andesite'):c='#858e89'
            if 'white_concrete' in name or 'quartz' in name:c='white'
            if 'blue_concrete' in name:c='#354c91'
            if 'yellow_concrete' in name:c='#d5b537'
            if 'black_concrete' in name:c='#323a38'
            if 'copper' in name:c='#6b9383'
            if 'chiseled_tuff' in name:c='#8d9388'
            if a[y+1,z,x]:c='#434e48'
            dr.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s-1,oy+(z+1)*s-1),fill=c)
    for zone in meta['zones']:
        x1,z1,x2,z2=zone['rect'];label=zone['label'];col='#5673a1'
        if label=='高台设备位':col='#a65e35'
        if label=='高台操作位':col='#82649b'
        if label=='后侧道路接口':label='道路接口'
        r=ox+x1*s,oy+z1*s,ox+(x2+1)*s,oy+(z2+1)*s
        dr.rectangle(r,outline=col,width=3)
        dr.text((r[0]+3,r[1]+3),label,font=sm,fill=col,stroke_width=1,stroke_fill='white')
    for n in range(0,w,4):dr.text((ox+n*s,oy-24),str(n),font=sm,fill='#5b655b')
    for n in range(0,d,4):dr.text((ox-29,oy+n*s),str(n),font=sm,fill='#5b655b')
    lines=['16×16 露天作业面：地坪 Y=1，作业空气 Y=2…21。',
           '外围观察台：楼板 Y=3，设备及操作空气从 Y=4 开始。',
           ('卸载标识为空心方框，货柜 → 贸易点。' if unloading else '装载标识为十字，贸易点 → 货柜。'),
           '深色格为平台上方构件；小仪器仅为外观构件，业务设备留待安装。']
    for i,line in enumerate(lines):dr.text((25,oy+d*s+27+30*i),line,font=f,fill='#4a6053')
    im.save(out)

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    for unloading in (False,True):
        name='unloading_yard_01' if unloading else 'loading_yard_01'
        target=args.assets/name;target.mkdir(parents=True,exist_ok=True)
        a,pal=render.load(args.world/(name+'.nbt'))
        render.view(a,pal,render.Textures(args.jar),target/'actual.png','HRI '+('卸载场' if unloading else '装载场')+' 01')
        meta=json.loads((args.work/(name+'.json')).read_text(encoding='utf-8'))
        plan(a,pal,meta,target/'plan.png',unloading)
    print('Saved HRI exteriors and platform plans; NBT files unchanged.')

if __name__=='__main__':main()
