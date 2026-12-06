"""One presentation read of the delivered master-led station; no repair operations."""
import argparse, json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
from render import render

FONT='C:/Windows/Fonts/msyh.ttc'
def floor(x,z):
    if 25<=x<=32 and 0<=z<=3:return 4+z
    if any(a<=x<=b and c<=z<=d for a,c,b,d in ((17,34,40,62),(41,40,70,61),(3,44,15,56),(15,48,18,52))):return 8
    return 7

def plan(a,pal,out):
    h,d,w=a.shape;s=18;ox=85;oy=135
    im=Image.new('RGB',(w*s+170,d*s+305),'#f2f1e9');dr=ImageDraw.Draw(im)
    title=ImageFont.truetype(FONT,27);font=ImageFont.truetype(FONT,20);small=ImageFont.truetype(FONT,17)
    dr.text((30,22),'远界异常交换站 · 紧密主体与开放前场',font=title,fill='#293d44')
    dr.text((30,69),'北 / -Z ↑  |  广场与 H 甲板 Y=7；营业主体 Y=8  |  一小格 = 一方块',font=font,fill='#53686a')
    for z in range(d):
        for x in range(w):
            y=floor(x,z);sid=int(a[y,z,x]);above=int(a[y+1,z,x]);c='#f2f1e9'
            if sid:c='#cbd1cf'
            if sid and 'spruce' in pal[sid]['Name']:c='#c3aa80'
            if sid and pal[sid]['Name']=='minecraft:gray_concrete':c='#758084'
            if sid and pal[sid]['Name']=='minecraft:white_concrete':c='white'
            if above:c='#3e5154'
            if above and 'door' in pal[above]['Name']:c='#ae8157'
            dr.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s-1,oy+(z+1)*s-1),fill=c)
    zones=[('01 营业厅',(17,34,40,62),'#8c653f'),('02 保管翼',(41,40,70,62),'#617da6'),('03 观测塔',(2,43,16,57),'#627b57'),('04 开放接收棚',(2,8,26,26),'#ad7962'),('05 共用 H 平台',(35,1,71,33),'#4b9292')]
    for name,(x1,z1,x2,z2),color in zones:
        r=(ox+x1*s,oy+z1*s,ox+(x2+1)*s,oy+(z2+1)*s)
        dr.rectangle(r,outline=color,width=3)
        dr.text((r[0]+5,r[1]+5),name,font=small,fill=color,stroke_width=2,stroke_fill='white')
    for x,z in ((16,50),(40,50)):
        dr.ellipse((ox+x*s-7,oy+z*s-7,ox+(x+1)*s+7,oy+(z+1)*s+7),outline='#c2503f',width=4)
    for n in range(0,max(w,d),5):
        if n<w:dr.text((ox+n*s,oy-28),str(n),font=small,fill='#596a69')
        if n<d:dr.text((ox-34,oy+n*s),str(n),font=small,fill='#596a69')
    yy=oy+d*s+20
    dr.text((30,yy),'红圈：紧密相接的内部通路   主厅—低翼／主厅—短接合段—塔楼',font=font,fill='#445858')
    dr.text((30,yy+38),'前场通过开放铺地联系接收棚、营业主体及平台；未添加分离建筑之间的有顶连廊。',font=small,fill='#59696a')
    im.save(out)

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);args=p.parse_args()
    a,pal=render.load(args.world/'station.nbt')
    render.view(a,pal,render.Textures(args.jar),args.assets/'station_front.png','REX 远界异常交换站 · 总图驱动')
    plan(a,pal,args.assets/'station_plan.png')
    print('Presentation exterior and floor plan saved; no NBT modifications.')

if __name__=='__main__':main()
