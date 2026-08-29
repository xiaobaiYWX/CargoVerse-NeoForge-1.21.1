# 贸易点经济仪表板素材

来源：`D:\仓库\天空遗民整合包\自制MOD工程\美术资产\通商惠工\GUI\通用素材\元素`。

以下文件原样复制到 `src/main/resources/assets/cargoverse/textures/gui/elements/`，未改画或重采样：

| 原文件 | 游戏资源文件 | 源图尺寸 |
| --- | --- | --- |
| 时钟.png | clock.png | 134×151 |
| 活跃度.png | activity.png | 154×94 |
| 贸易额.png | trade_value.png | 139×133 |
| 进度条.png | progress_filled.png | 57×96 |
| 进度条_空.png | progress_empty.png | 57×96 |

`TradePointDashboardPanel` 在固定 GUI 坐标中显示三个指标。`SegmentedTextureProgressBar` 独立绘制绿／灰整格，默认 20 格、每格 6×11、间距 1；默认素材路径可被资源包覆盖，也可在构造器中指定其他贴图。组件不计算业务活跃度或贸易额。

对齐及 API 规范见文档仓库 `docs/06开发与运维/02_UI信息显示与数据入口.md`。原输入／输出库存面板已移除，其他装卸终端的库存 UI 未改变。
