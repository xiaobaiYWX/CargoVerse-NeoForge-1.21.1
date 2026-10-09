"""Document the separate VBS yards without changing existing station business."""
import json,re,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from publish_manufacturers import TRADE

HERE=Path(__file__).resolve().parent
ASSET='../../../../assets/images/trade_points/common/cargo_yards/vbs'
PAGE='../../common/装卸场地/06_VBS_绿植高台装卸场.md'
SITES=['resource/梯田农林站','resource/云泽水产与育种站','factory/绿洲生物工程站']

def append(file,heading,body):
    s=file.read_text(encoding='utf-8')
    if heading not in s:file.write_text(s.rstrip()+'\n\n'+heading+'\n\n'+body.strip()+'\n',encoding='utf-8')

def station(relative):
    folder=TRADE/relative
    for unloading,filename in [(False,'03_装载区域结构.md'),(True,'04_卸载区域结构.md')]:
        file=folder/filename;old=file.read_text(encoding='utf-8')
        if '## VBS 独立绿植高台场' in old:continue
        name='unloading_yard_01' if unloading else 'loading_yard_01'
        kind='卸载' if unloading else '装载';mark='空心方框（□）' if unloading else '十字（＋）'
        meta=json.loads((HERE/'work'/(name+'.json')).read_text(encoding='utf-8'));sid=meta['loading_id']
        style='一处种植床、一处浅水槽，旁设空炼药锅与铜活板门整理台' if unloading else '两处低种植床和两个空堆肥桶'
        values={key:re.search(r'^\| '+key+r' \| (.+) \|$',old,re.M).group(1) for key in ['终端','定位点','贸易点']}
        head=old[:old.index('## 结构与设备布置')].replace(
            '> 功能安装设计；本页不新增一座平台，也不表示设备已安装或绑定。',
            '> 已交付 VBS 独立'+kind+'场 NBT；首层作业、二层操作，实际模组设备与绑定留待接入。')
        legacy=old[old.index('## 结构与设备布置'):old.index('## 操作与接入核对')]
        body=f'''## VBS 独立绿植高台场

本方向采用 **VBS {kind}场 01**，占地 **32×28 格**，提供完整 **16×16 首层露天作业面**，中心为齐平白色{mark}。后侧设置无屋顶的开放操作台，右侧五级直梯接入；外围和台下保留低矮植物，右前侧为{style}。黄绿色与白色集中在高台前缘及地面角标，主体使用石材与橡木。

![VBS 绿植高台装卸场概念图](<{ASSET}/concept.png>)

![VBS {kind}场实际模板](<{ASSET}/{name}/actual.png>)

材料对应表、两层平面与另一方向模板见[VBS 装卸场说明](<{PAGE}>)。本站继续按上文既有货物规则启用本方向，建筑交付不修改商品、库存和价格。

| 项目 | 本方向独立模板 |
| --- | --- |
| 结构 ID | `{sid}` |
| 文件尺寸 X × Y × Z | **32×22×28**；实体高 **9 格**，保存高度含作业空气 |
| 首层地坪／二层楼板 | **Y=1／Y=6**，相差五格 |
| 首层作业空腔 | **(3, 2, 3) → (18, 21, 18)**，16×20×16，含端点 |
| 二层设备位 | **(15, 7, 22) → (17, 9, 26)**，3×3×5 |
| 二层操作位 | **(19, 7, 22) → (21, 9, 26)**，3×3×5 |
| 三格地面通路 | X=20…22、Z=1…26，Y=1 |
| 五级直梯 | X=26…28、Z=16…20，阶梯 Y=2…6，朝 +Z 上行 |
| 后侧六格道路口 | X=14…19、Z=27，Y=1，从高台下方接入 |
| 前侧六格入口 | X=8…13、Z=0，Y=1 |
| 终端 | {values['终端']} |
| 定位点 | {values['定位点']} |
| 贸易点 | {values['贸易点']} |
| 坐标基准 | 本方向独立 NBT 的局部原点，正面朝 -Z；与制造附件、另一装卸场及旧整站分别记录 |

**作业空气从首层 Y=2 开始，设备与操作空间从二层 Y=7 开始。** 设备控制面朝东侧操作带，人员从首层三格通路经直梯到二层。两份场地分别配置本方向的定位范围，绑定本站同一实例；局部坐标一致不代表世界范围重合，不能将二层标高套入首层货柜检测。

圆石墙、苔石墙用于护栏和花床边界，蛙明灯立于独立端柱，海晶灯与地坪齐平。植物有泥土基底，持久叶片不会自然枯萎；浅水槽完整围合，花草、水体和梁板均不进入中央作业空腔。外露原版构件保留交互，不表示已安装业务设备。

```text
{sid}
```

相对存档文件：`generated/cargoverse/structures/common/cargo_yards/vbs/{name}.nbt`。实际设备朝向、模型外伸、控制器偏移与实例绑定留待落位后配置。制造及基础领取仍执行[货柜生成结构](<02_货柜生成结构.md>)的原有条件。

## 既有整站与共用平台记录

下方保留旧平台的安装与坐标记录。采用本次独立装卸场时以上方新坐标为准，不混用旧整站原点或共用范围。

<details>
<summary>展开旧平台记录</summary>

{legacy.rstrip()}

</details>

'''
        tail=old[old.index('## 操作与接入核对'):]
        tail=tail.replace('在已有共用区域各完成一次允许方向的交易','在本方向独立场地完成一次允许方向的交易').replace('[共用平台规范]','[既有共用平台记录]')
        file.write_text(head+body+tail,encoding='utf-8')
    file=folder/'00_总体说明.md';s=file.read_text(encoding='utf-8')
    s=s.replace('装载与卸载继续共用本站原航空平台。','旧方案共用本站原航空平台；采用新增 VBS 分离式装卸场时，按两份功能页的新坐标分别接入。')
    s=s.replace('功能结构页是安装与绑定说明，不要求分别导出三份平台 NBT。','功能结构页记录设备安装与绑定；新增 VBS 装载场与卸载场已提供独立 NBT，货柜生成仍按原启用条件配置。')
    s=re.sub(r'装载机、卸载机和相应定位点统一位于(?:整站内的|整站内)?一座共用平台内，使用同一货柜作业范围。',
             '既有整站方案将装载机、卸载机及定位点放在原共用平台；改用新增 VBS 分离式装卸场时，两个方向分别按功能页配置独立作业范围。',s)
    file.write_text(s,encoding='utf-8')
    append(file,'## VBS 分离式绿植装卸场',f'''已提供[绿植高台装载场与卸载场](<{PAGE}>)两份独立 NBT，每份占地 **32×28 格**、实体高 **9 格**，包含 **16×16 首层露天作业面**。后侧开放操作台抬高五格，由三格宽直梯接入；装载场采用两处种植床，卸载场加入浅水槽、空炼药锅和铜活板门小台。

![VBS 绿植高台装卸场概念图](<{ASSET}/concept.png>)

中心分别为十字（＋）和空心方框（□）；石木主体配黄绿、白色短识别带，圆石墙与苔石墙承担细护栏，蛙明灯及齐平海晶灯照明。实际预览、材料对应表和两层平面见制造商说明。

装载場：`cargoverse:common/cargo_yards/vbs/loading_yard_01`；卸载场：`cargoverse:common/cargo_yards/vbs/unloading_yard_01`。出售与收购规则保持不变，坐标分别见[装载区域结构](<03_装载区域结构.md>)和[卸载区域结构](<04_卸载区域结构.md>)。

原整站、共用平台和货柜制造附件保留，新装卸场按现场布局拼接。首层检测 Y=2 起，二层设备 Y=7 起，不套用制造附件的标高与定位范围。''')
    append(folder/'01_外观与装饰参考.md','## VBS 绿植高台装卸场补充',f'''[VBS 独立装卸场](<{PAGE}>)已交付两份 NBT：32×28 占地、16×16 首层露天面、后侧五格高差开放操作台及三格宽侧梯。两份分别采用十字（＋）与空心方框（□），绿化保持低矮并退出通路。概念图见[总体说明](<00_总体说明.md>)；材料对应表、实际展示与两层平面见制造商说明，各方向坐标与业务见装卸功能页。''')
    file=folder/'02_货柜生成结构.md';s=file.read_text(encoding='utf-8')
    s=s.replace('装载与卸载继续使用本站原共用平台','装载与卸载可按各自功能页改用 VBS 独立场地，生成附件保持原范围')
    s=s.replace('本站原 H 平台继续承担装载与卸载，两者使用自己的定位点及原共用范围；不再把本页的生成范围写入收发平台定位点。',
                '原 H 平台为既有收发方案；采用新增 VBS 独立装卸场时，两个方向各用其功能页记录的独立范围，不将本页制造附件的生成范围写入装卸定位点。')
    file.write_text(s,encoding='utf-8')

