"""Publish the three image-first stations from their final NBTs and authored plans."""
import argparse, importlib, json, re, sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
views = importlib.import_module('publish-far-reach')
DOCS = Path(__file__).resolve().parents[5] / 'CargoVerse-Docs/docs'
TRADE = DOCS / '10数据包定义与模板/07_贸易点'
COMMON = '../../../../../assets/images/trade_points/common'
CONFIG = {
 'reclamation_station': {
  'name': '净水与环境处理站', 'folder': 'factory/环境处理/净水与环境处理站',
  'asset': 'factory/sky_station/reclamation_station',
  'materials': '石砖与平滑石地面、磨制深板岩框架、白色／淡灰色／灰色陶瓦、青色与黄色陶瓦分区带；屋面采用磨制安山岩或深板岩砖，玻璃用于采光与高窗。',
  'translation': [
   ('宽体双罐与中央检修桥、前部过滤架和泵间', '双罐分列两侧，中央三格楼梯连接横向检修桥；前场分为过滤空框、人员主路与独立封闭泵间，保持水箱空壳。'),
   ('三联锯齿屋面与连续前廊', '三个独立格室对应三段单向升高的屋面，高侧玻璃带采光；隔墙承担分跨支承，前廊统一分流。'),
   ('厚壁低堡、折转入口与阶梯屋盖', '小前室的入口与后室门错位，中间挡墙形成折转；后室双层墙体与封闭通风帽不附带实际隔离设备。'),
   ('中央蝶形高顶与错位低翼', '中央营业厅以横向门式梁架承托谷形屋面，两侧翼房低于主厅；清洁与检测区域各有独立后门。'),
  ],
  'details': [
   '两罐中心为 (11,28)、(33,28)，半径 8 格。泵间位于 X=28…42、Z=4…14。中央楼梯 X=21…23、Z=11…16，由 Y=4 到 Y=9，终点接检修桥 Z=17…19。桥面沿两罐前缘贯通，设栏杆与独立落地支点。',
   '承重分隔轴为 X=3、16、29、42，纵向柱位对应 Z=9、16、22、28。各格室从 Z=9 的宽门进入；Z=3…8 为共用前廊。每跨锯齿屋面由 Y=14 升到 Y=18，高窗不构成额外楼层。',
   '隔离后室位于 X=8…27、Z=9…25；前室位于 X=3…13、Z=3…15。入口 X=5…7 沿北侧进入，绕过 X=8…11、Z=7…9 的挡墙，再从 Z=11…13 的侧口进入后室。',
   '中央主厅 X=15…29、Z=6…30，侧柱与横梁按 Z=6、14、22、30 分跨。两侧分流口分别位于 X=15、Z=16…18 与 X=29、Z=19…21。主信息柜仅在主厅前部预留；两翼从各自后门接人员支路。',
  ],
 },
 'remnant_exchange': {
  'name': '遗民打捞交换所', 'folder': 'resource/遗迹打捞/遗民打捞交换所',
  'asset': 'resource/sky_station/remnant_exchange',
  'materials': '石砖、裂纹石砖和苔石砖表现旧砌体，去皮云杉木与木板表现后加棚架；棕色、橙色及少量青色陶瓦表现修补屋面与残骸色差，吊机主体使用磨制深板岩。未用实际铜块或资源储存块。',
  'translation': [
   ('偏置残塔、厚石拱门、木构高棚与条纹小棚', '保留不对称营业庭院，重石门楼与轻木市棚分别落地；残塔不设置不可达的营业楼层。'),
   ('高脊中厅、两侧低廊、重复扶壁与修补屋面', '中厅通高，右侧三个保管间分别开门，左侧为连续低廊；高窗、扶壁和屋面按长向柱跨排列。'),
   ('四腿收分塔架、长臂三角桁架、侧梯与小鉴定棚', '吊臂采用双面上下弦与交叉腹杆，塔腿向上收分；楼梯到低检修台，吊臂保持静态。拆解庭院保留空地。'),
   ('半环破损拱廊与倾斜八角残骸', '多段石拱依次连接落地墩柱，断口集中在上缘；倾斜环壳落在两座托座上，前方与两翼留连续通路。'),
  ],
  'details': [
   '旧门楼位于 X=4…18、Z=5…13；木构市棚位于 X=24…43、Z=13…32，棚柱沿 Z=13、19、25、32 分跨。中央入口 X=20…22 接营业庭院；登记设备集中在市棚内部，旧墙高处不设可进入楼层。',
   '主厅位于 X=12…26、Z=5…39；两侧廊分别为 X=4…12 与 X=26…34。主厅中轴保持五格宽通路，右侧三间保管龛从独立门洞进入；外扶壁位于 Z=11、19、27、37 附近，与高窗和墙体共同形成纵向节奏。',
   '四腿脚点为 (8,18)、(22,18)、(8,32)、(22,32)，向上收分后接吊臂支座。吊臂上下弦 Y=25、30，宽度由 Z=23、27 两侧桁架限定。楼梯 X=7…9、Z=5…15 从 Y=4 到 Y=14，接入有护栏的低检修台；右前侧鉴定棚独立落地。',
   '拱廊墩柱依次为 (4,18)、(8,29)、(17,36)、(28,36)、(37,29)、(41,18)，形成向前开放的半环。残骸环在 X=12…32 范围内倾斜展开，底部两座托台承接壳体；正前方与左右两翼保持地面通行，不把碎石铺入主路。',
  ],
 },
 'phase_station': {
  'name': '虚空相位研究站', 'folder': 'resource/异常资源/虚空相位研究站',
  'asset': 'resource/sky_station/phase_station',
  'materials': '深板岩砖基座与磨制深板岩骨架，白色陶瓦墙体、方解石屋盖，青色与灰色陶瓦用于分带及静态壳片，淡蓝色玻璃用于环廊、舱体与连接廊。',
  'translation': [
   ('八角环厅、中央露天空井、径向骨架与后部冠体', '真实环形通行空间包围下沉空井；八组内外柱与径向梁承接环盖，后部高窗冠属于屋面构件。'),
   ('高位独立罐、竖向中空环、双墩与共用检修桥', '罐底架空、四脚落地；稳相环保持贯通空洞并由双墩支承。检修桥有地面楼梯，结构内不写入流体或能量效果。'),
   ('三座独立八角舱、低中央厅与窄玻璃廊', '左右舱与后舱分离，保持屋檐间隙；中央分流厅通过三条有顶短廊连接，各舱使用不同屋盖高度。'),
   ('两翼大角度斜片、三角支承与后弧空柱架', '两翼采用阶梯状倾斜壳片，支架直接落地；后部三组空柱架高低错落，庭院与前方保持露天。'),
  ],
  'details': [
   '环厅中心为 (23,24)，外墙八角半径 20、内井边界半径 10；营业入口 X=20…26 位于北侧。主通路在环廊内连续绕行，玻璃内壁围合空井；井底为 Y=1，上方露天。后侧高窗冠没有单独使用楼层。',
   '储罐中心 (12,23)，底部 Y=11、顶部 Y=27；稳相环位于 Z=23…25，横向中心 X=35、竖向中心 Y=23，外半径 10。楼梯 X=21…23、Z=4…10 接 Y=10 的横向检修廊。两侧造型作为空壳设备构筑物，不设置实际介质。',
   '左、右隔离舱中心分别为 (10,17)、(36,17)，半径 7；后舱中心 (23,36)，半径 8。中央厅位于 X=19…27、Z=6…21。左右廊在 Z=15…19，后廊在 X=21…25、Z=21…28；所有舱室地面同为 Y=4，不以屋顶高差制造额外夹层。',
   '左翼斜片位于 X=4…12、Z=7…24，右翼镜像位于 X=32…40；低缘 Y=9、高缘 Y=20，均有三角支架。后弧柱架中心 (12,33)、(22,36)、(32,33)，冠高分别为 Y=20、24、20。中央通路沿 X=20…24 进入开放庭院。',
  ],
 },
}

