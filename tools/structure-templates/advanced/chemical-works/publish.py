"""Publish the chemical station's reference, NBT views and architectural records."""
import argparse, importlib, json, re, sys
from pathlib import Path

sys.path.insert(0,str(Path(__file__).resolve().parents[2]))
views=importlib.import_module('publish-far-reach')
ROOT=Path(__file__).resolve().parents[5]
DOCS=ROOT/'CargoVerse-Docs/docs'
STATION=DOCS/'10数据包定义与模板/07_贸易点/factory/化工/工业化学品供应站'
ASSET=DOCS/'assets/images/trade_points/factory/sky_station/chemical_works'
PREFIX='../../../../../assets/images/trade_points/factory/sky_station/chemical_works'
COMMON='../../../../../assets/images/trade_points/common'
NAMES=['化学品成品仓','特殊材料间','废酸外运仓','静态工艺设备区']

def main():
    parser=argparse.ArgumentParser();parser.add_argument('report',type=Path);parser.add_argument('jar',type=Path)
    args=parser.parse_args();report=json.loads(args.report.read_text(encoding='utf-8-sig'))
    ASSET.mkdir(parents=True,exist_ok=True);models=views.renderer.Models(args.jar)
    exteriors=[];plans=[];rows=[];layout=[];reserves=[]
    for t in report['templates']:
        key=Path(t['file']).stem;p=t['plan'];root=views.reader.read_nbt(Path(report['output'])/t['file'])
        exterior=views.renderer.render(root,models,t['name']);exterior.save(ASSET/f'{key}_exterior.png');exteriors.append(exterior)
        plan=views.floorplan(p);plan.save(ASSET/f'{key}_plan.png');plans.append(plan)
        if p.get('upper'):
            views.floorplan({**p,**p['upper'],'title':p['title']+' · 检修层','columns':[]}).save(ASSET/f'{key}_upper_plan.png')
        if key in ('building_01','building_03'):
            views.renderer.render(root,models,t['name']+' · 首层剖视',cut=7).save(ASSET/f'{key}_cutaway.png')
        rows.append(f"| `{t['file']}` | {t['name']} | {' × '.join(map(str,t['size']))} | {t['notes']} | [平面]({PREFIX}/{key}_plan.png) · [实物预览]({PREFIX}/{key}_exterior.png) |")
        layout.append(f"| {t['name']} | "+'；'.join(f'{label}：X={r[0]}…{r[2]}，Z={r[1]}…{r[3]}' for label,r in p['zones'])+f" | {p['levels']} |")
        for a in t['reserved']:
            reserves.append(f"| {t['name']} | {a['label']} | {', '.join(map(str,a['min']))} → {', '.join(map(str,a['max']))} |")
    views.sheet(exteriors,ASSET/'overview.png');views.sheet(plans,ASSET/'floor_plans.png',row_height=850)
    block='\n'.join([
        '<!-- generated-chemical-advanced:start -->',
        '## 主体模板与概念图','',
        '### 高级流程：参考图与结构转译','',
        '本站采用旧版单张参考图方法（已停用，现行见[结构模板工作流](../../结构搭建说明/结构模板工作流.md)）：先生成一张四分建筑参考板，再落实平面分区、柱网、围护、屋面与通行。四个专用单体分别采用三跨高窗仓、通风坡顶材料间、偏置前室与围堰仓、露天双塔管桥区，避免套用同一种房屋轮廓。','',
        f'![工业化学品供应站：四个专用单体参考板]({PREFIX}/reference.png)','',
        f'参考板由内置图片生成功能制作；[完整提示词]({PREFIX}/reference_prompt.txt)。参考图用于明确体块与构件关系，实际方块尺寸、内部划分和支承以交付 NBT 为准。','',
        '| 单体 | 参考特征 | 实际结构处理 |',
        '| --- | --- | --- |',
        '| 化学品成品仓 | 中央抬高的长条高窗、两翼低顶、重复立柱与橙色入口雨棚 | 落实三个纵向跨；中央七格宽通行带贯通前后，营业位集中在前端，左右分别留高架与低位围堰。高窗不另算楼层。 |',
        '| 特殊材料间 | 小前室、窄立窗、双坡顶与屋脊通风体 | 前部缓冲间接两个独立后室；后室分别开门，屋脊仅作通风构件，内部不设难以到达的夹层。 |',
        '| 废酸外运仓 | 偏置小前室、前低后高屋面、围堰与维护开口 | 左侧三格干燥主路从前室贯通；围堰西侧设三格宽对向台阶，保持挡边连续，仓内不写入液体。 |',
        '| 静态工艺设备区 | 高低双塔、横向橙色管桥、前下方小检验室与外梯 | 塔壳采用八边形截面；底座、管桥支架、检修层支点分别落地，右前外梯连到两塔的共用检修廊。 |','',
        '本组专用建筑使用石砖、平滑石、磨制安山岩、磨制深板岩、深板岩砖、白色／淡灰色／灰色／橙色陶瓦；窗采用淡灰色染色玻璃，通风格栅与边缘防护使用铁栏杆。橙色仅集中于腰线、入口和管桥。未使用混凝土、资源储存块或高价值功能方块，入口雨棚仅设普通灯笼。','',
        '### 实际单体清单','',
        f'![工业化学品供应站：实际 NBT 外观总览]({PREFIX}/overview.png)','',
        '以下实物预览从交付 NBT 与原版模型离线绘制，材质采用平均色，光照、透明度和部分特殊形状经过简化，并非游戏截图。','',
        '| 文件 | 单体 | 实际尺寸 X × Y × Z | 空间与结构 | 图片 |',
        '| --- | --- | --- | --- | --- |',*rows,
        f'| `cargo_platform.nbt` | 共用收发货平台 | 43 × 12 × 35 | 本站独立交付，收货与发货共用一座；主甲板 Y=4，保留 H 标识。 | [平面]({COMMON}/shared_cargo_platform_plan.png) · [实物预览]({COMMON}/shared_cargo_platform_exterior.png) |','',
        '保存尺寸包含底梁、支点、屋檐和包围盒内空气。双塔区按塔体与检修层需要增高，屋面高度与建议初稿不同；尺寸不等同于室内净空。','',
        '### 平面、柱网与通行','',
        f'![工业化学品供应站：四个专用单体平面]({PREFIX}/floor_plans.png)','',
        '| 单体 | 平面分区（局部 X、Z，含边界） | 标高与层次 |',
        '| --- | --- | --- |',*layout,'',
        '所有单体主甲板方块均为 Y=4，底部支点及梁位于 Y=0…3，入口接向北侧 -Z。成品仓、材料间、外运仓和双塔区的前侧连接口分别为 X=13…17、9…13、5…9、14…18；外运仓连接口偏左，以便直接进入小前室。','',
        '**成品仓：**柱网为 X=3、11、19、27 与 Z=4、11、18、25 的交点。前部 X=4…26、Z=5…9 保持营业与分流空间；中央高跨上部采光，两侧低顶按跨设梁。围堰入口位于 X=19、Z=15…17，避开 Z=18 的柱位；设备布置后继续保持中央通道与后部横向通路。','',
        f'[成品仓首层剖视]({PREFIX}/building_01_cutaway.png)','',
        '**材料间：**前室经三格门洞进入缓冲间；Z=13 的横隔墙分别在 X=5…7、15…17 开门，后半部以 X=11 的纵墙分为两间。承重柱位于外围分跨位置，窄窗与屋脊通风体不改变单层布局。','',
        '**外运仓：**主路沿 X=5…7 从入口贯通至后侧。围堰范围 X=10…19、Z=13…18，挡边方块为 Y=5，内部地面仍为 Y=4。西侧在 Z=15…17 设置跨越台阶：X=9 向东上行、X=10 为挡边顶、X=11 向西上行，构成两侧均可行走的过堰桥；正面大门用于维护，实际货柜收发仍在共用平台。','',
        f'[外运仓围堰与通路剖视]({PREFIX}/building_03_cutaway.png)','',
        '**双塔区：**连续检修层为 Y=8。右前楼梯占 X=27…29、Z=7…11，向南由 Y=4 上至 Y=8，经 Z=12 的三格开口进入检修廊；廊道在 Z=14…16 横向连接两塔前门。塔中心为 X=9、24，Z=21，两塔内部仅保留检修层高度的底面与空壳，顶部不作为可进入楼层。管桥横梁 Y=19、橙色管段 Y=20，由 X=14、19 处的独立框架支承；前下方小检验室单独从地面进入。','',
        f'[双塔区检修层平面]({PREFIX}/building_04_upper_plan.png)','',
        '### 设备预留与共用平台','',
        '| 单体 | 用途 | 相对坐标 X, Y, Z（含边界） |',
        '| --- | --- | --- |',*reserves,'',
        '唯一主信息柜与仓库查询终端仅在成品仓前部预留。货架、桶装货物、样本、检验桌、业务终端及装饰均未写入主体；双塔、管桥和围堰仅为静态结构，不新增生产或处理机制。','',
        '本站目录包含独立的 `cargo_platform.nbt`，与四个专用单体组成完整五件套。每站现场只放置一座[共用收发货平台](../../../结构搭建说明/共用收发货平台.md)，收货与发货共享作业面；平台 H 标识保留，装卸设备仍按平台预留布置。','',
        '营业入口与共用平台之间接三至五格公共通路，外运仓与材料间分别接入支路；人员到营业区无需穿过围堰或货柜作业面。双塔布置在站点后缘，塔体、管桥和各仓屋檐避开平台的飞行净空。','',
        '### 文件与加载','',
        '存档相对目录：`generated/cargoverse/structures/trade_points/factory/sky_station/chemical_works/`。目录仅包含五个正式 NBT，结构方块加载名称：','',
        '```text',*[t['structureId'] for t in report['templates']],report['platform']['structureId'],'```','',
        '单体独立保存，组合时对齐甲板标高。包围盒包含空气，放置时为相邻建筑留出空间；当前未安装实际业务设备、Jigsaw 或实例绑定，也未接入自然生成。现场调整后可沿用相同结构名称保存。','',
        '<!-- generated-chemical-advanced:end -->',''
    ])
    doc=STATION/'00_总体说明.md';text=doc.read_text(encoding='utf-8')
    text=re.sub(r'^> 已同步内置数据包；.*$', '> 已同步内置数据包；四个专用主体 NBT 及本站共用平台已交付，参考图、平面和实物预览见下文。本站采用高级建造流程，尚未接入自然生成。',text,count=1,flags=re.M)
    text=text.replace('（待随本站模板制作交付）','（已提供，现场仍需实际放置）').replace('43 × 12 × 35（建议）','43 × 12 × 35')
    pattern=r'<!-- generated-chemical-advanced:start -->[\s\S]*?<!-- generated-chemical-advanced:end -->\s*'
    if re.search(pattern,text):text=re.sub(pattern,lambda _:block+'\n',text,count=1)
    else:text=text.replace('## 经济字段',block+'\n## 经济字段',1)
    for t in report['templates']:
        text=re.sub(r'(\| `'+re.escape(t['file'])+r'` \| )[^|]*(\| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' '+m[2]+'主体模板（高级流程） '+m[3],text,count=1)
    doc.write_text(text,encoding='utf-8')
    for i,t in enumerate(report['templates']):
        doc=STATION/f'{i+1:02d}_{NAMES[i]}.md';text=doc.read_text(encoding='utf-8')
        text=re.sub(r'^> 新增逐栋搭建建议；.*$', '> 主体 NBT 已制作；高级流程参考图、实际尺寸、平面及实物预览见[总体说明](00_总体说明.md#主体模板与概念图)。室内与设备留空，实际收发货使用本站共用平台。',text,count=1,flags=re.M)
        text=text.replace('模板文件／建议文件','模板文件').replace('资源 ID／规划 ID','结构资源 ID')
        text=re.sub(r'(\| 包围盒 X × Y × Z \| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' 格 '+m[2],text,count=1)
        text=re.sub(r'先画 \d+×\d+ 的水平边界',f"先画 {t['size'][0]}×{t['size'][2]} 的水平边界",text)
        text=text.replace('主体用石砖、灰色陶瓦与铁栏杆，以陶瓦、石墙和栏杆组合表现管线；橙黄陶瓦标识集中于设备边缘，净水设施可用白色、青色陶瓦配色。','主体用石砖、平滑石、白色与淡灰色陶瓦；框架用磨制深板岩和深板岩砖，屋面用磨制安山岩，窗用淡灰色染色玻璃，防护与通风构件用铁栏杆。橙色陶瓦仅用于腰线、入口和管桥，专用主体不使用混凝土、资源储存块或高价值功能方块。')
        if i==3:text=text.replace('下方是小检验室','前下方是小检验室')
        doc.write_text(text,encoding='utf-8')
    print('Published chemical station reference, four NBT previews, floor plans, cutaways and five-module documentation.')

if __name__=='__main__':main()
