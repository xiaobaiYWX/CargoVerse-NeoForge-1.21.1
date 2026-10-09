"""Classify the approved BDS module and publish the new AUI module to six station pages."""
from pathlib import Path
import json,re

HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[4]
DOCS=ROOT/'CargoVerse-Docs/docs'
TRADE=DOCS/'10数据包定义与模板/07_贸易点'
LIB=TRADE/'common/货柜生产附属结构'
ASSET='../../../../assets/images/trade_points/common/container_manufacturing'
MAKERS={
 'bds':{'name':'铁壁防务集团','page':'01_BDS_露天制造场.md','title':'露天制造场','height':10,'operator':'(11, 2, 26) → (17, 5, 28)',
        'style':'沿用首版已认可的深灰框架、绿色铜棚顶、外围护栏与黄黑警戒线；本次归入 BDS 系列，未重新改变其方块形体。',
        'sites':['factory/铁壁防务装备站','factory/安防设施集成厂','market/边境驻防补给港']},
 'aui':{'name':'天穹联合工业','page':'02_AUI_双锯齿顶制造场.md','title':'双锯齿顶制造场','height':14,'operator':'(14, 2, 26) → (21, 5, 28)',
        'style':'浅灰生产地坪与白色实体框架，后侧为两段同向锯齿采光顶；操作侧设连续玻璃挡风屏。青色在檐口、入口、边线与标识墙重复出现，主体仍以功能性浅色建材为主。',
        'sites':['factory/标准建材装配港','factory/通用机电装备厂','factory/飞艇总装与航修港']}}

