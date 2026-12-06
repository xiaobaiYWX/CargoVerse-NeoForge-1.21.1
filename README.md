# CargoVerse（万物在途）

CargoVerse 是为《天空遗民》整合包开发的 NeoForge 1.21.1 货柜贸易模组。玩家可以购买物理化货柜，将其装载到飞行器或运输平台，完成带有限时、环境和操作限制的运输任务，再在其他贸易点出售。

项目数据格式以当前源码和数据包定义为准。

当前货物系统使用实际物品、原生流体与生物载荷：一柜一种完整变体，物品数量按pcs、流体按mB，运输损耗直接扣除原生载荷。玩家贸易点管理核心通过插入结算器认领，各终端独立维护报价和权限。出售、收购终端、自动装卸设备与原生仓储均使用隧道入口接入，同频入口共享仓储，实际装卸仍核验实体隧道连通和默认32格路径距离。手持入口右键已有入口复制网络频率；空白入口放置时创建新网络，原隧道链接器暂作保留组件。公共交易统一结算。货物装载机与货柜卸载机接入同频仓储后可独立运行，使用红石和检测光束触发转移。

货柜卸载机 `cargoverse:automatic_cargo_unloader` 提供独立红石自动化。通电后沿光束识别货柜，按无人机往返周期把物品、流体或生物送入同频且实际连通的仓储。入口按接入面提供对应的仓储能力，围场可独立接收。具体用法见[货柜卸载机](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/03%E7%BB%84%E4%BB%B6%E6%89%8B%E5%86%8C/%E7%8E%A9%E5%AE%B6%E7%89%A9%E6%B5%81/06_%E8%B4%A7%E6%9F%9C%E5%8D%B8%E8%BD%BD%E6%9C%BA.md)。

自然站资源表配置报价及符合资格的买卖所授予的许可证经验。物资供应推进该站繁荣度，并在有制造商归属的站点给予个人声望。正式站点报价、库存和代表航程在 Beta 试运中继续校准。A／B 指令测试站保留在正式包，作为管理员主动布置的演练站，不参与自然生成。

玩家交易终端的装卸区域固定为模型南面外的 16×16×8，随朝向旋转，管理员可调节左、中、右对齐。网络归属、区域几何和表面就绪状态分别维护，状态灯不是激活前置条件。核心安装的结算器直接使用物品模型，不维护几何和贴图副本。

液体正式契约见[液体运输](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/02%E7%B3%BB%E7%BB%9F%E8%A7%84%E5%88%99/%E8%B4%A7%E7%89%A9%E4%B8%8E%E8%B4%A7%E6%9F%9C/13_%E6%B6%B2%E4%BD%93%E8%BF%90%E8%BE%93.md)。气态 Fluid 已复用同一流体后端，生物已接入统一舱室、玩家／自然站交易和核心后方固定位置释放；剩余重点为正式数据平衡、特殊实体范围，以及客户端视觉、Sable 实运和多人压力验收。

生物仓库使用 `cargoverse:enclosure_core`（围场核心，3×3×2多方块终端）和 `cargoverse:enclosure_fence`（标记围栏）。围栏接入核心后侧两端的5、6号接点，与核心底层处于同一水平面，机身其他位置不参与连接；核心内部后侧三格计入闭环。在核心左侧底层中部安装独立隧道入口，设置为与目标终端入口相同的网络频率，正式隧道不直接连接核心；四个保留的仪表基座依次显示围场状态、周长、内部面积和最大容量，不再通过右键输出测试数值。最大容量为内部面积每4㎡容纳1只生物，向下取整；同一围场在不同核心、终端及物种之间共用容量。超量手动放入的生物仍保留，库存仅识别容量以内的可运输个体；卸货按现有实际生物数量检查剩余名额，确认提交前再次重验，已满时拒绝继续添加。有效闭环的围栏顶端显示有效标识，连接线只沿实际边界拼接，支线和合并后的内部分隔不显示。断开失效、修复恢复，单条连接线不合并围场，共同外圈形成后多个核心读取相同范围。外圈周长上限128格，包含核心；从核心底层向上检测8格，可通过 `[livingEnclosure]` 的 `maxPerimeter`（8～128）、`height` 调整。围场核心可独立接入现有生物装卸物流，无需绑定贸易点。

当前工程版本为 `1.0.0-beta.1`。验证结果与剩余发布门槛见[项目收尾审查](doc/PROJECT_CLEANUP.md)。

