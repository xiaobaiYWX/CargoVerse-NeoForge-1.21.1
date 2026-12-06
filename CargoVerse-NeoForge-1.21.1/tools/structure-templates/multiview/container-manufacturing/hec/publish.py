"""Publish only HEC and extend shared indexes without rebuilding the BDS/AUI library."""
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from publish_manufacturers import publish_station,TRADE,DOCS,LIB

INFO={'name':'赫利俄斯能源集团','page':'03_HEC_红檐防护制造场.md','title':'红檐防护制造场','height':13,
      'operator':'(13, 2, 26) → (21, 5, 28)',
      'style':'灰色生产地坪与石砖防护棚，黑石柱架承托连续红色檐口；右后角为独立台基、阶梯挡墙与双排气造型立柱。红色陶瓦在棚檐、墙带、立柱色环和入口灯柱上重复出现，中央保持露天净空。',
      'sites':['factory/工业化学品供应站','factory/净水与环境处理站','factory/赫利俄斯燃料供应站']}

def edit(file,replacements):
    s=file.read_text(encoding='utf-8')
    for before,after in replacements:s=s.replace(before,after)
    file.write_text(s,encoding='utf-8')

def main():
    for site in INFO['sites']:publish_station('hec',INFO,site)
    fuel=TRADE/'factory/赫利俄斯燃料供应站'
    edit(fuel/'02_货柜生成结构.md',[
      ('实际启用制造／领取时配置 1 个生成点；未抽中工坊不额外生成制造设备或服务','每站配置 1 个有效生成点；工坊分支位于附件，装饰分支位于原 H 平台；注册领取不依赖工坊'),
      ('实际抽中工坊时，使用HEC 专用生产附件的 24×24 露天场地；装载与卸载继续使用本站原共用平台','抽中工坊：领取与制造共用 HEC 附件；未抽中：基础领取分时使用原 H 平台，无普通制造'),
      ('本站只在工坊分支中拼接该附件；装饰分支不因此取得制造服务。','本站只在工坊分支中拼接该附件；装饰分支没有普通制造，但现有注册领取继续可用。'),
      ('货柜制造及实际存在的基础领取使用本附件的一处生成点。本站原 H 平台继续承担装载与卸载，两者使用自己的定位点及原共用范围；不再把本页的生成范围写入收发平台定位点。','抽中工坊时，普通制造与基础领取共同使用附件上的一处生成点；未抽中工坊时，仅基础领取继续分时复用原 H 平台。两个分支各配置一处有效生成点，不同时启用两处。装载与卸载始终使用原 H 平台及自己的定位点，不能把附件局部坐标写入原平台范围。'),
      ('## 设备与绑定','''## 未抽中工坊时的基础领取

注册模块不依赖可选工坊。此分支保持原平台的领取安排，不安装本生产附件或普通制造台。

| 项目 | 原平台领取分支 |
| --- | --- |
| 平台结构 ID | `cargoverse:factory/sky_station/fuel_depot/cargo_platform` |
| 平台文件尺寸 | 33×7×30；整站已经包含一座，独立文件仅作同平台编辑组件 |
| 生成范围 | **(28, 5, 3) → (52, 24, 27)**，25×20×25，含端点 |
| 地坪与空气 | 地坪 Y=4，Y=5 为第一层空气 |
| 坐标基准 | **原 `station.nbt` 局部坐标**，与上表附件坐标属于不同原点 |

该范围沿用原功能页的安装初稿；控制器、旋转和世界坐标仍按实际落位配置。领取、装载与卸载分时占用平台，平台未清空时不能生成；不假设自动移柜或排队。

## 设备与绑定''')])
    edit(fuel/'00_总体说明.md',[
      ('货柜生成按启用条件使用本制造商的生产附属结构，装载与卸载继续共用本站原航空平台。','抽中工坊时货柜生成使用 HEC 生产附件，未抽中时基础领取继续分时使用原航空平台；装载与卸载仍共用原平台。')])
    for fn in ('03_装载区域结构.md','04_卸载区域结构.md'):
        edit(fuel/fn,[('货柜生成按[生成结构](<02_货柜生成结构.md>)使用制造商附属场地，两个区域分别配置','抽中工坊时货柜生成使用 HEC 附件，未抽中时基础领取继续分时复用原平台，分支与坐标见[生成结构](<02_货柜生成结构.md>)')])
    edit(fuel/'货柜制造台定义.md',[
      ('材料仍来自玩家背包与快捷栏，收发货继续使用原共用平台。','材料仍来自玩家背包与快捷栏，收发货继续使用原共用平台。抽中工坊时，注册领取与普通制造共同绑定附件上的一处生成点；未抽中时不安装附件，基础领取仍使用原平台的一处生成点，注册权益不随工坊抽取取消。')])
    edit(TRADE/'factory/净水与环境处理站/货柜制造台定义.md',[
      ('空柜出口直达唯一平台，不再建独立污染泊位。','空柜在 HEC 生产附件的露天场地生成，再按现场路线转运至原收发平台；不另建污染收发泊位。')])
    f=LIB/'00_总体说明.md'
    edit(f,[('本批两版均为','当前各版均为'),('两版均提供','各版均提供'),
      ('BDS 与 AUI 是不同外观模板，各站选择对应的一版，不需要把两版放在同一生产场地。','BDS、AUI 与 HEC 是不同外观模板，各站选用所属制造商的一版。'),
      ('生成范围与装卸范围分别设置。','采用附件时生成范围与装卸范围分别设置；燃料供应站未抽中工坊时，基础领取仍分时复用原 H 平台，按本站功能页保留独立注册权益。')])
    s=f.read_text(encoding='utf-8')
    if '| 赫利俄斯能源集团（HEC） |' not in s:
        s=s.replace('\n\n各版均提供','\n| 赫利俄斯能源集团（HEC） | [红檐防护制造场 01](<03_HEC_红檐防护制造场.md>) | 31×22×31；实体高 13 格 | 工业化学品供应站、净水与环境处理站、赫利俄斯燃料供应站 |\n\n各版均提供')
    if 'cargoverse:common/container_manufacturing/hec/open_yard_01' not in s:
        s=s.replace('cargoverse:common/container_manufacturing/aui/open_yard_01\n','cargoverse:common/container_manufacturing/aui/open_yard_01\ncargoverse:common/container_manufacturing/hec/open_yard_01\n')
    f.write_text(s,encoding='utf-8')
    edit(TRADE/'结构搭建说明/README.md',[
      ('BDS／AUI 制造附件','BDS／AUI／HEC 制造附件'),
      ('BDS、AUI 两个制造商系列','BDS、AUI、HEC 三个制造商系列'),
      ('BDS 露天制造场与 AUI 双锯齿顶制造场','BDS 露天制造场、AUI 双锯齿顶制造场与 HEC 红檐防护制造场'),
      ('对应六站的生成结构页已同步','对应九站的生成结构页已同步'),
      ('其余站点按各页现行记录。','其余站点按各页现行记录。燃料供应站未抽中工坊时，基础领取继续分时复用原 H 平台，注册权益不受影响。')])
    edit(DOCS/'10数据包定义与模板/08_货柜制造台/制造服务分布与模块生成方案.md',[
      ('BDS／AUI','BDS／AUI／HEC'),('BDS 与 AUI 附件','BDS、AUI 与 HEC 附件'),
      ('六站的生成页','九站的生成页'),
      ('其余站点尚未迁移时沿用原功能页。','其余站点尚未迁移时沿用原功能页。HEC 燃料站仅在工坊分支安装生产附件；未抽中时，注册领取继续分时使用原 H 平台，每个分支只启用一处生成点。')])
    print('Published HEC module and three station pages, preserving fuel registration fallback; extended indexes to nine sites.')

if __name__=='__main__':main()
