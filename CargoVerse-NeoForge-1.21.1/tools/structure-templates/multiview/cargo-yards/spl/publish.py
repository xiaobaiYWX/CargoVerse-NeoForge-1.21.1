"""Publish SPL annex descriptions without changing trade catalogs or existing structures."""
import re,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from publish_manufacturers import TRADE

ASSET='../../../../assets/images/trade_points/common/cargo_yards/spl'
PAGE='../../common/装卸场地/02_SPL_双层操作装卸场.md'
SITES=['远航货运枢纽','云港民生集配站','天空城综合市场']

def append_section(file,heading,body):
    s=file.read_text(encoding='utf-8')
    if heading in s:return
    file.write_text(s.rstrip()+'\n\n'+heading+'\n\n'+body.strip()+'\n',encoding='utf-8')

def station(name):
    folder=TRADE/'market'/name
    for unloading,filename in [(False,'03_装载区域结构.md'),(True,'04_卸载区域结构.md')]:
        file=folder/filename;old=file.read_text(encoding='utf-8')
        if '## SPL 独立双层操作场' in old:continue
        kind='卸载' if unloading else '装载';short='unloading_yard_01' if unloading else 'loading_yard_01'
        marker='空心方框（□）' if unloading else '十字（＋）'
        sid='cargoverse:common/cargo_yards/spl/'+short
        head=old[:old.index('## 结构与设备布置')]
        head=head.replace('> 功能安装设计；本页不新增一座平台，也不表示设备已安装或绑定。',
                          '> 已提供 SPL 独立'+kind+'场 NBT；二层操作、首层作业，实际设备与定位绑定留待接入。')
        legacy=old[old.index('## 结构与设备布置'):old.index('## 操作与接入核对')]
        values={key:re.search(r'^\| '+key+r' \| (.+) \|$',old,re.M).group(1) for key in ['终端','定位点','贸易点']}
        bounds='(13, 2, 4) → (28, 21, 19)' if unloading else '(3, 2, 4) → (18, 21, 19)'
        device='(2, 8, 11) → (4, 10, 15)' if unloading else '(27, 8, 11) → (29, 10, 15)'
        operator='(6, 8, 11) → (8, 10, 15)' if unloading else '(23, 8, 11) → (25, 10, 15)'
        stair='X=2…4' if unloading else 'X=27…29'
        rear='X=18…23' if unloading else 'X=8…13'
        style='左侧二层操作廊、两段棚顶，下方深灰及橙色货箱' if unloading else '右侧二层操作廊、连续棚顶，下方橙色及浅色货箱'
        body=f'''## SPL 独立双层操作场

采用 **SPL {kind}场 01**，每份占地 **32×28 格**，首层有 **16×16 露天作业面**和齐平白色{marker}。{style}；三格宽、六级外梯连接两层。完整形体与两层平面见[制造商装卸场说明](<{PAGE}>)。

![SPL 双层操作装卸场概念图](<{ASSET}/concept.png>)

![SPL {kind}场实际模板](<{ASSET}/{short}/actual.png>)

| 项目 | 本方向独立场地 |
| --- | --- |
| 结构 ID | `{sid}` |
| 文件尺寸 X × Y × Z | **32×22×28**，实体高 14 格，保存高度含作业空气 |
| 首层地坪／二层楼板 | **Y=1／Y=7** |
| 首层作业空腔 | **{bounds}**，16×20×16，含端点 |
| 二层设备位 | **{device}**，3×3×5 |
| 二层操作位 | **{operator}**，3×3×5 |
| 外梯通行净宽 | {stair}、Z=2…7，六级向 +Z 上行，阶梯 Y=2…7 |
| 后侧道路接口 | {rear}、Z=27，六格宽，地坪 Y=1 |
| 终端 | {values['终端']} |
| 定位点 | {values['定位点']} |
| 贸易点 | {values['贸易点']} |
| 坐标基准 | 本方向独立 NBT 的局部原点，正面朝 -Z；不沿用旧整站坐标 |

**设备从二层 Y=8 开始，货柜检测从首层 Y=2 开始。** 两份模板各自配置范围并绑定本站同一实例，不能将二层操作廊或静态货箱当成检测区。设备面板朝三格宽操作廊；棚顶、栏杆、支柱和楼梯均在作业空腔之外。中心印花、边线及地灯与地坪齐平，H 仅用于降落场。

首层货箱是原版建筑方块组成的布景，没有货柜实体或库存。实际模组设备、控制器、偏移和绑定另行配置；接入该场地不改变上文收售规则，也不新增制造或领取服务。制造与领取继续按[货柜生成结构](<02_货柜生成结构.md>)中的启用条件接入。

```text
{sid}
```

相对存档文件：`generated/cargoverse/structures/common/cargo_yards/spl/{short}.nbt`。本次交付的是独立附属结构，未自动拼入本站整站。

## 既有整站与共用平台记录

以下保留旧设备与共用范围记录；继续使用旧平台时沿用其原坐标，采用本页新独立场地时使用上方新坐标。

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
    s=s.replace('装载与卸载继续共用本站原航空平台。','既有方案共用本站原航空平台；采用新增 SPL 分离式装卸场时，分别按两份功能页的新坐标接入。')
    s=s.replace('装载与卸载始终使用原平台。','既有装卸方案使用原平台；采用新增 SPL 分离式场地时按装卸功能页分别配置。')
    s=s.replace('功能结构页是安装与绑定说明，不要求分别导出三份平台 NBT。','功能结构页记录设备安装与绑定；新增 SPL 装载场、卸载场已分别提供独立附属 NBT，货柜生成仍按原启用条件配置。')
    file.write_text(s,encoding='utf-8')
    business='本站已有出售和收购业务，分别按两份功能页接入。' if name=='云港民生集配站' else '本站无出售规则，装载模板只作空间预留；卸载按现有收购目录启用。'
    append_section(file,'## SPL 分离式双层操作装卸场',f'''已提供[按制造商划分的双层操作装卸场](<{PAGE}>)：装载和卸载各一份 NBT，每份占地 **32×28 格**，包含 **16×16 首层露天作业面**。二层设置设备和操作廊，首层为货箱堆场，六级外梯连接；装载以十字（＋）、卸载以空心方框（□）作为中心标识。

