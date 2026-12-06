"""Display the delivered workyard once, without NBT mutations."""
import argparse, importlib.util
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

HERE=Path(__file__).resolve().parent
spec=importlib.util.spec_from_file_location('station_renderer',HERE.parent/'remnant-exchange/render_v2.py')
render=importlib.util.module_from_spec(spec);spec.loader.exec_module(render)
FONT='C:/Windows/Fonts/msyh.ttc'

def plan(a,pal,out,manufacturer='bds'):
    s=26;ox=68;oy=105;w=d=31
    im=Image.new('RGB',(w*s+136,d*s+275),'#f1f2ef');dr=ImageDraw.Draw(im)
    title=ImageFont.truetype(FONT,27);f=ImageFont.truetype(FONT,19);sm=ImageFont.truetype(FONT,16)
    dr.text((25,20),manufacturer.upper()+' 货柜生产附属结构 01 · 地坪与接口',font=title,fill='#293d48')
    dr.text((25,62),'前方 / -Z ↑   地坪 Y=1   一小格 = 一方块',font=f,fill='#526573')
    for z in range(d):
        for x in range(w):
            sid=int(a[1,z,x]);above=int(a[2,z,x]);name=pal[sid]['Name'];c='#c9ced1'
            if 'yellow' in name:c='#d0b04a'
            if name=='minecraft:black_concrete':c='#414248'
            if name=='minecraft:white_concrete':c='#ffffff'
            if name=='minecraft:cyan_concrete':c='#3195a4'
            if name=='minecraft:red_terracotta':c='#a44e3b'
            if above:c='#485962'
            dr.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s-1,oy+(z+1)*s-1),fill=c)
    operator={'aui':(14,26,21,28),'bds':(11,26,17,28),'hec':(13,26,21,28)}[manufacturer]
    for r,col in [((4,1,27,24),'#b58828'),((4,25,8,30),'#359797'),(operator,'#9c6749')]:
        x1,z1,x2,z2=r
        dr.rectangle((ox+x1*s,oy+z1*s,ox+(x2+1)*s,oy+(z2+1)*s),outline=col,width=4)
    dr.text((ox+8*s,oy+10*s),'24 × 24 露天生产面',font=title,fill='#52606a')
    dr.text((ox+8*s,oy+12*s),'Y=2…21：20 格净空',font=f,fill='#61727a')
    for n in range(0,31,5):
        dr.text((ox+n*s,oy-24),str(n),font=sm,fill='#566874');dr.text((ox-28,oy+n*s),str(n),font=sm,fill='#566874')
    yy=oy+d*s+20
    dr.text((25,yy),'青框：5×6 制造台设备位  ·  棕框：棚下操作位',font=f,fill='#456773')
    dr.text((25,yy+32),'前方接口：X=13…18，Z=0；左侧入口：X=0，Z=13…16',font=sm,fill='#566874')
    dr.text((25,yy+60),'边界、转角标线均与地面齐平；棚顶不进入生产面上空。',font=sm,fill='#566874')
    im.save(out)

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path)
    p.add_argument('--manufacturer',choices=['aui','bds','hec'],default='bds');args=p.parse_args()
    a,pal=render.load(args.world/'open_yard_01.nbt')
    render.view(a,pal,render.Textures(args.jar),args.assets/'actual.png',args.manufacturer.upper()+' 货柜生产附属结构 01')
    plan(a,pal,args.assets/'plan.png',args.manufacturer)
    print('Saved final presentation and layout; NBT unchanged.')

if __name__=='__main__':main()
