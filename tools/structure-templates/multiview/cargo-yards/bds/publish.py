"""Document BDS annexes, preserving station catalogs and old platform records."""
import json,re,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from publish_manufacturers import TRADE

HERE=Path(__file__).resolve().parent
ASSET='../../../../assets/images/trade_points/common/cargo_yards/bds'
PAGE='../../common/装卸场地/03_BDS_防护式装卸场.md'
SITES={'factory/安防设施集成厂':'已有出售与收购业务，可按两份功能页分别接入。',
       'factory/铁壁防务装备站':'当前仅启用出售方向；卸载场随模板提供，但收购目录为空时仅作预留。',
       'market/边境驻防补给港':'当前仅启用收购方向；装载场随模板提供，但出售目录为空时仅作预留。'}

def append(file,heading,body):
    s=file.read_text(encoding='utf-8')
    if heading not in s:file.write_text(s.rstrip()+'\n\n'+heading+'\n\n'+body.strip()+'\n',encoding='utf-8')

def station(relative,business):
    folder=TRADE/relative
    for unloading,filename in [(False,'03_装载区域结构.md'),(True,'04_卸载区域结构.md')]:
        file=folder/filename;old=file.read_text(encoding='utf-8')
        if '## BDS 独立防护式场地' in old:continue
        name='unloading_yard_01' if unloading else 'loading_yard_01'
        kind='卸载' if unloading else '装载';mark='空心方框（□）' if unloading else '十字（＋）'
        meta=json.loads((HERE/'work'/(name+'.json')).read_text(encoding='utf-8'))
        areas={r['label']:str(tuple(r['box'][:3]))+' → '+str(tuple(r['box'][3:])) for r in meta['reserves']}
        sid=meta['loading_id'];road='X=15…20' if unloading else 'X=9…14'
        style='左侧前低后高的分段护棚与后侧短挑檐' if unloading else '右侧连续护棚与低矮屋顶风帽'
        values={key:re.search(r'^\| '+key+r' \| (.+) \|$',old,re.M).group(1) for key in ['终端','定位点','贸易点']}
        head=old[:old.index('## 结构与设备布置')].replace(
            '> 功能安装设计；本页不新增一座平台，也不表示设备已安装或绑定。',
            '> 已交付 BDS 独立'+kind+'场 NBT；实际设备、点位和绑定留待接入，启用方向仍按本站目录。')
        legacy=old[old.index('## 结构与设备布置'):old.index('## 操作与接入核对')]
        body=f'''## BDS 独立防护式场地

本方向采用 **BDS {kind}场 01**，占地 **30×26 格**，包含 **16×16 露天作业面**。中心为齐平白色{mark}，H 留给降落场；{style}、分段护墙与窄窗端墙体现防护设施轮廓。完整设计见[制造商装卸场说明](<{PAGE}>)。

![BDS 防护式装卸场概念图](<{ASSET}/concept.png>)

![BDS {kind}场实际模板](<{ASSET}/{name}/actual.png>)

| 项目 | 本方向独立模板 |
| --- | --- |
| 结构 ID | `{sid}` |
| 文件尺寸 X × Y × Z | **30×22×26**；实体最高 9 格，保存高度含作业空气 |
| 地坪／设备空间底面 | **Y=1／Y=2** |
| 作业空腔 | **{areas['露天作业空腔']}**，16×20×16，含端点 |
| 设备位 | **{areas['设备位']}**，3×3×5 |
| 操作位 | **{areas['操作位']}**，3×3×5，三格操作进深 |
| 后侧道路接口 | {road}、Z=25，六格宽，地坪 Y=1 |
| 正面台阶接口 | {road}、Z=0 |
| 终端 | {values['终端']} |
| 定位点 | {values['定位点']} |
| 贸易点 | {values['贸易点']} |
| 坐标基准 | 本方向独立 NBT 的局部原点，正面朝 -Z；与原整站和另一方向模板分别记录 |

设备位、操作通路、柱梁、护墙和棚檐均在作业净空之外，设备面板朝人员通道。模板只提供空间，没有实际业务设备、实例 UUID、库存或货柜实体；控制器位置、朝向、模型外伸及偏移按实际安装处理。装载与卸载分别设置范围，并绑定本站同一实例。

```text
{sid}
```

相对存档文件：`generated/cargoverse/structures/common/cargo_yards/bds/{name}.nbt`。场地未自动拼入旧整站；制造与领取服务仍按[货柜生成结构](<02_货柜生成结构.md>)的启用条件和坐标配置，建筑交付不更改收售规则。

## 既有整站与共用平台记录

下方是旧平台的设备与范围记录。采用本页新场地时使用上方局部坐标；继续保留旧平台时沿用其原方案。

<details>
<summary>展开旧平台记录</summary>

{legacy.rstrip()}

</details>

'''
        tail=old[old.index('## 操作与接入核对'):]
        tail=tail.replace('在已有共用区域各完成一次允许方向的交易','在本方向独立场地完成一次允许方向的交易').replace('[共用平台规范]','[既有共用平台记录]')
        file.write_text(head+body+tail,encoding='utf-8')
    file=folder/'00_总体说明.md';s=file.read_text(encoding='utf-8')
    s=s.replace('装载与卸载继续共用本站原航空平台。','既有方案共用本站原航空平台；采用新增 BDS 分离式装卸场时，按两份功能页的新坐标分别接入。')
    s=s.replace('功能结构页是安装与绑定说明，不要求分别导出三份平台 NBT。','功能结构页记录设备安装与绑定；新增 BDS 装载场、卸载场已分别提供独立附属 NBT，生成服务仍按原启用条件配置。')
    file.write_text(s,encoding='utf-8')
    append(file,'## BDS 分离式防护装卸场',f'''已提供[防护式装载场与卸载场](<{PAGE}>)两份独立 NBT，每份占地 **30×26 格**、实体高 **9 格**，包含 **16×16 露天平台**。装载用十字（＋），卸载用空心方框（□），均采用深灰柱墙、绿色檐带与地面操作通道。

![BDS 防护式装卸场概念图](<{ASSET}/concept.png>)

装载场：`cargoverse:common/cargo_yards/bds/loading_yard_01`；卸载场：`cargoverse:common/cargo_yards/bds/unloading_yard_01`。{business}

实际预览、设备位与各自检测坐标见[装载区域结构](<03_装载区域结构.md>)和[卸载区域结构](<04_卸载区域结构.md>)。原整站、共用平台与货柜制造附件保留，新场地按现场布局另行拼接。''')
    append(folder/'01_外观与装饰参考.md','## BDS 防护式装卸场补充',f'''[BDS 独立装载场与卸载场](<{PAGE}>)已交付：每件 30×26 占地、16×16 露天作业面、实体最高 9 格。连续护棚与分段验收棚采用深灰结构、绿色檐带和窄玻璃窗，分段护墙避开飞行接近面；地面中心分别为十字（＋）与空心方框（□）。概念图同步至[总体说明](<00_总体说明.md>)，实际预览与安装坐标见两份装卸功能页。''')

def main():
    for site,business in SITES.items():station(site,business)
    file=TRADE/'common/装卸场地/00_总体说明.md';s=file.read_text(encoding='utf-8')
    row='| 铁壁防务集团（BDS） | [防护式装卸场 01](<03_BDS_防护式装卸场.md>) | `loading_yard_01.nbt` | `unloading_yard_01.nbt` | 两份均为 30×22×26；实体高 9 格，保存高度含作业空气 |'
    if row not in s:
        lines=s.splitlines();i=next(i for i,line in enumerate(lines) if line.startswith('| 云港物流集团'))
        lines.insert(i+1,row);file.write_text('\n'.join(lines)+'\n',encoding='utf-8')
    append(TRADE/'结构搭建说明/README.md','## BDS 防护式装卸附件',
       '[BDS 防护式装卸场](<../common/装卸场地/03_BDS_防护式装卸场.md>)已交付两份独立 NBT：30×26 占地、16×16 露天平台、9 格实体高度，装载十字与卸载空心方框。安防设施集成厂、铁壁防务装备站、边境驻防补给港的总体说明及功能页已同步，原有业务目录保持不变。')
    print('Published BDS concept, actual previews and independent yard coordinates to three stations.')

if __name__=='__main__':main()
