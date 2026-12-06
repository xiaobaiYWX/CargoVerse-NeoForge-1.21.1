"""Publish floor plans, NBT-derived concept views and the station document."""
import argparse, importlib, json, re
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

renderer=importlib.import_module('render-reference-models')
reader=importlib.import_module('analyze-reference-nbt')
ROOT=Path(__file__).resolve().parents[3]
DOCS=ROOT/'CargoVerse-Docs/docs'
TRADE=DOCS/'10数据包定义与模板/07_贸易点'
IMAGES=DOCS/'assets/images/trade_points/resource/sky_station/far_reach_exchange'
FONT='C:/Windows/Fonts/msyh.ttc'

def floorplan(plan):
    im=Image.new('RGB',(860,850),(244,242,232));d=ImageDraw.Draw(im)
    font=ImageFont.truetype(FONT,24);small=ImageFont.truetype(FONT,16)
    d.text((26,18),plan['title']+' · 平面分区',font=font,fill='#253538')
    d.text((26,55),'北 / -Z ↑    '+plan['levels'],font=small,fill='#556667')
    s=min(620/plan['w'],540/plan['d']);ox=(860-plan['w']*s)/2;oy=107
    def bounds(r):return [ox+r[0]*s,oy+r[1]*s,ox+(r[2]+1)*s,oy+(r[3]+1)*s]
    for r in plan['floor']:d.rectangle(bounds(r),fill='#d5d8d0')
    colors=['#c3d9df','#e1d7b3','#ccdbc1','#d4c5de','#e6c8b5']
    for i,(label,r) in enumerate(plan['zones']):
        d.rectangle(bounds(r),fill=colors[i%len(colors)],outline='#6c797c',width=2)
    for r in plan['routes']:d.rectangle(bounds(r),fill='#f6f4e9',outline='#809a86',width=1)
    for x in range(plan['w']+1):d.line((ox+x*s,oy,ox+x*s,oy+plan['d']*s),fill='#b8bfba',width=1)
    for z in range(plan['d']+1):d.line((ox,oy+z*s,ox+plan['w']*s,oy+z*s),fill='#b8bfba',width=1)
    for reserve in plan['reserves']:d.rectangle(bounds(reserve[1]),outline='#80519e',width=3)
    if plan.get('marker') or plan['id'].endswith('_apron'):
        area=plan.get('marker') or next(r for label,r in plan['zones'] if label=='露天起降区')
        cx=(area[0]+area[2])/2;cz=(area[1]+area[3])/2
        for r in [[cx-4,cz-5,cx-3,cz+5],[cx+3,cz-5,cx+4,cz+5],[cx-2,cz-1,cx+2,cz+1]]:
            d.rectangle(bounds(r),fill='#ffffff')
    for r in plan.get('voids',[]):
        d.rectangle(bounds(r),fill='#f4f2e8',outline='#85918e',width=2)
    for run in plan.get('stairs',[]):
        x1,z1,x2,z2,y1,y2=run[:6];facing=run[6] if len(run)>6 else 'south'
        d.rectangle(bounds([x1,z1,x2,z2]),fill='#c4c1b7',outline='#526267',width=2)
        if facing in ('east','west'):
            for x in range(x1,x2+1):d.line((ox+x*s,oy+z1*s,ox+x*s,oy+(z2+1)*s),fill='#526267',width=2)
            cy=oy+(z1+z2+1)*s/2;a=ox+(x1+.3)*s;b=ox+(x2+.6)*s
            start,end=(a,b) if facing=='east' else (b,a);direction=1 if facing=='east' else -1
            d.line((start,cy,end,cy),fill='#253538',width=3)
            d.polygon([(end,cy),(end-10*direction,cy-6),(end-10*direction,cy+6)],fill='#253538')
        else:
            for z in range(z1,z2+1):d.line((ox+x1*s,oy+z*s,ox+(x2+1)*s,oy+z*s),fill='#526267',width=2)
            cx=ox+(x1+x2+1)*s/2;a=oy+(z1+.3)*s;b=oy+(z2+.6)*s
            start,end=(a,b) if facing=='south' else (b,a);direction=1 if facing=='south' else -1
            d.line((cx,start,cx,end),fill='#253538',width=3)
            d.polygon([(cx,end),(cx-6,end-10*direction),(cx+6,end-10*direction)],fill='#253538')
    for x,z in plan['columns']:
        q=[ox+(x+.2)*s,oy+(z+.2)*s,ox+(x+.8)*s,oy+(z+.8)*s];d.rectangle(q,fill='#303d44')
    for i,(label,r) in enumerate(plan['zones']):
        x=ox+(r[0]+.3)*s;y=oy+(r[1]+.15)*s;d.text((x,y),str(i+1),font=small,fill='#253538',stroke_width=2,stroke_fill=colors[i%len(colors)])
    for x in range(0,plan['w'],4):d.text((ox+(x+.1)*s,oy-23),str(x),font=small,fill='#506166')
    for z in range(0,plan['d'],4):d.text((ox-28,oy+z*s),str(z),font=small,fill='#506166')
    y=oy+plan['d']*s+27
    for i,(label,r) in enumerate(plan['zones']):
        xx=34+(i%2)*414;yy=y+(i//2)*31;d.rectangle((xx,yy+3,xx+18,yy+21),fill=colors[i%len(colors)]);d.text((xx+27,yy),f'{i+1}. {label}',font=small,fill='#253538')
    d.text((28,798),'■ 柱位   浅色带：通道   紫框：设备 / 航空净空预留   箭头：楼梯上行',font=small,fill='#556667')
    return im

def sheet(views,file,width=1720,row_height=670):
    im=Image.new('RGB',(width,((len(views)+1)//2)*row_height),(244,242,232))
    for i,v in enumerate(views):im.paste(v,((i%2)*860,(i//2)*row_height))
    im.save(file)

def main():
    p=argparse.ArgumentParser();p.add_argument('metadata',type=Path);p.add_argument('jar',type=Path);p.add_argument('--only',nargs='+');args=p.parse_args()
    report=json.loads(args.metadata.read_text(encoding='utf-8-sig'));IMAGES.mkdir(parents=True,exist_ok=True)
    models=renderer.Models(args.jar);exteriors=[];plans=[]
    for t in report['templates']:
        key=t['file'][:-4]
        if args.only and key not in args.only:
            exteriors.append(Image.open(IMAGES/(key+'_exterior.png')).copy())
            plans.append(Image.open(IMAGES/(key+'_plan.png')).copy())
            continue
        root=reader.read_nbt(Path(report['output'])/t['file'])
        ext=renderer.render(root,models,t['name']);ext.save(IMAGES/(key+'_exterior.png'));exteriors.append(ext)
        plan=floorplan(t['plan']);plan.save(IMAGES/(key+'_plan.png'));plans.append(plan)
        if key in ('stable_trade_cabin','finite_anomaly_vaults'):
            renderer.render(root,models,t['name']+' · 内部布局',cut=3).save(IMAGES/(key+'_cutaway.png'))
    sheet(exteriors,IMAGES/'overview.png');sheet(plans,IMAGES/'floor_plans.png',row_height=850)
    prefix='../../../../assets/images/trade_points/resource/sky_station/far_reach_exchange'
    rows=[]
    for t in report['templates']:
        key=t['file'][:-4];rows.append(f"| `{t['file']}` | {t['name']} | {' × '.join(map(str,t['size']))} | {t['notes']} | [平面]({prefix}/{key}_plan.png) · [外观]({prefix}/{key}_exterior.png) |")
    floor_rows=[]
    for t in report['templates']:
        q=t['plan'];z='；'.join(f'{name}：X={r[0]}…{r[2]}，Z={r[1]}…{r[3]}' for name,r in q['zones'])
        grid=f"X={q.get('gridX','见平面柱点')}；Z={q.get('gridZ','见平面柱点')}"
        floor_rows.append(f"| {t['name']} | {z} | {grid} | {q['levels']} |")
    reserves=[]
    for t in report['templates']:
        if t['reserved']:reserves.append('- **'+t['name']+'**：'+'；'.join(r['label']+'（'+', '.join(map(str,r['min']))+' → '+', '.join(map(str,r['max']))+'）' for r in t['reserved'])+'。')
    block='\n'.join([
     '<!-- generated-resource-templates:start -->',
     '## 独立建筑模板','',
     '六个独立模板分别承担营业、保管、接收、观测、航空出货与航空到货用途，仅使用 Minecraft Java 1.21.1 原版方块。主体范围包括空间布局、柱梁、楼地面、必要隔墙、门窗洞口、屋顶、楼梯及高位防护栏；室内为空房或空作业区，不放置家具、展品、货架、灯具、装饰标识和业务设备，不附带实体或实例绑定。航空平台中央的 H 地面标识属于基本停机引导设施，使用白色混凝土嵌入甲板。','',
     '存放路径：`<存档目录>/generated/cargoverse/structures/trade_points/resource/sky_station/far_reach_exchange/`。模板文件格式为 `.nbt`，加载名称见下表。','',
     '### 平面先行','',
     '先安排接待、值守、保管、交接与停靠区域，再根据分区边界和跨度确定柱位，依次搭建柱梁、楼地面、屋顶骨架、墙窗、屋面与楼梯。主体模板保证空间布局和构件连接；细节修饰与室内布置作为后续装修阶段。平面图与模板使用一致的分区和柱位坐标。','',
     f'![六个模板的平面分区]({prefix}/floor_plans.png)','',
     '| 模板 | 平面分区（局部 X、Z，含边界） | 柱网参考 | 地面标高 |',
     '| --- | --- | --- | --- |',*floor_rows,'',
     '柱网参考给出定位轴线，并非每个交点都设置柱子；实际柱位见平面图黑点。营业屋在入口处取消中柱，侧翼与主厅通过三格门洞连接。保管所与接收棚的中央通道净宽均为七格。观测平台通过三格净宽直跑楼梯上行，楼梯终点接入楼板开口。','',
     '### 外观与单体清单','',
     '深色木梁柱、浅色末地石砖墙、深板岩屋面与旧铜色棚顶构成统一材料体系。折翼主厅、高窗中廊、双侧低棚和高位平台形成不同轮廓；造型来自空间与结构层次。营业屋和保管所均为单层，屋顶下不设置夹层。','',
     f'![远界异常交换站概念总览]({prefix}/overview.png)','',
     '图片根据 NBT 方块与原版模型几何离线绘制，颜色采用材质平均色，灯光与部分特殊方块外形有简化；非游戏截图。','',
     '| 文件 | 建筑／构筑物 | 尺寸 X × Y × Z（格） | 内容 | 图片 |',
     '| --- | --- | --- | --- | --- |',*rows,'',
     f'[营业屋内部剖视]({prefix}/stable_trade_cabin_cutaway.png) · [保管所内部剖视]({prefix}/finite_anomaly_vaults_cutaway.png)','',
     '结构名称前缀：`cargoverse:trade_points/resource/sky_station/far_reach_exchange/`，后接文件名并去掉 `.nbt`。','',
     '### 设备与航空作业预留','',
     '坐标顺序 X, Y, Z，均相对各自模板原点，边界包含。表中地面标高指地面方块的 Y 坐标，人员站在该方块上表面：房屋与接收棚为 Y=0，观测楼板为 Y=6，航空甲板为 Y=2。航空甲板下保留梁格和支点；与房屋同高拼接时，航空模板原点应相对房屋原点降低两格。两个平台各有 23×23 格起降区，棚顶均位于起降区之外。上方净空需结合载具与场地保留，NBT 不会清理包围盒之外的障碍。','',
     *reserves,'',
     '接收棚承担平台后的分类与人工交接。观测平台为可进入的高位构筑物，应布置在飞行通道之外；后部屋盖不跨越楼梯。模板含包围盒内空气，加载前确认放置范围。结构方块中填写上述前缀与文件名（去掉 `.nbt`）；修改后沿用同一结构名称，按实际原点和尺寸保存至磁盘。','',
     '### 放置与检查','',
     '放置后检查入口与场地标高、连续通道、门扇开启空间和楼梯上下连接。人员通道至少保留两格通行高度，设备预留范围内避免构件冲突；航空净空还需结合实际载具和周边地形确定。','',
     '<!-- generated-resource-templates:end -->',''
    ])
    doc=TRADE/'resource/anomaly/远界异常交换站.md';content=doc.read_text(encoding='utf-8')
    pattern=r'<!-- generated-resource-templates:start -->[\s\S]*?<!-- generated-resource-templates:end -->\s*'
    if not re.search(pattern,content):raise ValueError('Missing station documentation marker')
    content=re.sub(pattern,lambda _:block+'\n',content,count=1)
    content=re.sub(r'^> 已同步内置(?:经济)?数据包；.*$', '> 已同步内置经济数据包；独立建筑模板与概念图见下文，模板尚未接入自然生成。',content,count=1,flags=re.M)
    content=re.sub(r'^\*\*建筑形象：\*\*.*$', '**建筑形象：**深色梁柱与浅色墙体构成远域前哨，营业屋、双库间和开放棚通过不同平面与屋面组织体量；高位观测平台提供竖向层次，航空甲板保持平整开放。',content,flags=re.M)
    content=re.sub(r'^\| 异常构件观测架 \|.*$', '| 高位观测平台 | 外部直跑楼梯连接高位观察区，后半部设屋盖；仅预留观察与设备布置空间。 |',content,flags=re.M)
    content=content.replace('**行走与装卸路线：**清楚可辨的泊位 → 直达营业核心 → 两侧异常货物柜；视觉错位结构放在不可进入的外围。','**行走与装卸路线：**航空泊位 → 地面操作带 → 营业核心与独立库间；观测平台使用单独楼梯，不占用货物通道。')
    content=content.replace('| 结构组成 | 异常结构外壳与独立交易甲板 |','| 结构组成 | 营业与保管建筑、高位观测平台及独立航空甲板 |')
    doc.write_text(content,encoding='utf-8')
    print('Updated selected template images, overview sheets and station documentation.')

if __name__=='__main__':main()
