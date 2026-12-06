"""Publish DMC's elevated gallery without inventing a refinery manufacturing service."""
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from publish_manufacturers import publish_station,TRADE,DOCS,LIB

INFO={'name':'深岩矿业集团','page':'05_DMC_二层监控制造场.md','title':'二层监控制造场','height':14,
      'operator':'(13, 2, 26) → (20, 4, 29)，首层操作位',
      'style':'平整地面生产场后方为连续深色框架，首层安装制造设备，二层布置开放操作台和玻璃控制室。右侧两格净宽外梯直接连接梯顶平台与控制室东侧入口；黄色用于柱脚、栏杆柱和黄黑地面警戒，玻璃内不混入铁栅栏。',
      'sites':['factory/重工材料与矿机厂','resource/深岩露天矿站']}

def edit(file,replacements):
    s=file.read_text(encoding='utf-8')
    for a,b in replacements:s=s.replace(a,b)
    file.write_text(s,encoding='utf-8')

def main():
    for site in INFO['sites']:
        publish_station('dmc',INFO,site)
        folder=TRADE/site
        edit(folder/'02_货柜生成结构.md',[
          ('**31 × 22 × 31**','**32 × 22 × 31**'),
          ('| 设备操作空间 |','| 首层操作空间 |'),
          ('| 坐标基准 |','| 二层楼板与操作台 | 楼板 Y=7，比地坪高六格；开放操作台 X=2…12、Z=26…29 |\n| 控制室操作位 | (14, 8, 28) → (25, 10, 29)，12×3×2；东侧入口 X=26、Z=28…29 |\n| 外梯 | X=29…30、Z=19…24，六级朝 +Z 上行，阶梯 Y=2…7；护栏在 X=28、31 |\n| 坐标基准 |'),
          ('屋顶、框架、灯具和边栏位于生成空腔之外。','制造台保持在首层，二层控制室只提供后续操作布置空间，不自动增加远程控制功能。屋顶、框架、楼梯、灯具和边栏位于生成空腔之外。')])
        edit(folder/'货柜制造台定义.md',[
          ('仅设计文档，运行时 JSON 和 NBT 尚未接入。','制造方案仍为设计文档；DMC 附属 NBT 已交付，运行时 JSON、整站拼装与设备绑定尚未接入。'),
          ('机器预留 5×4×6，另设操作位与 24×24 露天生产面；','机器在首层预留 5×4×6，另设地面操作位、二层控制室和 24×24 平整露天生产面；')])
    mine=TRADE/'resource/深岩露天矿站'
    edit(mine/'02_货柜生成结构.md',[
      ('实际启用制造／领取时配置 1 个生成点；未抽中工坊不额外生成制造设备或服务','每站配置 1 个有效生成点；工坊分支位于 DMC 附件，未抽中时位于原 H 平台，注册领取不依赖工坊'),
      ('实际抽中工坊时，使用DMC 专用生产附件的 24×24 露天场地；装载与卸载继续使用本站原共用平台','抽中工坊时领取与制造共用 DMC 附件；未抽中时基础领取分时使用原 H 平台，无普通制造'),
      ('本站只在工坊分支中拼接该附件；装饰分支不因此取得制造服务。','本站只在工坊分支中拼接该附件；未抽中时没有普通制造，现有注册领取继续可用。'),
      ('货柜制造及实际存在的基础领取使用本附件的一处生成点。本站原 H 平台继续承担装载与卸载，两者使用自己的定位点及原共用范围；不再把本页的生成范围写入收发平台定位点。','抽中工坊时，领取与制造共用附件的一处生成点；未抽中时，仅基础领取分时复用原 H 平台。每个分支只启用一处生成点。装载与卸载始终使用原 H 平台和各自定位点，不能把附件局部坐标写入原平台范围。'),
      ('## 设备与绑定','''## 未抽中工坊时的基础领取

现有注册模块不参加工坊抽取。此分支不安装生产附件或制造台，基础领取沿用原平台安排。

| 项目 | 原平台领取分支 |
| --- | --- |
| 平台结构 ID | `cargoverse:resource/sky_station/deepcore_mine/cargo_platform` |
| 文件尺寸 X × Y × Z | 36×12×35；整站已含一座，独立文件仅为同平台编辑组件 |
| 领取生成范围 | (43, 10, 4) → (67, 29, 28)，25×20×25，含端点 |
| 地坪与空气 | 地坪 Y=9，Y=10 为第一层空气 |
| 坐标基准 | **原 `station.nbt` 局部坐标**，与上文附件坐标不是同一原点 |

范围沿用原功能页安装初稿，超出原平台保存高度的空间、实际控制器与世界坐标按现场配置。领取与装卸分时占用平台，不假设自动移柜或排队。

## 设备与绑定''')])
    edit(mine/'00_总体说明.md',[
      ('货柜生成按启用条件使用本制造商的生产附属结构，装载与卸载继续共用本站原航空平台。','抽中工坊时领取与制造使用 DMC 生产附件，未抽中时基础领取继续分时复用原 H 平台；装载与卸载仍使用原平台。')])
    for fn in ('03_装载区域结构.md','04_卸载区域结构.md'):
        edit(mine/fn,[('货柜生成按[生成结构](<02_货柜生成结构.md>)使用制造商附属场地，两个区域分别配置','抽中工坊时货柜生成使用 DMC 附件，未抽中时基础领取继续分时复用原平台，分支与坐标见[生成结构](<02_货柜生成结构.md>)')])
    edit(mine/'货柜制造台定义.md',[
      ('机库边的耐磨内衬架与岩芯小柜桌相邻，但各自用途明确；装饰候选为钻具棚、矿务值班间和支护材料棚。','沿机库道路接入 DMC 二层监控制造场：首层设备区预留实际制造台与内衬操作位置，二层控制室用于后续操作布置，成品在平地露天场生成。装饰候选仍为钻具棚、矿务值班间和支护材料棚。'),
      ('材料仍来自玩家背包与快捷栏，收发货继续使用原共用平台。','材料仍来自玩家背包与快捷栏，收发货继续使用原共用平台。抽中工坊时，注册领取与制造共用附件生成点；未抽中时基础领取仍在原平台，注册权益不受影响。')])
    edit(TRADE/'factory/重工材料与矿机厂/货柜制造台定义.md',[
      ('矿机总装棚侧设重型框架工位，另有小型稀材缓冲衬装配台；二者通过共用实际制造台表达，背部大吊具为静态布景。','从矿机总装棚侧接入 DMC 二层监控制造场。首层共用一台实际制造台，并预留重型框架与稀材内衬操作位置；二层控制室和开放平台俯瞰生产场，内部设备后续安装。')])
    # D02 has no manufacturing or registration: reference the look only, preserving
    # its entire existing platform record and service conditions.
    refinery=TRADE/'factory/矿物分选精炼站'
    f=refinery/'02_货柜生成结构.md';s=f.read_text(encoding='utf-8')
    section='''## DMC 通用附属结构风格参考

同制造商已提供[二层监控制造场 01](<../../common/货柜生产附属结构/05_DMC_二层监控制造场.md>)：32×31 格占地，24×24 平地生产场，首层设备区与二层控制平台通过右侧外梯连接。

![DMC 通用制造附件概念图](<../../../../assets/images/trade_points/common/container_manufacturing/dmc/open_yard_01/concept.png>)

![DMC 通用制造附件实际 NBT](<../../../../assets/images/trade_points/common/container_manufacturing/dmc/open_yard_01/actual.png>)

**本站仅引用外观风格，不默认安装生产附件，不配置制造台或新增生成点。** 本站仍无普通制造和基础领取；上文原平台记录继续用于空间安排，不能把同制造商的模板交付视为制造服务已经接入。若后续采用其控制平台造型作为检修布景，仍不获得业务功能。

'''
    if '## DMC 通用附属结构风格参考' not in s:s=s.replace('## 设备与绑定',section+'## 设备与绑定')
    f.write_text(s,encoding='utf-8')
    f=refinery/'货柜制造台定义.md';s=f.read_text(encoding='utf-8')
    if '二层监控制造场' not in s:s=s.replace('[返回贸易点总体说明]','DMC [二层监控制造场](<../../common/货柜生产附属结构/05_DMC_二层监控制造场.md>)已作为同制造商外观参考归档；本站不安装其制造设备或新增服务。\n\n[返回贸易点总体说明]')
    f.write_text(s,encoding='utf-8')
    f=LIB/'00_总体说明.md';s=f.read_text(encoding='utf-8')
    s=s.replace('当前各版均为 31×31 格','现有模板为 31×31 格，DMC 版为容纳独立侧梯采用 32×31 格')
    row='| 深岩矿业集团（DMC） | [二层监控制造场 01](<05_DMC_二层监控制造场.md>) | 32×22×31；实体高 14 格 | 重工材料与矿机厂、深岩露天矿站；矿物分选精炼站仅风格参考 |'
    if row not in s:s=s.replace('\n\n各版均提供','\n'+row+'\n\n各版均提供')
    sid='cargoverse:common/container_manufacturing/dmc/open_yard_01'
    if sid not in s:s=s.replace('cargoverse:common/container_manufacturing/hri/open_yard_01\n','cargoverse:common/container_manufacturing/hri/open_yard_01\n'+sid+'\n')
    s=s.replace('BDS、AUI、HEC 与 HRI 是不同外观模板','BDS、AUI、HEC、HRI 与 DMC 是不同外观模板')
    s=s.replace('燃料供应站与地平线野外科考站未抽中工坊时','燃料供应站、地平线野外科考站与深岩露天矿站未抽中工坊时')
    s=s.replace('各版按自己的设备标高接入，不能套用同一套 Y 坐标。','DMC 版生产与设备地坪 Y=1、二层操作楼板 Y=7。各版按自己的设备标高接入，不能套用同一套 Y 坐标。')
    s=s.replace('建筑存在不代表设备已绑定。','建筑存在不代表设备已绑定。矿物分选精炼站不提供制造，仅同步外观参考。')
    f.write_text(s,encoding='utf-8')
    edit(TRADE/'结构搭建说明/README.md',[
      ('BDS／AUI／HEC／HRI 制造附件','BDS／AUI／HEC／HRI／DMC 制造附件'),
      ('BDS、AUI、HEC、HRI 四个制造商系列','BDS、AUI、HEC、HRI、DMC 五个制造商系列'),
      ('HEC 红檐防护制造场与 HRI 下沉观察制造场','HEC 红檐防护制造场、HRI 下沉观察制造场与 DMC 二层监控制造场'),
      ('均为 31×31 格占地、24×24 格户外生产面','水平占地不超过 32×32 格，均保留 24×24 格户外生产面'),
      ('对应十二站的生成结构页已同步；','五个制造商的相关生成结构页已同步，矿物分选精炼站仅引用风格；'),
      ('燃料供应站与地平线野外科考站未抽中工坊时','燃料供应站、地平线野外科考站与深岩露天矿站未抽中工坊时'),
      ('HRI 版高台比生产面高两格，设备标高按本站生成页设置。','HRI 版高台比生产面高两格；DMC 版设备在首层，二层操作楼板高六格。设备标高按本站生成页设置。')])
    edit(DOCS/'10数据包定义与模板/08_货柜制造台/制造服务分布与模块生成方案.md',[
      ('BDS／AUI／HEC／HRI ','BDS／AUI／HEC／HRI／DMC '),
      ('BDS、AUI、HEC 与 HRI 附件','BDS、AUI、HEC、HRI 与 DMC 附件'),
      ('均为 31×31 格水平占地、24×24 格露天生产面','水平占地不超过 32×32 格，均保留 24×24 格露天生产面'),
      ('十二站的生成页已同步结构与坐标','相关站点生成页已同步结构与坐标，矿物分选精炼站仅引用风格'),
      ('HEC 燃料站与 HRI 野外科考站仅在工坊分支安装生产附件','HEC 燃料站、HRI 野外科考站与 DMC 露天矿站仅在工坊分支安装生产附件'),
      ('其他模板不可直接套用该标高。','其他模板不可直接套用该标高。DMC 版将操作台与控制室升至 Y=7，实际制造台仍位于 Y=1 首层地坪上。')])
    print('Published DMC to two manufacturing sites and one reference-only site; mine registration preserved, no new refinery service.')

if __name__=='__main__':main()
