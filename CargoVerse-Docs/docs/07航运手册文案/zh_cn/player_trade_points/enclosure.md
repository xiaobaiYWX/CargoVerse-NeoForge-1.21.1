---
order: 500
icon: cargoverse:player_shipping_profile
---

# 围场与生物交接

<!-- 状态：已按百科／Ponder分工调整，待实机验证；配图占位保留（按本轮要求）；后续画面建议：核心后侧围栏接点、闭环、侧面入口及释放区俯视图。事实核对：组件手册/玩家物流/05；系统规则/货物与货柜/17。 -->
![经营贸易点](cargoverse:textures/gui/player_shipping_profile/encyclopedia/player_trade_points.png){width=48 max_height=48}

围场核心配合标记围栏形成活体仓储，既供装载时捕获，也供卸载时释放。普通围栏可以做内部隔间，不能替代外圈的标记围栏。

## 有面积，还得有名额

有效闭环的内部水平面积除以四、向下取整，就是围场容量，边界不计。35 格内部面积容纳 8 只；加高围墙不会增加名额。计算接收余量时，场内实际活着的生物也占位置，不只数目录里能卖的物种。

闭环断开会失效，修好可恢复。核心能读到有效范围和容量后，再核对库存及准入。

## 有名额，还得能落地

卸载还要检查核心后方的释放区、净空与实际落点。围场没满，出口也可能挤满。先把门后的生物引开，比拆核心有效；拆了核心也不会让牛消失。

水生生物也从核心出口释放，生存环境由你准备。名额只是空间预算，不是把鱼倒在地上也能存活的承诺。

## 看演示

[Ponder：围场闭环、物流接点与释放区域](ponder:cargoverse:enclosure_core)

个体准入见[生物运输](entry:cargoverse:containers/living)，私人搬运见[工厂与货柜装卸](entry:cargoverse:player_trade_points/factory_transfer)。
