"""One read of the delivered structure for public presentation, without modifying it."""
import argparse
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
from render import render

FONT='C:/Windows/Fonts/msyh.ttc'

def ground_plan(a,pal,out):
    h,d,w=a.shape;s=18;ox=70;oy=120
    im=Image.new('RGB',(w*s+140,d*s+280),'#f4f3ec');dr=ImageDraw.Draw(im)
    title=ImageFont.truetype(FONT,27);font=ImageFont.truetype(FONT,19);small=ImageFont.truetype(FONT,16)
    dr.text((25,20),'云泽水产与育种站 · 水池、干道与后部接合',font=title,fill='#314953')
    dr.text((25,65),'-Z / 前方 ↑  |  池沿与场地 Y=6 · 主体 Y=7 · H 甲板 Y=8  |  一小格 = 一方块',font=font,fill='#546c68')
    for z in range(d):
        for x in range(w):
            y=6
            if 40<=x<=74 and 3<=z<=36:y=8
            if 4<=x<=29 and 41<=z<=70 or 31<=x<=43 and 44<=z<=67 or 44<=x<=72 and 44<=z<=67:y=7
            sid=int(a[y,z,x]);above=int(a[y+1,z,x]);name=pal[sid]['Name'];c='#f4f3ec'
            if sid:c='#ccd3d1'
            if name=='minecraft:spruce_planks':c='#c4a373'
            if name=='minecraft:gray_concrete':c='#78858a'
            if name in ('minecraft:white_concrete','minecraft:smooth_quartz'):c='#ffffff'
            if name=='minecraft:lime_concrete':c='#98bc45'
            if above:
                na=pal[above]['Name']
                c='#83bdcc' if 'glass' in na else '#374d56'
                if 'door' in na:c='#a88653'
                if 'iron_bars' in na:c='#879997'
            # Water is below the rim, with deep and shallow pools deliberately distinguished.
            if pal[int(a[5,z,x])]['Name']=='minecraft:water':c='#318aa8' if x<18 else '#83c9cf'
            dr.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s-1,oy+(z+1)*s-1),fill=c)
    zones=[('01 育种温室',(4,41,29,70),'#538e91'),('02 营业翼',(31,44,43,67),'#79982e'),('03 整理 / 冷藏',(45,44,72,67),'#937743'),('04 深浅池组',(2,5,35,35),'#2e819e'),('05 共用 H 平台',(40,3,74,36),'#586f80')]
    for name,(x1,z1,x2,z2),color in zones:
        r=(ox+x1*s,oy+z1*s,ox+(x2+1)*s,oy+(z2+1)*s)
        dr.rectangle(r,outline=color,width=3);dr.text((r[0]+4,r[1]+3),name,font=small,fill=color,stroke_width=2,stroke_fill='white')
    for x in (30,44):
        dr.ellipse((ox+x*s-5,oy+55*s-5,ox+(x+1)*s+5,oy+56*s+5),outline='#ce6954',width=4)
    for x,z,t in ((8,11,'深 4'),(8,28,'深 4'),(26,11,'浅 1'),(26,28,'浅 1')):
        dr.text((ox+x*s,oy+z*s),t,font=small,fill='white',stroke_width=1,stroke_fill='#438694')
    for n in range(0,max(w,d),5):
        if n<w:dr.text((ox+n*s,oy-25),str(n),font=small,fill='#596d6a')
        if n<d:dr.text((ox-31,oy+n*s),str(n),font=small,fill='#596d6a')
    yy=oy+d*s+20
    dr.text((25,yy),'红圈：后部三个体块的直接接合通口；前部池组与平台通过开放步道连接。',font=font,fill='#41585d')
    dr.text((25,yy+34),'浅蓝为玻璃隔断；四个育种区保留空置，池组自带水体。H 平台已包含在整站中。',font=font,fill='#596d6a')
    im.save(out)

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);args=p.parse_args()
    args.assets.mkdir(parents=True,exist_ok=True)
    a,pal=render.load(args.world/'station.nbt')
    render.view(a,pal,render.Textures(args.jar),args.assets/'station_front.png','VBS 云泽水产与育种站')
    ground_plan(a,pal,args.assets/'station_plan.png')
    print('Saved final exterior and ground plan. No NBT repair or mutation.')

if __name__=='__main__':main()