![SPL 装载与卸载场概念图](<{ASSET}/concept.png>)

装载场加载名为 `cargoverse:common/cargo_yards/spl/loading_yard_01`，卸载场为 `cargoverse:common/cargo_yards/spl/unloading_yard_01`。{business} 实际预览与楼层坐标见[装载区域结构](<03_装载区域结构.md>)和[卸载区域结构](<04_卸载区域结构.md>)。

新结构未自动合入原整站，原平台、双层制造附件和圆柱塔台保留。设备高度与作业范围分别记录，生产与领取服务不因新增装卸附件而改变。''')
    append_section(folder/'01_外观与装饰参考.md','## SPL 双层操作装卸场补充',f'''[SPL 装载与卸载场](<{PAGE}>)已分别提供独立 NBT：32×28 占地、16×16 首层露天平台，二层操作廊和首层静态货箱形成物流设施轮廓。深灰柱梁配橙色檐边、白色识别条，纯玻璃屏不混入铁栏。中心分别使用十字（＋）和空心方框（□）；完整概念图同步至[总体说明](<00_总体说明.md>)，实际预览与坐标见两份装卸功能页。''')

def main():
    for name in SITES:station(name)
    file=TRADE/'common/装卸场地/00_总体说明.md';s=file.read_text(encoding='utf-8')
    row='| 云港物流集团（SPL） | [双层操作装卸场 01](<02_SPL_双层操作装卸场.md>) | `loading_yard_01.nbt` | `unloading_yard_01.nbt` | 两份均为 32×22×28；实体高 14 格，保存高度含作业空气 |'
    if row not in s:
        lines=s.splitlines();i=next(i for i,line in enumerate(lines) if line.startswith('| 天穹联合工业'))
        lines.insert(i+1,row);s='\n'.join(lines)+'\n'
    note='SPL 采用首层作业、二层操作的形式：首层地坪 Y=1，二层楼板 Y=7。设备从 Y=8 开始，但作业范围仍从首层 Y=2 开始；不同楼层和模板的坐标不混用。'
    if note not in s:s=s.replace('新系列不自动改写',note+'\n\n新系列不自动改写',1)
    file.write_text(s,encoding='utf-8')
    append_section(TRADE/'结构搭建说明/README.md','## SPL 双层操作装卸附件',
      '[SPL 双层操作装卸场](<../common/装卸场地/02_SPL_双层操作装卸场.md>)已交付两份 NBT。每份占地 32×28、首层露天作业面 16×16；二层操作、下方货箱堆场，中心印花为装载十字与卸载空心方框。三处 SPL 贸易点的总体说明及功能页已同步；运行时业务目录保持原定义。')
    print('Published SPL yard concept, previews and coordinates to three station folders.')

if __name__=='__main__':main()
