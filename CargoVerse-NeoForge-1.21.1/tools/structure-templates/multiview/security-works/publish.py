"""Publish this station's authored design notes and actual NBT dimensions."""
import argparse
import json
import re
from pathlib import Path

ASSET = '../../../../assets/images/trade_points/factory/sky_station/security_works/multiview/'
DESIGNS = [
    {
        'key': 'building_01', 'page': '01_安防系统展示墙.md',
        'form': '四跨展示墙、左端外梯与右端两层营业屋组成不对称折角；保留开放观察庭院。',
        'scale': '展示墙柱中心 X=5、9、13、17、21，四格一跨；营业屋主体宽九格。普通门扇两格高，外梯三格宽。',
        'layout': '展示墙位于后侧，营业屋位于右侧；墙前 X=7…19、Z=5…14 保持开放。营业屋首层楼板 Y=5，二层和墙顶检修廊楼板 Y=10。左侧外梯沿 +Z 上行，跨越主甲板至检修廊的六格高差；经高位通道进入二层，首层从前侧双扇门进入。',
        'structure': '墙段采用深色扶壁、内凹面板、窄蓝带、黄底线和外挑灯臂；营业屋采用深色转角柱、浅色围护、窄窗、层间腰线与薄檐。屋顶的小型天线保留剪影，室内服务设备留空。',
        'purpose': '本站营业入口及安防系统安装形式展示；只在营业屋预留一处主信息柜注册锚点。',
        'levels': '主甲板 4；营业屋首层 5；墙廊与营业屋二层 10',
    },
    {
        'key': 'building_02', 'page': '02_预制工事装配场.md',
        'form': '露天工事样件院：左前掩体、右侧三段墙样件、后部三跨棚，以及横跨院落的黄色门式吊机。',
        'scale': '中央观察通道五格宽；掩体门洞两格宽、三格高；吊机柱为窄双格构件，后棚按三跨组织。',
        'layout': '掩体外边界 X=3…11、Z=5…13，可进入空壳；预制墙位于 X=24…27、Z=7…19。中央 X=14…18 从入口通向后棚，吊钩偏置在右侧，不悬在中央通路上。后棚柱中心 X=3、11、20、28，Z=23、28。',
        'structure': '掩体使用层叠压顶和窄观察窗，预制墙按三段重复而不另建房屋。吊机含两侧支腿、上梁、栏杆、链条和空吊钩，只作为静态构筑物；后棚保持开敞，无货柜落点。',
        'purpose': '展示预制防御工事与构件装配背景，不设第二处营业锚点或货柜装卸坪。',
        'levels': '甲板与掩体室内地面均为 4',
    },
    {
        'key': 'building_03', 'page': '03_巡逻艇检修泊位.md',
        'form': '沿纵向展开的五跨检修棚，横向单坡屋面、左侧高位检修廊、中央双纵梁空艇架及右侧开放维护带。',
        'scale': '六榀屋架 Z=2、7、12、17、22、28；常规柱跨五格，末跨六格。检修廊和台阶三格宽，中央通道四格宽。',
        'layout': '左廊 X=4…6、Z=7…27，楼板 Y=7，由前端三格宽台阶接入；主甲板 Y=4。艇架位于 X=9…18、Z=8…26，中央 X=12…15 保留人员通路。右侧维护带位于 X=19…21，后墙同侧留服务出口。',
        'structure': '保留前端敞口、右侧柱间斜撑、左侧连续围护与高窗、六榀外露屋架、蓝色屋面和浅色封边。双纵梁上只有空支承，不生成巡逻艇实体或完整艇身。',
        'purpose': '用于轻型巡逻艇维护的空间背景，与货柜共用平台分开，不另承担整柜收发。',
        'levels': '主甲板 4；左侧检修廊 7',
    },
    {
        'key': 'building_04', 'page': '04_污染材料返运间.md',
        'form': '两道锯齿采光屋顶覆盖主仓，侧接较低的清洁器材间，入口设置独立格栅前室。',
        'scale': '主仓两道屋顶分别覆盖 X=2…9 与 X=10…18；侧墙柱沿 Z=6、12、18、24 排布。前室通道三格宽，侧间普通门扇两格高。',
        'layout': '污染材料仓位于 X=3…17、Z=11…23；前室位于 X=9…15、Z=2…10。清洁器材间位于 X=20…25、Z=7…23，实墙分隔并设独立前门。主通路 X=11…13 连通前室与主仓，地面统一 Y=4。',
        'structure': '锯齿屋顶以阶梯屋面、竖向玻璃面和深色端柱表达；低侧间采用平屋面与静态小通风构件。外墙有高窗、窄色带、外露柱脚和格栅入口，内部不放容器或工艺设备。',
        'purpose': '隔离污染材料暂存空间与清洁器材空间，货物实际收发仍使用本站唯一共用平台。',
        'levels': '前室、主仓与清洁器材间地面均为 4',
    },
    {
        'key': 'cargo_platform', 'page': None,
        'form': '紧凑的共用航空作业平台：25×25 平整作业面、齐平 H 标识、右侧两个设备棚位与后侧五格接口。',
        'scale': '完整平台外包围盒为 32×32；25×25 作业面之外布置边界线、人员通路和设备棚，不把附属棚放到保存边界外。',
        'layout': '共用作业面 X=1…25、Z=2…26，标线及白色 H 均位于地坪 Y=4。右侧 X=26…27 保留两格人员通道，设备位位于其外侧；后方横向人员路通向 X=27…31、Z=31 的五格接口。',
        'structure': '两个设备棚开口朝向同一作业面，棚顶由侧梁与背墙连续支撑。收货与发货分时共用一块场地，本站仅放置一座。设备、定位点及实例绑定留待布置。',
        'purpose': '本站必备的唯一实体收发平台，包含在本次五文件交付中。',
        'levels': '甲板与连接地坪均为 4',
    },
]