def main():
    for site in SITES:station(site)
    file=TRADE/'common/装卸场地/00_总体说明.md';s=file.read_text(encoding='utf-8')
    row='| 绿洲农业联盟（VBS） | [绿植高台装卸场 01](<06_VBS_绿植高台装卸场.md>) | `loading_yard_01.nbt` | `unloading_yard_01.nbt` | 两份均为 32×22×28；实体高 9 格，二层操作台高五格 |'
    if row not in s:
        lines=s.splitlines();i=next(i for i,line in enumerate(lines) if line.startswith('| 赫利俄斯能源集团'))
        lines.insert(i+1,row);file.write_text('\n'.join(lines)+'\n',encoding='utf-8')
    append(TRADE/'结构搭建说明/README.md','## VBS 绿植高台装卸附件',
       '[VBS 绿植高台装卸场](<../common/装卸场地/06_VBS_绿植高台装卸场.md>)已交付两份独立 NBT：32×28 占地、16×16 首层露天面、实体高 9 格。后侧开放高台比地面高五格，三格直梯接入；外围绿植、石墙护栏、蛙明灯及种植／水槽构件体现农业设施用途。三处正式 VBS 贸易点的总体说明与功能页已同步。')
    file=TRADE/'common/货柜生产附属结构/06_VBS_绿植高台制造场.md';s=file.read_text(encoding='utf-8')
    s=s.replace('原 H 平台承担装载和卸载，实际转运、落位和绑定后续配置；本附件尚未合入整站 NBT。',
                '原 H 平台为既有收发方案；采用新增[VBS 分离式装卸场](<../装卸场地/06_VBS_绿植高台装卸场.md>)时，按各方向功能页单独接入，不能混用本制造附件的 Y=7 楼板或 24×24 生成范围。实际转运、落位和绑定后续配置；本附件尚未合入整站 NBT。')
    file.write_text(s,encoding='utf-8')
    print('Published VBS concept, material mapping, previews and interfaces to three formal stations.')

if __name__=='__main__':main()
