"""Read each delivered yard once to create its exterior and a labelled interface plan."""
import argparse,sys
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from presentation import render,FONT

def plan(a,pal,out,unloading):
    s=26;ox=60;oy=100
    im=Image.new('RGB',(850,880),'#f1f2ef');dr=ImageDraw.Draw(im)
    f=ImageFont.truetype(FONT,19);title=ImageFont.truetype(FONT,25);sm=ImageFont.truetype(FONT,16)
    label='卸载场' if unloading else '装载场'
    dr.text((25,20),'AUI '+label+' · 地坪与接口',font=title,fill='#263c48')
    dr.text((25,61),'前方 / -Z ↑    地坪 Y=1；一小格 = 一个方块',font=f,fill='#536570')
    for z in range(24):
        for x in range(28):
            name=pal[int(a[1,z,x])]['Name'];c='#b6bec2'
            if name.endswith('andesite'):c='#879299'
            if 'white_concrete' in name:c='white'
            if 'cyan_concrete' in name:c='#299aab'
            if 'sea_lantern' in name:c='#c4f4ee'
            if a[2,z,x]:c='#344955'
            dr.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s-1,oy+(z+1)*s-1),fill=c)
    zones=([((8,2,23,17),'#147a95','16×16'),((1,8,3,12),'#c28642','设备'),((5,8,7,12),'#9f6fa3','操作')]
           if unloading else [((4,2,19,17),'#147a95','16×16'),((24,8,26,12),'#c28642','设备'),((20,8,22,12),'#9f6fa3','操作')])
    for (x1,z1,x2,z2),c,t in zones:
        r=(ox+x1*s,oy+z1*s,ox+(x2+1)*s,oy+(z2+1)*s)
        dr.rectangle(r,outline=c,width=3);dr.text((r[0]+4,r[1]+4),t,font=f,fill=c,stroke_width=1,stroke_fill='white')
    for n in range(0,28,4):dr.text((ox+n*s,oy-25),str(n),font=sm,fill='#526670')
    for n in range(0,24,4):dr.text((ox-30,oy+n*s),str(n),font=sm,fill='#526670')
    lines=['作业空腔：平台上方 Y=2…21，共 20 格，地板不计入。',
           ('卸载：空心方框标识；货柜 → 贸易点。' if unloading else '装载：十字标识；贸易点 → 货柜。'),
           '设备、控制器和实际绑定留待安装；深色格为首层构件。']
    for i,line in enumerate(lines):dr.text((25,755+32*i),line,font=f,fill='#455d6a')
    im.save(out)

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);args=p.parse_args()
    for unloading in (False,True):
        name='unloading_yard_01' if unloading else 'loading_yard_01'
        target=args.assets/name;target.mkdir(parents=True,exist_ok=True)
        a,pal=render.load(args.world/(name+'.nbt'))
        render.view(a,pal,render.Textures(args.jar),target/'actual.png','AUI '+('卸载场' if unloading else '装载场')+' 01')
        plan(a,pal,target/'plan.png',unloading)
    print('Saved both exterior views and interface plans; NBT files unchanged.')

if __name__=='__main__':main()
