---
order: 500
icon: cargoverse:player_shipping_profile
---

# 看懂载具仪表

<!-- 状态：已按百科／Ponder分工调整，待实机验证；配图占位保留（按本轮要求）；后续画面建议：基座四槽安装顺序、姿态速度与无数据读数。事实核对：组件手册/载具仪表/04；vehicleinstrument/VehicleInstrumentModules。 -->
![载具与仪表](cargoverse:textures/gui/player_shipping_profile/encyclopedia/vehicle_instruments.png){width=48 max_height=48}

仪表多不等于飞得稳。我建议先读懂速度、升降和姿态，再考虑把驾驶舱装得像调度室。载具仪表基座承载不同模块，表盘负责报告状态，不替你操纵。

## 这些读数在说什么

- 姿态仪看横滚与俯仰，垂直速度表看正在上升还是下降。
- 时速表看水平速度，注意 m/s、km/h 与节的单位区别；高度与速度不能互相替代。
- 指南针看朝向，航迹偏差看水平运动方向与船头的差别。船头指向目的地，不等于船没有侧滑。
- 气压计显示相对气压百分比，不是 Pa，也不是货柜内部压力。

方向读数以基座安装方向为参考，不跟着你的视线转。静态地面上的部分仪表会显示横杠或无数据，不能把它们读成有效的零。用低速直行与转向核对方向后，再信任指针。

先用机械动力的序列组装制作仪表机芯，再在工作台合成各个模块。安装与拆取可看演示，货物状态可用 PDA 查看。

## 看演示

[Ponder：仪表基座、模块安装与读数演示](ponder:cargoverse:vehicle_instrument_base)

试航见[载荷、质量与配平](entry:cargoverse:vehicle_instruments/balance)，转向辅助见[航行引导台](entry:cargoverse:vehicle_instruments/guidance)。
