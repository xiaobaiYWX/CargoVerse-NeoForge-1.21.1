# 航运百科篇目与编写规范

本页维护航运手册「航运百科」的六类篇目、正文入口与编写规则。条目 ID、排序和中文正文与游戏资源同步。

## 百科与 Ponder 的分工

**百科解释规则与决策，Ponder 演示设备操作。** 百科是企业配发、前运输员整理的补充手册，让玩家读懂账、判断风险、理解地图和系统特性；不再为每块设备另写一份逐步操作说明。

| 玩家问题 | 主要入口 | 必须保留的内容 |
| --- | --- | --- |
| 价格怎么算、为什么成交量变了、今天还能卖多少 | 百科 | 单位、取整、库存与限额、资金及信息时效，配简短算例 |
| 地图上能看见什么、导航为何与船上目标不同 | 百科 | 信息来源、更新边界、个人目标与设备目标的关系 |
| 能装什么、为什么损耗、哪种保护有效 | 百科 | 准入、计量、保护对应、损耗后果与选柜思路 |
| 谁能管理、货和钱属于谁、停业会失去什么 | 百科 | 所有权、授权、账户、库存与不可逆后果 |
| 这个方块有什么用、我是否需要它 | 百科简短介绍 | 一两段用途、适用场景、必要前提和演示入口 |
| 方块放哪、接哪一面、按哪个按钮、怎样搭建 | Ponder | 实际位置、朝向、接线、操作与直观成功反馈 |

Ponder 可以提示完成当前操作所必需的限制。地图和报价界面的关键查阅步骤也可直接写在百科对应条目中。

## 条目编写规范

机制篇采用“问题 → 规则 → 简短例子 → 边界／风险 → 相关条目”。经济篇可以写玩家需要的计算关系和取整例子，不讲代码类名、存档或配置实现；会变的报价、容量与配方引导查看当前界面。

设备篇采用“简短用途 → 与经济／运输／权限有关的限制 → Ponder 链接 → 相关规则”。删除反复描述按钮、接点和摆放顺序的长段落。演示尚未完成时，明确写待补并保留最小可用说明，不能放空链接，也不能拿相似设备的演示冒充。

口吻继续是老运输员对新人说话，允许经验与吐槽，但笑话不能代替费用、风险和不可逆后果。制造商背景由声望页表达，货运磁铁不纳入正文。天空站是入职背景，不虚构终端检测载具的准入规则。

## Ponder 入口规则

正文使用 `[Ponder：演示内容](ponder:cargoverse:物品ID)`，指向物品关联的实际演示目录，不填场景名或结构 NBT 路径。一个物品关联多段演示时，进入该物品的 Ponder 目录；其中可能包含已同步的组装演示。

入口会检查物品及其演示是否存在。缺少演示时显示不可用提示并阻止跳转，不打开空白页面。Ponder 返回入口回到原手册，百科条目与页码不因打开演示而主动改变；这不新增百科条目之间的历史导航。

只链接已核实的演示。下面的“—”不是要求每篇都制作 Ponder，概念、经济和地图说明通常不需要设备演示。

## 六分类篇目分工

### 启航指南

| 条目 | 百科负责解释 | 已接入的 Ponder 物品入口 |
| --- | --- | --- |
| [第一趟航运](zh_cn/getting_started/first_delivery.md) | 自备载具、入行路线与首趟运输准备 | — |
| [注册与初始蓝图](zh_cn/getting_started/registration.md) | 注册权益、初始柜名额与注销后果 | — |
| [结算器与航运资金](zh_cn/getting_started/settlement.md) | VB 余额、收款容量与资金准备 | — |
| [读懂航运手册](zh_cn/getting_started/handbook.md) | 六章分工、百科查阅与 Ponder 入口 | — |

### 贸易与交易

| 条目 | 百科负责解释 | 已接入的 Ponder 物品入口 |
| --- | --- | --- |
| [在贸易点买卖](zh_cn/trading/trade_points.md) | 买卖方向、货钱归属与取消边界 | `cargoverse:player_container_loader` |
| [报价、库存与限额](zh_cn/trading/offers.md) | 报价单位、尾量取整、库存、额度与成交时效 | — |
| [物资供应与繁荣](zh_cn/trading/supplies.md) | 供应与出售的区别、繁荣阶段与声望归属 | — |
| [许可证与制造商声望](zh_cn/trading/progression.md) | 许可经验、调度点、声望及签约权益的区别 | — |
| [产业物资与生产](zh_cn/trading/industrial_supplies.md) | 自产物资的用途、交易与施工材料的关系 | — |

### 货柜与运输

