"""Publish VBS's simple open deck and planting revision, replacing the greenhouse proposal."""
import re,sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
from publish_manufacturers import publish_station,TRADE,DOCS,LIB

PAGE='06_VBS_绿植高台制造场.md'
OLDPAGE='06_VBS_拱顶温室制造场.md'
INFO={'name':'绿洲农业联盟','page':PAGE,'title':'绿植高台制造场','height':11,
      'operator':'(10, 2, 26) → (13, 5, 29)，首层干燥操作位',
      'style':'后部仅设置六格深的二层开放操作平台，以侧梯连通；首层右侧和外围布置密集树叶、蕨类与花草。木柱梁、浅色柱脚和白色边缘构件配黄绿色标识，24×24 生产面、设备位与人员通路保持空旷。',
      'sites':['resource/梯田农林站','resource/云泽水产与育种站','factory/绿洲生物工程站']}

def edit(file,replacements):
    s=file.read_text(encoding='utf-8')
    for a,b in replacements:s=s.replace(a,b)
    file.write_text(s,encoding='utf-8')

def main():
    descriptions=[
      '沿农产品装卸仓道路接入 VBS 绿植高台制造场。制造台和干燥操作位保留在首层左侧；首层右侧与外围种植植物，二层开放平台供后续操作布置，成品在地面露天场生成。',
      '在育种温室侧接入 VBS 绿植高台制造场。首层设备与操作位保持干燥，养殖水体不进入生产面；二层为开放操作平台，植物只布置在净空外。成品按现场路线转运至原收发平台。',
      '生态大厅通过道路连接 VBS 绿植高台制造场。首层预留实际制造台，二层开放操作平台留待内部设备布置，首层右侧与外围布置绿植。原合作柜目录、材料来源与服务能力保持不变。']
    for site,description in zip(INFO['sites'],descriptions):
        publish_station('vbs',INFO,site)
        folder=TRADE/site
        edit(folder/'02_货柜生成结构.md',[
          ('**31 × 22 × 31**','**32 × 22 × 31**'),
          ('| 设备操作空间 |','| 首层操作空间 |'),
          ('沿边侧路线进入设备棚','沿边侧路线进入首层设备区'),
          ('| 坐标基准 |','| 二层开放平台 | 楼板 Y=7，X=0…31、Z=25…30；操作预留 (2, 8, 26) → (29, 11, 29) |\n| 侧梯 | X=29…30、Z=19…24，两格通行净宽，六级朝 +Z 上行，阶梯 Y=2…7 |\n| 主要绿植区 | 首层 X=15…27、Z=26…30 与外围边缘；避开设备、生产范围和通路 |\n| 坐标基准 |'),
          ('屋顶、框架、灯具和边栏位于生成空腔之外。','二层为开放操作台，实际制造台位于首层设备位。平台楼板、立柱、楼梯、灯具和植物位于生成空腔之外。')])
        f=folder/'货柜制造台定义.md';s=f.read_text(encoding='utf-8')
        s=re.sub(r'(## 建筑、生成与交付\n\n)[^\n]+',lambda m:m.group(1)+description,s,count=1)
        s=re.sub(r'机器在地面木棚预留[^；]+；','机器在首层预留 5×4×6，另设干燥操作位、二层开放平台和 24×24 平整露天生产面；',s)
        s=s.replace(OLDPAGE,PAGE).replace('拱顶温室制造场','绿植高台制造场')
        f.write_text(s,encoding='utf-8')
    farm=TRADE/'resource/梯田农林站/02_货柜生成结构.md'
    edit(farm,[('货柜制造及实际存在的基础领取使用本附件的一处生成点。','本站既有基础领取与普通制造共用附件的一处生成点，注册权益继续独立保留。')])
    f=LIB/'00_总体说明.md';s=f.read_text(encoding='utf-8')
    s=s.replace(OLDPAGE,PAGE).replace('拱顶温室制造场','绿植高台制造场')
    s=s.replace('现有模板为 31×31 格，DMC 版为容纳独立侧梯采用 32×31 格','现有模板为 31×31 格；DMC 与 VBS 版含独立侧梯，采用 32×31 格')
    s=re.sub(r'(\| 绿洲农业联盟（VBS） \|[^\n]+\| )31×22×31',r'\g<1>32×22×31',s)
    s=s.replace('VBS 版制造台位于 Y=1 木棚地坪，右侧玻璃工作间地坪 Y=2','VBS 版制造台位于 Y=1 首层地坪，二层开放操作楼板 Y=7，首层和外围布置植物')
    f.write_text(s,encoding='utf-8')
    edit(TRADE/'结构搭建说明/README.md',[
      ('VBS 拱顶温室制造场','VBS 绿植高台制造场'),
      ('VBS 的玻璃工作间高一格，实际制造台仍在地面木棚。','VBS 采用二层开放操作台，实际制造台保持在首层，植物布置于首层右侧和外围。')])
    edit(DOCS/'10数据包定义与模板/08_货柜制造台/制造服务分布与模块生成方案.md',[
      ('VBS 的制造台同样保持在 Y=1，只有玻璃工作间抬高至 Y=2；','VBS 的制造台同样保持在 Y=1，二层开放操作楼板位于 Y=7，首层与外围增加植物；')])
    print('Replaced VBS with one open upper deck and planted lower/peripheral areas; all three sites updated, loading ID unchanged.')

if __name__=='__main__':main()
