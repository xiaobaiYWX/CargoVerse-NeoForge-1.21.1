"""Publish separate AUI yard coordinates while retaining existing station-platform history."""
import re,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from publish_manufacturers import TRADE

ASSET='../../../../assets/images/trade_points/common/cargo_yards/aui'
PAGE='../../common/装卸场地/01_AUI_分离式装卸场.md'
SITES=['factory/标准建材装配港','factory/通用机电装备厂','factory/飞艇总装与航修港']

def edit(file,replacements):
    s=file.read_text(encoding='utf-8')
    for a,b in replacements:s=s.replace(a,b)
    file.write_text(s,encoding='utf-8')

def station(relative):
    folder=TRADE/relative
    for unloading,filename in ((False,'03_装载区域结构.md'),(True,'04_卸载区域结构.md')):
        file=folder/filename;old=file.read_text(encoding='utf-8')
        if '## AUI 独立场地模板' in old:continue
        kind='卸载' if unloading else '装载';name='unloading_yard_01' if unloading else 'loading_yard_01'
        sid=f'cargoverse:common/cargo_yards/aui/{name}'
        head=old[:old.index('## 结构与设备布置')]
        head=head.replace('> 功能安装设计；本页不新增一座平台，也不表示设备已安装或绑定。','> 2026-09-30：已提供 AUI 独立'+kind+'场 NBT；与另一方向分开布置，原整站未自动改造，设备与定位点尚待接入。')
        legacy=old[old.index('## 结构与设备布置'):old.index('## 操作与接入核对')]
        terminal=re.search(r'^\| 终端 \| (.+) \|$',old,re.M).group(1)
        point=re.search(r'^\| 定位点 \| (.+) \|$',old,re.M).group(1)
        station_id=re.search(r'^\| 贸易点 \| (.+) \|$',old,re.M).group(1)
        bounds='(8, 2, 2) → (23, 21, 17)' if unloading else '(4, 2, 2) → (19, 21, 17)'
        device='(1, 2, 8) → (3, 4, 12)' if unloading else '(24, 2, 8) → (26, 4, 12)'
        operator='(5, 2, 8) → (7, 4, 12)' if unloading else '(20, 2, 8) → (22, 4, 12)'
        entrance='X=13…18' if unloading else 'X=9…14'
        marker='空心方框（□）' if unloading else '十字（＋）'
        layout='左侧 L 形设备棚、短隔挡和后侧玻璃挡风屏，地面货流箭头从作业面指向站内道路' if unloading else '右侧高低双棚，地面货流箭头从后侧站内道路指向作业面'
        body=f'''## AUI 独立场地模板

采用 **AUI {kind}场 01**，与另一方向分别加载、分别设置作业范围。每件占地 **28×24**，包含 **16×16** 露天平台、齐平{marker}标识、设备带和人员连接；{layout}。完整概念图、两份平面与材料记录见[制造商装卸场说明](<{PAGE}>)。

> 概念图保留初版形体，交付模板的中心印花已按用途替换；以以下实际预览为准，H 仅用于降落场。

![AUI 分离式装卸场概念图](<{ASSET}/concept.png>)

![AUI {kind}场实际模板](<{ASSET}/{name}/actual.png>)

| 项目 | 本方向独立模板 |
| --- | --- |
| 结构 ID | `{sid}` |
| 文件尺寸 X × Y × Z | **28×22×24**；实体高 {8 if unloading else 9} 格，保存高度含作业空气 |
| 露天作业面 | **16×16 格**，地坪 Y=1 |
| 检测范围 | **{bounds}**，含端点，16×20×16；Y=2 为第一层空气 |
| 设备位 | {device}，3×3×5 |
| 操作位 | {operator}，3×3×5，三格操作进深 |
| 后侧接口 | {entrance}、Z=23，六格宽，地坪 Y=1 |
| 终端 | {terminal} |
| 定位点 | {point} |
| 贸易点 | {station_id} |
| 坐标基准 | **本方向独立 NBT 的局部原点**，不是另一份场地或原整站坐标 |

设备侧向布置，控制面朝人员通道；实际模组设备和模型外伸后续安装。棚檐、灯具与围栏都在作业空腔之外。{marker}、边线和地灯与地坪齐平；公共路线从后侧接口沿外围进入，不穿过正在作业的货柜。

装载点、卸载点分别指向各自场地，绑定同一贸易点实例；二者不再共用新模板的一个检测范围。控制器放在检测体积外，按实际落位与旋转配置偏移。货柜生成继续按[生成结构](<02_货柜生成结构.md>)配置生产附件，制造与注册能力不因装卸场存在而增加。

```text
{sid}
```

相对存档文件：`generated/cargoverse/structures/common/cargo_yards/aui/{name}.nbt`。独立模板已交付，尚未合入本站原整站，也未配置实际业务设备、实例 UUID 或定位点。

## 既有整站与共用平台记录

本站旧 NBT 和已摆放平台没有随新模板交付自动改变。以下仅保留旧设备与共用范围记录，旧平台继续使用时沿用原方案；改用上述独立场地后按各自新坐标接入。

<details>
<summary>展开旧平台记录</summary>

{legacy.rstrip()}

</details>

'''
        tail=old[old.index('## 操作与接入核对'):]
        tail=tail.replace('在已有共用区域各完成一次允许方向的交易','在本方向独立场地完成一次允许方向的交易')
        tail=tail.replace('[共用平台规范]','[既有共用平台记录]')
        file.write_text(head+body+tail,encoding='utf-8')
    file=folder/'00_总体说明.md';s=file.read_text(encoding='utf-8')
    section=f'''## AUI 分离式装卸场地

已提供[按制造商划分的独立装卸场](<{PAGE}>)：装载、卸载各一份 NBT，每份占地 28×24 格并包含 16×16 露天平台。装载场中心使用十字（＋），卸载场中心使用空心方框（□），H 留给降落场。青色、浅灰和白色沿用 AUI 识别，设备侧棚采用不同布局。

> 概念图保留初版形体，H 印花已在交付模板中替换；最新标识见装卸功能页的实际预览。

![AUI 装载与卸载场概念图](<{ASSET}/concept.png>)

装载场使用 `cargoverse:common/cargo_yards/aui/loading_yard_01`，卸载场使用 `cargoverse:common/cargo_yards/aui/unloading_yard_01`。实际预览、设备位与各自检测范围见[装载区域结构](<03_装载区域结构.md>)和[卸载区域结构](<04_卸载区域结构.md>)。新模板尚未拼入旧整站，现有平台与货柜生产附件不自动覆盖，本站资源目录及服务条件保持原定义。
'''
    if '## AUI 分离式装卸场地' not in s:s=s.rstrip()+'\n\n'+section
    file.write_text(s,encoding='utf-8')
    file=folder/'01_外观与装饰参考.md';s=file.read_text(encoding='utf-8')
    note=f'## 独立装卸场补充\n\nAUI 已新增[分离式装载场与卸载场](<{PAGE}>)，每份总占地 28×24 格、作业面 16×16 格；中心标识为装载十字（＋）、卸载空心方框（□），H 仅用于降落场。概念图在[总体说明](<00_总体说明.md>)同步，实际模型与接口见两份装卸功能页。当前整站及旧共用平台保持原资产记录，独立场地按现场布局另行拼接。\n'
    if '## 独立装卸场补充' not in s:s=s.rstrip()+'\n\n'+note
    file.write_text(s,encoding='utf-8')

