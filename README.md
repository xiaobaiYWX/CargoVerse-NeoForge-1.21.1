# CargoVerse（通商惠工）

CargoVerse 是为《天空遗民》整合包开发的 NeoForge 1.21.1 货柜贸易模组。玩家可以购买物理化货柜，将其装载到飞行器或运输平台，完成带有限时、环境和操作限制的运输任务，再在其他贸易点出售。

项目数据格式以当前源码和数据包定义为准。

当前货物系统只使用实际物品：一柜一种完整组件变体，数量按个数、质量按 Kpg，运输损耗直接扣除物品。玩家贸易点以 Create 保险库为唯一库存，通过仓库收发器绑定；核心需手动注册，默认每位玩家最多 3 个。仓库管理终端提供免费管理装卸和所有者专用 SET，公共交易对所有身份正常收费。开发期破坏性重构不迁移旧抽象货物或自有仓库。

报价与交付经验配置在具体站点，不属于物品运输参数。40 张正式自然站货物表尚待填充；A／B 指令测试站已覆盖 149 种实际物品，不能据此视为正式经济内容已完成。工程基线与剩余验收见外部文档[货物系统重构工程方案](../CargoVerse-Docs/docs/设计草案/货物系统重构工程方案.md)。

## 仓库导航

本仓库是 CargoVerse 的主仓库，用于保存可编译源码、模组资源、构建配置与版本发布。

