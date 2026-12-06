"""Publish standard-flow factory templates and actual block-based concept views."""
import argparse, importlib, json, re
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

views=importlib.import_module('publish-far-reach')
ROOT=Path(__file__).resolve().parents[3]
DOCS=ROOT/'CargoVerse-Docs/docs'
TRADE=DOCS/'10数据包定义与模板/07_贸易点'
COMMON='../../../../../assets/images/trade_points/common'
EXTRA={
 'standard_assembly':'接口展廊地面为 Y=5，前侧 X=11…13、Z=3…4 的三格台阶从主甲板上行；L 形展墙面向连续参观带。模块装配棚的主跨柱列位于 X=3、23，沿 Z=4、9、14、19、24 排布，侧跨为低温室骨架。营业核心的侧廊通过东墙门洞连到前厅。',
 'biosystems_station':'医疗制剂仓由营业前厅进入三格宽纵向走廊，四个药品间分别通过侧门到达；后部避光间减少开窗。培养室的观察廊与操作区由玻璃隔墙分开，生态展台为空温室及两处空床，样本接收舱单独接公共路。',
 'fuel_depot':'两座储罐半径分别为五格和四格，均为封闭空壳；围堰入口留在罐间通道，固体燃料单独留在前部低棚。返运小仓的两道错位隔墙形成双折入口；能源营业楼的员工间和设备间从前厅分别进入。',
 'reclamation_station':'净水供应区只提供封闭空水箱、过滤框和泵间，当前不填水。危废区的三间隔仓共用前廊，各自的低挡边均留通路；隔离间采用折角前室。营业楼的左右检验室经分色门框分流，中央联系廊接后门。',
 'heavy_works':'金属成品库的左前办公室独立接向公共路，并从侧门连到五格中轴；唯一主信息柜与仓库查询位在该办公室。矿机总装棚的纵向柱列按六格节奏布置，长边两处大门通向中段横向通路；维修附楼分设人员门与大件门。',
 'modular_equipment':'部件立体仓的检修层为 Y=10，左右窄廊由后部连接面相连；贴后墙楼梯占 X=11…17、Z=22…24，向东由 Y=4 上行至 Y=10，中央保持挑空。调试棚的检修坑地面为 Y=2，北侧三格宽台阶向北回到 Y=4；坑四周保留行走面，只有入坑位置断开挡边。',
 'mineral_refinery':'原矿接收仓在左前设置独立营业间，两个静态空料斗靠后，实际货柜卸载使用共用平台。分选塔的二层检修台为 Y=10，右侧楼梯占 X=24…26、Z=5…11，向南上行；半环步道连接两翼，漏斗由高处横梁承托。所谓三层筛分塔落实为三段框架轮廓，上部为静态设备空间，不额外设置不可达使用层。短输送架在本模块内收尾。'
}

