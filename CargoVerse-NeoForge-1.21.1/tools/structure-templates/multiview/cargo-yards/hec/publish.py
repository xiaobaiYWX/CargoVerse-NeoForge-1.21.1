"""Publish HEC cargo yards while preserving station business definitions."""
import json,re,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from publish_manufacturers import TRADE

HERE=Path(__file__).resolve().parent
ASSET='../../../../assets/images/trade_points/common/cargo_yards/hec'
PAGE='../../common/装卸场地/05_HEC_能源管罐装卸场.md'
SITES=['factory/工业化学品供应站','factory/净水与环境处理站','factory/赫利俄斯燃料供应站']

def append(file,heading,body):
    s=file.read_text(encoding='utf-8')
    if heading not in s:file.write_text(s.rstrip()+'\n\n'+heading+'\n\n'+body.strip()+'\n',encoding='utf-8')

def station(relative):
    folder=TRADE/relative
    chemical=folder.name=='工业化学品供应站'
    for unloading,filename in [(False,'03_装载区域结构.md'),(True,'04_卸载区域结构.md')]:
        file=folder/filename;old=file.read_text(encoding='utf-8')
        if '## HEC 独立能源管罐场' in old:continue
        name='unloading_yard_01' if unloading else 'loading_yard_01'
        kind='卸载' if unloading else '装载';mark='空心方框（□）' if unloading else '十字（＋）'
        meta=json.loads((HERE/'work'/(name+'.json')).read_text(encoding='utf-8'))
        sid=meta['loading_id']
        style='单罐、铜格栅设备箱与空炼药锅集液构件，后棚采用两段错高屋面' if unloading else '两只五格直径圆罐外壳，后棚采用连续平顶'
        business='**本站卸载方向仍未开放，模板仅作空间预留，不新增收购商品或营业入口。**' if unloading and chemical else '本站本方向继续按上文既有货物规则启用，建筑交付不修改商品、库存和价格。'
        values={key:re.search(r'^\| '+key+r' \| (.+) \|$',old,re.M).group(1) for key in ['终端','定位点','贸易点']}
        head=old[:old.index('## 结构与设备布置')].replace(
            '> 功能安装设计；本页不新增一座平台，也不表示设备已安装或绑定。',
            '> 已交付 HEC 独立'+kind+'场 NBT；模组设备、定位与实例绑定留待接入。')
        legacy=old[old.index('## 结构与设备布置'):old.index('## 操作与接入核对')]
        body=f'''## HEC 独立能源管罐场

本方向采用 **HEC {kind}场 01**，占地 **30×30 格**，提供完整 **16×16 露天作业面**，中心为齐平白色{mark}。左侧布置{style}。红色用于棚檐、罐带和角标，黑色用于结构框架与细管，主体保持灰白工业建材。

{business}

![HEC 能源管罐装卸场概念图](<{ASSET}/concept.png>)

![HEC {kind}场实际模板](<{ASSET}/{name}/actual.png>)

完整材料对应表、平面和另一方向模板见[HEC 装卸场说明](<{PAGE}>)。

| 项目 | 本方向独立模板 |
| --- | --- |
| 结构 ID | `{sid}` |
| 文件尺寸 X × Y × Z | **30×22×30**；实体高 **10 格**，文件高度包含作业空气 |
| 地坪 | **Y=1**，设备与人员均在首层 |
| 16×20×16 作业空腔 | **(12, 2, 3) → (27, 21, 18)**，含端点 |
| 后棚设备位 | **(24, 2, 23) → (26, 4, 27)**，3×3×5 |
| 后棚操作位 | **(20, 2, 23) → (22, 4, 27)**，3×3×5 |
| 左侧三格维护通路 | X=9…11、Z=2…20，Y=1 |
| 后侧六格道路口 | X=17…22、Z=29，Y=1 |
| 正面六格台阶口 | X=17…22、Z=0，Y=1，朝 +Z 上行 |
| 终端 | {values['终端']} |
| 定位点 | {values['定位点']} |
| 贸易点 | {values['贸易点']} |
| 坐标基准 | 本方向独立 NBT 的局部原点，正面朝 -Z；与旧整站、另一份装卸场和制造附件分别记录 |

作业空气从 **Y=2** 开始，地坪与地面印花不计入范围。设备控制面朝西侧操作位，人员沿三格维护通路或后侧道路接入。两份装卸场分别配置本方向检测范围，并绑定本站同一实例；局部坐标相同不代表世界范围共用。灯具、护栏、罐体及棚檐均在中央净空之外。

石砖墙作细护栏，磨制黑石墙作细管；齐平红石灯由基础内红石块供电，末地烛安装于棚底空格，铜灯用于入口与设备指示。铜格栅、阀门拉杆和空炼药锅按各方向外观布置并保留原版交互，不代表已安装模组业务设备或储运系统。

```text
{sid}
```

相对存档文件：`generated/cargoverse/structures/common/cargo_yards/hec/{name}.nbt`。实际设备朝向、模型外伸、定位偏移和实例绑定留待落位后配置；制造与领取仍按[货柜生成结构](<02_货柜生成结构.md>)的原有条件执行。

## 既有整站与共用平台记录

下方保留旧平台坐标与安装记录。使用本次独立场地时按上方坐标配置，不能混用旧整站原点或将两处作业面配置为同一范围。

<details>
<summary>展开旧平台记录</summary>

{legacy.rstrip()}

</details>

'''
        tail=old[old.index('## 操作与接入核对'):]
        tail=tail.replace('在已有共用区域各完成一次允许方向的交易','在本方向独立场地完成一次允许方向的交易').replace('[共用平台规范]','[既有共用平台记录]')
        file.write_text(head+body+tail,encoding='utf-8')
    file=folder/'00_总体说明.md';s=file.read_text(encoding='utf-8')
    s=s.replace('装载与卸载继续共用本站原航空平台。','既有方案共用本站原航空平台；采用新增 HEC 分离式装卸场时，按两份功能页的新坐标分别接入。')
    s=s.replace('装载与卸载仍共用原平台。','既有装卸方案共用原平台；采用新增 HEC 分离式场地时，分别按装卸功能页配置。')
    s=s.replace('功能结构页是安装与绑定说明，不要求分别导出三份平台 NBT。','功能结构页记录安装与绑定；新增 HEC 装载场和卸载场已分别提供独立附属 NBT，货柜生成服务仍按原启用条件配置。')
    file.write_text(s,encoding='utf-8')
    business='本站装载按既有出售规则接入；**卸载方向仅作预留，收购规则为空，不因模板交付而启用**。' if chemical else '本站装载和卸载分别按既有出售、收购规则接入。'
    append(file,'## HEC 分离式能源装卸场',f'''已提供[能源管罐装载场与卸载场](<{PAGE}>)两份独立 NBT，每份占地 **30×30 格**、实体高 **10 格**，含完整 **16×16 露天平台**。装载为双罐与连续红檐低棚，卸载为单罐、铜格栅箱、集液构件与错高棚顶；中心分别为十字（＋）和空心方框（□）。

![HEC 能源管罐装卸场概念图](<{ASSET}/concept.png>)

主体使用灰白工业建材，红黑作为识别带与结构点缀；实际采用石砖墙、黑石墙细构件、铜格栅、红石灯、末地烛和铜灯。各方向材料对应表、实际预览与接口平面见制造商说明。

装载场：`cargoverse:common/cargo_yards/hec/loading_yard_01`；卸载场：`cargoverse:common/cargo_yards/hec/unloading_yard_01`。{business} 接入坐标见[装载区域结构](<03_装载区域结构.md>)及[卸载区域结构](<04_卸载区域结构.md>)。

旧整站、原共用平台及货柜制造附件继续保留，新模板按现场布局拼接；制造与基础领取仍执行各自原有条件。''')
    append(folder/'01_外观与装饰参考.md','## HEC 能源管罐装卸场补充',f'''[HEC 独立装卸场](<{PAGE}>)已提供两份 NBT：30×30 占地、16×16 露天平台，左侧为管罐设备带，后侧为红檐低棚。装载场采用双罐和十字（＋），卸载场采用单罐、格栅箱、集液构件与空心方框（□）。概念图同步至[总体说明](<00_总体说明.md>)，材料对应表、实际展示和平面见制造商说明，业务与局部坐标见各方向功能页。''')

