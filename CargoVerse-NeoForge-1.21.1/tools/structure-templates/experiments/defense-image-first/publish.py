"""Publish the image-first experiment without changing the regular station workflow."""
import argparse
import importlib
import json
import re
import sys
from pathlib import Path

sys.path.insert(0,str(Path(__file__).resolve().parents[2]))
views=importlib.import_module('publish-far-reach')
ROOT=Path(__file__).resolve().parents[5]
DOCS=ROOT/'CargoVerse-Docs/docs'
TRADE=DOCS/'10数据包定义与模板/07_贸易点'
STATION=TRADE/'factory/防务/铁壁防务装备站'
IMAGES=DOCS/'assets/images/trade_points/factory/sky_station/defense_arsenal'
PREFIX='../../../../../assets/images/trade_points/factory/sky_station/defense_arsenal'
COMMON='../../../../../assets/images/trade_points/common'

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('report',type=Path)
    parser.add_argument('jar',type=Path)
    args=parser.parse_args()
    report=json.loads(args.report.read_text(encoding='utf-8-sig'))
    models=views.renderer.Models(args.jar)
    exterior=[];plans=[];rows=[];layout=[];reserves=[]
    for t in report['templates']:
        key=Path(t['file']).stem;p=t['plan']
        root=views.reader.read_nbt(Path(report['output'])/t['file'])
        img=views.renderer.render(root,models,t['name']);img.save(IMAGES/f'{key}_exterior.png');exterior.append(img)
        plan=views.floorplan(p);plan.save(IMAGES/f'{key}_plan.png');plans.append(plan)
        if p.get('upper'):
            upper={**p,**p['upper'],'title':p['title']+' · 屋顶','columns':[]}
            views.floorplan(upper).save(IMAGES/f'{key}_upper_plan.png')
        if key in ('building_01','building_04'):
            views.renderer.render(root,models,t['name']+' · 空间剖视',cut=7).save(IMAGES/f'{key}_cutaway.png')
        if key=='building_04':
            views.renderer.render(root,models,'登记营业堡 · 外梯与屋顶落点',side=True).save(IMAGES/f'{key}_rear.png')
        rows.append(f"| `{t['file']}` | {t['name']} | {' × '.join(map(str,t['size']))} | {t['notes']} | [平面]({PREFIX}/{key}_plan.png) · [实物预览]({PREFIX}/{key}_exterior.png) |")
        areas='；'.join(f'{label}：X={r[0]}…{r[2]}，Z={r[1]}…{r[3]}' for label,r in p['zones'])
        layout.append(f"| {t['name']} | {areas} | {p['levels']} |")
        for area in t['reserved']:
            reserves.append(f"| {t['name']} | {area['label']} | {', '.join(map(str,area['min']))} → {', '.join(map(str,area['max']))} |")
    views.sheet(exterior,IMAGES/'overview.png')
    views.sheet(plans,IMAGES/'floor_plans.png',row_height=850)
    block='\n'.join([
        '<!-- generated-defense-image-first:start -->',
        '## 主体模板与概念图','',
        '### 图像先行试作','',
        '本组模板采用一次图像先行试验：先生成四个单体的建筑参考图，再提取轮廓和构件，落实平面分区、柱网、围护与通行。此试验单独记录，常规建造流程保持不变。','',
        f'![铁壁防务装备站：图像生成参考板，01 至 04 对应下方单体]({PREFIX}/image_first_reference.png)','',
        f'参考图由内置图片生成功能制作；[完整提示词]({PREFIX}/image_first_reference_prompt.txt)。参考图描述外形与材质意向，下面的 NBT 实物预览和尺寸表记录实际结构。','',
        '| 单体 | 从参考图保留的特征 | 方块结构中的落实 |',
        '| --- | --- | --- |',
        '| 制式装备库 | 连续扶壁、厚门框、窄窗与纵向高窗屋脊 | 五格主路、两侧空陈列带和独立后室；高窗下方贯通采光，不增加夹层。 |',
        '| 重型炮组棚 | 开放前脸、三榀门架、双坡屋顶和吊梁 | 正面无墙，两侧留检修口；吊梁接入两侧梁架，中央样件区域留空。 |',
        '| 检验与封装台 | L 形实墙、低平屋面与角部高窗 | 前部两排工位保持空置；高窗形成采光井，不另造无法到达的上层房间。 |',
        '| 登记营业堡 | 厚角墩、凹入门厅、侧窗、外置楼梯与屋顶步道 | 前厅与后室分隔；三格宽外梯连到有护栏的屋面，登记入口与楼梯分开。 |','',
        '前侧接入口统一对齐 Y=4 甲板，参考图中的前门台阶不直接照搬。主体采用石砖、深板岩、磨制安山岩、青色陶瓦与灰色染色玻璃；黄色陶瓦区分构件，少量黄黑混凝土仅用于地面警示线。照明采用普通灯笼，模板不包含资源储存块、高价值功能方块、实际炮组、护甲架、货物或业务终端。','',
        '### 实际 NBT 单体','',
        f'![铁壁防务装备站：实际 NBT 外观总览]({PREFIX}/overview.png)','',
        '实物预览根据实际 NBT 与原版模型离线绘制，采用材质平均色；光照、透明度和部分方块形状经过简化，并非游戏截图。','',
        '| 文件 | 单体 | 实际尺寸 X × Y × Z | 空间与结构 | 图片 |',
        '| --- | --- | --- | --- | --- |',*rows,'',
        '装备库和高棚按屋脊及梁架净高扩展高度，长宽沿用原单体建议。尺寸包含基础支点、外檐、楼梯、屋顶构件及保存空气，不等同于室内净尺寸。','',
        '### 平面、柱网与楼梯','',
        f'![铁壁防务装备站：四个单体平面分区]({PREFIX}/floor_plans.png)','',
        '| 单体 | 平面分区（局部 X、Z，含边界） | 标高 |',
        '| --- | --- | --- |',*layout,'',
        '主甲板方块均位于 Y=4，下方 Y=0…3 为底梁和支点；前侧 -Z 保留五格人员连接口。装备库侧向柱跨沿 Z=4、10、16、21 排布；炮组棚门架位于 Z=4、10、17，两侧支柱位于 X=3、21。','',
        '营业堡的外梯位于 X=19…21、Z=5…12，自北向南由 Y=4 上升至 Y=11，落点位于 Z=13…16。屋顶从东侧三格开口接入，角墩、护栏与上层通路错开；屋顶是可到达的观察步道，不承担航空货柜作业。','',
        f'[营业堡屋顶平面]({PREFIX}/building_04_upper_plan.png) · [外梯及屋顶落点]({PREFIX}/building_04_rear.png) · [营业堡剖视]({PREFIX}/building_04_cutaway.png) · [装备库隔间剖视]({PREFIX}/building_01_cutaway.png)','',
        '### 设备预留与共用平台','',
        '| 单体 | 空间用途 | 相对坐标 X, Y, Z（含边界） |',
        '| --- | --- | --- |',*reserves,'',
        '登记营业堡预留唯一主信息柜、注册终端与查询终端。其余建筑仅保留设备和陈列空间；实际功能、物品和实例绑定另行配置。预留范围须结合设备真实占地调整。','',
        f'每站放置一座已有[共用收发货平台](../../../结构搭建说明/共用收发货平台.md)，使用 `cargoverse:trade_points/factory/sky_station/defense_arsenal/cargo_platform` 加载；本站目录内已提供独立的 `cargo_platform.nbt`。共用模板为 43 × 12 × 35，Y=4 甲板中央保留 H 标识。[平台外观]({COMMON}/shared_cargo_platform_exterior.png) · [平台平面]({COMMON}/shared_cargo_platform_plan.png)。','',
        '站内主路连接营业堡与共用平台，其他单体留三至五格人员通道及檐口间隔。高棚与屋顶步道避开飞行接近路线，共用平台上方的连续净空结合整站场地保留。','',
        '### 文件与加载','',
        '专用模板存放于 `<存档目录>/generated/cargoverse/structures/trade_points/factory/sky_station/defense_arsenal/`，目录包含四个专用 NBT 及 `cargo_platform.nbt`。专用结构方块加载名称：','',
        '```text',
        *[t['structureId'] for t in report['templates']],
        '```','',
        '四个单体独立保存，含包围盒内空气；现场拼装时对齐甲板标高。主体未设置 Jigsaw 或实例绑定，也未接入自然生成；修改后可沿用各自结构名称保存。','',
        '<!-- generated-defense-image-first:end -->',''
    ])
    doc=STATION/'00_总体说明.md';content=doc.read_text(encoding='utf-8')
    content=re.sub(r'^> 已同步内置数据包；.*$', '> 已同步内置数据包；四个专用主体 NBT 与图像先行试作参考图、实物预览见下文，收发货复用现有共用平台，尚未接入自然生成。',content,count=1,flags=re.M)
    pattern=r'<!-- generated-defense-image-first:start -->[\s\S]*?<!-- generated-defense-image-first:end -->\s*'
    if re.search(pattern,content):content=re.sub(pattern,lambda _:block+'\n',content,count=1)
    else:content=content.replace('## 经济字段',block+'\n## 经济字段',1)
    for t in report['templates']:
        content=re.sub(r'(\| `'+re.escape(t['file'])+r'` \| )[^|]*(\| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' '+m[2]+'主体模板（图像先行试作） '+m[3],content,count=1)
    content=content.replace('43 × 12 × 35（建议）','43 × 12 × 35')
    content=content.replace('深灰装甲板、冷色照明和醒目 BDS 标识；营业外墙厚重但入口清楚。','深灰石材与青灰陶瓦形成防护外壳，黄色陶瓦条带区分构件，入口设置普通灯笼；BDS 标识留待后续布置。')
    doc.write_text(content,encoding='utf-8')
    for name,t in zip(['01_制式装备库.md','02_重型炮组棚.md','03_检验与封装台.md','04_登记营业堡.md'],report['templates']):
        path=STATION/name;content=path.read_text(encoding='utf-8')
        content=re.sub(r'^> 新增逐栋搭建建议；.*$', '> 主体 NBT 已制作；图像先行试作参考图、实际尺寸、平面与实物预览见[总体说明](00_总体说明.md#主体模板与概念图)。实际设备和室内陈列留待布置，收发货使用共用平台。',content,count=1,flags=re.M)
        content=content.replace('模板文件／建议文件','模板文件').replace('资源 ID／规划 ID','结构资源 ID')
        content=re.sub(r'(\| 包围盒 X × Y × Z \| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' 格 '+m[2],content,count=1)
        content=content.replace('深灰装甲板、冷色照明和醒目 BDS 标识；营业外墙厚重但入口清楚。','深灰石材与青灰陶瓦形成防护外壳，黄色陶瓦条带区分构件，入口设置普通灯笼；BDS 标识留待后续布置。')
        path.write_text(content,encoding='utf-8')
    print('Published image-first reference, four NBT previews, plans and station documentation.')

if __name__=='__main__':main()
