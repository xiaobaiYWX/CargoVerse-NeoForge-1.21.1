"""Publish one REX manufacturing site and two explicitly non-service style references."""
import re,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from publish_manufacturers import publish_station,TRADE,DOCS,LIB,ASSET

PAGE='07_REX_露天修补制造场.md'
INFO={'name':'遗民贸易协会','page':PAGE,'title':'露天修补制造场','height':10,
      'operator':'(10, 2, 26) → (16, 5, 29)，7×4×4 露天操作位',
      'style':'全场露天，后侧仅保留六格深的设备与操作带、低矮工作台和旧材料架。八种涂蜡铜质地坪材料按错缝修补片混合铺装，间隔石砖、安山岩、深板岩及少量木板；所有生产面方块顶面齐平，以材质差异模拟修补和破损。',
      'sites':['resource/遗民打捞交换所']}

def edit(file,replacements):
    s=file.read_text(encoding='utf-8')
    for a,b in replacements:s=s.replace(a,b)
    file.write_text(s,encoding='utf-8')

def main():
    site=TRADE/INFO['sites'][0]
    publish_station('rex',INFO,INFO['sites'][0])
    edit(site/'02_货柜生成结构.md',[
      ('不依赖可选制造工坊','注册权益独立保留'),
      ('沿边侧路线进入设备棚','沿边侧路线进入露天设备区'),
      ('屋顶、框架、灯具和边栏位于生成空腔之外。','全场没有屋顶；灯柱、工作台、矮架和边栏位于生成空腔之外。'),
      ('货柜制造及实际存在的基础领取使用本附件的一处生成点。','本站既有注册领取与固定工坊制造共用本附件的一处生成点，注册权益保持原定义。')])
    f=site/'货柜制造台定义.md';s=f.read_text(encoding='utf-8')
    s=s.replace('仅设计文档，运行时 JSON 和 NBT 尚未接入。','制造目录仍为设计文档；独立 REX 附属 NBT 已交付，整站拼接、运行时 JSON 与业务绑定尚未接入。',1)
    s=re.sub(r'(## 建筑、生成与交付\n\n)[^\n]+',lambda m:m.group(1)+
      '在修补礼堂外接入 REX 露天修补制造场，承载既有“打捞运输柜翻制棚”的业务。铜板与旧石材混合铺装，设备位、操作位和生产面完全露天，后侧仅保留低矮工作台与静态材料架。只有运输柜可制造，陈列样件和遗迹机器保持静态。',s,count=1)
    f.write_text(s,encoding='utf-8')
    a=f'{ASSET}/rex/open_yard_01'
    for relative in ('market/旧世珍品商馆','resource/远界异常交换站'):
        folder=TRADE/relative;f=folder/'02_货柜生成结构.md';s=f.read_text(encoding='utf-8')
        section=f'''## REX 制造商附属模板参考

![REX 露天修补制造场概念图](<{a}/concept.png>)

![REX 露天修补制造场实际模板](<{a}/actual.png>)

同制造商已提供[露天修补制造场 01](<../../common/货柜生产附属结构/{PAGE}>)：31×31 格占地、24×24 格平整空地，以不同氧化程度的涂蜡铜板、旧石材和木板表现回收修补风格。加载名称为 `cargoverse:common/container_manufacturing/rex/open_yard_01`，文件尺寸 31×22×31，实体高 10 格。

**本站仅同步风格参考，不配置制造或注册领取。** 不将附件作为必需工坊接入，不替换本页原平台及作业范围；如借用地坪或护栏作静态布景，不附带设备、配方、生成点或业务能力。实际制造服务仍在遗民打捞交换所等关联节点准备。

'''
        if '## REX 制造商附属模板参考' in s:
            s=re.sub(r'## REX 制造商附属模板参考\n.*?(?=## 设备与绑定)',lambda m:section,s,flags=re.S)
        else:s=s.replace('## 设备与绑定',section+'## 设备与绑定',1)
        f.write_text(s,encoding='utf-8')
        f=folder/'货柜制造台定义.md';s=f.read_text(encoding='utf-8')
        note=f'制造商外观可参考[REX 露天修补制造场](<../../common/货柜生产附属结构/{PAGE}>)的涂蜡铜板修补地坪；本站只引用风格，不安装生产附件或增加服务。\n\n'
        if note not in s:s=s.replace('[返回贸易点总体说明]',note+'[返回贸易点总体说明]',1)
        f.write_text(s,encoding='utf-8')
    f=LIB/'00_总体说明.md';s=f.read_text(encoding='utf-8')
    s=s.replace('BDS、AUI、HEC、HRI 为 31×31 格','BDS、AUI、HEC、HRI、REX 为 31×31 格')
    row=f'| 遗民贸易协会（REX） | [露天修补制造场 01](<{PAGE}>) | 31×22×31；实体高 10 格 | 遗民打捞交换所；旧世珍品商馆、远界异常交换站仅风格参考 |\n'
    if row not in s:s=s.replace('\n\n各版均提供','\n'+row+'\n各版均提供',1)
    rexid='cargoverse:common/container_manufacturing/rex/open_yard_01'
    if rexid not in s:s=s.replace('cargoverse:common/container_manufacturing/vbs/open_yard_01\n','cargoverse:common/container_manufacturing/vbs/open_yard_01\n'+rexid+'\n',1)
    s=s.replace('BDS、AUI、HEC、HRI、DMC 与 VBS','BDS、AUI、HEC、HRI、DMC、VBS 与 REX')
    s=s.replace('矿物分选精炼站不提供制造，仅同步外观参考。','矿物分选精炼站、旧世珍品商馆和远界异常交换站不提供制造，仅同步外观参考。')
    s=s.replace('各版按自己的设备标高接入','REX 全场露天，生产与设备地坪均为 Y=1，以涂蜡铜板与旧石材表现齐平修补面。各版按自己的设备标高接入')
    f.write_text(s,encoding='utf-8')
    edit(TRADE/'结构搭建说明/README.md',[
      ('BDS／AUI／HEC／HRI／DMC／VBS','BDS／AUI／HEC／HRI／DMC／VBS／REX'),
      ('BDS、AUI、HEC、HRI、DMC、VBS 六个','BDS、AUI、HEC、HRI、DMC、VBS、REX 七个'),
      ('DMC 二层监控制造场与 VBS 绿植高台制造场','DMC 二层监控制造场、VBS 绿植高台制造场与 REX 露天修补制造场'),
      ('六个制造商的相关生成结构页已同步，矿物分选精炼站仅引用风格','七个制造商的相关生成结构页已同步，矿物分选精炼站、旧世珍品商馆和远界异常交换站仅引用风格'),
      ('设备标高按本站生成页设置。','REX 使用全露天修补地坪，设备和操作位均在地面；仅遗民打捞交换所按固定工坊接入。设备标高按本站生成页设置。')])
    edit(DOCS/'10数据包定义与模板/08_货柜制造台/制造服务分布与模块生成方案.md',[
      ('BDS／AUI／HEC／HRI／DMC／VBS','BDS／AUI／HEC／HRI／DMC／VBS／REX'),
      ('BDS、AUI、HEC、HRI、DMC 与 VBS','BDS、AUI、HEC、HRI、DMC、VBS 与 REX'),
      ('矿物分选精炼站仅引用风格','矿物分选精炼站、旧世珍品商馆和远界异常交换站仅引用风格'),
      ('三个 VBS 站点均按固定工坊接入，制造目录保持各自安排。','三个 VBS 站点均按固定工坊接入，制造目录保持各自安排。REX 采用全露天修补制造场，设备地坪 Y=1；遗民打捞交换所按固定工坊接入，另外两站仅引用回收修补风格，不新增制造或注册。')])
    print('Published REX: one fixed manufacturing site, two style-only references; service definitions preserved.')

if __name__=='__main__':main()
