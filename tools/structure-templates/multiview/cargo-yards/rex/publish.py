"""Publish the independent REX salvage yards while retaining service eligibility."""
import json,re,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from publish_manufacturers import TRADE

HERE=Path(__file__).resolve().parent
ASSET='../../../../assets/images/trade_points/common/cargo_yards/rex'
PAGE='../../common/装卸场地/07_REX_露天修补装卸场.md'
SITES=['resource/遗民打捞交换所','market/旧世珍品商馆','resource/远界异常交换站']

def append(file,heading,body):
    s=file.read_text(encoding='utf-8')
    if heading not in s:file.write_text(s.rstrip()+'\n\n'+heading+'\n\n'+body.strip()+'\n',encoding='utf-8')

def station(relative):
    folder=TRADE/relative
    manufacturing=folder.name=='遗民打捞交换所'
    service='本站注册领取及固定工坊制造仍使用 REX 货柜生产附件，生成范围与本装卸场分别配置。' if manufacturing else '本站仍不提供普通制造或基础领取；本次仅提供装载与卸载空间，不增加生成服务。'
    for unloading,filename in [(False,'03_装载区域结构.md'),(True,'04_卸载区域结构.md')]:
        file=folder/filename;old=file.read_text(encoding='utf-8')
        if '## REX 独立露天修补场' in old:continue
        name='unloading_yard_01' if unloading else 'loading_yard_01'
        kind='卸载' if unloading else '装载';mark='空心方框（□）' if unloading else '十字（＋）'
        meta=json.loads((HERE/'work'/(name+'.json')).read_text(encoding='utf-8'));sid=meta['loading_id']
        style='分格矮槽、铜格栅、空炼药锅与砂轮，后左料架采用错高搁板' if unloading else '两个铜板托盘、砂轮与切石机，后左料架采用连续搁板'
        values={key:re.search(r'^\| '+key+r' \| (.+) \|$',old,re.M).group(1) for key in ['终端','定位点','贸易点']}
        head=old[:old.index('## 结构与设备布置')].replace(
            '> 功能安装设计；本页不新增一座平台，也不表示设备已安装或绑定。',
            '> 已交付 REX 独立'+kind+'场 NBT；作业、设备与操作区均为露天，模组终端和绑定留待接入。')
        legacy=old[old.index('## 结构与设备布置'):old.index('## 操作与接入核对')]
        body=f'''## REX 独立露天修补场

本方向采用 **REX {kind}场 01**，占地 **30×28 格**，提供完整 **16×16 露天作业面**，中心为齐平白色{mark}。旧石材与不同氧化阶段的涂蜡铜板形成连续补片，少量木板表现后期修补；不指定固定品牌色，也不挖空路面。右前侧为{style}。

![REX 露天修补装卸场概念图](<{ASSET}/concept.png>)

![REX {kind}场实际模板](<{ASSET}/{name}/actual.png>)

完整材料对应表、平面与另一方向模板见[REX 装卸场说明](<{PAGE}>)。本站本方向沿用上文已有资源规则，不因建筑交付更改商品、库存或价格。

| 项目 | 本方向独立模板 |
| --- | --- |
| 结构 ID | `{sid}` |
| 文件尺寸 X × Y × Z | **30×22×28**；实体高 **9 格**，保存高度含作业空气 |
| 地坪 | **Y=1**，设备与人员均在首层 |
| 16×20×16 作业空腔 | **(3, 2, 3) → (18, 21, 18)**，含端点 |
| 后右设备位 | **(24, 2, 20) → (26, 4, 24)**，3×3×5 |
| 后右操作位 | **(20, 2, 20) → (22, 4, 24)**，3×3×5 |
| 三格右侧人员通路 | X=20…22、Z=1…26，Y=1 |
| 后侧六格道路口 | X=9…14、Z=27，Y=1 |
| 前侧六格台阶口 | X=8…13、Z=0，Y=1，朝 +Z 上行 |
| 终端 | {values['终端']} |
| 定位点 | {values['定位点']} |
| 贸易点 | {values['贸易点']} |
| 坐标基准 | 本方向独立 NBT 的局部原点，正面朝 -Z；与旧整站、另一装卸场及制造附件分别记录 |

作业空气从 **Y=2** 开始，地坪与齐平印花不计入范围。设备控制面朝西侧操作位，人员沿右侧三格通路接入。装载与卸载分别配置对应检测范围，再绑定同一贸易点实例；局部坐标相同不代表世界范围共用。

石砖墙和木栅栏通过完整端墩换段连接，铜灯在独立墩上点亮，后侧灯笼通过偏置横臂与锁链悬挂，立柱保持完整。托盘、矮架和分拣槽退出净空；砂轮、切石机或炼药锅保留原版交互，不代表已安装模组设备或自动回收系统。

```text
{sid}
```

相对存档文件：`generated/cargoverse/structures/common/cargo_yards/rex/{name}.nbt`。实际设备朝向、模型外伸、控制器偏移和实例绑定留待落位后配置。{service} 详见[货柜生成结构](<02_货柜生成结构.md>)。

## 既有整站与共用平台记录

下方保留旧平台的安装与范围记录。采用本次独立场地时以上方坐标为准，不混用旧整站原点、共用范围或制造附件的生成坐标。

<details>
<summary>展开旧平台记录</summary>

{legacy.rstrip()}

</details>

'''
        tail=old[old.index('## 操作与接入核对'):]
        tail=tail.replace('在已有共用区域各完成一次允许方向的交易','在本方向独立场地完成一次允许方向的交易').replace('[共用平台规范]','[既有共用平台记录]')
        file.write_text(head+body+tail,encoding='utf-8')
    file=folder/'00_总体说明.md';s=file.read_text(encoding='utf-8')
    s=s.replace('装载与卸载继续共用本站原航空平台。','旧方案共用本站原航空平台；采用新增 REX 分离式装卸场时，按两份功能页的新坐标分别接入。')
    s=s.replace('三项作业分时复用本站唯一共用平台。','原方案在本站共用平台记录作业预留；新增 REX 装载场与卸载场分别接入，货柜生成仍受本站原启用条件限制。')
    s=s.replace('功能结构页是安装与绑定说明，不要求分别导出三份平台 NBT。','功能结构页记录安装与绑定；新增 REX 装载场与卸载场已分别提供独立 NBT，生成服务仍按原启用条件配置。')
    s=re.sub(r'装载机、卸载机和相应定位点统一位于[^。\n]+使用同一货柜作业范围。',
             '既有方案将装卸设备放在原共用平台；采用新增 REX 分离式场地时，两个方向分别按功能页配置独立作业范围。',s)
    file.write_text(s,encoding='utf-8')
    append(file,'## REX 分离式露天装卸场',f'''已提供[露天修补装载场与卸载场](<{PAGE}>)两份独立 NBT，每份占地 **30×28 格**、实体高 **9 格**，含 **16×16 露天作业面**。地坪以成片涂蜡铜板、旧石砖和少量木板表现修补，全部齐平；没有固定品牌配色。装载使用十字（＋），卸载使用空心方框（□）。

![REX 露天修补装卸场概念图](<{ASSET}/concept.png>)

后左矮架、偏置吊灯及右前整理构件构成开放回收场。装载版设铜板托盘与维护工具，卸载版设分格矮槽、铜格栅和集液构件。实际预览、材料对应表与平面见制造商说明。

装载场：`cargoverse:common/cargo_yards/rex/loading_yard_01`；卸载场：`cargoverse:common/cargo_yards/rex/unloading_yard_01`。两方向分别按既有出售、收购规则启用，接口见[装载区域结构](<03_装载区域结构.md>)和[卸载区域结构](<04_卸载区域结构.md>)。

{service} 原整站、共用平台和货柜制造附件保留，本次仅将新场地作为独立拼接模板交付。''')
    append(folder/'01_外观与装饰参考.md','## REX 露天修补装卸场补充',f'''[REX 独立装卸场](<{PAGE}>)已交付两份 NBT：30×28 占地、16×16 单层露天作业面，中心分别为十字（＋）与空心方框（□）。铜板和旧石修补地坪配低料架、偏置吊灯与整理带，不设屋顶。概念图见[总体说明](<00_总体说明.md>)，材料、实际展示与平面见制造商说明；各站业务及坐标见装卸功能页。''')
    file=folder/'02_货柜生成结构.md';s=file.read_text(encoding='utf-8')
    s=s.replace('装载与卸载继续使用本站原共用平台','装载与卸载可按各自功能页改用 REX 独立场地，生成附件保持原范围')
    s=s.replace('本站原 H 平台继续承担装载与卸载，两者使用自己的定位点及原共用范围；不再把本页的生成范围写入收发平台定位点。',
                '原 H 平台是既有收发方案；采用 REX 独立装卸场时，两个方向分别使用其功能页的新范围，不将本页制造附件的生成范围写入装卸定位点。')
    if not manufacturing:
        s=s.replace('与装载、卸载分时共用本站唯一平台；工坊内部不设第二块场地','本页保留原共用平台的生成空间记录，当前不启用；装卸可采用各自独立场地')
        s=s.replace('装载／卸载按资源表正常使用本平台。','装载／卸载仍按资源表启用；选用新增 REX 独立场地时，按各方向功能页配置，不套用本页旧范围。')
    file.write_text(s,encoding='utf-8')