def main():
    for site in SITES:station(site)
    file=TRADE/'common/装卸场地/00_总体说明.md';s=file.read_text(encoding='utf-8')
    row='| 赫利俄斯能源集团（HEC） | [能源管罐装卸场 01](<05_HEC_能源管罐装卸场.md>) | `loading_yard_01.nbt` | `unloading_yard_01.nbt` | 两份均为 30×22×30；实体高 10 格，保存高度含作业空气 |'
    if row not in s:
        lines=s.splitlines();i=next(i for i,line in enumerate(lines) if line.startswith('| 深岩矿业集团'))
        lines.insert(i+1,row);file.write_text('\n'.join(lines)+'\n',encoding='utf-8')
    append(TRADE/'结构搭建说明/README.md','## HEC 能源管罐装卸附件',
       '[HEC 能源管罐装卸场](<../common/装卸场地/05_HEC_能源管罐装卸场.md>)已交付两份独立 NBT：30×30 占地、16×16 露天平台、实体高 10 格，红黑点缀的管罐带与后侧低棚形成能源作业场。按图使用墙类构件、铜格栅及不同光源，三处 HEC 贸易点总体说明和装卸页已同步；工业化学品供应站的卸载方向仍为未开放预留。')
    print('Published HEC concept, materials, actual previews and local interfaces to three stations.')

if __name__=='__main__':main()