def library():
    bdsfile=LIB/MAKERS['bds']['page']
    source=bdsfile if bdsfile.exists() else LIB/'00_总体说明.md'
    text=source.read_text(encoding='utf-8')
    text=text.replace('# 通用货柜生产附属结构','# BDS · 露天货柜制造场 01',1)
    text=text.replace('为不同贸易点复用的货柜制造场地。首版采用**露天制造场＋后部设备棚**，以独立拼接 NBT 交付；不附属于某个制造商。后续可在保持生产空间与接合尺寸的基础上增加其他外观版本。','本模板归入**铁壁防务集团（BDS）**系列，供铁壁防务装备站、安防设施集成厂与边境驻防补给港按各自制造服务条件使用。沿用已认可的首版实体、概念图与预览，当前按制造商目录归档；边境驻防补给港仍为可选工坊。')
    text=text.replace('没有固定制造商品牌色','本次按深灰构件与绿色铜棚顶的既有外观归入 BDS，黄黑标记承担作业警戒')
    text=text.replace('common/container_manufacturing/open_yard_01','common/container_manufacturing/bds/open_yard_01')
    text=text.replace('此前各站功能页记录的“生成与收发共用原平台”仍是既有方案；本次没有批量改动各站 NBT、运行时数据或绑定。选用这一附属模块的站点，再按实际落位更新其货柜生成结构页与点位坐标。固定、可选和无制造站仍按各自服务安排决定是否安装。','BDS 三站的“货柜生成结构”已同步为本制造场方案；装载与卸载继续使用各站已有共用 H 平台。本次只归档附属模板及更新安装设计，没有将其合入既有整站 NBT，也没有写入实际设备、点位或运行时绑定。固定与可选工坊安排继续按各站制造服务定义执行。')
    text=text.replace('[返回结构搭建说明]', '[制造商模板总览](<00_总体说明.md>) · [返回结构搭建说明]') if '[制造商模板总览]' not in text else text
    bdsfile.write_text(text,encoding='utf-8')
    a=f'{ASSET}/aui/open_yard_01'
    (LIB/MAKERS['aui']['page']).write_text(f'''# AUI · 双锯齿顶货柜制造场 01

供**天穹联合工业（AUI）**旗下贸易点复用的独立生产附属模板。标准建材装配港和通用机电装备厂按必需工坊接入，飞艇总装与航修港按其可选工坊条件接入；建筑复用不改变制造目录、材料来源或出现概率。

## 概念与形体

![AUI 货柜制造场：主参考图与俯视](<{a}/concept.png>)

本版先生成一张完整模块参考板，再按可辨柱跨、生产面及设备空间落实方块模型。后部由两段同向锯齿采光顶组成；左侧设备跨完全开敞，右侧操作跨保留玻璃挡风屏。外围采用浅色柱脚、连续玻璃护栏、短灯柱和前方六格接合口，与 BDS 铜顶重框架版形成不同轮廓。见[原始提示词](<{a}/concept_prompt.txt>)。

主体选用磨制安山岩、平滑石、石英砖和平滑石英，玻璃独立连续填充；青色用于檐口、入口柱、地面短线、灯座和标识墙，白色框架保持真实承托。海晶灯设置在独立灯柱顶部或棚顶支座下，不截断承重柱梁。大面积地坪保持浅灰，中央没有 H 标识或装饰性设备。

全部采用 Minecraft Java 1.21.1 原版方块，不使用铁块、金块、钻石块、下界合金块、绿宝石块或信标。玻璃中不混入铁栏杆；锯齿顶采用有连续背衬的实块与半砖收边。

## 实际模板

![AUI 双锯齿顶制造场：实际 NBT](<{a}/actual.png>)

![AUI 制造场：设备位、生产面与接口](<{a}/plan.png>)

展示图从最终交付 NBT 和原版模型、纹理离线绘制，不是游戏截图。导出后仅生成这组展示，没有反复读回校检和修改结构。

## 尺寸与接口

| 项目 | 模板局部坐标／尺寸 |
| --- | --- |
| 文件尺寸 X × Y × Z | **31 × 22 × 31** |
| 水平占地 | **31 × 31 格**，包含全部棚顶、灯具和接合构件 |
| 实体高度 | 14 格；保存高度包含生产面上方空气 |
| 地坪 | Y=1；Y=2 起为空气 |
| 户外生产面 | X=4…27、Z=1…24，**24 × 24 格** |
| 生成净空 | (4, 2, 1) → (27, 21, 24)，**24 × 20 × 24** |
| 制造台设备位 | (4, 2, 25) → (8, 5, 30)，**5 × 4 × 6** |
| 棚下操作位 | (14, 2, 26) → (21, 5, 28)，**8 × 4 × 3** |
| 后部双锯齿棚 | X=0…23、Z=25…30，完全位于生产净空之外 |
| 正面主接合口 | Z=0、X=13…18，六格宽，地坪 Y=1 |
| 左侧人员入口 | X=0、Z=13…16，四格宽，含侧向石阶 |
| 左侧人员路线 | X=1…3，沿生产面外缘进入后部服务带 |

坐标均以本附属模板的包围盒最小角为原点，正面朝向 -Z；与 BDS 版共用生产面、设备位、地坪和主要接合口。操作空间和棚架形体不同，不能把 BDS 棚下坐标全部照搬到 AUI 版。

设备位后方不封墙或栏杆，确保六格深度完整可用。上方屋面、边灯、玻璃围护均不进入生产体积；地面边线与转角标记齐平。NBT 保存二十格生产净空，拼装时为整个包围盒保留独立占位，并对齐邻接道路地坪；不通过空气覆盖其他建筑来接合。

## 加载与安装边界

```text
cargoverse:common/container_manufacturing/aui/open_yard_01
```

相对存档目录：`generated/cargoverse/structures/common/container_manufacturing/aui/open_yard_01.nbt`。

本次交付一份可在同制造商站点复用的 NBT，未合并进各站原整站文件。模板不包含业务设备、货柜实体、测试 UUID、生成点绑定或拼图池配置；制造台、生成点控制器及设备朝向后续按实际模型安装，控制器位于检测空腔外。

按各站启用条件配置一处货柜生成点；实际存在的注册终端与制造台共同绑定该点。收发货仍使用各站原有共用 H 平台，不能把附属场地自动视为第二座装卸平台。货柜生成后如何搬运到收发区由现场运输安排，模板不提供自动移柜机制。

[制造商模板总览](<00_总体说明.md>) · [结构搭建说明](<../../结构搭建说明/README.md>)
''',encoding='utf-8')
    (LIB/'00_总体说明.md').write_text('''# 按制造商划分的货柜生产附属结构

货柜生产附件按制造商风格制作，同制造商的贸易点复用一份模板，再按各站功能安装设备。每版均以约 24×24 格露天生产面为核心，水平包围盒控制在 32×32 以内；本批两版均为 31×31 格。

| 制造商 | 当前模板 | NBT 尺寸 X × Y × Z | 适用贸易点 |
| --- | --- | --- | --- |
| 铁壁防务集团（BDS） | [露天制造场 01](<01_BDS_露天制造场.md>) | 31×22×31；实体高 10 格 | 铁壁防务装备站、安防设施集成厂、边境驻防补给港 |
| 天穹联合工业（AUI） | [双锯齿顶制造场 01](<02_AUI_双锯齿顶制造场.md>) | 31×22×31；实体高 14 格 | 标准建材装配港、通用机电装备厂、飞艇总装与航修港 |

两版均提供 24×20×24 的生产空腔、5×4×6 的制造台设备预留、外围人员路线和六格宽主接合口。保存高度包含二十格净空，不代表棚顶高二十二格。

本批直接加载名称：

```text
cargoverse:common/container_manufacturing/bds/open_yard_01
cargoverse:common/container_manufacturing/aui/open_yard_01
```

首版已归入 BDS 子目录，当前以制造商目录中的名称加载。BDS 与 AUI 是不同外观模板，各站选择对应的一版，不需要把两版放在同一生产场地。

各站的 `02_货柜生成结构.md` 已同步本制造商模板的概念图、实物展示、坐标和接入方式。固定／可选工坊、基础货柜领取权益与制造目录继续由各站服务定义决定；建筑存在不代表设备已绑定。

制造场是独立生产附件，原有航空收发平台继续用于收货与发货。附属模板尚未合入现有整站 NBT，实际落位、旋转和点位偏移由现场安装记录；生成范围与装卸范围分别设置。结构目录仅交付 NBT，概念和说明使用文档资产的相对链接。

[结构搭建说明](<../../结构搭建说明/README.md>) · [贸易点目录](<../../README.md>)
''',encoding='utf-8')
    oldreport=HERE/'work/report.json'
    if oldreport.exists():
        r=json.loads(oldreport.read_text(encoding='utf-8'));r['manufacturer']='bds'
        r['loading_id']='cargoverse:common/container_manufacturing/bds/open_yard_01'
        oldreport.write_text(json.dumps(r,ensure_ascii=False,indent=2),encoding='utf-8')

