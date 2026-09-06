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
货柜模型、容量、质量、耐久和词条均取自 `container_definition` 指向的现行货柜定义。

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

管理员模式右键许可证注册终端，设置贸易点 ID 和货柜生成点 ID。终端不保存玩家 UUID；交互玩家就是当前业务对象。上方翻牌显示器读取注册点定义的 `display_name`。
贸易点 ID 留空时，仪表与主显示器仍会渲染，但主显示器提示未绑定，注册、注销和基础货柜领取均不可用。终端不会使用默认贸易点。
生成点 ID 留空或目标无效时不能发放基础货柜，且不会回退到终端坐标。自然结构中的注册终端使用贸易点实例写入的绑定。

退出管理员模式，手持玩家航运档案右键注册终端，即可登记或补领。
生成空间被占用、区块未加载或范围不足时，已完成的注册与物品奖励不会重复执行；排除问题后可再次领取基础货箱。

## 保障设备生命周期

- 每个玩家保存原注册定义、基础货箱定义及唯一货箱 ID；换终端不会更换奖励合约。
- 基础货箱通过注册或补领发放，不走购买、制造流程。
- 基础货箱按货柜定义正常占用调度点数；首次领取和补领均检查剩余额度，不足时暂不发放，可释放额度后重试。
- 丢失或损毁不会自动解除唯一登记，也不会因长期闲置自动清理。
- 第二章首页左侧仅列普通货柜，右侧固定显示基础货箱；丢失实体时保留可删除的登记记录。
- 玩家在管理页二次确认删除后，登记解除且不返还物品，再回注册终端补领。
- 删除时立即撤销货箱可用状态；未加载物理结构进入删除队列，删除任务按货箱 ID 清理目标。
- 注销许可证会删除玩家档案和基础货箱；普通货柜资产保留，仍可在个人航运档案第二章中查看和管理。