def actual_plan(t, root, upper=False):
    p=t['plan'];level=t['floorY'];q=dict(p)
    if upper:
        level=int(re.search(r'Y=(\d+)',p['upper']['levels'])[1])
        q={**p,**p['upper'],'title':p['title']+' · 检修层','columns':[], 'stairs':p['stairs']}
    # Keep the shared legend and title, replace the plot with an actual NBT cross-section.
    im=views.floorplan(q);d=ImageDraw.Draw(im);s=min(620/p['w'],540/p['d']);ox=(860-p['w']*s)/2;oy=107
    d.rectangle((ox,oy,ox+p['w']*s,oy+p['d']*s),fill='#f4f2e8')
    states={pos:state['Name'] for pos,state,_ in views.reader.blocks(root)}
    def rect(r):return [ox+r[0]*s,oy+r[1]*s,ox+(r[2]+1)*s,oy+(r[3]+1)*s]
    for x in range(p['w']):
        for z in range(p['d']):
            floor=states.get((x,level,z));a=states.get((x,level+1,z));c=states.get((x,level+2,z))
            color='#d5d8d0' if floor else '#f4f2e8'
            if a or c:color='#9ac1c9' if 'glass' in (a or '')+(c or '') else '#53626a'
            d.rectangle(rect([x,z,x,z]),fill=color,outline='#bbc2be')
    for r in q['routes']:
        d.rectangle(rect(r),outline='#398570',width=2)
    font=ImageFont.truetype(views.FONT,16)
    for i,(label,r) in enumerate(q['zones']):
        d.text((ox+(r[0]+.4)*s,oy+(r[1]+.4)*s),str(i+1),font=font,fill='#253538',stroke_width=2,stroke_fill='#f4f2e8')
    for a in q['reserves']:d.rectangle(rect(a[1]),outline='#80519e',width=3)
    for run in p['stairs']:
        r=run[:4];d.rectangle(rect(r),outline='#a46b31',width=3)
        for z in range(r[1],r[3]+1):d.line((ox+r[0]*s,oy+z*s,ox+(r[2]+1)*s,oy+z*s),fill='#a46b31',width=2)
    d.rectangle((22,796,842,830),fill='#f4f2e8')
    d.text((28,798),'深灰：墙柱截面  浅灰：地面  蓝：玻璃  绿框：通路  紫框：预留  棕框：楼梯',font=ImageFont.truetype(views.FONT,14),fill='#556667')
    return im

