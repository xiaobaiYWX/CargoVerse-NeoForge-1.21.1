---
order: 600
icon: cargoverse:player_shipping_profile
---

# 工厂与货柜装卸

<!-- 状态：已按百科／Ponder分工调整，待实机验证；配图占位保留（按本轮要求）；后续画面建议：橙色装载机、蓝色卸载机、检测光束和物流接线。事实核对：组件手册/玩家物流/06；trade/AutomaticCargoLoading、AutomaticCargoUnloading。 -->
![经营贸易点](cargoverse:textures/gui/player_shipping_profile/encyclopedia/player_trade_points.png){width=48 max_height=48}

把工厂成品装船，不必先卖给自己一次。橙色货物装载机把仓储货物送进货柜，蓝色货柜卸载机反向搬运；它们能独立接入仓储，搬运过程无需结算。

## 批次与成交是两回事

装载机支持物品、流体与生物；目前卸载机处理物品与生物，流体卸载须安排支持该业务的交易终端。出发前先确认两端能工作。

物品按组、流体按 1000 mB、生物按只设定批次。定量搬运通常要求货源与空间足够完成整批：设置十组而仓库只有九组，先补货或调低批量，更强的红石不会变出第十组。

卸载选择“仅仓储已有货物”时，首次引入空仓库的新货或新物种可能受阻。搬运是否成功，要看仓储和货柜的实际数量。

> [!NOTE]
> 断电停止后续轮次，已经起飞的一轮仍会完成并复核。先等当前轮结束再移走货柜，拉电闸不是撤销键。

## 看演示

[Ponder：装卸机朝向、检测、物流连接与批次设置](ponder:cargoverse:automatic_cargo_loader)

库存接入见[仓储与物流接入](entry:cargoverse:player_trade_points/warehouse)，公开营业见[建立自己的贸易点](entry:cargoverse:player_trade_points/starting)。