def main():
    for site in SITES:station(site)
    file=TRADE/'common/装卸场地/00_总体说明.md';s=file.read_text(encoding='utf-8')
    row='| 遗民贸易协会（REX） | [露天修补装卸场 01](<07_REX_露天修补装卸场.md>) | `loading_yard_01.nbt` | `unloading_yard_01.nbt` | 两份均为 30×22×28；实体高 9 格，全场露天 |'
    if row not in s:
        lines=s.splitlines();i=next(i for i,line in enumerate(lines) if line.startswith('| 绿洲农业联盟'))
        lines.insert(i+1,row);file.write_text('\n'.join(lines)+'\n',encoding='utf-8')
    append(TRADE/'结构搭建说明/README.md','## REX 露天修补装卸附件',
       '[REX 露天修补装卸场](<../common/装卸场地/07_REX_露天修补装卸场.md>)已交付两份独立 NBT：30×28 占地、16×16 露天平台、实体高 9 格。涂蜡铜板与旧石材成片修补，墙类细栏、木栏、铜灯和偏置吊灯按构件布置。三个 REX 站点装卸页与总体说明已同步；旧世珍品商馆和远界异常交换站仍不新增制造或基础领取。')
    file=TRADE/'common/货柜生产附属结构/07_REX_露天修补制造场.md';s=file.read_text(encoding='utf-8')
    s=s.replace('原 H 平台继续承担装载和卸载，本附件不增加第二座收发平台。',
                '原 H 平台为既有收发方案；改用新增[REX 分离式装卸场](<../装卸场地/07_REX_露天修补装卸场.md>)时，按各方向功能页单独接入，不套用本附件的 24×24 生成范围。制造附件本身不增加装卸场。')
    file.write_text(s,encoding='utf-8')
    print('Published REX reference, materials, previews and interfaces to three stations.')

if __name__=='__main__':main()