def main():
    for site in SITES:station(site)
    # Scope the older shared-platform standard explicitly, without erasing stored designs.
    policy=TRADE/'结构搭建说明/共用收发货平台.md';s=policy.read_text(encoding='utf-8')
    note='> **适用范围更新（2026-09-30）：**本页保留既有共用平台资产及安装记录。新制作的[制造商装卸场地系列](<../common/装卸场地/00_总体说明.md>)采用装载、卸载分别交付，每份 16×16 露天平台、总占地不超过 32×32；下文“一处共用平台”等规则不套用于该新系列。新装载场以十字（＋）标识，卸载场以空心方框（□）标识，H 仅用于降落场；下文的共用 H 平台为历史设计记录。存量整站和手工修改的平台不自动重制。'
    if note not in s:s=s.replace('# 共用收发货平台\n','# 共用收发货平台\n\n'+note+'\n',1)
    policy.write_text(s,encoding='utf-8')
    workflow=TRADE/'结构搭建说明/结构模板工作流.md';s=workflow.read_text(encoding='utf-8')
    note='> **装卸附属模板更新（2026-09-30）：**按制造商新制装卸场地时，装载场和卸载场必须分为两份独立 NBT，各有 16×16 露天作业面，总水平占地各不超过 32×32。装载场使用齐平十字（＋），卸载场使用齐平空心方框（□）；H 仅用于降落场。各自保留设备位、人员通路与飞行净空。两份模板可在一张统一参考板内设计，分别落地和配置定位范围。本文其他“一处共用平台”要求仅对应既有整站方案，新系列按[装卸场地规范](<../common/装卸场地/00_总体说明.md>)执行，不自动修改旧结构。'
    if note not in s:s=s.replace('\n\n新建与重制','\n\n'+note+'\n\n新建与重制',1)
    workflow.write_text(s,encoding='utf-8')
    file=TRADE/'结构搭建说明/README.md';s=file.read_text(encoding='utf-8')
    s=s.replace('每站必须有一处实际收发共用平台，包含 H 标识、设备空间、人员连接和飞行净空。','每站必须有实际收发作业设施，包含用途明确的地面标识、设备空间、人员连接和飞行净空。装载场用十字（＋），卸载场用空心方框（□），H 仅用于降落场。既有整站保留共用平台；2026-09-30 起新制的制造商装卸附属模板采用装载、卸载两个独立场地，各有 16×16 露天作业面、总占地不超过 32×32。')
    s=s.replace('每站目录保留 `cargo_platform.nbt`；整站已含平台时不重复放置。','既有共用模板在各站目录保留 `cargo_platform.nbt`；新系列通过 `common/cargo_yards/<制造商>/` 分别交付两个模板。整站已含的旧平台不因新模板自动覆盖。')
    s=s.replace('装载与卸载共用原平台；已有','既有整站装载与卸载共用原平台；采用新分离式模板时分别设置范围，见两份装卸功能页。已有',1)
    note='[制造商装卸场地](<../common/装卸场地/00_总体说明.md>)已提供 AUI 装载场和卸载场两份独立 NBT：每件 28×24 格占地、16×16 露天平台；中心印花为装载十字、卸载空心方框。装载使用右侧高低双棚，卸载使用左侧 L 形棚，各自有三格操作通道。AUI 三站的总体说明与装卸页已同步；旧整站、生产附件和运行时业务数据未自动改造。'
    if note not in s:s=s.replace('## 通用附属模板\n','## 通用附属模板\n\n'+note+'\n',1)
    file.write_text(s,encoding='utf-8')
    edit(TRADE/'README.md',[
      ('每站保留一处实际共用平台，生成、装载、卸载按业务分时使用。','既有整站保留共用平台；新增[制造商装卸场地](<common/装卸场地/00_总体说明.md>)将装载、卸载分开交付，货柜生成按各站生产附件安排。'),
      ('每个贸易点实例都必须实际配置一座收发共用停机坪，未在单体描述中重复列出也不能省略。平台可包含在整站 NBT 中，或以独立模块拼装；每站收货与发货共用这一处实际平台。','每个贸易点实例必须实际配置收发作业面，未在单体描述中重复列出也不能省略。既有整站可沿用一座共用停机坪；新制造商装卸场地系列采用两份独立模板，各自包含 16×16 露天平台，水平占地各不超过 32×32。平台可包含在整站 NBT 中，或以独立模块拼装；分离式场地分别设置装载、卸载范围，地面中心分别采用十字（＋）与空心方框（□）；H 仅用于降落场。')])
    print('Published AUI loading/unloading yards to three stations; scoped old shared-platform rules to existing assets.')

if __name__=='__main__':main()
