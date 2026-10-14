# CargoVerse 一级系统边界

CargoVerse 的业务内容统一归入五个一级系统。现有注册 ID、资源路径和存档字段保持兼容，源码整理以逐步收拢入口为主，不通过大规模改包制造迁移风险。

| 一级系统 | 业务职责 | 当前主要源码 |
| --- | --- | --- |
| 主要贸易点系统 | 普通终端、自然贸易点、经济库存、结构绑定和管理员功能 | `trade`、`tradepoint`、普通贸易终端对应的 `block` / `blockentity` / `client` |
| 玩家贸易点系统 | 私人贸易点、权限、聚合仓库、报价、装卸区、航标与公共交易 | `playertrade`、`terminalconnection`、`PlayerTrade*` 与 `PlayerWarehouse*` 类 |
| 货柜系统 | 货柜定义、实例数据、物理货柜、装配、轨道、对接和贴花 | `cargo`、`physical`、货柜相关的 `block` / `blockentity` / `client` |
| 玩家档案系统 | 航运手册、贸易地图、许可证、制造商发现、声望、生涯统计和玩家持久化数据 | `player`、`trademap`、现存于 `trade` 的许可证/航运风格存档，以及相关 `client` / `menu` / `network` |
| 载具仪表 | 载具端仪表、导航硬件和航行信息显示 | `ShipVelocity*`、`InstrumentTest*`、导航标记与相关 `client` |

`cn.or15.cargoverse.system` 是五个一级系统的组合入口。模组主类只负责 NeoForge 注册表、网络、公共基础设施和生命周期转发；领域事件、领域 Tick 与创造栏归类由对应系统入口承接。

## 共享基础设施

以下内容不构成第六个业务系统，只作为五个系统可复用的技术层：

- `registry`：保持所有稳定注册名，禁止因目录整理修改已有 ID；
- `network`：协议入口及跨系统数据包；具体处理逻辑应下沉到所属领域服务；
- `worldui`：世界表面仪表和交互组件；
- `client`：渲染与界面技术层，新增页面应按业务系统建立子包；
- `config`、`command`、`maintenance`：应用级配置、命令和维护任务。

## 新内容落位规则

1. 新功能先确定所属一级系统，再创建领域服务、客户端视图和网络处理器。
2. 不允许从货柜系统反向依赖具体终端界面；交易系统通过货柜服务接口读取或修改货柜数据。
3. 玩家档案保存玩家长期进度，不承载贸易点仓库或物理货柜实例。
4. 航运手册是贸易地图的唯一界面入口；保留的航图台不再打开或绘制地图。
5. 载具仪表消费其他系统提供的只读快照，不直接拥有贸易库存或玩家档案数据。
6. 同时服务普通贸易点与玩家贸易点的终端连接工具只注册一次，由主要贸易点系统托管交互会话；两类贸易点各自校验绑定规则和权限。
7. 后续整理优先迁移入口与依赖，再迁移类目录；任何改包都必须保证注册 ID、NBT 字段和 SavedData 名称不变。

## 航运手册地图与导航边界

| 层 | 职责 | 主要入口 |
| --- | --- | --- |
| 手册生命周期 | 阅读位置、翻页、先收图再离开章节、快捷显示航线 | `PlayerShippingProfileScreen`、`PlayerShippingProfileMapFoldAnimation` |
| 页面展示 | 左页潜在航线、右页当前目的地；不持有目标状态 | `PlayerShippingProfileRoutesPage`、`PlayerShippingProfileDestinationPage` |
| 地图画布 | 视口、平移、缩放、聚焦标记和打开信息卡 | `TradeMapView`、`TradeMapMarkerLayer` |
| 标记与缓存 | 世界/维度会话、地形与标记存储、网络更新转交 | `TradeMapClientController` |
| 个人导航选择 | 按玩家 UUID 保持目标引用，重新解析最新标记，目标消失或会话结束时清除 | `TradeMapNavigationSession` |
| 航线推荐 | 货量排序及最近收购点计算；一秒缓存，货量或贸易标记变化立即失效 | `TradeMapPotentialRoutes`、`TradeMapPotentialRouteCache` |

普通结构与贸易点通过 `TradeMapSelectableMarker` 共用交互接口；引用由标记类型和实例 ID 组成，不用名称或坐标作为唯一键。信息卡选中状态、地图中心和导航目的地分别管理，关闭卡片或快捷聚焦不会改变导航目的地。

`TradeMapClient.navigationDestination()` 提供只读 `TradeMapNavigationDestination`，名称和坐标不暴露可变输入。当前目标只在客户端会话内保存，退出世界、切换维度/玩家或目标记录失效时清除；不写入玩家 SavedData，不承诺跨重连恢复。

这一版只完成 GUI 目的地选择与实时水平直线航程显示，不包含路径规划、到达判定、自动驾驶或航向保持。后续导航硬件不能直接依赖客户端地图类；需要先在公共领域层定义服务端权威目标、玩家/载具归属及更新协议，再让手册和载具仪表分别消费快照。已有世界导航标记的同步通道与个人目的地选择是不同概念，不应混用。
