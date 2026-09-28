"""Publish image-first market shells using the shared NBT renderer."""
import argparse, importlib.util, json, re
from pathlib import Path
from PIL import ImageDraw, ImageFont

BASE=Path(__file__).resolve().parent
spec=importlib.util.spec_from_file_location('market_publication',BASE.parent/'environment-salvage-phase/publish.py')
pub=importlib.util.module_from_spec(spec);spec.loader.exec_module(pub)
pub.CONFIG=json.loads((BASE/'documentation.json').read_text(encoding='utf-8'))
original_plan=pub.actual_plan

def plan(t,root,upper=False):
    im=original_plan(t,root,upper)
    if upper:
        d=ImageDraw.Draw(im);d.rectangle((20,12,842,49),fill='#f4f2e8')
        label='酒藏层' if t['plan']['upper']['levels'].startswith('下沉') else '上层'
        d.text((26,18),t['name']+' · '+label+'平面',font=ImageFont.truetype(pub.views.FONT,24),fill='#253538')
    return im

pub.actual_plan=plan

def main():
    p=argparse.ArgumentParser();p.add_argument('report_dir',type=Path);p.add_argument('jar',type=Path);p.add_argument('--stations',nargs='+',choices=pub.CONFIG);p.add_argument('--only',nargs='+');args=p.parse_args()
    models=pub.views.renderer.Models(args.jar)
    for station in args.stations or pub.CONFIG:
        cfg=pub.CONFIG[station];folder=pub.TRADE/cfg['folder'];doc=folder/'00_总体说明.md';text=doc.read_text(encoding='utf-8')
        if not re.search(r'<!-- generated-(?:factory-standard|resource-templates|image-first-48):start -->',text):
            text=text.replace('## 经济字段','<!-- generated-resource-templates:start -->\n<!-- generated-resource-templates:end -->\n\n## 经济字段',1)
            doc.write_text(text,encoding='utf-8')
        report=json.loads((args.report_dir/f'cargoverse-{station}-advanced-48-report.json').read_text(encoding='utf-8-sig'))
        pub.publish(station,report,models,args.only)
        text=doc.read_text(encoding='utf-8')
        for a,b in [
            ('已按高级流程重制','已按高级流程制作'),
            ('本站共用收发平台保留','本站独立交付共用收发平台'),
            ('（待随本站模板制作交付）','（已交付）'),
            ('43 × 12 × 35（建议）','43 × 12 × 35'),
            ('已存在的模板以当前文档记录为基础，未制作部分明确标为建议。','以下四个专用主体和一份共用平台均已交付；室内与细节可在现场继续完善。'),
            ('四个专用主体重新组织空间与体量，沿用原文件名。','四个专用主体分别按用途组织空间与体量，配套独立的共用平台文件。'),
            ('本站已有文件保留','本站独立交付'),
            ('[检修层]','[分层平面]'),
            ('高罐、吊臂、研究环、残墙及屋檐均应避开飞行净空。','塔台、哨塔、吊架及屋檐均应避开飞行净空。'),
            ('房内为空，静态罐壳、环架、吊机与残骸不附带工作机制。','室内与设备位留空，静态检修门架和样构框架不附带工作机制。'),
            ('早期分别收货、发货的旧平台不属于本版组合，既有历史文件未作改写；新布置统一使用本站 `cargo_platform.nbt`。\n\n',''),
        ]:text=text.replace(a,b)
        doc.write_text(text,encoding='utf-8')
        for sub in folder.glob('0[1-4]_*.md'):
            s=sub.read_text(encoding='utf-8').replace('已按高级流程重制','已按高级流程制作')
            sub.write_text(s,encoding='utf-8')

if __name__=='__main__':main()
