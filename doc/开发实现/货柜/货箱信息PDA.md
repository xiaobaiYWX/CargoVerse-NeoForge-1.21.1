# 货箱信息 PDA 实现

对外规则与操作见[原章节](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/03%E7%BB%84%E4%BB%B6%E6%89%8B%E5%86%8C/%E6%89%8B%E5%86%8C%E4%B8%8E%E5%AF%BC%E8%88%AA/04_%E8%B4%A7%E7%AE%B1%E4%BF%A1%E6%81%AFPDA.md)。

## 实现与维护边界

- 服务端访问、会话与清空操作由 `CargoInspectionService` 处理；HUD 和详情都由 `CargoInspectionProjection` 生成只读投影，数值仪表使用 `CargoInspectionGauges`，不从格式化字符串反推数值。
- 客户端分为交互屏幕、`CargoInspectionAtlas` 图块裁剪、`CargoInspectionLayout` 布局/命中、`CargoInspectionRenderer` 仪表/能力绘制。背景固定布局与清空按钮命中范围使用同一图集坐标。窗口重排会取消正在进行的长按。
- 能力名称直接传输翻译键和等级参数，图案与说明在能力条目变化时准备；旧文字 HUD 回包和空兼容分支已删除。网络版本见[统一数据契约](07_运行时与存档.md#当前数据契约)，不改变资产存档格式。
- 回归覆盖固定底图布局、滚动及按钮命中、DTO 参数边界、数值定位、最近一次致损撞击持久化与装载重置；服务端 GameTest 使用 `cargoverse_inspection` 和 `cargoverse_transport` 命名空间验证实际交互与运输。