| 条目 | 百科负责解释 | 已接入的 Ponder 物品入口 |
| --- | --- | --- |
| [货物与货柜](zh_cn/containers/cargo.md) | 三类介质、件／组／mB／只／舱位与容量 | — |
| [从蓝图到货柜](zh_cn/containers/blueprints.md) | 打印资格与施工资格、费用和材料 | `cargoverse:cargo_builder` |
| [装载区域与货柜识别](zh_cn/containers/loading_area.md) | 区域与选柜规则、扫描成功不等于成交 | — |
| [运输条件与选柜](zh_cn/containers/protection.md) | 货物条件如何对应货柜保护、损耗与选柜 | — |
| [液体运输](zh_cn/containers/fluids.md) | 精确流体、组件、尾量与液体交接限制 | `cargoverse:automatic_cargo_loader` |
| [生物运输](zh_cn/containers/living.md) | 物种与个体准入、舱位、生命与释放环境 | `cargoverse:enclosure_core` |
| [货柜状态与常见问题](zh_cn/containers/inspection.md) | PDA 状态解释、损耗排查与不可逆清空 | — |

### 经营贸易点

| 条目 | 百科负责解释 | 已接入的 Ponder 物品入口 |
| --- | --- | --- |
| [建立自己的贸易点](zh_cn/player_trade_points/starting.md) | 真实仓储、站点账户与公共营业的最低条件 | `cargoverse:player_trade_point` |
| [仓储与物流接入](zh_cn/player_trade_points/warehouse.md) | 同频、实际连通、库存可达与管理权限的区别 | `cargoverse:logistics_tunnel_entrance` |
| [设置出售与收购](zh_cn/player_trade_points/offers.md) | 商品身份、样品、独立报价与站长交易仍付款 | `cargoverse:player_container_loader` |
| [权限与站点管理](zh_cn/player_trade_points/permissions.md) | 所有者／管理员边界、停业与解除归属后果 | `cargoverse:player_trade_point` |
| [围场与生物交接](zh_cn/player_trade_points/enclosure.md) | 面积容量、场内生物占位与出口可用性 | `cargoverse:enclosure_core` |
| [工厂与货柜装卸](zh_cn/player_trade_points/factory_transfer.md) | 自用搬运与贸易的区别、批次、支持介质与在途轮次 | `cargoverse:automatic_cargo_loader` |

### 地图与导航

| 条目 | 百科负责解释 | 已接入的 Ponder 物品入口 |
| --- | --- | --- |
| [找到目的地](zh_cn/map_and_navigation/destination.md) | 已知地点、信息卡与地图商品信息 | — |
| [设定个人导航](zh_cn/map_and_navigation/personal_navigation.md) | 个人目标、维度、显示反馈与清除 | — |
| [航标与已知地点](zh_cn/map_and_navigation/beacons.md) | 广播与已知资料的区别、固定坐标与营业时效 | `cargoverse:player_trade_beacon` |
| [规划一条运输路线](zh_cn/map_and_navigation/routes.md) | 实际价差、交付额度、回程与航程风险 | — |

### 载具与仪表

| 条目 | 百科负责解释 | 已接入的 Ponder 物品入口 |
| --- | --- | --- |
| [连接货柜与载具](zh_cn/vehicle_instruments/connectors.md) | 整组连接、接口职责与起吊安全边界 | `cargoverse:cargo_docking_connector` |
| [机械直轨与滑车](zh_cn/vehicle_instruments/handling.md) | 轨道约束、供电状态与行程边界 | `cargoverse:cargo_rail` |
| [载荷、质量与配平](zh_cn/vehicle_instruments/balance.md) | 柜体与载荷质量、承载与配平、满载试航 | `cargoverse:mass_trim_block` |
| [航行引导台](zh_cn/vehicle_instruments/guidance.md) | 个人与载具目标独立、控制边界与驾驶责任 | `cargoverse:navigation_guide` |
| [看懂载具仪表](zh_cn/vehicle_instruments/instruments.md) | 姿态、速度、气压与航迹偏差的读数含义 | `cargoverse:vehicle_instrument_base` |

专用演示与翻译的后续工作见[待完成事项](<../90设计草案/待完成事项清单.md#终端仪表与交互调整>)。

## 校验与维护

每次编辑同时修改本目录 `zh_cn/` 与模组 `assets/cargoverse/handbook/entries/zh_cn/` 的同路径正文。条目内容以当前实现为准，组件手册继续作为开发与维护参考，不再直接照搬成玩家百科。

维护时在客户端检查实际字体、分页、命中区、条目链接、图片和 Ponder 打开与返回。内置条目的自动检查命令见[工程验证](<https://github.com/xiaobaiYWX/CargoVerse-NeoForge-1.21.1/blob/main/doc/开发实现/航运百科.md#内置条目开发验证>)。

[制作语法](../06制作与开发/资源制作/航运百科/02_Markdown与自动排版.md) · [条目模板](../06制作与开发/资源制作/航运百科/03_条目模板.md) · [组件手册](../03组件手册/README.md) · [文档中心](../README.md)