Beta 仅支持当前 CargoVerse 存档格式，不迁移开发版数据。建议新建世界。模组不会在启动时扫描历史存档、创建额外的世界标记或自动删除磁盘数据。

发布包只包含运行时所需的代码、数据、资源和游戏内航运手册。创造模式蓝图打印机保留，仍按创造模式／管理员权限使用。仪表预览方块和运输条件测试货物只由开发客户端及测试服务器加载。工具源码、设计草案、制作文件和历史资料不随 JAR 分发。

## 仓库导航

本仓库是 CargoVerse 的主仓库，用于保存可编译源码、模组资源、构建配置与版本发布。

| 仓库 | 定位 |
|---|---|
| **[CargoVerse-NeoForge-1.21.1](https://github.com/xiaobaiYWX/CargoVerse-NeoForge-1.21.1)** | 当前主仓库：NeoForge 1.21.1 源码、构建与发布 |
| [CargoVerse-Docs](https://github.com/xiaobaiYWX/CargoVerse-Docs) | 正式文档、数据格式与结构制作规范 |

问题反馈、代码提交和版本发布以本主仓库为准；仅修改说明文档时，请前往文档仓库。

自制的小型开发与资源制作工具统一放在 [`dev-tools/`](dev-tools/README.md)，当前提供 [Minecraft 程序化动态贴图生成器](dev-tools/procedural-texture-generator/index.html)，可直接在浏览器中离线打开。

## 一级系统

| 系统 | 范围 |
| --- | --- |
| 主要贸易点系统 | 普通终端、自然贸易点、资源表、库存经济、结构绑定及相关功能方块 |
| 玩家贸易点系统 | 玩家私人贸易点的核心、管理与公共终端，聚合仓库、装卸区、权限和地图广播 |
| 货柜系统 | 货柜模板与定义、物理货柜实例、运输数据、对接和贴花 |
| 玩家档案系统 | 玩家航运手册、贸易地图、许可证、制造商发现、声望、生涯统计和持久化数据 |
| 载具构件与仪表 | 机械直轨与滑车、载具端信息显示、导航硬件与航行仪表 |

源码边界、共享基础设施和新增内容落位规则见 [ARCHITECTURE.md](doc/ARCHITECTURE.md)。

鼠标悬停在支持演示的物品上，按住 **W** 即可打开 Create「思索」。贸易设施、货柜搭建与连接、载具仪表、航行引导台、质量配平及机械直轨的演示入口见[组件手册](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/03%E7%BB%84%E4%BB%B6%E6%89%8B%E5%86%8C/README.md)。

可组装成品的「思索」会根据数据包配方生成逐层搭建演示。玩家用 Create 扳手右键组装核心来消耗材料、取得成品。 [世界组装配方](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/04%E6%95%B0%E6%8D%AE%E8%A7%84%E8%8C%83/%E7%BB%84%E8%A3%85%E9%85%8D%E6%96%B9.md)

在航运手册的贸易地图中双击标记或点击信息卡上的指南针，可设置个人目的地。导航区域可以定位或清除目标，目的地随玩家档案保存。手持手册、磁石指南针或追溯指针右键航行引导台可以写入目标坐标。空手右键配置 PID。[贸易地图与个人导航](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/03%E7%BB%84%E4%BB%B6%E6%89%8B%E5%86%8C/%E6%89%8B%E5%86%8C%E4%B8%8E%E5%AF%BC%E8%88%AA/03_%E8%B4%B8%E6%98%93%E5%9C%B0%E5%9B%BE%E4%B8%8E%E4%B8%AA%E4%BA%BA%E5%AF%BC%E8%88%AA.md)

自然贸易点繁荣度屏板可组成 4×2、6×3 或 8×4 的整屏，显示站名、等级阶段和升级进度。屏幕根据贸易点的制造商归属选取背景。使用说明见[繁荣度显示屏](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/02%E7%B3%BB%E7%BB%9F%E8%A7%84%E5%88%99/%E8%87%AA%E7%84%B6%E8%B4%B8%E6%98%93%E7%82%B9/02_%E7%B9%81%E8%8D%A3%E5%BA%A6%E6%98%BE%E7%A4%BA%E5%B1%8F.md)。

质量配平方块（`mass_trim_block`）放置时正面朝向玩家。六面取最大红石输入，0～15 级分别对应 0～15 Kpg，核心随信号逐级变亮。质量、质心与惯量由 Sable 按方块状态维护。[质量配平方块](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/03%E7%BB%84%E4%BB%B6%E6%89%8B%E5%86%8C/%E8%BD%BD%E5%85%B7%E4%BB%AA%E8%A1%A8/03_%E8%B4%A8%E9%87%8F%E9%85%8D%E5%B9%B3%E6%96%B9%E5%9D%97.md)

## 技术栈

| 项目 | 当前目标 |
|---|---|
| Minecraft | 1.21.1 |
| Java | 21 |
| 模组加载器 | NeoForge 21.1.233 起 |
| 物理结构 | Sable |
| 载具生态 | Create / Create Aeronautics |
| 数据定义 | Minecraft 数据包 JSON 与 NBT 结构模板 |

## 运行模型

```text
数据包定义
├─ cargoverse_item_properties/<form>/<物品路径>.json（位于物品自身命名空间）
├─ cargoverse_fluid_properties/liquid/<流体路径>.json（位于流体自身命名空间）
├─ cargoverse:item_storage_adapters.json（已验证空态适配器清单）
├─ cargo_containers
├─ manufacturers
├─ starter_containers
├─ trade_points
├─ trade_points/resource_tables
├─ trade_point_structure_bindings/<factory|market|resource>
└─ trade_points/trade_points_subfunctions/
   ├─ cargo_manufacturing_platform_definitions
   └─ registration_point_definitions
        ↓
服务端运行时状态
├─ 货柜实例
├─ 贸易点经济
├─ 运输许可、制造商发现与声望
├─ 玩家生涯统计
└─ 结构实例绑定
        ↓
世界表面终端、管理员 GUI、HUD、物理结构与交易操作
```

服务端是价格、库存、实际货物数量、运输损耗和交易结果的唯一权威来源。客户端快照只负责显示。

## 数据包入口

```text
data/<namespace>/
├─ cargoverse_item_properties/<form>/<物品路径>.json
├─ cargoverse_fluid_properties/liquid/<流体路径>.json
├─ cargo_containers/
├─ manufacturers/
├─ trade_points/
│  ├─ resource_tables/
│  └─ trade_points_subfunctions/
│     ├─ cargo_manufacturing_platform_definitions/
│     └─ registration_point_definitions/
├─ starter_containers/
├─ trade_point_structure_bindings/
│  ├─ factory/
│  ├─ market/
│  └─ resource/
├─ structure/
└─ worldgen/
```

内置运输属性按资源 ID 分别维护，当前发布包含 2346 份物品属性、26 份流体属性和 80 份生物属性。作者格式统一为 schema 3。货柜有 90 份定义、105 份 G2 模板，每款声明固体、流体或活体中的一种运输介质。装载时冻结运输规则和贴花，重载不会改写途中货物。实际模板清单与 SHA-256 见 `tools/container-template-catalog.json`，可用 `tools/verify-container-templates.cjs` 只读核验。详见[运输属性规范](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/04%E6%95%B0%E6%8D%AE%E8%A7%84%E8%8C%83/%E8%BF%90%E8%BE%93%E5%B1%9E%E6%80%A7/README.md)及[货柜定义](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/04%E6%95%B0%E6%8D%AE%E8%A7%84%E8%8C%83/%E8%B4%A7%E6%9F%9C/01_%E8%B4%A7%E6%9F%9C%E5%AE%9A%E4%B9%89.md)。

`cargoverse:container_loader`、`cargoverse:cargo_unloader`、`cargoverse:cargo_manufacturing_platform` 与许可证注册终端分别承担装载、卸载、空柜制造和许可证业务。普通贸易点的装载、卸载和生成范围由定位点提供；玩家贸易点的装卸终端使用各自的固定检测范围。业务终端没有默认定位回退。早期无功能终端与旧舰船速度传感器已移除，不保留装饰壳或兼容注册；旧开发存档中的对应方块和物品不再受支持。

交易币种固定为 `cargoverse:void_byte`。玩家必须携带 `cargoverse:void_settlement_unit` 才能完成需要付款或收款的业务；终端价格仪表统一显示缩写 `VB`。虚空混合物保留异常物质设定，不再提供抽象货物定义、世界流体或配套流体储运，也不会自动转换为交易余额。

## 文档

维护模组时，从[工程文档](doc/README.md)查找架构、源码入口、构建测试和性能排查。

[外部文档中心](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/README.md)提供玩法、设计和整合包制作规范。

推荐入口：

- [一级系统总览](<https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/00阅读导航/系统边界/README.md>)
- [项目概览](<https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/01玩法指南/01_项目概览.md>)
- [货柜定义系统](<https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/04数据规范/货柜/01_货柜定义.md>)
- [贸易点运行时与经济](<https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/02系统规则/自然贸易点/01_运行与经济.md>)
- [贸易点结构生成与制作](<https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/06制作与开发/结构制作/贸易点/01_生成与制作规范.md>)
- [数据包维护流程](<https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/06制作与开发/运维与验证/01_数据包维护流程.md>)
- [虚空字节与虚空混合物](<https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/02系统规则/经济与货币/01_虚空字节与虚空混合物.md>)
- [命令](<https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/06制作与开发/运维与验证/03_命令.md>)
- [世界表面 UI 系统](doc/开发实现/世界表面UI/README.md)
- [玩家贸易点](<https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/02系统规则/玩家贸易点/README.md>)
- [航运手册与玩家档案](<https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/02系统规则/玩家档案/README.md>)
- [载具仪表](<https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/03组件手册/载具仪表/README.md>)
- [服务器性能检查](doc/维护/04_服务器性能检查.md)

## 开发数据包

当前整合包开发环境使用 KubeJS 数据目录覆盖模组内置资源：

```text
.minecraft/kubejs/data/cargoverse
```

数据调整应先在外部数据包中通过 `/reload` 验证，格式确定后再同步回项目资源。不要同时维护两份不同内容的同名资源。

## 构建

Windows：

```powershell
.\gradlew.bat build
```

默认构建编译 `src/main` 并校验发布 JAR。工程测试在可选的 `testing/` 目录，使用 `.\gradlew.bat -PwithTests verifyCargoVerse runGameTestServer` 执行完整回归。日常变更可按影响范围选测。见[测试说明](testing/README.md)和[变更验证策略](doc/维护/06_变更验证策略.md)。现行版本与保存边界见[运输运行时](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/02%E7%B3%BB%E7%BB%9F%E8%A7%84%E5%88%99/%E8%B4%A7%E7%89%A9%E4%B8%8E%E8%B4%A7%E6%9F%9C/14_%E8%BF%90%E8%BE%93%E6%95%B0%E5%80%BC%E8%BF%90%E8%A1%8C%E6%97%B6.md#%E4%BF%9D%E5%AD%98%E9%87%87%E6%A0%B7%E4%B8%8E%E6%80%A7%E8%83%BD)；客户端和服务端须使用同版。Beta 验收覆盖新建世界和本版本创建的世界保存后重启。`dev_world` 与 Gradle 开发世界属于临时测试存档。现行货柜账本中的异常货物仍保留原文并隔离。

构建产物位于：

```text
build/libs/
```

Create、Create Aeronautics、Sable 与 Architectury API 开发依赖均由 Gradle 从公开 Maven 仓库解析。构建不依赖开发者本机的游戏实例或 `.minecraft/mods` 目录。

### 外部模组依赖

| 依赖 | 开发版本 | 获取方式 |
|---|---:|---|
| Create | `6.0.10+mc1.21.1` | Modrinth Maven |
| Create Aeronautics | `1.3.0+mc1.21.1` | Modrinth Maven |
| Sable | `2.0.3+mc1.21.1` | Modrinth Maven |
| Architectury API | `13.0.8` | Architectury Maven |

将 CargoVerse 与表中四个前置模组的 NeoForge 版本一起放入客户端和服务端的 `mods` 目录，两端使用同一份 CargoVerse JAR。`simulated` 和 `offroad` 随 Create Aeronautics 提供。Gradle 的 `localRuntime` 只为开发客户端和测试服务器准备依赖。

## 文档与数据贡献约束

- 文档只描述当前实现；未实现内容不进入正式系统文档；
- 新数据字段必须同步更新对应系统文档与数据包维护流程；
- 新命令必须同步更新命令章节；
- 新贸易点结构必须提供结构绑定文件，并检查所有终端共享同一 `tradePointId`；
- 数据格式只维护当前版本。

## 许可证

CargoVerse 自有代码和美术资源采用 [MIT 许可证](LICENSE)。NeoForge 模板文件沿用 [NeoForge 的 MIT 许可证](TEMPLATE_LICENSE.txt)。两份正文均随发布 JAR 放在 `META-INF/`。
