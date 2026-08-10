# CargoVerse 测试工具

在项目根目录执行：

```powershell
.\tools\cargoverse-test.bat -Suite unit
.\tools\cargoverse-test.bat -Suite verify
.\tools\cargoverse-test.bat -Suite game
```

推荐使用 `.bat` 入口，以避免本机 PowerShell 执行策略拦截脚本。

- `unit`：运行无需启动 Minecraft 的 JUnit 测试。
- `verify`：运行 CargoVerse 聚合验证，适合作为提交前检查和 CI 入口。
- `game`：启动 NeoForge GameTest 服务器，运行必须依赖游戏环境的测试。
- `-Clean`：执行测试前先清理 Gradle 构建产物。

首批测试重点覆盖货柜数据访问边界、轨道连接索引、轨道恢复队列以及货物类型规范化。