def publish_station(maker,info,relative):
    site=TRADE/relative;file=site/'02_货柜生成结构.md';old=file.read_text(encoding='utf-8')
    optional='概率配套工坊' in old
    head=old[:old.index('## 场地与结构')]
    head=head.replace('> 功能安装设计；本轮未修改平台 NBT 或设备绑定。生成服务按下列制造／注册条件启用。',f'> 已配套 {maker.upper()} 制造商系列的独立货柜生产附属 NBT；实际落位、设备与绑定后续配置。本站制造与注册的启用条件按下文保留。')
    where=f'{maker.upper()} 专用生产附件的 24×24 露天场地；装载与卸载继续使用本站原共用平台'
    if optional:where='实际抽中工坊时，使用'+where
    head=head.replace('与装载、卸载分时共用本站唯一平台；工坊内部不设第二块场地',where)
    if optional:head=head.replace('本站配置 1 个生成点；实际存在的注册终端／制造台各绑定此点','实际启用制造／领取时配置 1 个生成点；未抽中工坊不额外生成制造设备或服务')
    a=f'{ASSET}/{maker}/open_yard_01'
    req='本站按必需业务组件拼接该制造附件。' if not optional else '本站只在工坊分支中拼接该附件；装饰分支不因此取得制造服务。'
    body=f'''## 场地与结构

采用**{info['name']}（{maker.upper()}）· {info['title']} 01**，同制造商站点共用一份模板。{req}原有整站文件尚未合入本附件，需以主接合口另行连接到站内道路；不直接覆盖原收发平台。

![{maker.upper()} 制造附件概念图](<{a}/concept.png>)

![{maker.upper()} 制造附件实际 NBT](<{a}/actual.png>)

{info['style']} 图片资产集中存放，由各站引用；完整平面、材料与提示词见[制造商模板说明](<../../common/货柜生产附属结构/{info['page']}>)。

| 项目 | 本站采用的附属模板 |
| --- | --- |
| 结构 ID | `cargoverse:common/container_manufacturing/{maker}/open_yard_01` |
| 模板尺寸 X × Y × Z | **31 × 22 × 31**；实体高 {info['height']} 格，上部为空气净空 |
| 生产平面 | X=4…27、Z=1…24，**24×24** |
| 生成检测空腔 | **(4, 2, 1) → (27, 21, 24)**，含端点，24×20×24 |
| 地坪 | Y=1；Y=2 为第一层空气，地板与齐平标记不计入检测体积 |
| 制造台设备位 | (4, 2, 25) → (8, 5, 30)，5×4×6 |
| 设备操作空间 | {info['operator']} |
| 正面主接口 | Z=0、X=13…18，六格宽；邻接道路对齐 Y=1 地坪 |
| 左侧人员入口 | X=0、Z=13…16，四格宽，含石阶；沿边侧路线进入设备棚 |
| 坐标基准 | 本附属 `open_yard_01.nbt` 的局部坐标，不是原整站坐标或世界坐标 |

屋顶、框架、灯具和边栏位于生成空腔之外。设备位保留完整后缘，不用围栏封掉安装深度。定位点控制器需放在检测体积外，制造台朝向与实际占地后续按设备模型落实。

当前 NBT 只提供原版建筑与地面标识，不含模组终端、生成点、货柜实体、测试 UUID 或拼图绑定。现场需记录本附件原点、旋转以及控制器位置，再计算点位偏移；不能将上述局部坐标当成已完成配置。

## 与收发平台的分工

货柜制造及实际存在的基础领取使用本附件的一处生成点。本站原 H 平台继续承担装载与卸载，两者使用自己的定位点及原共用范围；不再把本页的生成范围写入收发平台定位点。

成品生成后，按现场运输方式移到收发区域或驶离，不假设自动移柜、自动排队或额外产生货物。本站原平台形体与记录仍见[外观参考](<01_外观与装饰参考.md>)、[装载结构](<03_装载区域结构.md>)和[卸载结构](<04_卸载区域结构.md>)。

## 设备与绑定

制造台、实际存在的注册终端与生成点绑定本站同一实例 UUID；业务终端指向同一个生成点 ID。装载、卸载终端仍绑定同一实例，使用各自装卸点。

点位偏移按目标原点减控制器位置计算，每轴 -64..64，范围每轴 1..32。检测空腔须为空气且能容纳目标货柜；后续配置以旋转和落位后的世界范围为准。保存二十格空气不能代替相邻建筑、地形与现场点位的实际安排。

## 加载与接入状态

```text
cargoverse:common/container_manufacturing/{maker}/open_yard_01
```

相对存档文件：`generated/cargoverse/structures/common/container_manufacturing/{maker}/open_yard_01.nbt`。

{req}模板已提供，现场安装与功能接入尚未完成；本轮未改造原整站 NBT、运行时 JSON 或业务绑定。制造目录、繁荣门槛、材料消耗和可选工坊概率仍按[本站制造台定义](<货柜制造台定义.md>)执行。

[总体说明](<00_总体说明.md>) · [外观参考](<01_外观与装饰参考.md>) · [装载区域](<03_装载区域结构.md>) · [卸载区域](<04_卸载区域结构.md>) · [制造商模板总览](<../../common/货柜生产附属结构/00_总体说明.md>)
'''
    file.write_text(head+body,encoding='utf-8')
    # Only update directly conflicting descriptions; economic values and placement coordinates remain.
    overview=site/'00_总体说明.md';s=overview.read_text(encoding='utf-8')
    s=s.replace('功能页描述实际设备及可用条件，三项作业分时复用本站唯一共用平台。','功能页描述实际设备及可用条件；货柜生成按启用条件使用本制造商的生产附属结构，装载与卸载继续共用本站原航空平台。')
    overview.write_text(s,encoding='utf-8')
    for filename in ('03_装载区域结构.md','04_卸载区域结构.md'):
        f=site/filename;s=f.read_text(encoding='utf-8')
        s=s.replace('装载点与卸载点分别配置但指向同一世界范围；生成点按需分时复用，不增加第二处作业面','装载点与卸载点分别配置但指向本站同一收发范围；货柜生成按[生成结构](<02_货柜生成结构.md>)使用制造商附属场地，两个区域分别配置')
        f.write_text(s,encoding='utf-8')
    f=site/'货柜制造台定义.md';s=f.read_text(encoding='utf-8')
    s=s.replace('不同站点不套用统一外壳，按本站空间确定尺寸；','同制造商站点复用当前已交付的生产附件，按本站空间选择落位；')
    s=re.sub(r'建议模块路径 `[^`]+/manufacturing_workshop\.nbt`，当前仅为制作目标。[^\n]+',
      f'当前附属模板为 `common/container_manufacturing/{maker}/open_yard_01.nbt`，已交付独立 NBT，尚未合入本站整站文件。机器预留 5×4×6，另设操作位与 24×24 露天生产面；安装坐标见[本站货柜生成结构](<02_货柜生成结构.md>)。材料仍来自玩家背包与快捷栏，收发货继续使用原共用平台。',s)
    f.write_text(s,encoding='utf-8')