def publish(station,report,models,only):
    cfg=CONFIG[station];folder=TRADE/cfg['folder'];asset=DOCS/'assets/images/trade_points'/cfg['asset'];asset.mkdir(parents=True,exist_ok=True)
    prefix='../../../../../assets/images/trade_points/'+cfg['asset'];exts=[];plans=[];rows=[];reserves=[];layouts=[]
    for i,t in enumerate(report['templates']):
        key=Path(t['file']).stem;p=t['plan'];size=' × '.join(map(str,t['size']))
        if not only or key in only:
            root=views.reader.read_nbt(Path(report['output'])/t['file'])
            ext=views.renderer.render(root,models,t['name']);ext.save(asset/f'{key}_exterior.png')
            plan=actual_plan(t,root);plan.save(asset/f'{key}_plan.png')
            if p.get('upper'):actual_plan(t,root,True).save(asset/f'{key}_upper_plan.png')
        else:
            ext=Image.open(asset/f'{key}_exterior.png').copy();plan=Image.open(asset/f'{key}_plan.png').copy()
        exts.append(ext);plans.append(plan)
        extra=f' · [检修层]({prefix}/{key}_upper_plan.png)' if p.get('upper') else ''
        rows.append(f"| `{t['file']}` | {t['name']} | {size} | {t['notes']} | [平面]({prefix}/{key}_plan.png) · [实物预览]({prefix}/{key}_exterior.png){extra} |")
        layouts += [f"**{t['name']}：**{cfg['details'][i]}",'',p['levels']+'','']
        reserves += [f"| {t['name']} | {r['label']} | {', '.join(map(str,r['min']))} → {', '.join(map(str,r['max']))} |" for r in t['reserved']]
        doc=next(folder.glob(f'{i+1:02d}_*.md'));text=doc.read_text(encoding='utf-8')
        text=re.sub(r'^> .*$', '> 主体 NBT 已按高级流程重制；参考板、实际尺寸、平面与实物预览见[总体说明](00_总体说明.md#主体模板与概念图)。室内与设备留空，实际收发货统一使用本站共用平台。',text,count=1,flags=re.M)
        text=re.sub(r'(## 作用与站内关系\n\n)[^\n]+',lambda m:m[1]+t['notes'],text,count=1)
        text=text.replace('模板文件／建议文件','模板文件').replace('资源 ID／规划 ID','结构资源 ID')
        text=re.sub(r'(\| 包围盒 X × Y × Z \| )[^|]*(\|)',lambda m:m[1]+size+' 格 '+m[2],text,count=1)
        text=re.sub(r'先画 \d+×\d+ 的水平边界',f"先画 {t['size'][0]}×{t['size'][2]} 的水平边界",text)
        text=text.replace('铜皮修补','锈色陶瓦修补').replace('水体由模板自带','水箱交付为空壳，后续再添加完全围合的水体')
        text=re.sub(r'(\| 层高与构件 \|[^\n]*\n)\n[^#\n][^\n]*\n\n(?=尺寸包含)',lambda m:m[1]+'\n'+t['notes']+'\n\n',text,count=1)
        body='\n'.join(['<!-- generated-advanced-body:start -->','### 已交付主体','',t['notes'],'',cfg['details'][i],'',p['levels']+' 室内陈列、业务设备与细节装修留待后续布置。','', '<!-- generated-advanced-body:end -->',''])
        pattern=r'<!-- generated-(?:standard|advanced)-body:start -->[\s\S]*?<!-- generated-(?:standard|advanced)-body:end -->\s*'
        if re.search(pattern,text):text=re.sub(pattern,lambda _:body+'\n',text,count=1)
        else:text=text.replace('## 整体风格与外立面',body+'\n## 整体风格与外立面',1)
        text=text.replace('## 已有外观记录','## 实际外观').replace('以上图像为已有资产参考，不表示本次进行了新渲染或结构改造。','以上实物预览由本版交付 NBT 离线绘制；原始图片参考板集中在总体说明中。')
        text=text.replace('[概念图](<','[实物预览](<')
        doc.write_text(text,encoding='utf-8')
    views.sheet(exts,asset/'overview.png');views.sheet(plans,asset/'floor_plans.png',row_height=850)
    translations=[f"| {t['name']} | {ref} | {actual} |" for t,(ref,actual) in zip(report['templates'],cfg['translation'])]
    block='\n'.join([
     '<!-- generated-image-first-48:start -->','## 主体模板与概念图','',
     '### 高级流程：参考图与结构转译','',
     '本站采用旧版单张参考图方法（已停用，现行见[结构模板工作流](../../结构搭建说明/结构模板工作流.md)）：先生成建筑参考板，再落实平面分区、通路、柱网、围护与屋面。较大的单体根据跨度和交通关系放宽至约 48 格；尺寸包含屋檐、吊臂、外梯和底部支点。四个专用主体重新组织空间与体量，沿用原文件名。','',
     f"![{cfg['name']}：图片生成参考板]({prefix}/reference.png)",'',
     f'参考板由图片生成功能制作；[完整提示词]({prefix}/reference_prompt.txt)。参考图用于确定体块与支承关系，实际方块尺寸和空间以交付 NBT 为准；图中的灯具、液体、设备与细碎装饰不属于本次主体交付。','',
     '| 单体 | 参考特征 | 实际结构处理 |','| --- | --- | --- |',*translations,'',
     cfg['materials']+' 专用主体只使用 Minecraft Java 1.21.1 原版建筑材料，没有资源储存块、高价值功能方块或混凝土大面。','',
     '### 实际单体清单','',f"![{cfg['name']}：实际 NBT 外观总览]({prefix}/overview.png)",'',
     '以下外观从交付 NBT 与原版方块模型离线绘制，材质使用平均色，光照与透明度经过简化，并非游戏截图。','',
     '| 文件 | 单体 | 实际尺寸 X × Y × Z | 空间与结构 | 图片 |','| --- | --- | --- | --- | --- |',*rows,
     f'| `cargo_platform.nbt` | 共用收发货平台 | 43 × 12 × 35 | 本站已有文件保留；现场放置一座，收货与发货共用，中央 H 标识保留。 | [平面]({COMMON}/shared_cargo_platform_plan.png) · [实物预览]({COMMON}/shared_cargo_platform_exterior.png) |','',
     '### 平面、柱网与通行','',f"![{cfg['name']}：主体平面]({prefix}/floor_plans.png)",'',
     '平面底图取自本版 NBT 的地面与墙柱截面，通路、楼梯及预留框叠加标示。坐标均相对单体原点，区间包含边界；地面标高指承脚方块的 Y 坐标。主甲板统一为 Y=4，入口朝北侧 -Z，底梁与支点位于 Y=0…3。','',*layouts,
     '### 空间预留与共用平台','',
     '| 单体 | 用途 | 相对坐标 X, Y, Z（含边界） |','| --- | --- | --- |',*reserves,'',
     '每站以四个专用主体和独立的 `cargo_platform.nbt` 组成当前五件套。平台负责实际收货、发货与货柜作业，人员路线从平台外围连接唯一营业核心；其余结构经三至五格通路接入。高罐、吊臂、研究环、残墙及屋檐均应避开飞行净空。','',
     '主体仅交付布局、柱梁、墙窗、屋面、楼梯与必要防护；房内为空，静态罐壳、环架、吊机与残骸不附带工作机制。预留框用于后续布置，实际模组设备仍按真实尺寸调整。','',
     '### 文件与加载','',f"存档相对目录：`generated/cargoverse/structures/trade_points/{cfg['asset']}/`。正式交付文件为 NBT；结构方块加载名称：",'',
     '```text',*[t['structureId'] for t in report['templates']],report['platform']['structureId'],'```','',
     '单体独立保存，拼装时对齐主甲板。NBT 包含包围盒内空气，加载时需给相邻建筑留出余量；现场调整后可沿用相同结构名称保存。模板未写入业务设备、实例绑定、Jigsaw 或自然生成配置。','',
     *(['早期分别收货、发货的旧平台不属于本版组合，既有历史文件未作改写；新布置统一使用本站 `cargo_platform.nbt`。',''] if station!='reclamation_station' else []),
     '<!-- generated-image-first-48:end -->',''
    ])
    doc=folder/'00_总体说明.md';text=doc.read_text(encoding='utf-8')
    pattern=r'<!-- generated-(?:factory-standard|resource-templates|image-first-48):start -->[\s\S]*?<!-- generated-(?:factory-standard|resource-templates|image-first-48):end -->\s*'
    if not re.search(pattern,text):raise ValueError('Missing managed station section: '+station)
    text=re.sub(pattern,lambda _:block+'\n',text,count=1)
    text=re.sub(r'^> .*$', '> 已同步内置经济数据包；四个专用主体已按高级流程重制，参考板、平面和实物预览见下文。本站共用收发平台保留，模板尚未接入自然生成。',text,count=1,flags=re.M)
    for t in report['templates']:
        text=re.sub(r'(\| `'+re.escape(t['file'])+r'` \| )[^|]*(\| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' '+m[2]+'主体模板（高级流程） '+m[3],text,count=1)
    doc.write_text(text,encoding='utf-8')
    print(station+': published 4 NBT previews, plans, reference and 5 documentation pages.',flush=True)

def main():
    p=argparse.ArgumentParser();p.add_argument('report_dir',type=Path);p.add_argument('jar',type=Path);p.add_argument('--stations',nargs='+',choices=CONFIG);p.add_argument('--only',nargs='+');args=p.parse_args()
    models=views.renderer.Models(args.jar)
    for station in args.stations or CONFIG:
        report=json.loads((args.report_dir/f'cargoverse-{station}-advanced-48-report.json').read_text(encoding='utf-8-sig'))
        publish(station,report,models,args.only)

if __name__=='__main__':main()
