"""Reuse NBT rendering and document publication for the field/frontier/aquaculture group."""
import argparse, importlib.util, json, re
from pathlib import Path
from PIL import ImageDraw, ImageFont

BASE=Path(__file__).resolve().parent
spec=importlib.util.spec_from_file_location('station_publication',BASE.parent/'environment-salvage-phase/publish.py')
pub=importlib.util.module_from_spec(spec);spec.loader.exec_module(pub)
pub.CONFIG=json.loads((BASE/'documentation.json').read_text(encoding='utf-8'))
original_plan=pub.actual_plan

def plan(t,root,upper=False):
    im=original_plan(t,root,upper)
    if t['file']!='aquaculture_pools.nbt':return im
    p=t['plan'];level=9 if upper else 4;s=min(620/p['w'],540/p['d']);ox=(860-p['w']*s)/2;oy=107
    d=ImageDraw.Draw(im);water={pos for pos,state,_ in pub.views.reader.blocks(root) if state['Name']=='minecraft:water'}
    for x,z in {(x,z) for x,y,z in water if y in (level-1,level+1)}:
        d.rectangle((ox+x*s,oy+z*s,ox+(x+1)*s,oy+(z+1)*s),fill='#82b9c6',outline='#adc7c9')
    d.rectangle((22,796,842,830),fill='#f4f2e8')
    d.text((28,798),'深灰：墙柱截面  浅灰：地面  蓝：玻璃/水  绿框：通路  紫框：预留  棕框：楼梯',font=ImageFont.truetype(pub.views.FONT,14),fill='#556667')
    return im

pub.actual_plan=plan

def main():
    p=argparse.ArgumentParser();p.add_argument('report_dir',type=Path);p.add_argument('jar',type=Path);p.add_argument('--stations',nargs='+',choices=pub.CONFIG);p.add_argument('--only',nargs='+');args=p.parse_args()
    models=pub.views.renderer.Models(args.jar)
    for station in args.stations or pub.CONFIG:
        cfg=pub.CONFIG[station];folder=pub.TRADE/cfg['folder'];doc=folder/'00_总体说明.md';text=doc.read_text(encoding='utf-8')
        if station=='aquaculture_station' and '<!-- generated-image-first-48:start -->' not in text:
            # Its original record predates managed sections and includes retired separate aprons.
            text=re.sub(r'## 已有模板资产记录[\s\S]*?(?=## 经济字段)', '<!-- generated-resource-templates:start -->\n<!-- generated-resource-templates:end -->\n\n',text,count=1)
            doc.write_text(text,encoding='utf-8')
        report=json.loads((args.report_dir/f'cargoverse-{station}-advanced-48-report.json').read_text(encoding='utf-8-sig'))
        pub.publish(station,report,models,args.only)
        text=doc.read_text(encoding='utf-8')
        text=text.replace('图中的灯具、液体、设备与细碎装饰不属于本次主体交付。','图中的灯具、设备与细碎装饰不属于本次主体交付；养殖池按用途保留封闭水体，其他室内空间留空。' if station=='aquaculture_station' else '图中的灯具、设备与细碎装饰不属于本次主体交付。')
        text=text.replace('高罐、吊臂、研究环、残墙及屋檐均应避开飞行净空。','天线、桅杆、观测棚和各建筑屋檐均应避开飞行净空。')
        text=text.replace('房内为空，静态罐壳、环架、吊机与残骸不附带工作机制。','房内与设备位留空，静态天线、支架和遮护棚不附带工作机制；养殖池按本文记录交付封闭池体与水体。' if station=='aquaculture_station' else '房内与设备位留空，静态天线、支架和遮护棚不附带工作机制。')
        doc.write_text(text,encoding='utf-8')

if __name__=='__main__':main()
