"""Publish the Airship Yard advanced-flow reference and NBT-derived documentation."""
import argparse, importlib, json, re, sys
from pathlib import Path

sys.path.insert(0,str(Path(__file__).resolve().parents[2]))
views=importlib.import_module('publish-far-reach')
ROOT=Path(__file__).resolve().parents[5]
DOCS=ROOT/'CargoVerse-Docs/docs'
STATION=DOCS/'10数据包定义与模板/07_贸易点/factory/航空/飞艇总装与航修港'
ASSET=DOCS/'assets/images/trade_points/factory/sky_station/airship_yard'
PREFIX='../../../../../assets/images/trade_points/factory/sky_station/airship_yard'
COMMON='../../../../../assets/images/trade_points/common'

def main():
    parser=argparse.ArgumentParser();parser.add_argument('report',type=Path);parser.add_argument('jar',type=Path)
    args=parser.parse_args();report=json.loads(args.report.read_text(encoding='utf-8-sig'))
    models=views.renderer.Models(args.jar)
    exteriors=[];plans=[];rows=[];layout=[];reserves=[]
    for t in report['templates']:
        key=Path(t['file']).stem;p=t['plan'];root=views.reader.read_nbt(Path(report['output'])/t['file'])
        exterior=views.renderer.render(root,models,t['name']);exterior.save(ASSET/f'{key}_exterior.png');exteriors.append(exterior)
        plan=views.floorplan(p);plan.save(ASSET/f'{key}_plan.png');plans.append(plan)
        if p.get('upper'):
            upper={**p,**p['upper'],'title':p['title']+' · 上层','columns':[]}
            views.floorplan(upper).save(ASSET/f'{key}_upper_plan.png')
        if key in ('building_01','building_03'):
            views.renderer.render(root,models,t['name']+' · 首层剖视',cut=7).save(ASSET/f'{key}_cutaway.png')
        if key=='building_03':
            views.renderer.render(root,models,'航电检查室 · 上层与外梯',cut=13).save(ASSET/f'{key}_upper_cutaway.png')
        rows.append(f"| `{t['file']}` | {t['name']} | {' × '.join(map(str,t['size']))} | {t['notes']} | [平面]({PREFIX}/{key}_plan.png) · [实物预览]({PREFIX}/{key}_exterior.png) |")
        areas='；'.join(f'{label}：X={r[0]}…{r[2]}，Z={r[1]}…{r[3]}' for label,r in p['zones'])
        layout.append(f"| {t['name']} | {areas} | {p['levels']} |")
        for a in t['reserved']:
            reserves.append(f"| {t['name']} | {a['label']} | {', '.join(map(str,a['min']))} → {', '.join(map(str,a['max']))} |")
    views.sheet(exteriors,ASSET/'overview.png');views.sheet(plans,ASSET/'floor_plans.png',row_height=850)
    block='\n'.join([
        '<!-- generated-airship-advanced:start -->',
        '## 主体模板与概念图','',
        '### 高级流程：参考图与结构转译','',
        '本站采用旧版单张参考图方法（已停用，现行见[结构模板工作流](../../结构搭建说明/结构模板工作流.md)）：先用图片生成功能制作一张四分参考板，再将图中的开放船坞、单坡高棚、双层观察廊与 L 形空院落实为独立建筑。实际平面、支承、楼梯和设备空间以 NBT 及下方记录为准。','',
        f'![飞艇总装与航修港：四个单体的图像生成参考板]({PREFIX}/reference.png)','',
        f'参考图通过内置图片生成功能制作，01 至 04 对应下方单体；[完整提示词]({PREFIX}/reference_prompt.txt)。实物图单独从交付 NBT 离线绘制，便于比较参考与落地结果。','',
        '| 单体 | 参考图中的特征 | 实际结构处理 |',
        '| --- | --- | --- |',
        '| 飞艇总装坞 | 渐高双翼桁架、侧廊、前端接待间、后部工房与低龙骨托架 | 扩为 33×39 长轴占地；两翼高架廊通过后端相连，左侧外梯可达，入口及中央上空保持开放。 |',
        '| 推进检修棚 | 前低后高的单坡顶、侧向框架、后窗及空支架 | 中央保持五格检修通道，侧门通向室外；只制作立架和低基台，不生成发动机或叶轮。 |',
        '| 航电检查室 | 连续上层窗带、前侧阳台、右后外梯 | 落实两层真实楼板与上层入口；首层分验收室、仪器间，上层观察廊可达。 |',
        '| 港区作业场 | L 形院落、较高地勤翼、低车位棚和侧向挑台 | 地勤翼为单层高窗空间，缩减非必要层数；车位仅留空，挑台有下部支承，不承担货柜装卸。 |','',
        '主体采用石砖、平滑石、磨制安山岩、磨制深板岩、白色与青色陶瓦，窗采用淡灰色染色玻璃；铁栏杆提供防护，入口和必要通路使用普通灯笼。本组专用模板未使用混凝土、资源储存块或高价值功能方块。原图中的设备、整船、车辆和室内布置不纳入主体。','',
        '### 实际单体清单','',
        f'![飞艇总装与航修港：实际 NBT 外观总览]({PREFIX}/overview.png)','',
        '实物预览采用实际 NBT 和原版模型的离线绘制结果，材质以平均色呈现；光照、透明度和部分特殊形状经过简化，并非游戏截图。','',
        '| 文件 | 单体 | 实际尺寸 X × Y × Z | 空间与结构 | 图片 |',
        '| --- | --- | --- | --- | --- |',*rows,'',
        '尺寸包含底梁、支点、外檐、楼梯与保存空气。总装坞按长轴工位和侧廊需求扩大，其他建筑按通路、两层净高与侧挑台调整；包围盒不等同于室内净尺寸。','',
        '### 平面、柱网与竖向交通','',
        f'![飞艇总装与航修港：四个单体平面]({PREFIX}/floor_plans.png)','',
        '| 单体 | 平面分区（局部 X、Z，含边界） | 标高与层次 |',
        '| --- | --- | --- |',*layout,'',
        '各单体主甲板方块为 Y=4，Y=0…3 为支点和底梁。北侧 -Z 接入站内人员通道。总装坞的营业入口偏左，X=3…9 的前侧接口直接到接待间；中间开口接整备通道，访客无需穿越龙骨作业区。其余单体前侧保留五格公共连接口。','',
        '**总装坞：**侧柱位于 X=3、9、23、29 与 Z=4、11、18、25、32 的交点。两翼检修廊为 Y=11；楼梯占 X=10…12、Z=8…15，向南由 Y=4 上行至 Y=11，落点经左廊内侧三格开口接入。后端步道连接左右两翼，中部不跨设屋面或门头。龙骨托架仅到 Y=6，上方保持空置。','',
        f'[总装坞高架廊平面]({PREFIX}/building_01_upper_plan.png) · [接待间与后工房剖视]({PREFIX}/building_01_cutaway.png)','',
        '**推进检修棚：**两侧柱列位于 X=3、21，分跨位置为 Z=4、10、16、21。单坡顶从前侧 Y=12 逐步升到后侧 Y=18，梁架随屋面变化；中央 X=10…14 保持五格通道，后侧高窗引入采光。','',
        '**航电检查室：**首层与上层地面分别为 Y=4、Y=10。外梯占 X=19…21、Z=10…16，向南升高六格，落点位于 Z=17…20，经东侧三格门洞进入上层。前侧阳台由下方挑梁承托，观察廊通过北侧门洞连到阳台。','',
        f'[航电房上层平面]({PREFIX}/building_03_upper_plan.png) · [上层与外梯剖视]({PREFIX}/building_03_upper_cutaway.png) · [首层隔间剖视]({PREFIX}/building_03_cutaway.png)','',
        '**作业场：**地勤房高窗下不设夹层；后侧低棚分为两处空车位，中间院落连续开放。侧检修挑台位于 X=28…31、Z=11…15，与甲板齐平，设边缘护栏和下方支点。','',
        '### 设备预留与共用平台','',
        '| 单体 | 用途 | 相对坐标 X, Y, Z（含边界） |',
        '| --- | --- | --- |',*reserves,'',
        '唯一主信息柜与仓库查询终端位于总装坞左前接待间。工具、仪表、车辆及模组业务设备不写入主体；架内、基台上方与龙骨托架上方的预留从各自支承面计算，需按实际设备占地布置。','',
        f'整站复用一座[共用收发货平台](../../../结构搭建说明/共用收发货平台.md)，加载名称为 `cargoverse:trade_points/factory/sky_station/airship_yard/cargo_platform`。平台保存尺寸为 43 × 12 × 35，Y=4 甲板保留中央 H 标识；[平台外观]({COMMON}/shared_cargo_platform_exterior.png)与[平台平面]({COMMON}/shared_cargo_platform_plan.png)沿用现有资源。本站目录包含独立的 `cargo_platform.nbt`，与四个专用单体组成五个模块；每站只放置一座收发共用平台。','',
        '总装坞开口朝向整备接近方向，桁架和高棚应避开共用平台的飞行路线。站内人员主路连接接待间、检查室与共用平台，各模块间保留三至五格通道及檐口间距；共用平台的连续净空结合实际整站场地处理。','',
        '### 文件与加载','',
        '专用文件目录：`<存档目录>/generated/cargoverse/structures/trade_points/factory/sky_station/airship_yard/`，包含四个专用 NBT 及 `cargo_platform.nbt`。专用结构方块加载名称：','',
        '```text',*[t['structureId'] for t in report['templates']],'```','',
        '各建筑独立保存并包含包围盒内空气，组合时对齐主甲板标高。主体尚未安装实际设备、Jigsaw 或实例绑定，也未接入自然生成；现场调整后可沿用原结构名称保存。','',
        '<!-- generated-airship-advanced:end -->',''
    ])
    doc=STATION/'00_总体说明.md';text=doc.read_text(encoding='utf-8')
    text=re.sub(r'^> 已同步内置数据包；.*$', '> 已同步内置数据包；四个专用主体 NBT 已制作，参考图、平面与实物预览见下文。本站采用高级建造流程，收发货复用现有共用平台，尚未接入自然生成。',text,count=1,flags=re.M)
    pattern=r'<!-- generated-airship-advanced:start -->[\s\S]*?<!-- generated-airship-advanced:end -->\s*'
    if re.search(pattern,text):text=re.sub(pattern,lambda _:block+'\n',text,count=1)
    else:text=text.replace('## 经济字段',block+'\n## 经济字段',1)
    for t in report['templates']:
        text=re.sub(r'(\| `'+re.escape(t['file'])+r'` \| )[^|]*(\| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' '+m[2]+'主体模板（高级流程） '+m[3],text,count=1)
    text=text.replace('43 × 12 × 35（建议）','43 × 12 × 35');doc.write_text(text,encoding='utf-8')
    for name,t in zip(['01_飞艇总装坞.md','02_推进检修棚.md','03_航电检查室.md','04_港区作业场.md'],report['templates']):
        path=STATION/name;text=path.read_text(encoding='utf-8')
        text=re.sub(r'^> 新增逐栋搭建建议；.*$', '> 主体 NBT 已制作；高级流程参考图、实际尺寸、分层平面及实物预览见[总体说明](00_总体说明.md#主体模板与概念图)。设备和室内陈列留待布置，收发货使用共用平台。',text,count=1,flags=re.M)
        text=text.replace('模板文件／建议文件','模板文件').replace('资源 ID／规划 ID','结构资源 ID')
        text=re.sub(r'(\| 包围盒 X × Y × Z \| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' 格 '+m[2],text,count=1)
        text=re.sub(r'先画 \d+×\d+ 的水平边界',f"先画 {t['size'][0]}×{t['size'][2]} 的水平边界",text)
        if t['file']=='building_03.nbt':text=text.replace('楼梯靠远离公共入口的一角。','三格宽外梯位于右后侧，由 Y=4 接至 Y=10，远离公共入口。')
        if t['file']=='building_04.nbt':text=text.replace('地勤楼与车辆陈列院相接，','单层高窗地勤房与车辆陈列院相接，')
        text=text.replace('主体用平滑石、石砖、淡灰色陶瓦；框架用磨制深板岩或铁栏杆，蓝色混凝土仅少量用于局部腰线与门框标记。','主体用平滑石、石砖、白色与青色陶瓦；框架用磨制安山岩及磨制深板岩，护栏使用铁栏杆。本组专用模板不使用混凝土，普通灯笼仅设置于入口和必要通路。')
        path.write_text(text,encoding='utf-8')
    print('Published advanced Airship Yard reference, four NBT previews, floor plans and station documentation.')

if __name__=='__main__':main()
