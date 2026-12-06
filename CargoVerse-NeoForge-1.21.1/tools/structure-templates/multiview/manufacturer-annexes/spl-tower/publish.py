"""Link the optional standalone tower into SPL's existing public structure pages."""
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]/'container-manufacturing'))
from publish_manufacturers import TRADE

def main():
    link='../../common/制造商通用附属结构/01_SPL_圆柱物流塔台.md'
    asset='../../../../assets/images/trade_points/common/manufacturer_annexes/spl/control_tower_01'
    section=f'''## 独立附属模板：SPL 圆柱物流塔台

可选用[圆柱物流塔台 01](<{link}>)作为独立观察与值守建筑。尺寸 **12×18×12**，含圆形基座和屋檐；圆柱塔身内设两格宽四段折返楼梯，上部为环形玻璃观察室，保留橙色、白色和深灰色识别元素。

![SPL 圆柱物流塔台概念图](<{asset}/concept.png>)

![SPL 圆柱物流塔台实际模板](<{asset}/actual.png>)

加载名称：`cargoverse:common/manufacturer_annexes/spl/control_tower_01`。本次提供独立 NBT，未替换本站原主体或合入整站；入口地坪 Y=1，观察室地坪 Y=12，内部控制台和实际设备留待场地布置。建筑仅提供观察与交通空间，不改变本站业务服务。
'''
    for site in ('market/远航货运枢纽','market/云港民生集配站','market/天空城综合市场'):
        f=TRADE/site/'01_外观与装饰参考.md';s=f.read_text(encoding='utf-8')
        if '## 独立附属模板：SPL 圆柱物流塔台' not in s:s=s.rstrip()+'\n\n'+section
        f.write_text(s,encoding='utf-8')
        f=TRADE/site/'00_总体说明.md';s=f.read_text(encoding='utf-8')
        note=f'可选独立附属建筑：[SPL 圆柱物流塔台 01](<{link}>)，12×18×12，已提供独立 NBT；[概念及实际展示](<01_外观与装饰参考.md#独立附属模板spl-圆柱物流塔台>)见外观参考。未合入本站整站，不改变功能安排。'
        if note not in s:s=s.rstrip()+'\n\n'+note+'\n'
        f.write_text(s,encoding='utf-8')
    f=TRADE/'结构搭建说明/README.md';s=f.read_text(encoding='utf-8')
    note='[制造商通用附属结构](<../common/制造商通用附属结构/00_总体说明.md>)另外提供 SPL 圆柱物流塔台：12×18×12，内部楼梯连通上部环形观察室；作为独立建筑按需拼接，不属于货柜生产场地。'
    if note not in s:s=s.replace('## 站点索引',note+'\n\n## 站点索引',1)
    f.write_text(s,encoding='utf-8')
    print('Published optional SPL round tower links and images; station NBT and services unchanged.')

if __name__=='__main__':main()
