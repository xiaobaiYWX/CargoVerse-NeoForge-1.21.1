"""Read final NBT once for presentation. Never writes or repairs structures."""
import argparse, importlib.util, json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

HERE=Path(__file__).resolve().parent
spec=importlib.util.spec_from_file_location('station_renderer',HERE.parent/'remnant-exchange/render_v2.py')
render=importlib.util.module_from_spec(spec);spec.loader.exec_module(render)
FONT='C:/Windows/Fonts/msyh.ttc'

def plan(a,palette,report,out):
    h,d,w=a.shape;s=18;ox=85;oy=150
    im=Image.new('RGB',(w*s+170,d*s+345),'#f1f1e9');dr=ImageDraw.Draw(im)
    title=ImageFont.truetype(FONT,29);font=ImageFont.truetype(FONT,21);small=ImageFont.truetype(FONT,17)
    dr.text((30,23),'远界异常交换站 · 单体组装与首层通路',font=title,fill='#293c42')
    dr.text((30,70),'实际 NBT 地坪截面 Y=3  |  北 / -Z ↑  |  一小格 = 一方块',font=font,fill='#576365')
    for z in range(d):
        for x in range(w):
            sid=int(a[3,z,x]);above=int(a[4,z,x]);c='#f1f1e9'
            if sid:c='#cdd4cf'
            if sid and 'spruce' in palette[sid]['Name']:c='#bda987'
            if sid and palette[sid]['Name']=='minecraft:gray_concrete':c='#778085'
            if sid and palette[sid]['Name']=='minecraft:white_concrete':c='white'
            if sid and palette[sid]['Name']=='minecraft:yellow_terracotta':c='#cca954'
            if above:c='#364b51'
            dr.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s-1,oy+(z+1)*s-1),fill=c)
    colors=['#8c6547','#6875a4','#438576','#a76c51']
    for i,(zone,m) in enumerate(zip(report['zones'],report['modules'])):
        x1,z1,x2,z2=zone['rect'];r=(ox+x1*s,oy+z1*s,ox+(x2+1)*s,oy+(z2+1)*s)
        dr.rectangle(r,outline=colors[i],width=3)
        dr.text((r[0]+5,r[1]+5),f'{i+1:02}',font=font,fill=colors[i],stroke_width=2,stroke_fill='white')
    for n in range(0,max(w,d),5):
        if n<w:dr.text((ox+n*s,oy-30),str(n),font=small,fill='#697674')
        if n<d:dr.text((ox-36,oy+n*s),str(n),font=small,fill='#697674')
    for i,m in enumerate(report['modules']):
        yy=oy+d*s+22+(i//2)*37
        dr.text((30+(i%2)*710,yy),f"{i+1:02} {m['title']}   {m['size'][0]}×{m['size'][1]}×{m['size'][2]}",font=small,fill=colors[i])
    dr.text((30,oy+d*s+111),'棕色：首层木地面／连廊    深灰：墙柱与护栏    白色 H：共用作业面',font=small,fill='#526564')
    im.save(out)

def main():
    p=argparse.ArgumentParser();p.add_argument('world',type=Path);p.add_argument('jar',type=Path);p.add_argument('work',type=Path);p.add_argument('assets',type=Path);args=p.parse_args()
    report=json.loads((args.work/'report.json').read_text(encoding='utf-8'))[0]
    a,palette=render.load(args.world/'station.nbt')
    render.view(a,palette,render.Textures(args.jar),args.assets/'station_front.png','REX 远界异常交换站 · 分栋组装')
    plan(a,palette,report,args.assets/'station_plan.png')
    print('Saved one final exterior and one ground plan. NBT unchanged.')

if __name__=='__main__':main()
