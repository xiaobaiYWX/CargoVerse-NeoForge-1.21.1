# CargoVerse 测试工具

在项目根目录执行：

```powershell
.\tools\cargoverse-test.bat -Suite unit
.\tools\cargoverse-test.bat -Suite verify
.\tools\cargoverse-test.bat -Suite game
```

推荐使用 `.bat` 入口，避免本机 PowerShell 执行策略拦截脚本。

- `unit`：运行不需要启动 Minecraft 的 JUnit 测试。
- `verify`：运行 CargoVerse 聚合验证，适合作为提交前检查和 CI 入口。
- `game`：启动 NeoForge GameTest 服务器，运行依赖游戏环境的测试。
- `-Clean`：执行测试前先清理 Gradle 构建产物。

`verify` 聚合单元测试与 `verifyReleaseJar`，会构建并检查正式 JAR，不启动 Minecraft。完整收尾检查使用 `./gradlew.bat verifyCargoVerse runGameTestServer`，结果不能替代多人压测与客户端视觉验收。

运行时代码放在 `src/main`，世界测试及夹具放在 `src/gametest`，JUnit 放在 `src/test`。开发运行仍加载 GameTest；正式包不包含这些测试类、批次钩子和六份生成场景。`verifyReleaseJar` 同时拒绝没有现行源码的资源条目，防止历史 build 输出混入发布。两类资源任务重做时清理 build 内各自的输出目录，不需要通过手工恢复旧资源修复启动。

通用和载具仪表测试方块不再列入普通创造栏；需要开发展示时使用 `/give @s cargoverse:instrument_test_block` 或 `/give @s cargoverse:vehicle_instrument_test_block`。模板锚点、质量占位方块和管理员命令仍有正式用途，不归入可删除测试夹具。

专用 GameTest 启动将网格固定在 `(0,-59,0)`，保持原生物理初始场景可重复；原版随机网格可能落到约 ±1500 万格，已观测到夹具初始位置偏移。测试专用 Mixin 不进入正式 JAR，也不改变普通客户端或服务器的世界布局。需要调查远坐标精度时可显式运行以下探针；它可能因初始对齐失败而退出，不替代常规回归：

```powershell
./gradlew.bat runGameTestServer '-PgameTestNamespaces=cargoverse' '-PgameTestOriginX=14000000' '-PgameTestOriginZ=14000000'
```

## 货物重构后的工具边界

已移除依赖旧抽象货物的 `generate-test-trade-points.cjs`、图标缩放工具及其说明。A／B 测试站商品直接维护 schema 3 的实际物品资源表与外部文档；不从运输分类或质量自动生成价格。旧站点脚本的经济导入仍含历史格式，不能用于发布当前交易内容，详见结构工具说明。

## 测试维护边界

- JUnit 保留状态机、方向/命中几何、交易补偿、NBT 往返、网络数据限制和索引行为验证。
- 架构检查优先约束稳定的依赖方向；不以文件行数、私有变量名、特定调用表达式或历史拆分文件清单作为验收条件。
- 2026-09-05 清理了 11 份上述实现快照式测试，改用依赖方向检查及冻结资产维护行为测试。保留现有物理 GameTest 与资源有效性检查，不用删除行为测试来掩盖失败。
- 档案测试以当前 `radar_chart` 配置结构为夹具；调度点测试遵循当前运行时的 active 资产口径，pending_removal 仍保存身份但不再占点。
- 冻结资产测试覆盖独立计时、禁用条件、重启、短暂上线、预算轮询和整资产队列。真实跨维度静态/Sable 删除仍需在备份测试存档验收；JUnit 通过不等价于物理集成验证。
- Windows 短类路径 JAR 只保存路径；`test` 额外声明真实运行时类路径及架构检查源码作为输入，生产类、资源或被检查源码变化时不得沿用旧的通过结果。

## 生物打包机资源

`node tools/import-bio-packer-model.cjs <生物围栏导出目录> <玩家装卸区标记杆导出目录>` 导入模型、物品display与黄色贴图。世界模型剥离旋转件，复用通用区域标记动画；源旋转件分组发生改变时工具会拒绝导入，需同时核对渲染器位置。

生物识别专项：`./gradlew.bat runGameTestServer -PgameTestNamespaces=cargoverse_biological`，仅运行四向区域／接口／拆除与实体聚合／失效两项世界回归。
