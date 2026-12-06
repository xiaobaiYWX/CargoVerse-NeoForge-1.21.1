"""Read the delivered NBT once for an actual render and a textured floor/interface plan."""
import argparse,sys
from pathlib import Path
from PIL import Image,ImageDraw,ImageFont
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from presentation import render,FONT

def plan(a,pal,models,out):
    s=26;ox=68;oy=110;w=d=31
    im=Image.new('RGB',(950,1120),'#f1f2ef');dr=ImageDraw.Draw(im)
    title=ImageFont.truetype(FONT,27);f=ImageFont.truetype(FONT,18);sm=ImageFont.truetype(FONT,16)
    dr.text((25,20),'REX 露天修补制造场 · 地面与接口',font=title,fill='#293d48')
    dr.text((25,66),'前方 / -Z ↑   地坪 Y=1   一小格 = 一方块；纹理来自最终模板',font=f,fill='#526573')
    for z in range(d):
        for x in range(w):
            block=pal[int(a[1,z,x])]
            polys,_=models.mesh(block['Name'],tuple(sorted(block.get('Properties',{}).items())))
            top=next(p for p in polys if p[1][1]>.99)
            im.paste(models.bitmap(top[2]).convert('RGB').resize((s,s),Image.Resampling.NEAREST),(ox+x*s,oy+z*s))
            if a[2,z,x]:dr.rectangle((ox+x*s+5,oy+z*s+5,ox+(x+1)*s-5,oy+(z+1)*s-5),fill='#283943')
    zones=[((4,1,27,24),'#d6b252','生产'),((4,25,8,30),'#4dabe6','设备'),((10,26,16,29),'#d39bea','操作')]
    for (x1,z1,x2,z2),col,label in zones:
        r=(ox+x1*s,oy+z1*s,ox+(x2+1)*s,oy+(z2+1)*s)
        dr.rectangle(r,outline=col,width=4)
        dr.text((r[0]+6,r[1]+5),label,font=f,fill='white',stroke_width=2,stroke_fill='#333333')
    for n in range(0,31,5):
        dr.text((ox+n*s,oy-24),str(n),font=sm,fill='#566874');dr.text((ox-28,oy+n*s),str(n),font=sm,fill='#566874')
    yy=oy+d*s+20
    for i,line in enumerate(['黄框：24×24 生产面，向上 20 格为空气。黑色方点：地面上的构件。',
                             '蓝框：5×6 设备平面；紫框：7×4 操作平面，二者均预留 4 格高。',
                             '前接口：X=13…18、Z=0；侧入口：X=0、Z=13…16。',
                             '铜板、石材和木板均为完整方块，修补纹理不形成坑洞或高差。']):
        dr.text((25,yy+i*32),line,font=f,fill='#465963')
    im.save(out)

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('assets',type=Path);args=p.parse_args()
    a,pal=render.load(args.world/'open_yard_01.nbt');models=render.Textures(args.jar)
    render.view(a,pal,models,args.assets/'actual.png','REX 露天修补制造场 01')
    plan(a,pal,models,args.assets/'plan.png')
    print('Saved actual render and textured ground plan; NBT unchanged.')

if __name__=='__main__':main()
