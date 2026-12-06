"""Publish DMC geometry and material mapping, retaining business and legacy records."""
import json,re,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from publish_manufacturers import TRADE

HERE=Path(__file__).resolve().parent
ASSET='../../../../assets/images/trade_points/common/cargo_yards/dmc'
PAGE='../../common/装卸场地/04_DMC_矿务转运装卸场.md'
SITES=['factory/重工材料与矿机厂','factory/矿物分选精炼站','resource/深岩露天矿站']

def append(file,heading,body):
    s=file.read_text(encoding='utf-8')
    if heading not in s:file.write_text(s.rstrip()+'\n\n'+heading+'\n\n'+body.strip()+'\n',encoding='utf-8')

def station(relative):
    folder=TRADE/relative
    for unloading,filename in [(False,'03_装载区域结构.md'),(True,'04_卸载区域结构.md')]:
        file=folder/filename;old=file.read_text(encoding='utf-8')
        if '## DMC 独立矿务转运场' in old:continue
        name='unloading_yard_01' if unloading else 'loading_yard_01'
        kind='卸载' if unloading else '装载';mark='空心方框（□）' if unloading else '十字（＋）'
        meta=json.loads((HERE/'work'/(name+'.json')).read_text(encoding='utf-8'))
        areas={r['label']:str(tuple(r['box'][:3]))+' → '+str(tuple(r['box'][3:])) for r in meta['reserves']}
        sid=meta['loading_id'];road='X=18…23' if unloading else 'X=8…13';stairs='X=3…5' if unloading else 'X=26…28'
        style='左侧两级操作台、前低后高铜棚、短风道及后侧空炼药锅与切石机' if unloading else '右侧两级操作台、连续铜棚及后侧样本槽与砂轮'
        values={key:re.search(r'^\| '+key+r' \| (.+) \|$',old,re.M).group(1) for key in ['终端','定位点','贸易点']}
        head=old[:old.index('## 结构与设备布置')].replace(
            '> 功能安装设计；本页不新增一座平台，也不表示设备已安装或绑定。',
            '> 已交付 DMC 独立'+kind+'场 NBT；首层作业、侧台操作，模组设备与实例绑定留待接入。')
        legacy=old[old.index('## 结构与设备布置'):old.index('## 操作与接入核对')]
        body=f'''## DMC 独立矿务转运场

本方向采用 **DMC {kind}场 01**，占地 **32×28 格**，包含 **16×16 露天作业面**。中心为齐平白色{mark}，H 仅用于降落场。{style}；黑色框架与局部黄黑警戒线体现 DMC 识别。完整材料对应表和坐标见[制造商装卸场说明](<{PAGE}>)。

![DMC 矿务转运装卸场概念图](<{ASSET}/concept.png>)

![DMC {kind}场实际模板](<{ASSET}/{name}/actual.png>)

| 项目 | 本方向独立模板 |
| --- | --- |
| 结构 ID | `{sid}` |
| 文件尺寸 X × Y × Z | **32×22×28**；实体高 {meta['physical_height']} 格，保存高度含作业空气 |
| 首层地坪／侧台地坪 | **Y=1／Y=3**，相差两格 |
| 首层作业空腔 | **{areas['露天作业空腔']}**，16×20×16，含端点 |
| 侧台设备位 | **{areas['设备位']}**，3×3×5 |
| 侧台操作位 | **{areas['操作位']}**，3×3×5 |
| 两级台阶 | {stairs}、Z=2…3，阶梯 Y=2…3，三格净宽，朝 +Z 上行 |
| 后侧道路接口 | {road}、Z=27，六格宽，地坪 Y=1 |
| 正面台阶接口 | {road}、Z=0 |
| 终端 | {values['终端']} |
| 定位点 | {values['定位点']} |
| 贸易点 | {values['贸易点']} |
| 坐标基准 | 本方向独立 NBT 的局部原点，正面朝 -Z；与另一份场地、制造附件及旧整站分别记录 |

**作业空气从首层 Y=2 开始，设备与操作空间从侧台 Y=4 开始。** 两份场地分别配置检测范围，并绑定本站同一实例。人员沿地面三格通路到前侧台阶，再进入操作台；设备控制面朝人员操作位，棚顶、灯具和外露工具均避开中央作业净空。

凝灰岩砖墙用于细护栏，磨制黑石墙用于灯柱；蛙明灯、末地烛和保持点亮的铜灯分别承担场地照明、棚下照明和入口指示，涂蜡铜格栅用于检修边带与屏面。砂轮、切石机或炼药锅保留其原版交互，不代表已安装贸易点业务设备，也不附带库存。

```text
{sid}
```

相对存档文件：`generated/cargoverse/structures/common/cargo_yards/dmc/{name}.nbt`。本次没有写入模组设备、控制器偏移、UUID 或货柜实体；实际朝向与绑定另行配置。收售资源保持上文定义，制造及领取服务仍按[货柜生成结构](<02_货柜生成结构.md>)安排。

## 既有整站与共用平台记录

下方保留旧平台的设备与范围记录；使用本次独立场地时按上方新坐标接入，不能把操作台标高或旧整站原点混入检测范围。

<details>
<summary>展开旧平台记录</summary>

{legacy.rstrip()}

</details>

'''
        tail=old[old.index('## 操作与接入核对'):]
        tail=tail.replace('在已有共用区域各完成一次允许方向的交易','在本方向独立场地完成一次允许方向的交易').replace('[共用平台规范]','[既有共用平台记录]')
        file.write_text(head+body+tail,encoding='utf-8')
    file=folder/'00_总体说明.md';s=file.read_text(encoding='utf-8')
    s=s.replace('装载与卸载继续共用本站原航空平台。','既有方案共用本站原航空平台；采用新增 DMC 分离式装卸场时，按两份功能页的新坐标分别接入。')
    s=s.replace('装载与卸载仍使用原平台。','既有装卸方案使用原平台；采用新增 DMC 分离式场地时，分别按装卸功能页配置。')
    s=s.replace('功能结构页是安装与绑定说明，不要求分别导出三份平台 NBT。','功能结构页记录设备安装与绑定；新增 DMC 装载场、卸载场已分别提供独立附属 NBT，生成服务仍按原启用条件配置。')
    file.write_text(s,encoding='utf-8')
    append(file,'## DMC 分离式矿务装卸场',f'''已提供[矿务转运装载场与卸载场](<{PAGE}>)两份独立 NBT，每份占地 **32×28 格**、含 **16×16 露天平台**，装载场实体高 11 格、卸载场高 12 格。侧台比作业面高两格，三格宽台阶连接；中心分别使用十字（＋）与空心方框（□）。

![DMC 矿务转运装卸场概念图](<{ASSET}/concept.png>)

按图使用凝灰岩砖墙、黑石墙细柱、铜格栅和铜板棚顶，配合蛙明灯、末地烛与铜灯；后側外露工具保留原版交互。详细的“部位—材料—状态”对应关系、实际预览及平面见制造商说明。

装载场：`cargoverse:common/cargo_yards/dmc/loading_yard_01`；卸载场：`cargoverse:common/cargo_yards/dmc/unloading_yard_01`。本站两种交易方向按既有资源规则启用，接入坐标见[装载区域结构](<03_装载区域结构.md>)和[卸载区域结构](<04_卸载区域结构.md>)。

原整站、共用平台与货柜制造附件保留；新场地按现场布局拼接，不因建筑交付改变制造或领取资格。''')
    append(folder/'01_外观与装饰参考.md','## DMC 矿务转运装卸场补充',f'''[DMC 独立装卸场](<{PAGE}>)已交付两份 NBT：32×28 占地、16×16 首层露天面，侧边两级操作台与短铜棚构成矿务转运设施。实际使用凝灰岩砖墙护栏、黑石墙灯柱、铜格栅及三类光源，中心分别为十字（＋）与空心方框（□）。概念图同步至[总体说明](<00_总体说明.md>)，材料对应表、实际展示和平面见制造商说明，接入信息见装卸功能页。''')

def main():
    for site in SITES:station(site)
    file=TRADE/'common/装卸场地/00_总体说明.md';s=file.read_text(encoding='utf-8')
    row='| 深岩矿业集团（DMC） | [矿务转运装卸场 01](<04_DMC_矿务转运装卸场.md>) | `loading_yard_01.nbt` | `unloading_yard_01.nbt` | 两份均为 32×22×28；实体高 11／12 格，侧台高两格 |'
    if row not in s:
        lines=s.splitlines();i=next(i for i,line in enumerate(lines) if line.startswith('| 铁壁防务集团'))
        lines.insert(i+1,row);file.write_text('\n'.join(lines)+'\n',encoding='utf-8')
    append(TRADE/'结构搭建说明/README.md','## DMC 矿务转运装卸附件',
       '[DMC 矿务转运装卸场](<../common/装卸场地/04_DMC_矿务转运装卸场.md>)已交付两份独立 NBT：32×28 占地、16×16 露天平台，操作台抬高两格。材料对应表落实墙类细构件、铜格栅、不同光源和外露原版功能方块；三处 DMC 贸易点总体说明及装卸页已同步。')
    print('Published DMC material mapping, concept, previews and local coordinates to three stations.')

if __name__=='__main__':main()
