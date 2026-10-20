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

`verify` 当前只聚合单元测试，不会自动启动 GameTest 或构建 JAR。完整提交前检查使用 `./gradlew.bat test jar runGameTestServer`，结果不能替代多人压测与客户端视觉验收。

## 货物重构后的工具边界

已移除依赖旧抽象货物的 `generate-test-trade-points.cjs`、图标缩放工具及其说明。A／B 测试站商品直接维护 schema 3 的实际物品资源表与外部文档；不从运输分类或质量自动生成价格。旧站点脚本的经济导入仍含历史格式，不能用于发布当前交易内容，详见结构工具说明。

## 测试维护边界

- JUnit 保留状态机、方向/命中几何、交易补偿、NBT 往返、网络数据限制和索引行为验证。
- 架构检查优先约束稳定的依赖方向；不以文件行数、私有变量名、特定调用表达式或历史拆分文件清单作为验收条件。
- 2026-09-05 清理了 11 份上述实现快照式测试，改用依赖方向检查及冻结资产维护行为测试。保留现有物理 GameTest 与资源有效性检查，不用删除行为测试来掩盖失败。
- 档案测试以当前 `radar_chart` 配置结构为夹具；调度点测试遵循当前运行时的 active 资产口径，pending_removal 仍保存身份但不再占点。
- 冻结资产测试覆盖独立计时、禁用条件、重启、短暂上线、预算轮询和整资产队列。真实跨维度静态/Sable 删除仍需在备份测试存档验收；JUnit 通过不等价于物理集成验证。
- Windows 短类路径 JAR 只保存路径；`test` 额外声明真实运行时类路径及架构检查源码作为输入，生产类、资源或被检查源码变化时不得沿用旧的通过结果。
