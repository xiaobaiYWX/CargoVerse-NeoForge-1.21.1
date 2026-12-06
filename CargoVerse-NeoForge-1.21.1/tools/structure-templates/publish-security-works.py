"""Render structure-derived previews and publish them in the station overview."""
import argparse
import importlib
import json
import re
from pathlib import Path

views = importlib.import_module('publish-far-reach')
ROOT = Path(__file__).resolve().parents[3]
DOCS = ROOT / 'CargoVerse-Docs/docs'
TRADE = DOCS / '10数据包定义与模板/07_贸易点'
STATION = TRADE / 'factory/安防/安防设施集成厂'
ASSET = DOCS / 'assets/images/trade_points/factory/sky_station/security_works'
COMMON = DOCS / 'assets/images/trade_points/common'
PREFIX = '../../../../../assets/images/trade_points/factory/sky_station/security_works'
COMMON_PREFIX = '../../../../../assets/images/trade_points/common'


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('station_report', type=Path)
    parser.add_argument('common_report', type=Path)
    parser.add_argument('jar', type=Path)
    args = parser.parse_args()
    report = json.loads(args.station_report.read_text(encoding='utf-8-sig'))
    common = json.loads(args.common_report.read_text(encoding='utf-8-sig'))
    ASSET.mkdir(parents=True, exist_ok=True)
    COMMON.mkdir(parents=True, exist_ok=True)
    models = views.renderer.Models(args.jar)
    exterior, plans = [], []
    for t in report['templates']:
        key = Path(t['file']).stem
        root = views.reader.read_nbt(Path(report['output']) / t['file'])
        view = views.renderer.render(root, models, t['name'])
        view.save(ASSET / f'{key}_exterior.png')
        exterior.append(view)
        plan = views.floorplan(t['plan'])
        plan.save(ASSET / f'{key}_plan.png')
        plans.append(plan)
        if key in ('building_01', 'building_04'):
            views.renderer.render(root, models, t['name']+' · 空间剖视', cut=7).save(ASSET / f'{key}_cutaway.png')
    views.sheet(exterior, ASSET / 'overview.png')
    views.sheet(plans, ASSET / 'floor_plans.png', row_height=850)
    shared = common['templates'][0]
    root = views.reader.read_nbt(Path(common['output']) / shared['file'])
    views.renderer.render(root, models, shared['name']).save(COMMON / 'shared_cargo_platform_exterior.png')
    views.floorplan(shared['plan']).save(COMMON / 'shared_cargo_platform_plan.png')

    rows, layout, reserves = [], [], []
    for t in report['templates']:
        key = Path(t['file']).stem
        rows.append(f"| `{t['file']}` | {t['name']} | {' × '.join(map(str,t['size']))} | {t['notes']} | [平面]({PREFIX}/{key}_plan.png) · [外观]({PREFIX}/{key}_exterior.png) |")
        p = t['plan']
        regions = '；'.join(f'{label}：X={r[0]}…{r[2]}，Z={r[1]}…{r[3]}' for label, r in p['zones'])
        layout.append(f"| {t['name']} | {regions} | {p['levels']} |")
        for area in t['reserved']:
            reserves.append(f"| {t['name']} | {area['label']} | {', '.join(map(str,area['min']))} → {', '.join(map(str,area['max']))} |")
    for area in shared['reserved']:
        reserves.append(f"| 共用收发货平台 | {area['label']} | {', '.join(map(str,area['min']))} → {', '.join(map(str,area['max']))} |")

    block = '\n'.join([
        '<!-- generated-security-templates:start -->',
        '## 主体模板与概念图', '',
        '四份专用建筑 NBT 与一份独立共用平台共同构成本贸易点的单体模板。模板使用 Minecraft Java 1.21.1 原版方块，包含平面分区、柱梁、围护、屋顶、必要楼梯及外缘防护。样板墙、掩体和预制墙保留主体形状，巡逻艇使用空检修架；室内、储藏区和设备位留空。H 标识、必要警示线和少量嵌入式入口照明属于基本作业引导。', '',
        '### 单体清单', '',
        f'![安防设施集成厂四个专用单体概念总览]({PREFIX}/overview.png)', '',
        '概念图根据 NBT 方块和原版模型离线绘制，使用材质平均色；图中颜色、光照及部分特殊方块形状经过简化，并非游戏截图。', '',
        '| 文件 | 单体 | 实际尺寸 X × Y × Z | 空间与结构 | 图片 |',
        '| --- | --- | --- | --- | --- |', *rows, '',
        f'[营业屋与样板墙剖视]({PREFIX}/building_01_cutaway.png) · [返运间隔间剖视]({PREFIX}/building_04_cutaway.png)', '',
        '### 平面与柱网', '',
        '先按用途划分入口、工作区与通道，再设置转角柱、分跨柱及梁架，最后完成墙窗、屋面与楼梯。营业屋采用约四至五格柱距；样板墙按五格分段。装配场以独立掩体和后棚围合，中央保留五格观察通道。检修棚只有两侧主柱，横向屋架跨过艇架和维护空间。返运间柱网与格栅前室、后部实墙分区分别定位。', '',
        f'![安防设施集成厂平面分区]({PREFIX}/floor_plans.png)', '',
        '| 单体 | 平面分区（局部 X、Z，含边界） | 地坪与楼层 |',
        '| --- | --- | --- |', *layout, '',
        '平面图黑点为实际柱位。各单体主甲板方块均位于 Y=4，下方 Y=0…3 为支点和底梁；人员站在甲板上表面。展示墙检修廊楼板为 Y=9，由北向南上行的三格净宽直跑楼梯接入；巡逻艇左侧检修廊为 Y=6，通过两格高差的三格宽台阶接入。', '',
        '### 独立共用收发货平台', '',
        f'![共用收发货平台概念图]({COMMON_PREFIX}/shared_cargo_platform_exterior.png)', '',
        f'共用模板为 **43 × 12 × 35** 格，参见[平台平面图]({COMMON_PREFIX}/shared_cargo_platform_plan.png)和[共用收发货平台说明](../../../结构搭建说明/共用收发货平台.md)。25×25 格作业面中心保留白色 H 标识，标线与甲板齐平；右侧空设备棚分别预留装载和卸载位置，两者面向同一作业面。后侧五格人员接口与站内道路连接，人员可从右侧绕过作业区。', '',
        '平台作为通用模板独立保存，每站只放置一座。展示墙、工事场、巡逻艇检修棚和返运间均不另设货柜收发泊位。共用作业面上方预留至少二十格连续净空；模板保存高度十二格，不代表外部障碍已清除，也不保证任意飞行载具均能降落。', '',
        '### 功能预留与加载', '',
        '| 单体 | 用途 | 相对坐标 X, Y, Z（含边界） |',
        '| --- | --- | --- |', *reserves, '',
        '仅展示墙值班屋预留唯一主信息柜，其他单体不增加注册锚点。业务设备、定位点及实例绑定另行配置；预留范围是空间设计依据，安装时仍需按实际设备形态调整。', '',
        '专用模板存放路径：`<存档目录>/generated/cargoverse/structures/trade_points/factory/sky_station/security_works/`。加载名称依次为：', '',
        '```text',
        'cargoverse:trade_points/factory/sky_station/security_works/building_01',
        'cargoverse:trade_points/factory/sky_station/security_works/building_02',
        'cargoverse:trade_points/factory/sky_station/security_works/building_03',
        'cargoverse:trade_points/factory/sky_station/security_works/building_04',
        '```', '',
        '共用平台存放路径：`<存档目录>/generated/cargoverse/structures/trade_points/factory/sky_station/security_works/cargo_platform.nbt`；加载名称为 `cargoverse:trade_points/factory/sky_station/security_works/cargo_platform`。存档模板目录只存放 NBT。', '',
        '四个专用单体默认入口朝北（-Z），接五格人员通道；共用平台的人员接口朝南（+Z），位于 X=34…38、Z=34，地坪同为 Y=4。各模板坐标均从自身保存原点计算，旋转和拼装时对齐甲板标高，保留三至五格通道及檐口间隔。此处未布置 Jigsaw 方块，也未接入自然生成。', '',
        '模板包含包围盒内空气；加载前确认放置范围。修改后沿用对应结构名称，按实际原点和尺寸保存至磁盘。游戏内通行、设备适配和整站组合需在实际场地确认。', '',
        '<!-- generated-security-templates:end -->', ''
    ])
    doc = STATION / '00_总体说明.md'
    content = doc.read_text(encoding='utf-8')
    content = re.sub(r'^> 已同步内置数据包；.*$', '> 已同步内置数据包；四个专用单体及独立共用平台的 NBT、平面图与概念图见下文，尚未接入自然生成。', content, count=1, flags=re.M)
    pattern = r'<!-- generated-security-templates:start -->[\s\S]*?<!-- generated-security-templates:end -->\s*'
    if re.search(pattern, content):
        content = re.sub(pattern, lambda _: block+'\n', content, count=1)
    else:
        content = content.replace('## 经济字段', block+'\n## 经济字段', 1)
    for t in report['templates']:
        size = ' × '.join(map(str,t['size']))
        content = re.sub(r'(\| `'+re.escape(t['file'])+r'` \| )[^|]*(\| )[^|]*(\|)', lambda m:m[1]+size+' '+m[2]+'主体模板 '+m[3], content, count=1)
    content = content.replace('43 × 12 × 35（建议）', '43 × 12 × 35')
    doc.write_text(content, encoding='utf-8')

    # Preserve the detailed design prose; synchronize only completion, size and overview link.
    files=['01_安防系统展示墙.md','02_预制工事装配场.md','03_巡逻艇检修泊位.md','04_污染材料返运间.md']
    for name,t in zip(files, report['templates']):
        p=STATION/name
        text=p.read_text(encoding='utf-8')
        text=re.sub(r'^> 新增逐栋搭建建议；.*$', '> 主体 NBT 已制作；实际尺寸、平面图、概念图与功能预留汇总见[总体说明](00_总体说明.md#主体模板与概念图)。收发货统一使用独立共用平台，室内和设备可继续布置。',text,count=1,flags=re.M)
        text=text.replace('模板文件／建议文件','模板文件').replace('资源 ID／规划 ID','结构资源 ID')
        text=re.sub(r'(\| 包围盒 X × Y × Z \| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' 格 '+m[2],text,count=1)
        p.write_text(text,encoding='utf-8')

    p=TRADE/'结构搭建说明/共用收发货平台.md'
    text=p.read_text(encoding='utf-8')
    text=re.sub(r'^> 当前统一设计，.*$', '> 独立共用平台 NBT 已制作；主甲板与设备位为空间模板，实际业务设备及绑定另行配置。',text,count=1,flags=re.M)
    text=text.replace('建议模板 ID：','模板 ID：').replace('名称为规划值，不表示文件已经存在。','模板包含原版主体与地面引导标识。')
    text=text.replace('建议保存尺寸 **43 × 12 × 35（X × Y × Z）**','保存尺寸 **43 × 12 × 35（X × Y × Z）**')
    text=text.replace('统一模板预留并安装装载机、卸载机两套位置。','统一模板预留装载机、卸载机两套位置，安装时使用实际模组设备。')
    text=text.replace('本轮没有删除或修改旧 NBT、概念图。','新站点使用共用平台模板。')
    text=text.replace('白色细线标出货柜范围，','中央保留与甲板齐平的白色 H 标识，白色细线标出共用作业面，')
    notice='右侧设备棚位于 X=32…41、Z=3…29，上方屋盖不伸入共用作业面。人员从 X=30…32 的通道绕行，后侧人员接口位于 X=34…38、Z=34。当前模板只包含原版主体，未安装模组终端或定位点。概念图与平面图见[安防设施集成厂总体说明](../factory/安防/安防设施集成厂/00_总体说明.md#独立共用收发货平台)。'
    if notice not in text:text=text.replace('## 定位点与功能设备',notice+'\n\n## 定位点与功能设备',1)
    p.write_text(text,encoding='utf-8')
    print('Published four station templates and one shared platform to the station overview.')


if __name__=='__main__':
    main()