def dimensions(row):
    return ' × '.join(map(str, row['size']))


def image(key, kind, caption):
    return f'![{caption}](<{ASSET}{kind}/{key}.png>)'


def views(key):
    return ' · '.join(f'[{label}](<{ASSET}actual/{key}_{suffix}.png>)' for label, suffix in [('正面', 'front'), ('背面', 'rear'), ('平面', 'plan')])


def xyz(values):
    return ', '.join(map(str, values))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('docs', type=Path)
    parser.add_argument('report', type=Path)
    args = parser.parse_args()
    station = args.docs / 'docs/10数据包定义与模板/07_贸易点/factory/安防设施集成厂'
    report = json.loads(args.report.read_text(encoding='utf-8'))
    rows = {Path(r['file']).stem: r for r in report}
    summary = station / '00_总体说明.md'
    current = summary.read_text(encoding='utf-8')
    current = re.sub(r'^> .*$', '> 已按多视角概念图重制为拼接模板：四个专用单体与一座共用平台，所有包围盒各轴均不超过 32 格；尚未接入自然生成。', current, count=1, flags=re.M)
    table = ['| 结构 | 模板文件 | 尺寸 X × Y × Z | 当前定位 |', '| --- | --- | --- | --- |']
    for design in DESIGNS:
        r = rows[design['key']]
        target = design['page'] or '#独立共用收发货平台'
        table.append(f"| [{r['name']}](<{target}>) | `{r['file']}` | {dimensions(r)} | {'本站一座，紧凑型' if not design['page'] else '多视角重制单体'} |")
    current = re.sub(r'\| 结构 \| 模板文件 \| 尺寸 X × Y × Z \| 当前定位 \|.*?(?=\n\n)', '\n'.join(table), current, count=1, flags=re.S)
    sections = [
        '## 主体模板与概念图',
        '本版采用[多视角结构模板工作流](<../../结构搭建说明/结构模板工作流.md>)的**拼接模板**路线。先为每个单体与共用平台分别生成正面、背面、俯视和尺度细节参考，再确定方块平面、柱网、围护与楼梯，最后导出 NBT。五个文件共同构成本站，未额外导出整站文件。',
        '生成概念图时即限制完整包围盒各轴不超过 32 格，计入檐口、柱脚、外梯与支点；使用一格网格、正常两格高门扇、三格宽台阶、柱跨和楼层标高作为尺度参照。此次概念板采用加入明确边界后的修订版，不沿用超出边界的早期构图。图中自动生成的数字仅辅助阅读，实际尺寸与空间以本页 NBT 数据为准。',
        '### 多视角设计依据',
        f'以下是内置图片生成功能制作的设计参考，并非游戏截图或 NBT 渲染。[完整提示词及修订记录](<{ASSET}concept/prompts.json>)保留了各单体的构图、尺度与材料要求。四视图描述同一对象，而不是一张图中的四栋不同建筑。',
    ]
    for i, design in enumerate(DESIGNS):
        r = rows[design['key']]
        sections.extend([
            f"#### {str(i+1).zfill(2) if i < 4 else '基础平台'} · {r['name']}",
            design['form'] + ' ' + design['scale'],
            image(design['key'], 'concept', r['name'] + '多视角概念参考'),
        ])
    sections.extend([
        '### 实际 NBT 外观与尺寸',
        image('overview', 'actual', '五个已交付 NBT 的实际外观总览'),
        '下面的预览从交付 NBT 读取方块、原版模型和纹理绘制，属于离线预览；透明、光照和阴影与游戏可能不同。全套采用 Java 1.21.1 原版方块，家具、库存和业务设备留空。',
        '| 文件 | 模块 | 包围盒 X × Y × Z | 实际预览 |\n| --- | --- | --- | --- |\n' + '\n'.join(f"| `{r['file']}` | {r['name']} | {dimensions(r)} | {views(Path(r['file']).stem)} |" for r in report),
        '### 平面、柱网与标高',
        '坐标均以各 NBT 保存原点为基准，范围包含两端；Y 表示地坪或楼板方块所在层，人员站在其上表面。五个模块的主甲板均为 Y=4，下方为底梁与支点。',
    ])
    for design in DESIGNS[:4]:
        r = rows[design['key']]
        sections.extend([f"**{r['name']}：**{design['layout']}", design['structure']])
    sections.extend([
        '### 材料与概念图转换',
        '| 图中部位 | 实际方块对应 |\n| --- | --- |\n| 深色柱梁、扶壁与吊机支腿 | 深板岩砖、磨制深板岩、磨制玄武岩 |\n| 浅色设备仓、围护与压顶 | 石英砖、平滑石英及其台阶 |\n| 基础、铺地、层间线与灰色屋面 | 石砖、石头、安山岩、磨制安山岩、平滑石头及相应楼梯／台阶 |\n| 蓝色面板与检修棚屋面 | 青色混凝土 |\n| 黄色吊梁、泊位线与警示线 | 黄色陶瓦 |\n| 窗、栏杆、吊索与小灯 | 灰色染色玻璃、铁栏杆、锁链、灯笼 |\n| 平台薄屋面、白色 H | 深板岩瓦台阶、白色混凝土 |',
        '禁用铁块、金块、钻石块、下界合金块、绿宝石块和信标，其余原版材料按参考图选用。不是把同一通用房屋换色：四个专用单体分别以展示墙、吊机院、单坡检修棚和锯齿屋面形成轮廓。',
        '方块化时将连续斜面转换为楼梯或分段坡面，将工事场斜置的概念墙段整理为可拼接的三段正交样墙。概念图中的装饰设备不当作业务设备安装。平台采用 32×32 的完整边界，人员通过后侧齐平接口接路；参考透视中若出现外伸连接段，不计为边界外另附构件。',
        '### 独立共用收发货平台',
        DESIGNS[4]['layout'] + ' ' + DESIGNS[4]['structure'],
        f"本站 `cargo_platform.nbt` 为 **{dimensions(rows['cargo_platform'])}** 格的紧凑版本，功能遵循[共用收发货平台规范](<../../结构搭建说明/共用收发货平台.md>)；不沿用早期 43×35 的通用平面。作业面上方至少二十格净空需由场地保证，模板保存高度十二格并不会清除更高处的外部障碍。右侧两个设备预留区各为 3×4×5 格（X×Y×Z），安装时按实际设备调整朝向及操作空间。",
        '### 功能预留',
        '| 模块 | 预留用途 | 局部坐标 X, Y, Z（含边界） |\n| --- | --- | --- |\n' + '\n'.join(f"| {r['name']} | {reserve['label']} | {xyz(reserve['box'][:3])} → {xyz(reserve['box'][3:])} |" for r in report for reserve in r['reserves']),
        '仅营业屋预留唯一主信息柜；其他单体不增加注册锚点。平台的收货、发货和货柜生成使用同一作业面。预留坐标是空空间建议，未安装服务终端、装卸设备或绑定实例 UUID，不表示任意型号设备已经适配。',
        '### 拼接关系与入口',
        image('assembly_plan', 'actual', '本站五个模块的拼接关系建议'),
        '建议以展示墙营业屋和工事场面向公共主街，检修泊位与返运间在街道另一侧。共用平台放在两者之间，人员由东侧绕行到平台后接口，营业通路无需穿越 H 作业面。图中位置为旋转后包围盒的最小角建议，不是结构方块旋转时的自动定位偏移；道路、短连接段和场地修补在拼装时完成。',
        '| 模块 | 未旋转时入口中心 X, Y, Z | 默认方向 | 地坪／楼板层 |\n| --- | --- | --- | --- |\n' + '\n'.join(f"| {rows[d['key']]['name']} | {xyz(rows[d['key']]['entry'])} | {'南 +Z' if d['key']=='cargo_platform' else '北 -Z'} | {d['levels']} |" for d in DESIGNS),
        '平台后接口为 X=27…31、Z=31，其余模块从前侧接入。主街建议五格宽，建筑间保留三至五格步道及檐口间距；对齐 Y=4 主甲板，营业屋首层一格台阶已包含在模板内。没有写入 Jigsaw，也没有修改自然生成配置。',
        '### 文件交付',
        '五个正式文件位于 `generated/cargoverse/structures/factory/security_works/`，仅交付 NBT，不在存档目录附带说明、备份、清单或脚本。结构方块加载名称如下：',
        '```text\n' + '\n'.join('cargoverse:factory/sky_station/security_works/' + d['key'] for d in DESIGNS) + '\n```',
        '本次覆盖四个专用单体与本站共用平台。模板保存了包围盒内的空气，加载范围需留空；修改后可沿用对应结构名称保存。已完成生成过程的格式、方块状态、尺寸边界及关键通路检查，并进行一次实际 NBT 外观对照；未在游戏中加载验收。游戏内通行、设备适配与最终组合由现场调整。',
    ])
    section = '\n\n'.join(sections)
    current = re.sub(r'<!-- generated-security-templates:start -->.*?<!-- generated-security-templates:end -->', '<!-- generated-security-templates:start -->\n' + section + '\n\n<!-- generated-security-templates:end -->', current, count=1, flags=re.S)
    summary.write_text(current, encoding='utf-8')

    for design in DESIGNS[:4]:
        r = rows[design['key']]
        body = [
            f"# 安防设施集成厂 · {r['name']}",
            '> 已按多视角概念图重制。完整概念板、实际预览、设备预留与拼接关系集中见[总体说明](<00_总体说明.md#主体模板与概念图>)。',
            '## 作用与结构形象', design['purpose'], design['form'],
            '## 实际尺寸与尺度依据',
            '| 项目 | 当前模板 |\n| --- | --- |\n' +
            f"| 模板文件 | `{r['file']}` |\n| 结构 ID | `cargoverse:factory/sky_station/security_works/{design['key']}` |\n| 包围盒 X × Y × Z | {dimensions(r)} 格，含檐口、支点与外梯 |\n| 主入口 | 北侧 -Z；接口中心 {xyz(r['entry'])} |\n| 地坪／楼板方块层 | {design['levels']} |",
            design['scale'],
            '尺寸在概念图生成阶段确定，正常门扇、台阶和柱跨用于读取空间尺度；不通过缩放整栋方块数组适配 32 格边界。',
            '## 平面与柱网', design['layout'],
            '## 外立面与内部预留', design['structure'],
            '基础、柱梁、墙窗、屋面、必要楼梯和外观识别构件已包含；室内陈列、库存和业务设备留空。材料按概念图对应原版方块，仅排除统一规范所列六种禁用方块。设备预留坐标和材料对应见总体说明。',
            '## 与其他模块的连接',
            '旋转时同步转动入口与设备朝向，主甲板对齐 Y=4，并接入站内公共通路。各建筑之间留出三至五格人员路及檐口间距，共用平台只放置一座，不在本单体另设收发货坪。此文件未配置 Jigsaw 或自然生成绑定。',
            '[返回总体说明与全部图片](<00_总体说明.md>) · [结构模板工作流](<../../结构搭建说明/结构模板工作流.md>)',
        ]
        (station / design['page']).write_text('\n\n'.join(body) + '\n', encoding='utf-8')
    print('Updated the station overview and four module pages from the current design and NBT report.')


if __name__ == '__main__':
    main()
