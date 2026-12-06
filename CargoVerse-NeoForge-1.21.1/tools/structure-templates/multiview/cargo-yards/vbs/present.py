"""Read each completed VBS NBT once for an exterior and a two-level interface plan."""
import argparse,json,sys
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from presentation import render,FONT

def plan(a,pal,meta,out,unloading):
    h,d,w=a.shape;s=20;oy=138;panel=w*s+80
    im=Image.new('RGB',(panel*2+20,d*s+310),'#f2f3eb');dr=ImageDraw.Draw(im)
    f=ImageFont.truetype(FONT,18);title=ImageFont.truetype(FONT,27);sm=ImageFont.truetype(FONT,15)
    dr.text((25,18),'VBS '+('卸载场' if unloading else '装载场')+' · 首层与开放高台',font=title,fill='#526839')
    dr.text((25,62),'前方 / -Z ↑    一小格 = 一个方块；虚线区域为台下首层空间。',font=f,fill='#5b6650')
    for i,y in enumerate((1,6)):
        ox=52+i*panel
        dr.text((ox,99),'首层地坪 Y=1' if y==1 else '二层楼板 Y=6（高差五格）',font=f,fill='#526839')
        for z in range(d):
            for x in range(w):
                n=pal[int(a[y,z,x])]['Name'];above=pal[int(a[y+1,z,x])]['Name'];c='#aab0a7'
                if n.endswith(':air'):c='#e0e3da'
                elif 'oak' in n:c='#bf9e6d'
                elif 'white_concrete' in n:c='white'
                elif 'lime' in n:c='#90a74e'
                elif 'water' in n:c='#6d9fb6'
                elif 'dirt' in n:c='#8d7d55'
                elif 'sea_lantern' in n:c='#d6f4e9'
                if not above.endswith(':air'):
                    c='#82934e' if any(k in above for k in ('leaves','fern','allium','daisy')) else '#666d5d'
                dr.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s-1,oy+(z+1)*s-1),fill=c)
        for zone in meta['zones']:
            label=zone['label']
            upper=label.startswith('二层')
            if upper!=(y==6) and label!='五级直梯':continue
            x1,z1,x2,z2=zone['rect'];col='#ad7a42' if '设备' in label else '#776299' if '操作' in label else '#537d44'
            label=label.replace('后侧道路接口','道路口').replace('右侧绿植与水槽','绿植 / 水槽')
            r=ox+x1*s,oy+z1*s,ox+(x2+1)*s,oy+(z2+1)*s
            dr.rectangle(r,outline=col,width=3)
            dr.text((r[0]+3,r[1]+3),label,font=sm,fill=col,stroke_width=1,stroke_fill='white')
        if y==1:
            for x in range(1,31,2):
                dr.line((ox+x*s,oy+21*s,ox+(x+1)*s,oy+21*s),fill='#8b785c',width=3)
        for n in range(0,w,4):dr.text((ox+n*s,oy-20),str(n),font=sm,fill='#596650')
        for n in range(0,d,4):dr.text((ox-25,oy+n*s),str(n),font=sm,fill='#596650')
    lines=['16×16 作业面在首层；其上方 Y=2…21 保持空旷。二层设备从 Y=7 开始。',
           '右侧直梯：三格净宽、五级上行；梯顶转向进入设备与操作位。',
           ('卸载：空心方框；前侧浅水槽与作业面隔开。' if unloading else '装载：十字；右侧两处低种植床与空堆肥桶。')]
    for i,line in enumerate(lines):dr.text((25,oy+d*s+27+31*i),line,font=f,fill='#526839')
    im.save(out)

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);p.add_argument('work',type=Path);args=p.parse_args()
    for unloading in (False,True):
        name='unloading_yard_01' if unloading else 'loading_yard_01'
        target=args.assets/name;target.mkdir(parents=True,exist_ok=True)
        a,pal=render.load(args.world/(name+'.nbt'))
        render.view(a,pal,render.Textures(args.jar),target/'actual.png','VBS '+('卸载场' if unloading else '装载场')+' 01')
        meta=json.loads((args.work/(name+'.json')).read_text(encoding='utf-8'))
        plan(a,pal,meta,target/'plan.png',unloading)
    print('Saved VBS exterior and two-level plans; NBT files unchanged.')

if __name__=='__main__':main()
