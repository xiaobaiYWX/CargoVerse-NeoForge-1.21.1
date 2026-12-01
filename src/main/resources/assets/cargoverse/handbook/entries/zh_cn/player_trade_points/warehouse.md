---
order: 200
icon: cargoverse:player_shipping_profile
---

# 仓储与物流接入

<!-- 状态：已按百科／Ponder分工调整，待实机验证；配图占位保留（按本轮要求）；后续画面建议：入口背板、复制频率、同频管线与储罐接点。事实核对：组件手册/玩家物流/02、04。 -->
![经营贸易点](cargoverse:textures/gui/player_shipping_profile/encyclopedia/player_trade_points.png){width=48 max_height=48}

这里的库存就是世界里的箱子、保险库、储罐与围场，终端不会额外替你保管一份。物流隧道入口让设备访问并搬运这些库存；拆了管线，货还留在原来的仓储中。

## 同频、连通、权限是三件事

入口同频只说明属于同一物流网络，实际搬运还要求有效接点和连通的管线。看得到目录却运不动时，要检查路径、仓储是否加载，以及容器该侧是否允许输入输出。

绑定同一贸易点不自动接通仓库；同频也不授予管理权。各终端只使用自己实际可达的仓储。仓库很大，却不是每台设备都能隔墙取货。

物品、流体、生物分别由物品仓储、储罐和围场提供。设备的物流接点与频率复制方法交给演示，建成后用小批量转移核对两端实际数量。

## 看演示

[Ponder：物流入口、频率复制与隧道布置](ponder:cargoverse:logistics_tunnel_entrance)

营业规则见[设置出售与收购](entry:cargoverse:player_trade_points/offers)，自用搬运见[工厂与货柜装卸](entry:cargoverse:player_trade_points/factory_transfer)。
