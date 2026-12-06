# CargoVerse 工程测试

`testing/` 是可选的开发目录。`unit/` 保存 JUnit、测试数据和离线测量，`gametest/` 保存服务端场景，`dev/` 保存仪表预览、运输测试件及其独立注册。可直接从生产工程副本中省略整个 `testing/` 目录。测试服务器临时世界放在 `build/testing/run-gametest`，每次启动重建。

在代码仓库根目录执行：

```powershell
.\gradlew.bat build
.\gradlew.bat -PwithTests verifyCargoVerse
.\gradlew.bat -PwithTests runGameTestServer
.\gradlew.bat -PwithTests runDevClient
.\gradlew.bat -PwithTests runGameTestServer '-PgameTestNamespaces=cargoverse_transport,cargoverse_logistics'
```

`build` 默认只构建和校验正式 JAR。`verifyCargoVerse` 运行 JUnit 及正式 JAR 校验。`runGameTestServer` 启动专用测试服务器，默认覆盖全部测试命名空间。Windows 也可用 `testing/run.bat -Suite unit|verify|game`，其中 `-Clean` 会先执行 Gradle `clean`。表面 UI 离线测量使用 `.\gradlew.bat -PwithTests benchmarkWorldUi`。

`runDevClient` 在 `build/testing/run-dev-client` 独立运行，使用「CargoVerse 开发夹具」创造栏。不要把使用这些夹具的世界用作正式存档。A／B 指令站和创造模式蓝图打印机是随正式包交付的运营及创造玩法工具，不由这个开发开关控制。

单元测试验证数学、状态和数据契约。GameTest 验证需要真实世界、注册表、联动设备或故障注入的行为。相同交易流程优先复用一套场景，数据差异集中在有业务意义的输入变化。固定像素、图集尺寸、绘制语句及临时导出交给制作或人工验收流程。

专用物理测试网格默认位于 `(0,-59,0)`。可通过 `-PgameTestOriginX` 和 `-PgameTestOriginZ` 单独复现远坐标工况。视觉验收、多玩家压测和实机物理复测单独记录。