| 仓库 | 定位 |
|---|---|
| **[CargoVerse-NeoForge-1.21.1](https://github.com/xiaobaiYWX/CargoVerse-NeoForge-1.21.1)** | 当前主仓库：NeoForge 1.21.1 源码、构建与发布 |
| [CargoVerse-Docs](https://github.com/xiaobaiYWX/CargoVerse-Docs) | 正式文档、数据格式与结构制作规范 |

问题反馈、代码提交和版本发布以本主仓库为准；仅修改说明文档时，请前往文档仓库。

## 一级系统

| 系统 | 范围 |
| --- | --- |
| 主要贸易点系统 | 普通终端、自然贸易点、资源表、库存经济、结构绑定及相关功能方块 |
| 玩家贸易点系统 | 玩家私人贸易点的核心、管理与公共终端，聚合仓库、装卸区、权限和地图广播 |
| 货柜系统 | 货柜模板与定义、物理货柜实例、运输数据、轨道、对接和贴花 |
| 玩家档案系统 | 玩家航运手册、贸易地图、许可证、制造商发现、声望、生涯统计和持久化数据 |
| 载具仪表 | 载具端信息显示、导航硬件与航行仪表 |

源码边界、共享基础设施和新增内容落位规则见 [ARCHITECTURE.md](ARCHITECTURE.md)。

航运手册的最后一个章节已接入折叠贸易地图、潜在航线与当前导航目的地。地图支持双击标记或信息卡按钮设定目的地、导航高亮与玩家朝向；手册导航区域支持显示/清除目标。航行引导台可空手右键打开独立地图设置自身目标，也可手持手册右键复制个人目标，潜行右键配置 PID。地图缓存共用、个人目标与各台硬件目标独立，只有仪表方块执行载具姿态计算与 Create 动力控制；不提供路径规划、避障或自动到达。航图台为独立的原版地图桌：手持已绘制地图右键放入、右键旋转、潜行且双手空闲时右键取回，破坏时掉落地图；不再拼接、采样地形或展示三维结构。

质量配平方块（`mass_trim_block`）提供手动红石配平：六面取最大输入，0～15 级分别对应总质量 0～15 Kpg。核心随信号逐级变亮，质量、质心与惯量由 Sable 原生方块状态映射维护；不记录期望重心，也不执行自动配平。使用说明见外部文档[质量配平方块](../CargoVerse-Docs/docs/13载具仪表/03_质量配平方块.md)。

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
├─ item_transport_profiles/<class>/<group>.json
├─ tags/item/transport/<class>/<group>.json
├─ cargo_containers
├─ manufacturers
├─ starter_containers
├─ trade_points
├─ trade_points/resource_tables
├─ trade_point_structure_bindings/<factory|market|resource>
└─ trade_points/trade_points_subfunctions/
   ├─ shop_definitions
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
├─ item_transport_profiles/
├─ tags/item/transport/
├─ cargo_containers/
├─ manufacturers/
├─ trade_points/
│  ├─ resource_tables/
│  └─ trade_points_subfunctions/
│     ├─ shop_definitions/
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

物品运输属性由运输 JSON 与原版物品标签共同确定，装柜时冻结最终规则；当前采用 14 个业务分类及 V4.0 分类图标。自然贸易点引用 schema 3 资源表，按精确物品 ID、完整组件、本站单价及可选库存／收购额度交易；玩家贸易点使用所有者在仓库 SET 中配置的精确变体报价与实际保险库容量。价格和经验不写入物品运输配置。

`cargoverse:container_loader`、`cargoverse:cargo_unloader`、`cargoverse:cargo_manufacturing_platform`、`cargoverse:item_vending_machine` 与许可证注册终端分别承担装载、卸载、空柜制造、普通物品购买和许可证业务。装载、卸载和生成范围由独立定位点提供；业务终端没有默认定位回退。早期无功能终端与旧舰船速度传感器已移除，不保留装饰壳或兼容注册；旧开发存档中的对应方块和物品不再受支持。

交易币种固定为 `cargoverse:void_byte`。玩家必须携带 `cargoverse:void_settlement_unit` 才能完成需要付款或收款的业务；终端价格仪表统一显示缩写 `VB`。虚空混合物保留异常物质设定，不再提供抽象货物定义、世界流体或配套流体储运，也不会自动转换为交易余额。

## 文档

完整文档由独立仓库维护：

**[打开 CargoVerse 文档中心](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/README.md)**

推荐入口：

- [一级系统总览](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/00一级系统总览/README.md)
- [项目概览](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/01货柜系统/01核心系统/01_项目概览.md)
- [货柜定义系统](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/01货柜系统/01核心系统/02_货柜定义系统.md)
- [贸易点运行时与经济](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/02贸易点系统/01_贸易点运行时与经济.md)
- [贸易点结构生成与制作](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/02贸易点系统/02_贸易点结构生成层与制作规范.md)
- [数据包维护流程](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/06开发与运维/01_数据包维护流程.md)
- [虚空字节与虚空混合物](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/07货币系统/01_虚空字节与虚空混合物.md)
- [命令](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/06开发与运维/03_命令.md)
- [世界表面 UI 系统](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/09世界表面UI系统/README.md)
- [玩家贸易点](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/11玩家贸易点/README.md)
- [航运手册与玩家档案](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/12航运手册与玩家档案/README.md)
- [载具仪表](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/13载具仪表/README.md)
- [服务器性能检查](https://github.com/xiaobaiYWX/CargoVerse-Docs/blob/main/docs/06开发与运维/04_服务器性能检查.md)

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

提交前完整回归使用 `.\gradlew.bat test jar runGameTestServer`；单元测试不替代 GameTest，自动回归也不替代客户端视觉与多人性能验收。当前货柜根版本 5、实例格式 9、经济版本 15、网络协议 64；客户端和服务端须使用同版。

构建产物位于：

```text
build/libs/
```

Create、Create Aeronautics、Sable 与 Architectury API 开发依赖均由 Gradle 从公开 Maven 仓库解析。构建不依赖开发者本机的游戏实例或 `.minecraft/mods` 目录。

### 外部模组依赖

| 依赖 | 开发版本 | 获取方式 |
|---|---:|---|
| Create | `6.0.10+mc1.21.1` | Modrinth Maven |
| Create Aeronautics | `1.2.1+mc1.21.1` | Modrinth Maven |
| Sable | `1.2.2+mc1.21.1` | Modrinth Maven |
| Architectury API | `13.0.8` | Architectury Maven |

这些依赖是独立模组或开发 API，不会合并进 CargoVerse 成品 JAR。实际运行实例仍需安装对应模组；Gradle 的 `localRuntime` 只负责为开发客户端和测试服务器自动准备它们。

## 文档与数据贡献约束

- 文档只描述当前实现；未实现内容不进入正式系统文档；
- 新数据字段必须同步更新对应系统文档与数据包维护流程；
- 新命令必须同步更新命令章节；
- 新贸易点结构必须提供结构绑定文件，并检查所有终端共享同一 `tradePointId`；
- 数据格式只维护当前版本。

## 许可证

项目许可证与资源使用范围以仓库中的 [TEMPLATE_LICENSE.txt](TEMPLATE_LICENSE.txt) 和发布说明为准。
