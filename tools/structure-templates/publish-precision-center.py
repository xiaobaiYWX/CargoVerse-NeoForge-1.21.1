"""Publish Precision Center plans and NBT-derived views into its overview."""
import argparse
import importlib
import json
import re
from pathlib import Path

views=importlib.import_module('publish-far-reach')
ROOT=Path(__file__).resolve().parents[3]
DOCS=ROOT/'CargoVerse-Docs/docs'
TRADE=DOCS/'10数据包定义与模板/07_贸易点'
STATION=TRADE/'factory/电子/精密电子与测绘中心'
IMAGES=DOCS/'assets/images/trade_points/factory/electronics/precision_center'
PREFIX='../../../../../assets/images/trade_points/factory/electronics/precision_center'
COMMON='../../../../../assets/images/trade_points/common'


def main():
    parser=argparse.ArgumentParser()
    parser.add_argument('report',type=Path)
    parser.add_argument('jar',type=Path)
    args=parser.parse_args()
    report=json.loads(args.report.read_text(encoding='utf-8-sig'))
    IMAGES.mkdir(parents=True,exist_ok=True)
    models=views.renderer.Models(args.jar)
    exteriors=[];plans=[];rows=[];layout=[];reserves=[]
    for t in report['templates']:
        key=Path(t['file']).stem;p=t['plan']
        root=views.reader.read_nbt(Path(report['output'])/t['file'])
        ext=views.renderer.render(root,models,t['name'])
        ext.save(IMAGES/f'{key}_exterior.png');exteriors.append(ext)
        plan=views.floorplan(p);plan.save(IMAGES/f'{key}_plan.png');plans.append(plan)
        if p.get('upper'):
            upper={**p,**p['upper'],'title':p['title']+' · 上层','columns':[]}
            views.floorplan(upper).save(IMAGES/f'{key}_upper_plan.png')
        if key in ('building_01','building_02'):
            views.renderer.render(root,models,t['name']+' · 首层剖视',cut=7).save(IMAGES/f'{key}_cutaway.png')
        if key=='building_01':
            views.renderer.render(root,models,'电子设备仓 · 夹层与楼梯',cut=11).save(IMAGES/'building_01_mezzanine.png')
        if key=='building_04':
            views.renderer.render(root,models,'通信观测塔 · 背侧楼梯',side=True).save(IMAGES/'building_04_rear.png')
        rows.append(f"| `{t['file']}` | {t['name']} | {' × '.join(map(str,t['size']))} | {t['notes']} | [平面]({PREFIX}/{key}_plan.png) · [外观]({PREFIX}/{key}_exterior.png) |")
        areas='；'.join(f'{label}：X={r[0]}…{r[2]}，Z={r[1]}…{r[3]}' for label,r in p['zones'])
        layout.append(f"| {t['name']} | {areas} | {p['levels']} |")
        for area in t['reserved']:
            reserves.append(f"| {t['name']} | {area['label']} | {', '.join(map(str,area['min']))} → {', '.join(map(str,area['max']))} |")
    views.sheet(exteriors,IMAGES/'overview.png')
    views.sheet(plans,IMAGES/'floor_plans.png',row_height=850)

    block='\n'.join([
        '<!-- generated-precision-templates:start -->',
        '## 主体模板与概念图','',
        '四个专用主体模板采用白色陶瓦墙面、青色陶瓦梁柱与蓝色染色玻璃，屋面和楼梯使用磨制安山岩，地坪使用平滑石，基础使用石砖。少量橙色陶瓦表达连接件和线路，入口设置普通灯笼，防护构件使用铁栏杆。专用模板不使用混凝土、资源储存块或高价值功能方块，配色与选材遵循[建筑材料选择](../../../README.md#建筑材料选择)。模板包含空间分区、柱网、墙窗、屋顶、楼板、楼梯及必要防护；设备柜、货架、检验台、实际无人机和功能终端留待布置。无人机空支架及通信塔天线骨架属于单体轮廓中的构筑物。','',
        '### 单体清单','',
        f'![精密电子与测绘中心单体概念总览]({PREFIX}/overview.png)','',
        '概念图根据实际 NBT 方块与原版模型离线绘制，使用材质平均色；部分特殊方块、光照与透明效果经过简化，并非游戏截图。','',
        '| 文件 | 单体 | 实际尺寸 X × Y × Z | 空间与结构 | 图片 |',
        '| --- | --- | --- | --- | --- |',*rows,'',
        '设备仓按双层空间和夹层净高确定为十七格高；通信塔按折返楼梯、观察台及后置天线骨架确定为二十七格高。表中尺寸为实际保存包围盒，包含支点、屋檐和天线，不等同于室内净尺寸。','',
        '### 平面、柱网与竖向通行','',
        f'![精密电子与测绘中心平面分区]({PREFIX}/floor_plans.png)','',
        '| 单体 | 平面分区（局部 X、Z，含边界） | 主要标高 |',
        '| --- | --- | --- |',*layout,'',
        '四个单体的主甲板方块均位于 Y=4，底梁与支点位于 Y=0…3。入口朝北（-Z），前侧边界留五格人员连接口。平面图黑点为柱位，箭头表示楼梯上行方向；上层图省略下层柱点，避免与上层可用空间混淆。','',
        '**电子设备仓：**前厅与设备仓主路保持连通，后部七格进深的浅夹层和左侧回廊位于 Y=10。后墙楼梯位于 X=10…16、Z=18…20，由西向东上行，净宽三格；楼板明确留出楼梯开口，东端接入夹层。楼梯开口与夹层临空边设置防护。','',
        f'[设备仓夹层平面]({PREFIX}/building_01_upper_plan.png) · [楼板与楼梯剖视]({PREFIX}/building_01_mezzanine.png) · [首层剖视]({PREFIX}/building_01_cutaway.png)','',
        '**光学与硅材室：**前室分别通过三格门洞接入两间材料室。光学室采用较高屋面与分跨大窗；硅材室采用低屋面与高位细窗。中央实墙分隔两室，前室保持连续人员通路，室内不放置检验台或展示柜。','',
        f'[双室与前室剖视]({PREFIX}/building_02_cutaway.png)','',
        '**测绘无人机工位：**两侧主柱按 Z=4、9、14、18 分跨，四道拱肋跨过中央五格通道。两边各有两个低矮空支架，右侧屋外另留小支架；后端保留工具安装墙。此处是整备与静态展示空间，不承担整柜收发货。','',
        '**通信观测塔：**侧置机房与塔脚分开，楼梯第一跑位于 X=4…6，由 Z=11 向 Z=16 上行至 Y=9；折返平台位于 Z=17…19。第二跑位于 X=9…11，由 Z=16 向 Z=11 上行至 Y=14，接入北侧到达平台和观察台。两跑均为三格净宽；天线骨架位于观察台后侧，塔脚不压住地面主通道。','',
        f'[通信塔上层平面]({PREFIX}/building_04_upper_plan.png) · [背侧楼梯视图]({PREFIX}/building_04_rear.png)','',
        '### 设备预留与共用平台','',
        '| 单体 | 用途 | 相对坐标 X, Y, Z（含边界） |',
        '| --- | --- | --- |',*reserves,'',
        '主信息柜仅在电子设备仓前厅预留一个锚点。所有预留范围均为空间参考；实际模组设备、库存、注册信息及实例绑定不写入主体模板。支架上方的坐标从架面计算，不能视为任意载具尺寸的适配保证。','',
        f'本站复用现有[共用收发货平台](../../../结构搭建说明/共用收发货平台.md)，每站放置一座。[平台外观]({COMMON}/shared_cargo_platform_exterior.png) · [平台平面]({COMMON}/shared_cargo_platform_plan.png)。其保存尺寸为 **43 × 12 × 35**，甲板同为 Y=4，25×25 格作业面保留齐平的 H 标识；装载与卸载设备共用同一作业范围。','',
        '通信塔应位于飞行接近路线之外。共用平台上方的二十格连续净空需要结合整站落点保留，不能只依据模板保存高度判断；无人机工位不另设货柜作业平台。','',
        '### 文件与加载','',
        '专用模板存放路径：`<存档目录>/generated/cargoverse/structures/trade_points/factory/electronics/precision_center/`。结构方块加载名称为：','',
        '```text',
        'cargoverse:trade_points/factory/electronics/precision_center/building_01',
        'cargoverse:trade_points/factory/electronics/precision_center/building_02',
        'cargoverse:trade_points/factory/electronics/precision_center/building_03',
        'cargoverse:trade_points/factory/electronics/precision_center/building_04',
        '```','',
        '共用平台另用 `cargoverse:trade_points/factory/electronics/precision_center/cargo_platform` 加载。本站目录包含四个专用 NBT 及 `cargo_platform.nbt`，共五个模块。','',
        '各模板独立保存，组合时对齐 Y=4 甲板，保留三至五格通道和屋檐间距。模板含包围盒内空气，放置前确认范围；调整后沿用结构名称并按实际原点和尺寸保存至磁盘。主体未布置 Jigsaw 或业务终端，也未接入自然生成；游戏内设备适配和整站拼装需结合实际场地处理。','',
        '<!-- generated-precision-templates:end -->',''
    ])
    doc=STATION/'00_总体说明.md';text=doc.read_text(encoding='utf-8')
    text=re.sub(r'^> 已同步内置数据包；.*$', '> 已同步内置数据包；四个专用主体 NBT、平面图与概念图见下文，共用收发货平台复用现有模板，尚未接入自然生成。',text,count=1,flags=re.M)
    pattern=r'<!-- generated-precision-templates:start -->[\s\S]*?<!-- generated-precision-templates:end -->\s*'
    if re.search(pattern,text):text=re.sub(pattern,lambda _:block+'\n',text,count=1)
    else:text=text.replace('## 经济字段',block+'\n## 经济字段',1)
    for t in report['templates']:
        text=re.sub(r'(\| `'+re.escape(t['file'])+r'` \| )[^|]*(\| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' '+m[2]+'主体模板 '+m[3],text,count=1)
    text=text.replace('43 × 12 × 35（建议）','43 × 12 × 35')
    doc.write_text(text,encoding='utf-8')
    names=['01_电子设备仓.md','02_光学与硅材室.md','03_测绘无人机工位.md','04_通信观测塔.md']
    for name,t in zip(names,report['templates']):
        path=STATION/name;content=path.read_text(encoding='utf-8')
        content=re.sub(r'^> 新增逐栋搭建建议；.*$', '> 主体 NBT 已制作；实际尺寸、平面图、概念图与设备预留见[总体说明](00_总体说明.md#主体模板与概念图)。收发货使用独立共用平台，室内和实际设备留待布置。',content,count=1,flags=re.M)
        content=content.replace('模板文件／建议文件','模板文件').replace('资源 ID／规划 ID','结构资源 ID')
        content=re.sub(r'(\| 包围盒 X × Y × Z \| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' 格 '+m[2],content,count=1)
        path.write_text(content,encoding='utf-8')
    print('Published four Precision Center templates, upper-level plans and overview documentation.')


if __name__=='__main__':main()
