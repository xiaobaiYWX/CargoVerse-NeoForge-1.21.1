# 注册点与基础货箱

## 数据定义

注册点目录：`data/<namespace>/trade_points/trade_points_subfunctions/registration_point_definitions/`。
示例 `oasis_agriculture.json` 的引用 ID 为 `cargoverse:oasis_agriculture`。

- `schema_version`：当前为 1。
- `display_name`：注册终端名称，显示在终端上方的翻牌显示器中。
- `license_type`：注册成功后写入玩家航运档案执照页的许可证类型。
- `initial_license_level`：首次注册的许可等级，支持 S、M、L、X、XL。
- `registration_rewards.items`：仅首次登记发放；背包不足时剩余物品掉落在玩家旁边。
- `registration_rewards.starter_container.definition`：基础货箱定义 ID。
- `reputation_rewards`：读取和保存定义，但暂不发放声望。

基础货箱目录：`data/<namespace>/starter_containers/`。例如：

```json
{
  "schema_version": 1,
  "container_definition": "cargoverse:aui/atlas_sd_s"
}
```

文件 `starter_containers/oasis_basic.json` 的引用 ID 为 `cargoverse:starter_containers/oasis_basic`。
该包装定义复用已有货柜的模型、容量、质量、耐久和词条；发放的实例单独标记为基础货箱。
示例暂用 AUI Atlas S 型，后续可直接替换 `container_definition`。

## 贸易点绑定与测试

贸易点定义的 `modules` 中添加：

```json
"registration_point": {
  "min_prosperity_level": 0,
  "definitions_pool": [
    { "weight": 1, "definition": "cargoverse:oasis_agriculture" }
  ]
}
```

管理员模式右键执照办理占位方块，设置贸易点 ID 和货柜生成点 ID。
管理员界面还可手动保存一个玩家 UUID；本阶段该字段仅持久化，尚不参与注册对象选择或按钮交互。上方翻牌显示器读取注册点定义的 `display_name`。
生成点 ID 留空时，在同一贸易点内查找生成点；没有可用点时不发放货箱，也不回退到终端坐标。
测试时贸易点 ID 可留空，使用示例注册定义，但仍需绑定生成点。
自然结构中的注册终端沿用贸易点实例绑定。已有实例的子功能绑定是持久化的，修改定义后应使用新生成的贸易点验证。

退出管理员模式，手持玩家航运档案右键注册终端，即可登记或补领。
生成空间被占用、区块未加载或范围不足时，已完成的注册与物品奖励不会重复执行，可排除问题后再次领取基础货箱。

## 保障设备生命周期

- 每个玩家保存原注册定义、基础货箱定义及唯一货箱 ID；换终端不会更换奖励合约。
- 基础货箱通过注册/补领免费发放，不走购买、制造流程。
- 基础货箱按货柜定义正常占用调度点数；首次领取和补领均检查剩余额度，不足时暂不发放，可释放额度后重试。旧回收交互只结算其中货物，不回收基础设备。
- 丢失或损毁不会自动解除唯一登记，也不会因长期闲置自动清理。
- 第二章首页左侧仅列普通货柜，右侧固定显示基础货箱；丢失实体时保留可删除的登记记录。
- 玩家在管理页二次确认删除后，登记解除且不返还物品，再回注册终端补领。
- 删除时立即撤销货箱可用状态；未加载物理结构沿用删除队列清理，旧删除任务不会清除新补领货箱的 ID。
- 旧 DEMO 档案首次接触注册终端可以建立基础货箱领取资格，不重复领取首次注册物品，也不重置等级。

物理生成、跨维度/未加载结构删除及 GUI 对齐仍需在备份测试存档中验收。
