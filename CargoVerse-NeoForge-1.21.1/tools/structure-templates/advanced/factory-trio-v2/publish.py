"""Publish three image-first factory rebuilds and their NBT-derived plans/previews."""
import argparse, importlib, json, re, sys
from pathlib import Path

sys.path.insert(0,str(Path(__file__).resolve().parents[2]))
views=importlib.import_module('publish-far-reach')
ROOT=Path(__file__).resolve().parents[5]
DOCS=ROOT/'CargoVerse-Docs/docs'
TRADE=DOCS/'10数据包定义与模板/07_贸易点'
COMMON='../../../../../assets/images/trade_points/common'
STATIONS={
 'biosystems_station':{
  'name':'绿洲生物工程站','folder':'factory/生物工程/绿洲生物工程站','asset':'factory/sky_station/biosystems_station',
  'pages':['01_医疗制剂仓.md','02_培养与检测室.md','03_生态模块展台.md','04_样本与种群接收舱.md'],
  'features':[('医疗制剂仓','十字采光脊、四个不等药品翼与突出前端营业门廊','保留十字走廊，采光脊只提供单层采光；后部房间保持低窗。'),('培养与检测室','封闭观察廊后接双列高玻璃培养厅','两组重复屋架夹出宽中轴，培养位保持空置，观察廊与操作区隔开。'),('生态模块展台','高玻璃中殿、低侧廊与重复外扶壁','两处低围边空床沿中轴布置，屋面实体带与玻璃带交替。'),('样本与种群接收舱','突出前室、较高后操作厅和有柱人员雨廊','前后空间分级，侧廊连接人员支路，不穿越培养建筑。')],
  'materials':'石砖、平滑石、白色与绿色陶瓦、去皮云杉木、普通玻璃和淡灰色玻璃构成主体；没有植物、培养液、货物或高价值功能块。'
 },
 'fuel_depot':{
  'name':'赫利俄斯燃料供应站','folder':'factory/能源/赫利俄斯燃料供应站','asset':'factory/sky_station/fuel_depot',
  'pages':['01_燃料储存区.md','02_储能设备库.md','03_特殊返运小仓.md','04_能源营业与登记核心.md'],
  'features':[('燃料储存区','不等双罐、干式围堰、罐间检修脊与架空管桥','检修脊由三格楼梯到达，管桥有独立支点；罐壳内部和围堰均保持干燥。'),('储能设备库','两条低设备湾与贯通中轴高窗','抬高高窗跨不设楼板，低屋面用重复深色肋分段，后墙保留通风格栅。'),('特殊返运小仓','无窗加固体量、两级屋顶和侧向检视凹间','双折入口继续遮挡后仓；封闭通风体仅是建筑造型。'),('能源营业与登记核心','宽等待廊、抬高登记灯厅和后部双翼','注册角靠主门，员工间与设备间分开，侧门只承担人员通行。')],
  'materials':'石砖、平滑石、淡灰色陶瓦、磨制深板岩、磨制安山岩和橙色陶瓦形成低饱和能源设施；未放置燃料、液体、资源储存块或红石设备。'
 },
 'standard_assembly':{
  'name':'标准建材装配港','folder':'factory/建材/标准建材装配港','asset':'factory/sky_station/standard_assembly',
  'pages':['01_建材堆场.md','02_模块装配棚.md','03_标准接口展墙.md','04_营业与收货核心.md'],
  'features':[('建材堆场','相反坡向双棚、开放中轴和带扶壁的后靠架','四个低围边材料位继续留空，后墙框架与各棚支柱分别落地。'),('模块装配棚','通高前门、重复横向桁架和东侧低玻璃跨','主跨维持六格结构节奏，人员门、大型入口及温室骨架空位分开。'),('标准接口展墙','抬高 L 形展台、细柱遮棚和蓝色标柱','保持无围护展廊，前宽阶与东侧短阶均能到达参观面。'),('营业与收货核心','抬高角部灯厅、低前厅与开放登记廊','五格入口接营业前厅，员工室独立，东侧廊不承担货柜装卸。')],
  'materials':'石砖、平滑石、白色陶瓦、磨制安山岩、磨制深板岩、淡灰玻璃与青色陶瓦组成标准化建筑体系；不使用资源储存块或大面积混凝土。'
 }
}

