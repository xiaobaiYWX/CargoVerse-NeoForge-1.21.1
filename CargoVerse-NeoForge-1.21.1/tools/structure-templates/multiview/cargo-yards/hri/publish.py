"""Complete the manufacturer-yard series and preserve HRI workshop branches."""
import json,re,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from publish_manufacturers import TRADE

HERE=Path(__file__).resolve().parent
ASSET='../../../../assets/images/trade_points/common/cargo_yards/hri'
PAGE='../../common/装卸场地/08_HRI_观察高台装卸场.md'
SITES={
 'factory/精密电子与测绘中心':'固定专业工坊继续使用 HRI 生产附件，不新增基础领取。',
 'resource/地平线野外科考站':'抽中工坊时，领取与制造共用 HRI 生产附件；未抽中时仅基础领取使用原 H 平台，每个分支只启用一处生成点。',
 'resource/虚空相位研究站':'仅实际抽中工坊时安装 HRI 生产附件并启用制造；本站没有基础领取，未抽中时不启用生成点。'}

def append(file,heading,body):
    s=file.read_text(encoding='utf-8')
    if heading not in s:file.write_text(s.rstrip()+'\n\n'+heading+'\n\n'+body.strip()+'\n',encoding='utf-8')

def station(relative,service):
    folder=TRADE/relative
    for unloading,filename in [(False,'03_装载区域结构.md'),(True,'04_卸载区域结构.md')]:
        file=folder/filename;old=file.read_text(encoding='utf-8')
        if '## HRI 独立观察高台场' in old:continue
        name='unloading_yard_01' if unloading else 'loading_yard_01'
        kind='卸载' if unloading else '装载';mark='空心方框（□）' if unloading else '十字（＋）'
        meta=json.loads((HERE/'work'/(name+'.json')).read_text(encoding='utf-8'));sid=meta['loading_id']
        style='小型检查框，框内为三格见方样品台' if unloading else '带深色镜面和短天线的定向监测台'
        values={key:re.search(r'^\| '+key+r' \| (.+) \|$',old,re.M).group(1) for key in ['终端','定位点','贸易点']}
        head=old[:old.index('## 结构与设备布置')].replace(
            '> 功能安装设计；本页不新增一座平台，也不表示设备已安装或绑定。',
            '> 已交付 HRI 独立'+kind+'场 NBT；首层作业、外围高台操作，实际模组设备与绑定留待接入。')
        legacy=old[old.index('## 结构与设备布置'):old.index('## 操作与接入核对')]
        body=f'''## HRI 独立观察高台场

本方向采用 **HRI {kind}场 01**，占地 **30×28 格**，提供完整 **16×16 首层露天作业面**。浅色地面上的蓝色{mark}与棚檐、角标相呼应；图形按装载／卸载用途区分，不使用 H。后侧及右后侧观察台抬高两格，后右小棚使用纯玻璃挡风，前右为{style}。

![HRI 观察高台装卸场概念图](<{ASSET}/concept.png>)

![HRI {kind}场实际模板](<{ASSET}/{name}/actual.png>)

材料对应表、平面及另一方向模板见[HRI 装卸场说明](<{PAGE}>)。本站本方向继续按上文已有资源规则启用，不改商品、库存和价格。

| 项目 | 本方向独立模板 |
| --- | --- |
| 结构 ID | `{sid}` |
| 文件尺寸 X × Y × Z | **30×22×28**；实体最高 **13 格**，保存高度含作业空气 |
| 首层地坪／观察台地坪 | **Y=1／Y=3**，相差两格 |
| 首层作业空腔 | **(3, 2, 2) → (18, 21, 17)**，16×20×16，含端点 |
| 高台设备位 | **(24, 4, 22) → (26, 6, 26)**，3×3×5 |
| 高台操作位 | **(20, 4, 22) → (22, 6, 26)**，3×3×5 |
| 首层三格侧通路 | X=20…22、Z=1…18，Y=1 |
| 前侧观察台两级梯 | X=11…13；Z=19 下级 Y=2、Z=20 上级 Y=3，朝 +Z 上行 |
| 后侧六格道路梯口 | X=8…13；Z=27 下级 Y=2、Z=26 上级 Y=3，朝 -Z 上行；外接地面 Y=1 |
| 正面六格入口 | X=8…13、Z=0，石阶 Y=1 |
| 终端 | {values['终端']} |
| 定位点 | {values['定位点']} |
| 贸易点 | {values['贸易点']} |
| 坐标基准 | 本方向独立 NBT 的局部原点，正面朝 -Z；与另一场地、旧整站和生产附件分别记录 |

**作业空气从首层 Y=2 开始，高台设备与操作空间从 Y=4 开始。** 地坪与印花不计入作业体积，控制面朝西侧操作位。两份场地分别设置对应方向定位范围，并绑定本站同一实例；不能把高台标高套入首层检测，也不能因局部坐标相同合并世界范围。

玻璃护栏按实际连接设置，安山岩墙作细灯墩，末地烛和海晶灯分别用于棚下、短天线与挡墙照明，灯具不替换连续柱梁。仪器构件只作外观，阳光探测器保留原版行为，不表示实现货物扫描或科研系统。

```text
{sid}
```

相对存档文件：`generated/cargoverse/structures/common/cargo_yards/hri/{name}.nbt`。实际设备朝向、模型外伸、定位偏移和实例绑定在落位后配置。{service} 详见[货柜生成结构](<02_货柜生成结构.md>)。

## 既有整站与共用平台记录

下方保留旧平台坐标及安装记录。采用新增独立场地时以上方新坐标为准，不照抄旧整站原点或生产附件的范围。

<details>
<summary>展开旧平台记录</summary>

{legacy.rstrip()}

</details>

'''
        tail=old[old.index('## 操作与接入核对'):]
        tail=tail.replace('在已有共用区域各完成一次允许方向的交易','在本方向独立场地完成一次允许方向的交易').replace('[共用平台规范]','[既有共用平台记录]')
        file.write_text(head+body+tail,encoding='utf-8')
    file=folder/'00_总体说明.md';s=file.read_text(encoding='utf-8')
    s=s.replace('装载与卸载继续共用本站原航空平台。','旧方案共用本站原航空平台；采用新增 HRI 分离式装卸场时，按两份功能页的新坐标分别接入。')
    s=s.replace('装载与卸载始终使用原平台。','既有装卸方案使用原平台；采用新增 HRI 分离式场地时，两个方向分别按功能页配置。')
    s=s.replace('功能结构页是安装与绑定说明，不要求分别导出三份平台 NBT。','功能结构页记录设备安装与绑定；新增 HRI 装载场、卸载场已分别提供独立 NBT，生成服务仍按原启用条件配置。')
    s=re.sub(r'装载机、卸载机和相应定位点统一位于[^。\n]+使用同一货柜作业范围。',
             '既有整站使用原共用收发平台；采用新增 HRI 分离式场地时，装载与卸载分别按功能页设置独立作业范围。',s)
    file.write_text(s,encoding='utf-8')
    append(file,'## HRI 分离式观察装卸场',f'''已提供[观察高台装载场与卸载场](<{PAGE}>)两份独立 NBT，每份占地 **30×28 格**、实体最高 **13 格**，包含 **16×16 首层露天作业面**。外围观察台抬高两格，纯玻璃护栏和后右小棚界定操作区；装载场设定向监测台，卸载场设小型检查框。

![HRI 观察高台装卸场概念图](<{ASSET}/concept.png>)

浅色作业面上的蓝色十字（＋）与空心方框（□）分别对应两种方向，蓝色同时用于角标和棚檐；主体为灰白石材。实际预览、材料对应表和标高平面见制造商说明。

装载场：`cargoverse:common/cargo_yards/hri/loading_yard_01`；卸载场：`cargoverse:common/cargo_yards/hri/unloading_yard_01`。出售与收购规则保持不变，接口分别见[装载区域结构](<03_装载区域结构.md>)和[卸载区域结构](<04_卸载区域结构.md>)。

{service} 原整站、共用平台和生产附件保留；本次新场地只作为独立拼接模板交付，不代替原有生成服务分支。''')
    append(folder/'01_外观与装饰参考.md','## HRI 观察高台装卸场补充',f'''[HRI 独立装卸场](<{PAGE}>)已提供两份 NBT：30×28 占地、16×16 首层露天面、外围两格高差观察台，搭配纯玻璃护栏和小型监测构件。浅色地面分别采用蓝色十字（＋）与空心方框（□），H 留给降落场。概念图见[总体说明](<00_总体说明.md>)；实际展示、材料和标高平面见制造商说明，业务与接口见装卸功能页。''')
    file=folder/'02_货柜生成结构.md';s=file.read_text(encoding='utf-8')
    s=s.replace('装载与卸载继续使用本站原共用平台','装载与卸载可按各自功能页改用 HRI 独立场地，生成附件保持原范围')
    s=s.replace('本站原 H 平台继续承担装载与卸载，两者使用自己的定位点及原共用范围；不再把本页的生成范围写入收发平台定位点。',
                '原 H 平台为既有收发方案；采用新增 HRI 独立装卸场时，两个方向分别使用其功能页的新范围，不将本页生产附件的生成范围写入装卸定位点。')
    s=s.replace('装载与卸载继续使用原 H 平台各自的定位点。','采用新增 HRI 独立装卸场时，两个方向改用各功能页的独立定位范围，原 H 平台在未抽中工坊分支中仍保留基础领取用途。')
    file.write_text(s,encoding='utf-8')