def shared_notes():
    f=TRADE/'结构搭建说明/README.md';s=f.read_text(encoding='utf-8')
    s=s.replace('货柜生成点本身不是制造台，外观车间也不自带制造功能。工坊采用','货柜生成点本身不是制造台，外观车间也不自带制造功能。已提供 BDS、AUI 两个制造商系列的独立生产附件，对应站点生成范围按各自功能页设置。工坊采用')
    s=s.replace('营业与主信息柜仍在原站内空间，三个功能页共同指向同一作业面。','营业与主信息柜仍在原站内空间。装载与卸载共用原平台；已有 BDS／AUI 制造附件的站点，生成页指向独立生产场地，其余站点按各页现行记录。')
    s=s.replace('已提供首版露天制造场：31×31 格占地，24×24 格户外生产面，后侧预留制造台设备与操作空间。它是可独立拼接的生产附件，采用中性材料，不增加第二座收发停机坪。选用独立生产场地的站点，按实际落位另行更新生成点安排；既有站点的绑定不因通用模板交付自动改变。','已按制造商提供 BDS 露天制造场与 AUI 双锯齿顶制造场，均为 31×31 格占地、24×24 格户外生产面，后侧预留制造台与操作空间。对应六站的生成结构页已同步；固定／可选工坊安排保持原定义。附件用于生产，原 H 平台继续收发货；既有绑定不因模板交付自动改变。')
    f.write_text(s,encoding='utf-8')
    f=DOCS/'10数据包定义与模板/08_货柜制造台/制造服务分布与模块生成方案.md';s=f.read_text(encoding='utf-8')
    s=s.replace('不再给所有工坊统一套一个 25×12×21 外壳。每站以功能和现有建筑确定接口及场地，可用柜亭、侧房、封装附舱或重型装配棚。','工坊外观按制造商系列划分，已经交付的 BDS 与 AUI 附件由各自旗下贸易点复用，均为 31×31 格水平占地、24×24 格露天生产面，保留六格宽主接口。其余制造商模板后续制作，未迁移站点仍按现有记录。')
    s=s.replace('制造台仍预留至少 5×4×6 的设备与操作空间，按实际模型朝向复核；用具、架体、隔离墙均位于唯一平台的生成净空以外。附楼只增加服务设备，不另造收发或生成平台；柜亭、资料室、备件棚等装饰候选没有制造、修柜、消毒或回收能力。','制造台至少预留 5×4×6 的设备空间并另设操作位置，按实际模型朝向安装；用具、架体、隔离墙位于生成净空之外。BDS／AUI 已交付方案在附属模块内提供独立生产空地，原共用 H 平台保留收发用途；其余站点尚未迁移时沿用原功能页。柜亭、资料室、备件棚等装饰候选没有制造、修柜、消毒或回收能力。')
    s=s.replace('结构路径继续为 **大类/具体贸易点/manufacturing_workshop.nbt**，装饰候选在同一目录。新模块名称和接口是设计建议，不代表已有 NBT 已改造。既有整站和手工平台需按实际空间选择嵌入或外接，不能直接加载一个统一棚子覆盖。','制造商共享模板路径为 `common/container_manufacturing/<制造商>/open_yard_01.nbt`，详见[附属模板总览](<../07_贸易点/common/货柜生产附属结构/00_总体说明.md>)。BDS／AUI 六站的生成页已同步结构与坐标；这些 NBT 尚未合入既有整站，实际拼图池、落位与业务设备另行配置。装饰候选可以继续使用站点目录，同一随机池内按接口匹配，不将生产附件直接覆盖原收发平台。')
    f.write_text(s,encoding='utf-8')

def main():
    library()
    for maker,info in MAKERS.items():
        for site in info['sites']:publish_station(maker,info,site)
    shared_notes()
    print('Published BDS classification, AUI template and six station generation pages; updated directly conflicting descriptions only.')

if __name__=='__main__':main()
