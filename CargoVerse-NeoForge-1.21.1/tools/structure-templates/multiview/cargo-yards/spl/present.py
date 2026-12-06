"""Read each delivered NBT once for exterior and two-floor plan illustrations."""
import argparse,sys
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from presentation import render,FONT

def plan(a,pal,out,unloading):
    s=18;pw=662;oy=120
    im=Image.new('RGB',(pw*2,806),'#f1f2ef');dr=ImageDraw.Draw(im)
    title=ImageFont.truetype(FONT,26);f=ImageFont.truetype(FONT,19);sm=ImageFont.truetype(FONT,15)
    kind='卸载场' if unloading else '装载场'
    dr.text((24,16),'SPL '+kind+' · 首层作业面与二层操作廊',font=title,fill='#35434c')
    dr.text((24,56),'前方 / -Z ↑    一小格 = 一个方块；两层共用同一局部 X/Z 原点',font=f,fill='#5c666b')
    trans=lambda x:31-x if unloading else x
    def rect(x1,z1,x2,z2):return min(trans(x1),trans(x2)),z1,max(trans(x1),trans(x2)),z2
    for panel,y in enumerate((1,7)):
        ox=50+panel*pw
        dr.text((ox,89),'首层地坪 Y=1' if y==1 else '二层楼板 Y=7',font=f,fill='#35434c')
        for z in range(28):
            for x in range(32):
                name=pal[int(a[y,z,x])]['Name'];c='#b2b9bc'
                if name.endswith(':air'):c='#e4e7e6'
                if name.endswith(':andesite'):c='#868f94'
                if 'white_concrete' in name:c='white'
                if 'orange' in name:c='#da7928'
                if 'deepslate' in name:c='#536067'
                if 'sea_lantern' in name:c='#d2f3e5'
                if a[y+1,z,x]:c='#364750'
                dr.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s-1,oy+(z+1)*s-1),fill=c)
        zones=[(rect(3,4,18,19),'#bb691c','16×16 作业面'),(rect(27,10,30,15),'#a86c34','货箱'),
               (rect(27,18,30,23),'#a86c34','货箱')]
        if y==7:zones=[(rect(27,11,29,15),'#b76c25','设备'),(rect(23,11,25,15),'#836394','操作')]
        zones.append((rect(26,2,30,7),'#347e8c','外梯'))
        for (x1,z1,x2,z2),col,label in zones:
            r=ox+x1*s,oy+z1*s,ox+(x2+1)*s,oy+(z2+1)*s
            dr.rectangle(r,outline=col,width=3)
            dr.text((r[0]+3,r[1]+3),label,font=sm,fill=col,stroke_width=1,stroke_fill='white')
        for n in range(0,32,4):dr.text((ox+n*s,oy+28*s+5),str(n),font=sm,fill='#526570')
        for n in range(0,28,4):dr.text((ox-25,oy+n*s),str(n),font=sm,fill='#526570')
    lines=['首层：16×16 露天平台，作业空气 Y=2…21；二层设备不在作业检测体积内。',
           '二层：设备与操作位置从 Y=8 开始；六级外梯、三格通行净宽，层间相差六格。',
           ('中心为白色空心方框；卸载方向：货柜 → 贸易点。' if unloading else '中心为白色十字；装载方向：贸易点 → 货柜。'),
           '深色格为该层上方的构件；货箱为静态布景，实际设备与点位留待安装。']
    for i,line in enumerate(lines):dr.text((24,662+31*i),line,font=f,fill='#455e68')
    im.save(out)

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);args=p.parse_args()
    for unloading in (False,True):
        name='unloading_yard_01' if unloading else 'loading_yard_01'
        target=args.assets/name;target.mkdir(parents=True,exist_ok=True)
        a,pal=render.load(args.world/(name+'.nbt'))
        render.view(a,pal,render.Textures(args.jar),target/'actual.png','SPL '+('卸载场' if unloading else '装载场')+' 01')
        plan(a,pal,target/'plan.png',unloading)
    print('Saved SPL exteriors and two-floor plans; NBT files unchanged.')

if __name__=='__main__':main()