def main():
    parser=argparse.ArgumentParser();parser.add_argument('report_dir',type=Path);parser.add_argument('jar',type=Path)
    args=parser.parse_args();models=views.renderer.Models(args.jar)
    for sid,s in STATIONS.items():
        report=json.loads((args.report_dir/f'cargoverse-{sid}-advanced-report.json').read_text(encoding='utf-8-sig'))
        station=TRADE/s['folder'];asset=DOCS/'assets/images/trade_points'/s['asset'];asset.mkdir(parents=True,exist_ok=True)
        prefix='../../../../../assets/images/trade_points/'+s['asset'];exteriors=[];plans=[];rows=[];layouts=[];reserves=[]
        for t in report['templates']:
            key=Path(t['file']).stem;p=t['plan'];root=views.reader.read_nbt(Path(report['output'])/t['file'])
            ext=views.renderer.render(root,models,t['name']);ext.save(asset/f'{key}_exterior.png');exteriors.append(ext)
            fp=views.floorplan(p);fp.save(asset/f'{key}_plan.png');plans.append(fp)
            if p.get('upper'):
                views.floorplan({**p,**p['upper'],'title':p['title']+' · 抬高层','columns':p['upper'].get('columns',[])}).save(asset/f'{key}_upper_plan.png')
            if (sid,key) in [('fuel_depot','building_01'),('standard_assembly','building_02'),('biosystems_station','building_01')]:
                views.renderer.render(root,models,t['name']+' · 空间剖视',cut=8).save(asset/f'{key}_cutaway.png')
            rows.append(f"| `{t['file']}` | {t['name']} | {' × '.join(map(str,t['size']))} | {t['notes']} | [平面]({prefix}/{key}_plan.png) · [实物预览]({prefix}/{key}_exterior.png) |")
            layouts.append(f"| {t['name']} | "+'；'.join(f'{label}：X={r[0]}…{r[2]}，Z={r[1]}…{r[3]}' for label,r in p['zones'])+f" | {p['levels']} |")
            for a in t['reserved']:reserves.append(f"| {t['name']} | {a['label']} | {', '.join(map(str,a['min']))} → {', '.join(map(str,a['max']))} |")
        views.sheet(exteriors,asset/'overview.png');views.sheet(plans,asset/'floor_plans.png',row_height=850)
        feature_rows=[f'| {a} | {b} | {c} |' for a,b,c in s['features']]
        special=''
        if sid=='fuel_depot':special=f"罐间检修脊地面为 Y=10，前侧三格楼梯自 Z=7 向南上行，X=15…17；检修脊位于 X=14…18、Z=13…25，两侧护栏在罐门位置断开。管桥位于 Y=14…15，由端部立柱落地。[燃料储存区剖视]({prefix}/building_01_cutaway.png)。"
        elif sid=='standard_assembly':special=f"接口展台地面为 Y=5，前宽阶和东侧短阶接入；遮棚不封闭展墙前的参观面。装配棚通高入口位于北侧中部，横向桁架按 Z=4、9、14、19、24 重复。[模块装配棚剖视]({prefix}/building_02_cutaway.png)。"
        else:special=f"医疗制剂仓以十字采光脊标识四翼关系，采光脊下仍为单层连续通道；培养室与生态展台的玻璃屋顶只提供净空和采光。[医疗制剂仓剖视]({prefix}/building_01_cutaway.png)。"
        block='\n'.join([
            '<!-- generated-factory-advanced-v2:start -->','## 主体模板与概念图','',
            '### 高级流程：参考图与结构转译','',
            '本站按旧版单张参考图方法（已停用，现行见[结构模板工作流](../../结构搭建说明/结构模板工作流.md)）重新制作：先生成四单体参考板，再以既定用途为基础重画体量和结构层次。实际方案保留原有人员通路和设备预留，对参考图中不适合方块落地的跨度、层高与装饰作结构化简。','',
            f'![{s["name"]}：高级流程参考板]({prefix}/reference.png)','',
            f'参考板由内置图片生成功能制作；[完整提示词]({prefix}/reference_prompt.txt)。参考板用于选择轮廓、屋面层级和支承关系，尺寸与内部布局以 NBT 和下方记录为准。','',
            '| 单体 | 参考板采用的特征 | NBT 落地处理 |','| --- | --- | --- |',*feature_rows,'',s['materials'],'',
            '### 实际模板与外观','',f'![{s["name"]}：高级版实际 NBT 外观]({prefix}/overview.png)','',
            '实物预览根据交付 NBT 与原版模型离线绘制，材质使用平均色，光照、透明度和特殊模型有所简化，并非游戏截图。','',
            '| 文件 | 单体 | 实际尺寸 X × Y × Z | 空间与结构 | 图片 |','| --- | --- | --- | --- | --- |',*rows,
            f'| `cargo_platform.nbt` | 共用收发货平台 | 43 × 12 × 35 | 沿用本站现有文件，现场只放置一座；中央 H 标识保留。 | [平面]({COMMON}/shared_cargo_platform_plan.png) · [实物预览]({COMMON}/shared_cargo_platform_exterior.png) |','',
            '本次覆盖四个专用主体 NBT，本站原有 `cargo_platform.nbt` 未覆盖。尺寸包括底梁、柱脚、外檐、楼梯和保存空气。','',
            '### 平面、柱网与竖向关系','',f'![{s["name"]}：高级版主体平面]({prefix}/floor_plans.png)','',
            '| 单体 | 平面分区（局部 X、Z，含边界） | 标高与层次 |','| --- | --- | --- |',*layouts,'',
            '各模板主甲板方块为 Y=4，底梁和支点位于 Y=0…3，主入口朝北侧 -Z。上方采光脊、屋面桁架和通风体不自动视为可使用楼层；只有明确列出的检修层与楼梯可供通行。','',special,'',
            '### 设备预留与共用平台','',
            '| 单体 | 用途 | 相对坐标 X, Y, Z（含边界） |','| --- | --- | --- |',*reserves,'',
            '设备、货架、商品、容器、室内家具与实际业务模块未写入主体。唯一主信息柜只在本站指定营业建筑中预留，其余单体不设置第二个注册锚点。','',
            '本站目录继续包含一份独立 `cargo_platform.nbt`，与四个高级版专用主体组成五件套。现场将营业入口与平台用三至五格通路连接，屋檐、玻璃脊、罐体和高架构件避开平台飞行净空。','',
            '### 文件与加载','',f"存档相对目录：`generated/cargoverse/structures/trade_points/{s['asset']}/`。目录仅包含五个正式 NBT；结构方块加载名称：",'',
            '```text',*[t['structureId'] for t in report['templates']],report['platform']['structureId'],'```','',
            '模板独立保存并包含包围盒内空气，组合时对齐主甲板标高。实际设备、实例绑定、Jigsaw 拼接和自然生成仍待配置；现场修改后可沿用相同结构名称保存。','',
            '<!-- generated-factory-advanced-v2:end -->',''
        ])
        doc=station/'00_总体说明.md';text=doc.read_text(encoding='utf-8')
        text=re.sub(r'^> 已同步内置数据包；.*$', '> 已同步内置数据包；四个专用主体已按高级流程重新制作，本站现有收发平台继续沿用。参考板、平面、实际尺寸及外观预览见下文，尚未接入自然生成。',text,count=1,flags=re.M)
        text=re.sub(r'<!-- generated-factory-standard:start -->[\s\S]*?<!-- generated-factory-standard:end -->\s*','',text,count=1)
        pattern=r'<!-- generated-factory-advanced-v2:start -->[\s\S]*?<!-- generated-factory-advanced-v2:end -->\s*'
        if re.search(pattern,text):text=re.sub(pattern,lambda _:block+'\n',text,count=1)
        else:text=text.replace('## 经济字段',block+'\n## 经济字段',1)
        for t in report['templates']:
            text=re.sub(r'(\| `'+re.escape(t['file'])+r'` \| )[^|]*(\| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' '+m[2]+'主体模板（高级流程重制） '+m[3],text,count=1)
        doc.write_text(text,encoding='utf-8')
        for page,t in zip(s['pages'],report['templates']):
            doc=station/page;text=doc.read_text(encoding='utf-8')
            text=re.sub(r'^> 主体 NBT 已按一般流程制作；.*$', '> 主体 NBT 已按高级流程重新制作；参考板、实际尺寸、平面与外观预览见[总体说明](00_总体说明.md#主体模板与概念图)。设备和内部陈列留待后续布置。',text,count=1,flags=re.M)
            text=re.sub(r'(\| 包围盒 X × Y × Z \| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' 格 '+m[2],text,count=1)
            text=re.sub(r'先画 \d+×\d+ 的水平边界',f"先画 {t['size'][0]}×{t['size'][2]} 的水平边界",text)
            actual='\n'.join(['<!-- generated-standard-body:start -->','### 已交付主体','',t['notes'],'',f"{t['plan']['levels']}。参考图中的货物、设备与装饰未纳入主体；现场布置时继续保留文档记录的通路和设备预留。",'','<!-- generated-standard-body:end -->'])
            text=re.sub(r'<!-- generated-standard-body:start -->[\s\S]*?<!-- generated-standard-body:end -->',lambda _:actual,text,count=1)
            doc.write_text(text,encoding='utf-8')
        print(sid+': published advanced rebuild')

if __name__=='__main__':main()
