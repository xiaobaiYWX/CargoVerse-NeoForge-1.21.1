"""One final NBT read for an actual view and a plan documenting both floor heights."""
import argparse,sys
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from presentation import render,FONT

def plan(a,pal,out):
    s=26;ox=68;oy=110
    im=Image.new('RGB',(942,1140),'#f0f2f3');d=ImageDraw.Draw(im)
    title=ImageFont.truetype(FONT,26);f=ImageFont.truetype(FONT,19);sm=ImageFont.truetype(FONT,16)
    d.text((24,20),'HRI 下沉观察制造场 01 · 双标高平面',font=title,fill='#293d48')
    d.text((24,65),'前方 / -Z ↑   生产地坪 Y=1   高台地坪 Y=3   一格 = 一方块',font=f,fill='#526573')
    for z in range(31):
        for x in range(31):
            high=x<=3 or x>=28 or z>=25 or (z==0 and not 13<=x<=18)
            y=3 if high else 1
            if (10<=x<=12 and z==25) or (x==0 and 13<=z<=16):y=2
            name=pal[int(a[y,z,x])]['Name'];above=pal[int(a[y+1,z,x])]['Name']
            c='#b7cadc' if high else '#d6d7d8'
            if 'stairs' in name:c='#b99b66'
            elif 'white_concrete' in name:c='white'
            elif 'blue_concrete' in name:c='#365ea8'
            if above!='minecraft:air':c='#78a8bb' if 'glass' in above else '#485962'
            d.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s-1,oy+(z+1)*s-1),fill=c)
    for box,c in [((4,1,27,24),'#b58828'),((4,25,8,30),'#359797'),((16,27,23,29),'#98634b')]:
        x1,z1,x2,z2=box;d.rectangle((ox+x1*s,oy+z1*s,ox+(x2+1)*s,oy+(z2+1)*s),outline=c,width=4)
    d.text((ox+8*s,oy+10*s),'24 × 24 平整露天生产面',font=title,fill='#53606b')
    d.text((ox+8*s,oy+12*s),'净空 Y=2…21，与高台相差两格',font=f,fill='#56697b')
    for n in range(0,31,5):
        d.text((ox+n*s,oy-25),str(n),font=sm,fill='#566874');d.text((ox-28,oy+n*s),str(n),font=sm,fill='#566874')
    for i,t in enumerate(['浅蓝底：Y=3 高台；灰底：Y=1 生产面；土黄：连接楼梯。',
      '青框：5×6 设备位（空气 Y=4…7）；棕框：8×3 观察操作位。',
      '正面六格接口保持 Y=1；后部三格楼梯位于 X=10…12、Z=25…26。',
      '左侧四格入口先经两级石阶进入高台；高台边缘为连续玻璃护栏。']):
        d.text((25,940+i*35),t,font=f,fill='#526573')
    im.save(out)

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);args=p.parse_args()
    a,pal=render.load(args.world/'open_yard_01.nbt')
    render.view(a,pal,render.Textures(args.jar),args.assets/'actual.png','HRI 下沉观察制造场 01')
    plan(a,pal,args.assets/'plan.png')
    print('Saved actual view and two-level plan; no NBT edits or repeat validation.')

if __name__=='__main__':main()