def main():
    for site,service in SITES.items():station(site,service)
    file=TRADE/'common/装卸场地/00_总体说明.md';s=file.read_text(encoding='utf-8')
    row='| 地平线研究院（HRI） | [观察高台装卸场 01](<08_HRI_观察高台装卸场.md>) | `loading_yard_01.nbt` | `unloading_yard_01.nbt` | 两份均为 30×22×28；实体高 13 格，外围观察台高两格 |'
    if row not in s:
        lines=s.splitlines();i=next(i for i,line in enumerate(lines) if line.startswith('| 遗民贸易协会'))
        lines.insert(i+1,row);file.write_text('\n'.join(lines)+'\n',encoding='utf-8')
    append(file,'## 首批模板交付状态','AUI、SPL、BDS、DMC、HEC、VBS、REX、HRI 八个制造商的首批独立装载场与卸载场均已交付，共 **16 份 NBT**。表中尺寸为各自正式文件记录；概念图、实际展示和站点接入说明已同步，游戏内落位、设备安装及最终调整由现场完成。')
    append(TRADE/'结构搭建说明/README.md','## HRI 观察高台装卸附件',
       '[HRI 观察高台装卸场](<../common/装卸场地/08_HRI_观察高台装卸场.md>)已交付两份独立 NBT：30×28 占地、16×16 首层露天面，外围高两格观察台配纯玻璃护栏与小型监测构件。三处 HRI 站点文档已同步，各自的工坊分支及基础领取条件保持原定义。至此[首批八制造商装卸场](<../common/装卸场地/00_总体说明.md>)共 16 份 NBT 已齐备。')
    file=TRADE/'common/货柜生产附属结构/04_HRI_下沉观察制造场.md';s=file.read_text(encoding='utf-8')
    s=s.replace('装载、卸载继续使用原站的共用 H 平台，成品搬运按现场安排。',
                '原 H 平台为既有装卸方案；采用新增[HRI 分离式装卸场](<../装卸场地/08_HRI_观察高台装卸场.md>)时，两个方向按各自功能页独立接入，不套用生产附件的 24×24 生成范围。野外科考站未抽中工坊时仍保留原 H 平台的基础领取用途。成品搬运按现场安排。')
    file.write_text(s,encoding='utf-8')
    print('Published HRI reference, previews and interfaces to three stations; first eight-manufacturer series complete.')

if __name__=='__main__':main()
