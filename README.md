# CargoVerse（通商惠工）

CargoVerse 是为《天空遗民》整合包开发的 NeoForge 1.21.1 货柜贸易模组。玩家可以购买物理化货柜，将其装载到飞行器或运输平台，完成带有限时、环境和操作限制的运输任务，再在其他贸易点出售。

项目目前处于开发阶段，数据格式只维护当前版本，不承诺兼容早期开发存档和已废弃的数据包字段。

## 仓库导航

本仓库是 CargoVerse 的主仓库，用于保存可编译源码、模组资源、构建配置与版本发布。

| 仓库 | 定位 |
|---|---|
| **[CargoVerse-NeoForge-1.21.1](https://github.com/xiaobaiYWX/CargoVerse-NeoForge-1.21.1)** | 当前主仓库：NeoForge 1.21.1 源码、构建与发布 |
| [CargoVerse-Docs](https://github.com/xiaobaiYWX/CargoVerse-Docs) | 正式文档、数据格式、结构制作规范与设计记录 |

问题反馈、代码提交和版本发布以本主仓库为准；仅修改说明文档时，请前往文档仓库。

## 核心系统

- CargoClass 硬编码大类与 CargoGood 数据包货物、独立货柜容器与制造商定义；
- 基于 Create Aeronautics / Sable 的物理货柜生成与运输；
- 按 `tradePointId + 完整 cargo_good ID` 隔离的动态经济；
- 贸易点输入库存、产出库存、自然增长和配方生产；
- 完整度、运输词条、失效反馈和货柜自动清理；
- 世界表面货柜制造台、物品售货机、货柜装载机／货物卸载机、生产线终端、贸易点与仓库信息柜；
- 组件化世界表面仪表、四向按钮、大按钮、钮子开关和有界数值滑轨；
- 静态贴花、CargoClass 占位贴花和 Affixes 警示槽位；
- 原版 Jigsaw 贸易点结构生成及运行时终端绑定；
- 可选 FTB Quests 兼容。

## 技术栈

| 项目 | 当前目标 |
|---|---|
| Minecraft | 1.21.1 |
| 模组加载器 | NeoForge 21.1 |
| 物理结构 | Sable |
| 载具生态 | Create / Create Aeronautics |
| 数据定义 | Minecraft 数据包 JSON 与 NBT 结构模板 |

## 运行模型

```text
数据包定义
├─ cargo_goods/<class>/<good>.json
├─ cargo_containers
├─ manufacturers
├─ currency_groups
├─ trade_points
├─ trade_point_structure_bindings/<factory|market|resource>
└─ trade_points/trade_points_subfunctions/
   ├─ shop_definitions
   └─ cargo_manufacturing_platform_definitions
        ↓
服务端运行时状态
├─ 货柜实例
├─ 贸易点经济
├─ 运输许可
└─ 结构实例绑定
        ↓
世界表面终端、管理员 GUI、HUD、物理结构与交易操作
```

服务端是价格、库存、完整度和交易结果的唯一权威来源。客户端快照只负责显示。

## 数据包入口

```text
data/<namespace>/
├─ cargo_goods/<class>/<good>.json
├─ cargo_containers/
├─ manufacturers/
├─ currency_groups/
├─ trade_points/
│  └─ trade_points_subfunctions/
│     ├─ shop_definitions/
│     └─ cargo_manufacturing_platform_definitions/
├─ trade_point_structure_bindings/
│  ├─ factory/
│  ├─ market/
│  └─ resource/
├─ structure/
└─ worldgen/
```

已移除的旧入口包括：

- `cargo_definitions`
- `cargo_materials`（已迁移到 `cargo_goods`，不保留旧路径加载）
- `cargo_value_constants`
- `cargo_sale_definitions`
- `cargo_buyback_definitions`
- `cargo_terminal_definitions`
- `market_economy`
- `shipping_license`
- 独立 `cargo_sales` / `cargo_buybacks`

装载货物由贸易点 `sales.resources` 决定；卸货需求由 `acquisitions.resources` 决定，两者均以 `namespace:class/good` 为键。一级分类固定为 24 类，二级货物可由数据包增删；分类贴花已接入 V3.0 图标，未知分类使用 none。

当前 `cargoverse:container_loader`、`cargoverse:cargo_unloader`、`cargoverse:cargo_manufacturing_platform` 与 `cargoverse:item_vending_machine` 分别承担装载、卸载、空柜制造和普通物品购买。旧 `cargo_loading_terminal`、`cargo_handling_terminal`、`cargo_assembly_terminal`、`shop_terminal` 及其 GUI／Menu／网络／资源已经删除；`trade_point_terminal` 只保留方块、物品和模型作为装饰结构，不再具有方块实体、GUI 或业务逻辑。

## 文档

完整文档由独立仓库维护：

**[打开 CargoVerse 文档中心](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/README.md)**

推荐入口：

- [项目概览](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/01货柜系统/01核心系统/01_项目概览.md)
- [货柜定义系统](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/01货柜系统/01核心系统/02_货柜定义系统.md)
- [贸易点运行时与经济](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/02贸易点系统/01_贸易点运行时与经济.md)
- [贸易点结构生成与制作](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/02贸易点系统/02_贸易点结构生成层与制作规范.md)
- [数据包维护流程](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/06开发与运维/01_数据包维护流程.md)
- [命令](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/06开发与运维/03_命令.md)
- [世界表面 UI 系统](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/10世界表面UI系统/README.md)
- [阶段性重构评估](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/06开发与运维/08_阶段性重构评估.md)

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

构建产物位于：

```text
build/libs/
```

Create、Create Aeronautics、Sable、Architectury API 与 FTB 系列开发依赖均由 Gradle 从公开 Maven 仓库解析。构建不依赖开发者本机的游戏实例或 `.minecraft/mods` 目录。

### 外部模组依赖

| 依赖 | 开发版本 | 获取方式 |
|---|---:|---|
| Create | `6.0.10+mc1.21.1` | Modrinth Maven |
| Create Aeronautics | `1.2.1+mc1.21.1` | Modrinth Maven |
| Sable | `1.2.2+mc1.21.1` | Modrinth Maven |
| Architectury API | `13.0.8` | Architectury Maven |
| FTB Library | `2101.1.32` | FTB Maven |
| FTB Teams | `2101.1.10` | FTB Maven |
| FTB Quests | `2101.1.26` | FTB Maven |

这些依赖是独立模组或开发 API，不会合并进 CargoVerse 成品 JAR。实际运行实例仍需安装对应模组；Gradle 的 `localRuntime` 只负责为开发客户端和测试服务器自动准备它们。

## 文档与数据贡献约束

- 文档只描述当前实现；规划内容应放入明确标记的“内容设计”或“设计草案”目录；
- 新数据字段必须同步更新对应系统文档与数据包维护流程；
- 新命令必须同步更新命令章节；
- 新贸易点结构必须提供结构绑定文件，并检查所有终端共享同一 `tradePointId`；
- 不要恢复已删除的数据入口或开发期兼容分支。

## 许可证

项目许可证与资源使用范围以仓库中的 [TEMPLATE_LICENSE.txt](TEMPLATE_LICENSE.txt) 和发布说明为准。
