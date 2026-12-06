# CargoVerse 制作工具

工程测试入口已移至 [`testing/`](../testing/README.md)。

自制 HTML 编辑器等小型开发工具统一放在 [`dev-tools/`](../dev-tools/README.md)。

## 货物重构后的工具边界

已移除依赖旧抽象货物的 `generate-test-trade-points.cjs`、图标缩放工具及其说明。A／B 测试站商品直接维护 schema 3 的实际物品资源表与外部文档；不从运输分类或质量自动生成价格。旧站点脚本的经济导入仍含历史格式，不能用于发布当前交易内容，详见结构工具说明。

## 围场模型资源

`node tools/import-enclosure-models.cjs <生物围场目录>` 读取目录内的`二进制模型`导出及根目录PNG，导入核心本体、左右门、围栏柱体与侧栏、有效标识、物品 display，并重建`EnclosureCoreShapes`碰撞数据。核心保留1～4号仪表基座；有效标识自动移到18px高的围栏柱顶。

更新基座布局时还应同步核对`EnclosureCoreWorldUi`的表面锚点；围栏接点对应5、6号部件，独立隧道入口只接左侧底层中部。生成的碰撞体和贴图使用现有模型目录。
