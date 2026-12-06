"""Publish SPL's elevated production volume, preserving optional registration fallback."""
import re,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from publish_manufacturers import publish_station,TRADE,DOCS,LIB,ASSET

PAGE='08_SPL_双层物流制造场.md'
INFO={'name':'云港物流集团','page':PAGE,'title':'双层物流制造场','height':13,
      'operator':'(15, 2, 25) → (20, 5, 29)，首层 6×4×5 操作位',
      'style':'首层为柱网承托的开放物流作业区，两只静态货运箱体、木托盘和矮工作台位于通道之外；实际制造台与操作位预留在首层后侧。二层设置完整的 24×24 露天生产面，以右侧两格宽侧梯连接。深灰柱梁配灰色地坪，橙色边带与白色柱身标记体现 SPL 风格。',
      'sites':['market/远航货运枢纽','market/云港民生集配站']}

def edit(file,replacements):
    s=file.read_text(encoding='utf-8')
    for a,b in replacements:s=s.replace(a,b)
    file.write_text(s,encoding='utf-8')

def main():
    for site in INFO['sites']:
        publish_station('spl',INFO,site);folder=TRADE/site
        edit(folder/'02_货柜生成结构.md',[
          ('SPL 专用生产附件的 24×24 露天场地','SPL 专用生产附件二层的 24×24 露天场地'),
          ('**31 × 22 × 31**','**32 × 29 × 31**'),
          ('| 生产平面 |','| 二层生产平面 |'),
          ('**(4, 2, 1) → (27, 21, 24)**','**(4, 9, 1) → (27, 28, 24)**'),
          ('| 地坪 | Y=1；Y=2 为第一层空气，地板与齐平标记不计入检测体积 |','| 二层生产地坪 | **Y=8，Y=9 为检测空腔第一层空气**；地板与齐平标记不计入检测体积 |\n| 首层设备地坪 | **Y=1，Y=2 为设备空气第一层**；设备与二层生成范围采用不同标高 |'),
          ('Z=0、X=13…18','Z=0、X=15…20'),
          ('X=0、Z=13…16，四格宽，含石阶；沿边侧路线进入设备棚','X=0、Z=7…10，四格宽，含石阶；沿 X=2…4 的侧通路进入设备区'),
          ('| 坐标基准 |','| 两层连接 | 侧梯 X=29…30、Z=17…23，七级上行 Y=2…8；梯顶经 X=28、Z=25…27 连入二层后通路 |\n| 坐标基准 |'),
          ('屋顶、框架、灯具和边栏位于生成空腔之外。','首层屋面即二层生产楼板；柱梁在检测空腔下方，二层上方完全露天，灯具、边栏与侧梯均退出生成空腔。'),
          ('定位点控制器需放在检测体积外，制造台朝向与实际占地后续按设备模型落实。','定位点控制器放在检测体积外并配置二层范围；首层制造台绑定该生成点，朝向与占地按实际模型落实。装饰货柜与托盘均为静态原版布景，不带货柜实体或库存。侧梯用于人员通行，不提供自动升降或移柜。')])
        f=folder/'货柜制造台定义.md';s=f.read_text(encoding='utf-8')
        s=s.replace('仅设计文档，运行时 JSON 和 NBT 尚未接入。','制造目录仍为设计文档；SPL 附属 NBT 已交付，整站拼装、运行时 JSON 与业务绑定尚未接入。',1)
        description=('在港务调度楼侧接入 SPL 双层物流制造场。首层预留共用制造台与操作位，两侧静态货柜和托盘表现周转作业；二层露天平台生成成品，SPL 与 AUI 合作目录保持原定义。' if '远航' in site else '营业区道路接入 SPL 双层物流制造场。工坊分支在首层配置制造设备和操作位，二层露天生成成品；原值班亭、空包装棚和休息廊继续作为无制造的装饰候选。')
        s=re.sub(r'(## 建筑、生成与交付\n\n)[^\n]+',lambda m:m.group(1)+description,s,count=1)
        s=s.replace('机器预留 5×4×6，另设操作位与 24×24 露天生产面；','机器位于首层 Y=1 地坪，预留 5×4×6 并另设操作位；24×24 露天生产面位于二层 Y=8，生成空气从 Y=9 开始；')
        f.write_text(s,encoding='utf-8')
    civic=TRADE/'market/云港民生集配站'
    edit(civic/'02_货柜生成结构.md',[
      ('实际启用制造／领取时配置 1 个生成点；未抽中工坊不额外生成制造设备或服务','每站只配置 1 个有效生成点；工坊分支使用 SPL 二层场地，未抽中时注册领取仍使用原 H 平台'),
      ('实际抽中工坊时，使用SPL 专用生产附件二层的 24×24 露天场地；装载与卸载继续使用本站原共用平台','抽中工坊时领取与制造共用 SPL 二层场地；未抽中时基础领取分时使用原 H 平台，无普通制造'),
      ('本站只在工坊分支中拼接该附件；装饰分支不因此取得制造服务。','本站只在工坊分支拼接该附件；未抽中时没有普通制造，基础领取继续可用。'),
      ('货柜制造及实际存在的基础领取使用本附件的一处生成点。本站原 H 平台继续承担装载与卸载，两者使用自己的定位点及原共用范围；不再把本页的生成范围写入收发平台定位点。','抽中工坊时，基础领取与普通制造共用附件二层的一处生成点。未抽中时仅基础领取分时复用原 H 平台。每个分支只配置一处有效生成点，装载与卸载继续使用原 H 平台各自的定位点。'),
      ('## 设备与绑定','''## 未抽中工坊时的基础领取

此分支不安装 SPL 生产附件或制造台，注册权益独立保留，领取分时使用原 H 平台。

| 项目 | 原平台领取分支 |
| --- | --- |
| 平台结构 ID | `cargoverse:market/sky_station/civic_distribution/cargo_platform` |
| 文件尺寸 X × Y × Z | 35×10×35；整站已含一座，独立文件仅为同平台编辑组件 |
| 领取生成范围 | (5, 6, 4) → (29, 31, 28)，25×26×25，含端点 |
| 地坪与空气 | 地坪 Y=5，Y=6 为第一层空气 |
| 坐标基准 | **原 station.nbt 的局部坐标**，与附属模板不是同一个原点 |

范围保留原功能页的安装记录，实际落位及超出原保存高度的净空由现场安排。领取与装卸分时使用，平台占用时不生成。

## 设备与绑定''')])
    edit(civic/'00_总体说明.md',[
      ('货柜生成按启用条件使用本制造商的生产附属结构，装载与卸载继续共用本站原航空平台。','抽中工坊时领取与制造使用 SPL 二层生产附件，未抽中时基础领取继续分时复用原 H 平台；装载与卸载始终使用原平台。')])
    for fn in ('03_装载区域结构.md','04_卸载区域结构.md'):
        edit(civic/fn,[('货柜生成按[生成结构](<02_货柜生成结构.md>)使用制造商附属场地，两个区域分别配置','抽中工坊时货柜生成使用 SPL 二层附件，未抽中时基础领取继续分时复用原平台，按[生成结构](<02_货柜生成结构.md>)分别配置')])
    edit(civic/'货柜制造台定义.md',[
      ('材料仍来自玩家背包与快捷栏，收发货继续使用原共用平台。','材料仍来自玩家背包与快捷栏，收发货继续使用原共用平台。抽中工坊时领取与制造共用附件二层生成点；未抽中时注册领取仍分时使用原平台，不新增普通制造。')])
    edit(TRADE/'market/远航货运枢纽/02_货柜生成结构.md',[
      ('货柜制造及实际存在的基础领取使用本附件的一处生成点。','货柜制造使用本附件二层的一处生成点；本站没有注册领取，不增加基础货柜发放。')])
    a=f'{ASSET}/spl/open_yard_01';market=TRADE/'market/天空城综合市场'
    f=market/'02_货柜生成结构.md';s=f.read_text(encoding='utf-8')
    section=f'''## SPL 制造商附属模板参考

![SPL 双层物流制造场概念图](<{a}/concept.png>)

![SPL 双层物流制造场实际模板](<{a}/actual.png>)

同制造商已提供[双层物流制造场 01](<../../common/货柜生产附属结构/{PAGE}>)：32×31 格占地，一层操作与物流布景，二层为 24×24 露天场地。共享加载名称为 `cargoverse:common/container_manufacturing/spl/open_yard_01`，文件尺寸 32×29×31，实体高 13 格。

**本站仅引用物流风格，不安装生产附件或新增制造、注册领取服务。** 保留原公共作业平台与坐标；静态货柜、托盘与橙白标记可以用于外观设计，不构成实际货柜实体或业务设备。

'''
    if '## SPL 制造商附属模板参考' not in s:s=s.replace('## 设备与绑定',section+'## 设备与绑定',1)
    f.write_text(s,encoding='utf-8')
    f=market/'货柜制造台定义.md';s=f.read_text(encoding='utf-8')
    note=f'外观可参考[SPL 双层物流制造场](<../../common/货柜生产附属结构/{PAGE}>)的物流道具与橙白标识；本站不安装生产附件或增加服务。\n\n'
    if note not in s:s=s.replace('[返回贸易点总体说明]',note+'[返回贸易点总体说明]',1)
    f.write_text(s,encoding='utf-8')
    f=LIB/'00_总体说明.md';s=f.read_text(encoding='utf-8')
    row=f'| 云港物流集团（SPL） | [双层物流制造场 01](<{PAGE}>) | 32×29×31；实体高 13 格 | 远航货运枢纽、云港民生集配站；天空城综合市场仅风格参考 |\n'
    if row not in s:s=s.replace('\n\n各版均提供','\n'+row+'\n各版均提供',1)
    s=s.replace('DMC 与 VBS 含独立侧梯，采用 32×31 格','DMC、VBS 与 SPL 含独立侧梯，采用 32×31 格')
    s=s.replace('保存高度包含二十格净空，不代表棚顶高二十二格。','保存高度包含二十格生产净空；SPL 将生产面抬至二层，因此保存高度为 29 格，其余版为 22 格，均不代表实际建筑高度。')
    s=s.replace('各版按自己的设备标高接入','SPL 首层设备地坪 Y=1，二层生产地坪 Y=8、检测空气 Y=9…28。各版按自己的设备与生产标高接入')
    sid='cargoverse:common/container_manufacturing/spl/open_yard_01'
    if sid not in s:s=s.replace('cargoverse:common/container_manufacturing/rex/open_yard_01\n','cargoverse:common/container_manufacturing/rex/open_yard_01\n'+sid+'\n',1)
    s=s.replace('BDS、AUI、HEC、HRI、DMC、VBS 与 REX','BDS、AUI、HEC、HRI、DMC、VBS、REX 与 SPL')
    s=s.replace('矿物分选精炼站、旧世珍品商馆和远界异常交换站不提供制造','矿物分选精炼站、旧世珍品商馆、远界异常交换站和天空城综合市场不提供制造')
    s=s.replace('燃料供应站、地平线野外科考站与深岩露天矿站未抽中工坊时','燃料供应站、地平线野外科考站、深岩露天矿站与云港民生集配站未抽中工坊时')
    f.write_text(s,encoding='utf-8')
    shared=[TRADE/'结构搭建说明/README.md',DOCS/'10数据包定义与模板/08_货柜制造台/制造服务分布与模块生成方案.md']
    for f in shared:
        edit(f,[
          ('BDS／AUI／HEC／HRI／DMC／VBS／REX','BDS／AUI／HEC／HRI／DMC／VBS／REX／SPL'),
          ('BDS、AUI、HEC、HRI、DMC、VBS、REX 七个','BDS、AUI、HEC、HRI、DMC、VBS、REX、SPL 八个'),
          ('BDS、AUI、HEC、HRI、DMC、VBS 与 REX','BDS、AUI、HEC、HRI、DMC、VBS、REX 与 SPL'),
          ('七个制造商','八个制造商'),
          ('VBS 绿植高台制造场与 REX 露天修补制造场','VBS 绿植高台制造场、REX 露天修补制造场与 SPL 双层物流制造场'),
          ('矿物分选精炼站、旧世珍品商馆和远界异常交换站仅引用风格','矿物分选精炼站、旧世珍品商馆、远界异常交换站和天空城综合市场仅引用风格'),
          ('燃料供应站、地平线野外科考站与深岩露天矿站未抽中工坊时','燃料供应站、地平线野外科考站、深岩露天矿站与云港民生集配站未抽中工坊时'),
          ('HEC 燃料站、HRI 野外科考站与 DMC 露天矿站仅在工坊分支','HEC 燃料站、HRI 野外科考站、DMC 露天矿站与 SPL 民生集配站仅在工坊分支'),
          ('其余制造商模板后续制作，未迁移站点仍按现有记录。','八个制造商系列模板均已提供，未安装附件或仅引用风格的站点仍按现有记录。')])
        s=f.read_text(encoding='utf-8')
        note='SPL 采用双层附件：首层设备地坪 Y=1，二层生产地坪 Y=8，生成范围为 (4, 9, 1) → (27, 28, 24)，文件高 29 格；首层物流箱体均为静态布景。远航货运枢纽按固定工坊接入，云港民生集配站保留可选工坊与独立注册权益，天空城综合市场仅引用风格。'
        if note not in s:
            if f.name=='README.md':s=s.replace('设备标高按本站生成页设置。',note+'设备与生产标高按本站生成页设置。')
            else:s=s.replace('另外两站仅引用回收修补风格，不新增制造或注册。','另外两站仅引用回收修补风格，不新增制造或注册。'+note)
        f.write_text(s,encoding='utf-8')
    print('Published SPL upper-deck production: fixed/optional/style-only sites; registration fallback preserved.')

if __name__=='__main__':main()