def main():
    parser=argparse.ArgumentParser();parser.add_argument('catalog',type=Path);parser.add_argument('jar',type=Path);parser.add_argument('reports',type=Path)
    args=parser.parse_args();catalog=json.loads(args.catalog.read_text(encoding='utf-8'));models=views.renderer.Models(args.jar)
    allviews=[];indexrows=[]
    for station in catalog:
        sid=station['path'].split('/')[-1];name=station['name'];report=json.loads((args.reports/f'cargoverse-{sid}-report.json').read_text(encoding='utf-8-sig'))
        folder=ROOT/station['folder'];asset=DOCS/'assets/images/trade_points'/station['path'];asset.mkdir(parents=True,exist_ok=True)
        prefix='../../../../../assets/images/trade_points/'+station['path'];exteriors=[];plans=[];rows=[];layouts=[];reserves=[];extras=[]
        for t in report['templates']:
            key=Path(t['file']).stem;p=t['plan'];root=views.reader.read_nbt(Path(report['output'])/t['file'])
            ext=views.renderer.render(root,models,t['name']);ext.save(asset/f'{key}_exterior.png');exteriors.append(ext)
            fp=views.floorplan(p);fp.save(asset/f'{key}_plan.png');plans.append(fp)
            if p.get('upper'):
                views.floorplan({**p,**p['upper'],'title':p['title']+' · 抬高层','columns':p['upper'].get('columns',[])}).save(asset/f'{key}_upper_plan.png')
                extras.append(f"[{t['name']}：抬高层平面]({prefix}/{key}_upper_plan.png)")
            if (sid,key) in [('modular_equipment','building_02'),('modular_equipment','building_03'),('biosystems_station','building_01'),('fuel_depot','building_03'),('reclamation_station','building_03')]:
                views.renderer.render(root,models,t['name']+' · 空间剖视',cut=7).save(asset/f'{key}_cutaway.png')
                extras.append(f"[{t['name']}：空间剖视]({prefix}/{key}_cutaway.png)")
            rows.append(f"| `{t['file']}` | {t['name']} | {' × '.join(map(str,t['size']))} | {t['notes']} | [平面]({prefix}/{key}_plan.png) · [实物预览]({prefix}/{key}_exterior.png) |")
            areas='；'.join(f'{label}：X={r[0]}…{r[2]}，Z={r[1]}…{r[3]}' for label,r in p['zones'])
            cols='、'.join(f'({x},{z})' for x,z in p['columns'])
            layouts.extend([f"**{t['name']}：**{areas}。",'',f"标高：{p['levels']}。入口：{t['entrance']}。",'',f"柱位（X,Z）：{cols}。",''])
            for a in t['reserved']:reserves.append(f"| {t['name']} | {a['label']} | {', '.join(map(str,a['min']))} → {', '.join(map(str,a['max']))} |")
        views.sheet(exteriors,asset/'overview.png');views.sheet(plans,asset/'floor_plans.png',row_height=850);allviews.append((name,exteriors))
        block='\n'.join([
            '<!-- generated-factory-standard:start -->','## 主体模板与概念图','',
            '### 一般流程与交付范围','',
            '本组采用一般流程：依据逐栋用途先划分平面、入口、通路与设备预留，再确定柱网和基础，最后搭建墙窗、屋顶、楼梯及必要防护。外观概念与实物预览直接由交付方块数据绘制，本组未另行生成图像参考板。','',
            '交付四个专用主体及本站独立的 `cargo_platform.nbt`。家具、货物、业务设备和室内装饰保持空置；塔壳、水箱壳、料斗壳、框架、围堰和展墙仅在逐栋说明需要时作为静态结构保留。','',
            '专用主体采用石砖、平滑石、磨制安山岩、磨制深板岩、普通砖、去皮木材和低饱和陶瓦，按站点选用其中的组合；玻璃和铁栏杆用于采光、防护及通风造型。未使用资源储存块、高价值功能方块或大面积混凝土，橙、黄、青、蓝、绿色陶瓦仅承担对应分区与轮廓配色。','',
            '### 实际模板与外观','',
            f'![{name}：四个主体的实际外观]({prefix}/overview.png)','',
            '图像根据实际 NBT 与原版模型离线绘制，材质使用平均色，光照、透明度及部分特殊形状经过简化；这是方块结构示意，并非游戏截图。','',
            '| 文件 | 单体 | 实际尺寸 X × Y × Z | 空间与结构 | 图片 |','| --- | --- | --- | --- | --- |',*rows,
            f'| `cargo_platform.nbt` | 共用收发货平台 | 43 × 12 × 35 | 每站独立交付一份，现场放置一座；中央 H 标识保留。 | [平面]({COMMON}/shared_cargo_platform_plan.png) · [实物预览]({COMMON}/shared_cargo_platform_exterior.png) |','',
            '尺寸包含底梁、柱脚、外檐、楼梯及保存空气。大型厂房按跨度和通路扩大，隔离小间保持紧凑；包围盒不等同于室内净尺寸。','',
            '### 平面、柱网与标高','',f'![{name}：主体平面]({prefix}/floor_plans.png)','',
            '各单体主甲板方块均为 Y=4，底梁和支点位于 Y=0…3；入口朝北侧 -Z。以下坐标相对各自模板原点，区间含边界。柱位列出支承构件，后续墙窗和门洞处理以实际模板为准。','',*layouts,
            EXTRA[sid],'',' · '.join(extras),'',
            '### 设备预留与站内组合','',
            '| 单体 | 用途 | 相对坐标 X, Y, Z（含边界） |','| --- | --- | --- |',*reserves,'',
            '预留仅表示空置空间，实际业务设备按真实尺寸与朝向布置。唯一主信息柜集中在本贸易点营业建筑；其余单体不另设主注册锚点，也不建立独立库存。','',
            '整站现场必须放置一座收发共用平台，并将营业入口与平台通过三至五格公共通路相连；无需穿过设备展区或危废隔间即可到达营业处。高塔、屋檐和检修廊避开飞行净空，不增加第二处收货或发货平台。','',
            '### 文件与加载','',
            f"存档相对目录：`generated/cargoverse/structures/trade_points/{station['path']}/`。仅交付五个正式 NBT，结构方块加载名称如下：",'',
            '```text',*[t['structureId'] for t in report['templates']],report['platform']['structureId'],'```','',
            '模板独立保存并包含包围盒内空气，组合时对齐甲板标高并留出屋檐和通路间距。当前交付主体结构；实际业务设备、实例绑定、Jigsaw 拼接与自然生成仍待配置。调整后可沿用相同结构名称保存。','',
            '<!-- generated-factory-standard:end -->',''
        ])
        doc=folder/'00_总体说明.md';text=doc.read_text(encoding='utf-8')
        text=re.sub(r'^> 已同步内置数据包；.*$', '> 已同步内置数据包；一般流程的四个专用主体及本站收发平台 NBT 已交付，平面、实际尺寸及外观预览见下文。尚未接入自然生成。',text,count=1,flags=re.M)
        text=text.replace('（待随本站模板制作交付）','（已提供，现场仍需实际放置）').replace('43 × 12 × 35（建议）','43 × 12 × 35')
        pattern=r'<!-- generated-factory-standard:start -->[\s\S]*?<!-- generated-factory-standard:end -->\s*'
        if re.search(pattern,text):text=re.sub(pattern,lambda _:block+'\n',text,count=1)
        else:text=text.replace('## 经济字段',block+'\n## 经济字段',1)
        for t in report['templates']:
            text=re.sub(r'(\| `'+re.escape(t['file'])+r'` \| )[^|]*(\| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' '+m[2]+'主体模板（一般流程） '+m[3],text,count=1)
        doc.write_text(text,encoding='utf-8')
        for entry,t in zip(station['buildings'],report['templates']):
            doc=folder/entry['page'];text=doc.read_text(encoding='utf-8')
            text=re.sub(r'^> 新增逐栋搭建建议；.*$', '> 主体 NBT 已按一般流程制作；实际尺寸、平面与外观预览见[总体说明](00_总体说明.md#主体模板与概念图)。设备与室内陈列留空，货柜收发统一使用本站平台。',text,count=1,flags=re.M)
            text=text.replace('模板文件／建议文件','模板文件').replace('资源 ID／规划 ID','结构资源 ID')
            text=re.sub(r'(\| 包围盒 X × Y × Z \| )[^|]*(\|)',lambda m:m[1]+' × '.join(map(str,t['size']))+' 格 '+m[2],text,count=1)
            text=re.sub(r'先画 \d+×\d+ 的水平边界',f"先画 {t['size'][0]}×{t['size'][2]} 的水平边界",text)
            pattern=r'<!-- generated-standard-body:start -->[\s\S]*?<!-- generated-standard-body:end -->\s*'
            actual='\n'.join(['<!-- generated-standard-body:start -->','### 已交付主体','',t['notes'],'',f"主甲板 Y=4；{t['plan']['levels']}。货架、货物、模组设备及室内装饰留待后续布置；上述用途中的陈列描述不表示模板已经安装陈列。",'', '<!-- generated-standard-body:end -->',''])
            if re.search(pattern,text):text=re.sub(pattern,lambda _:actual+'\n',text,count=1)
            else:text=text.replace('## 整体风格与外立面',actual+'\n## 整体风格与外立面',1)
            if sid=='mineral_refinery' and t['file']=='building_01.nbt':text=text.replace('地面通道通往站内营业屋','左前营业间承担本站唯一营业锚点，地面通道与其侧门相接')
            if sid=='reclamation_station' and t['file']=='building_01.nbt':text=text.replace('自带水体全部围合','当前水箱为封闭空壳，后续如添加水体须全部围合')
            doc.write_text(text,encoding='utf-8')
        rel=folder.relative_to(TRADE).as_posix()+'/00_总体说明.md'
        indexrows.append(f'| [{name}]({rel}) | 4 个主体＋本站平台，共 5 个 NBT | 一般流程；空置室内，设备与自然生成待配置 |')
        print(sid+': published 5-module documentation and actual previews')
    # One compact review sheet outside all public asset and delivery directories.
    sheet=Image.new('RGB',(2000,7*410),(244,242,232));draw=ImageDraw.Draw(sheet);font=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',21)
    for row,(name,images) in enumerate(allviews):
        draw.text((15,row*410+3),name,font=font,fill='#253538')
        for col,im in enumerate(images):
            small=im.resize((500,380));sheet.paste(small,(col*500,row*410+29))
    sheet.save(args.reports/'cargoverse-factory-remaining-review.png')
    index=TRADE/'README.md';text=index.read_text(encoding='utf-8');block='\n'.join(['<!-- generated-factory-completion:start -->','## 工厂类主体模板进度','',
        '工厂分类的 12 个贸易点均已有专用主体 NBT 与本站独立收发平台文件。本批按一般流程补齐下列 7 站；原有 5 站的模板继续沿用各站记录。这里只表示模板文件已交付，现场组合、设备绑定与自然生成不因此自动完成。','',
        '| 本批贸易点 | 模板组成 | 状态 |','| --- | --- | --- |',*indexrows,'','<!-- generated-factory-completion:end -->',''])
    pattern=r'<!-- generated-factory-completion:start -->[\s\S]*?<!-- generated-factory-completion:end -->\s*'
    if re.search(pattern,text):text=re.sub(pattern,lambda _:block+'\n',text,count=1)
    else:text=text.rstrip()+'\n\n'+block
    index.write_text(text,encoding='utf-8')

if __name__=='__main__':main()
