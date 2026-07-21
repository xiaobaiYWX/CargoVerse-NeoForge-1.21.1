
| 产品系列     | 规格      | 接口  | 定位     | 特点             |
| -------- | ------- | --- | ------ | -------------- |
| Atlas 系列 | S/M/L/X | SD  | 通用标准货柜 | 最普及；最低成本；最高兼容性 |

#### 适用货物

| 代码                  | 名称      | 是否可用 |   额外条件   |
| ------------------- | ------- | :--: | :------: |
| `agriculture`       | 农业产品    |  √   |    限时    |
| `livestock`         | 活体生物    |  ×   |          |
| `ore`               | 矿石资源    |  √   |    无     |
| `wood`              | 木材      |  √   |    无     |
| `stone`             | 石材      |  √   |    无     |
| `fuel_resource`     | 能源原料    |  √   |   易燃物    |
| `textile`           | 纺织与轻工业品 |  √   |    无     |
| `security`          | 安防与武装设备 |  √   |    无     |
| `component`         | 工业零件    |  √   |   易碎品    |
| `machinery`         | 机械设备    |  ×   |          |
| `electronics`       | 电子设备    |  √   |    防潮    |
| `chemical`          | 化工材料    |  ×   |          |
| `construction`      | 建筑材料    |  √   |    无     |
| `structural_module` | 大型结构组件  |  ×   |          |
| `supplies`          | 生活补给    |  √   |    无     |
| `medical`           | 医疗物资    |  √   | 限时\冷链运输  |
| `luxury`            | 贵重消费品   |  √   | 易碎品\请勿倒置 |
| `research_sample`   | 科研样本    |  ×   |          |
| `data`              | 数据资源    |  ×   |          |
| `experimental`      | 实验品     |  ×   |          |


# AUI-Atlas-SD-S
#### AUI Atlas 标准货柜 S 型
> 天穹联合工业 Atlas 系列最小规格标准货柜，专为小型飞艇、短距离运输以及快速补给任务设计。采用统一标准接口，可快速接入各类运输平台，是个人运输与小型贸易网络中最常见的货柜型号。

**制造商：** Aether Union Industries  
**系列：** Atlas Series  
**接口：** SD 标准对接接口

##### 货柜模板基础参数
>以下为货柜定义的通用基础数值。

| 代码                  | 名称           | 参数                                                                                                                                                                                                |
| ------------------- | ------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `template`          | 货柜结构ID       | `cargoverse:aui_atlas_sd_s`                                                                                                                                                                       |
| `display_name`      | 显示名称         | `AUI Atlas 标准货柜 S 型`                                                                                                                                                                              |
| `cargo_description` | 货柜描述         | `§lAUI Atlas 标准货柜 S 型\n§r§7天穹联合工业[Atlas]系列最小规格标准货柜，专为小型飞艇、短距离运输以及快速补给任务设计。采用统一标准接口，可快速接入各类运输平台，是个人运输与小型贸易网络中最常见的货柜型号。\n§r§l制造商：Aether Union Industries  \n§r§l系列：Atlas Series \n§r§l接口：SD 标准对接接口` |
| `base_buy_price`    | 基础买入价        |                                                                                                                                                                                                   |
| `base_sell_price`   | 基础卖出价        |                                                                                                                                                                                                   |
| `currency_id`       | 交易物品ID       |                                                                                                                                                                                                   |
| `max_owned`         | 每个玩家的同时最大持有量 | 10                                                                                                                                                                                                |
| `cargo_level`       | 货柜等级         | `S`                                                                                                                                                                                               |
| `max_integrity`     | 最大完整性        | 100                                                                                                                                                                                               |

##### 货柜类型参数
> 以下为`cargo_type`中的不同货物类型的参数。

| `cargo_type`<br>(货物类型) | `weight`<br>(权重) | `mass`<br>(最终物理质量) | `affixes`<br>(词条)            | `license_experience`<br>(航运许可经验) | `trade_point_experience`<br>(贸易点繁荣度经验) |
| ---------------------- | :--------------: | :----------------: | ---------------------------- | :------------------------------: | :------------------------------------: |
| `agriculture`          |        2         |         20         | `time_limit`                 |                                  |                                        |
| `ore`                  |        3         |         40         | 无                            |                                  |                                        |
| `wood`                 |        3         |         20         | 无                            |                                  |                                        |
| `stone`                |        3         |         30         | 无                            |                                  |                                        |
| `fuel_resource`        |        1         |         30         | `flammable`                  |                                  |                                        |
| `textile`              |        3         |         20         | 无                            |                                  |                                        |
| `security`             |        1         |         25         | 无                            |                                  |                                        |
| `component`            |        2         |         25         | `fragile`                    |                                  |                                        |
| `electronics`          |        2         |         20         | `moisture_proof`             |                                  |                                        |
| `construction`         |        2         |         30         | 无                            |                                  |                                        |
| `supplies`             |        3         |         20         | 无                            |                                  |                                        |
| `medical`              |        1         |         10         | `time_limit`<br>`cold_chain` |                                  |                                        |
| `luxury`               |        1         |         10         | `keep_upright`<br>`fragile`  |                                  |                                        |


---
# AUI-Atlas-SD-M

#### AUI Atlas 标准货柜 M 型

> Atlas 系列的主力型号，也是天穹联合工业销量最高的标准货柜。M 型货柜在容量、重量和通用性之间取得平衡，被广泛应用于商业运输、资源贸易以及工业补给任务。

**制造商：** Aether Union Industries  
**系列：** Atlas Series  
**接口：** SD 标准对接接口

##### 货柜模板基础参数
>以下为货柜定义的通用基础数值。

| 代码                  | 名称           | 参数                                                                                                                                                                                    |
| ------------------- | ------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `template`          | 货柜结构ID       | `cargoverse:aui_atlas_sd_m                                                                                                                                                            |
| `display_name`      | 显示名称         | `AUI Atlas 标准货柜 M 型`                                                                                                                                                                  |
| `cargo_description` | 货柜描述         | `§lAUI Atlas 标准货柜 M 型\n§r§7[Atlas]系列的主力型号，也是天穹联合工业销量最高的标准货柜。M型货柜在容量、重量和通用性之间取得平衡，被广泛应用于商业运输、资源贸易以及工业补给任务。\n§r§l制造商：Aether Union Industries  \n§r§l系列：Atlas Series \n§r§l接口：SD 标准对接接口` |
| `base_buy_price`    | 基础买入价        |                                                                                                                                                                                       |
| `base_sell_price`   | 基础卖出价        |                                                                                                                                                                                       |
| `currency_id`       | 交易物品ID       |                                                                                                                                                                                       |
| `max_owned`         | 每个玩家的同时最大持有量 | 10                                                                                                                                                                                    |
| `cargo_level`       | 货柜等级         | `M`                                                                                                                                                                                   |
| `max_integrity`     | 最大完整性        | 100                                                                                                                                                                                   |

##### 货柜类型参数
> 以下为`cargo_type`中的不同货物类型的参数。

| `cargo_type`(货物类型) | `weight`(权重) | `mass`(最终物理质量) | `license_experience`(航运许可经验) | `trade_point_experience`(贸易点繁荣度经验) | `affixes`(词条) |
| ------------------ | ------------ | -------------------- | ---------------------------- | ---------------------------------- | ------------- |
| `agriculture`      |              |                      |                              |                                    |               |
| `textile`          |              |                      |                              |                                    |               |
| `security`         |              |                      |                              |                                    |               |
| `component`        |              |                      |                              |                                    |               |
| `electronics`      |              |                      |                              |                                    |               |
| `supplies`         |              |                      |                              |                                    |               |
| `medical`          |              |                      |                              |                                    |               |
| `luxury`           |              |                      |                              |                                    |               |
| `research_sample`  |              |                      |                              |                                    |               |


---
# AUI-Atlas-SD-L
#### AUI Atlas 标准货柜 L 型

> 面向大型运输飞艇设计的标准化货柜。L 型 Atlas 在保持标准接口兼容性的同时扩大了载货空间，是矿产运输、工业原料供应以及区域贸易网络中的核心运输单元。

**制造商：** Aether Union Industries  
**系列：** Atlas Series  
**接口：** SD 标准对接接口

##### 货柜模板基础参数
>以下为货柜定义的通用基础数值。

| 代码                  | 名称           | 参数                                                                                                                                                                                  |
| ------------------- | ------------ | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `template`          | 货柜结构ID       | `cargoverse:aui_atlas_slm                                                                                                                                                           |
| `display_name`      | 显示名称         | `AUI Atlas 标准货柜 L 型`                                                                                                                                                                |
| `cargo_description` | 货柜描述         | `§lAUI Atlas 标准货柜 L 型\n§r§7面向大型运输飞艇设计的标准化货柜。L型[Atlas]在保持标准接口兼容性的同时扩大了载货空间，是矿产运输、工业原料供应以及区域贸易网络中的核心运输单元。\n§r§l制造商：Aether Union Industries  \n§r§l系列：Atlas Series \n§r§l接口：SD 标准对接接口` |
| `base_buy_price`    | 基础买入价        |                                                                                                                                                                                     |
| `base_sell_price`   | 基础卖出价        |                                                                                                                                                                                     |
| `currency_id`       | 交易物品ID       |                                                                                                                                                                                     |
| `max_owned`         | 每个玩家的同时最大持有量 | 5                                                                                                                                                                                   |
| `cargo_level`       | 货柜等级         | `L`                                                                                                                                                                                 |
| `max_integrity`     | 最大完整性        | 100                                                                                                                                                                                 |

##### 货柜类型参数
> 以下为`cargo_type`中的不同货物类型的参数。

| `cargo_type`(货物类型) | `weight`(权重) | `mass`(最终物理质量) | `license_experience`(航运许可经验) | `trade_point_experience`(贸易点繁荣度经验) | `affixes`(词条) |
| ------------------ | ------------ | -------------------- | ---------------------------- | ---------------------------------- | ------------- |
| `agriculture`      |              |                      |                              |                                    |               |
| `textile`          |              |                      |                              |                                    |               |
| `security`         |              |                      |                              |                                    |               |
| `component`        |              |                      |                              |                                    |               |
| `electronics`      |              |                      |                              |                                    |               |
| `supplies`         |              |                      |                              |                                    |               |
| `medical`          |              |                      |                              |                                    |               |
| `luxury`           |              |                      |                              |                                    |               |
| `research_sample`  |              |                      |                              |                                    |               |


---
# AUI-Atlas-SD-X
#### AUI Atlas 重型标准货柜 X 型

> Atlas 系列最大规模标准化型号之一，为满足大型工业运输需求而设计。X 型货柜采用强化框架结构，可用于大型工程材料、工业设备以及区域级物资调配，是现代天空工业体系的重要组成部分。

**制造商：** Aether Union Industries  
**系列：** Atlas Series  
**接口：** SD 标准对接接口

##### 货柜模板基础参数
>以下为货柜定义的通用基础数值。

| 代码                  | 名称           | 参数                                                                                                                                                                                                |
| ------------------- | ------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `template`          | 货柜结构ID       | `cargoverse:aui_atlas_sxm                                                                                                                                                                         |
| `display_name`      | 显示名称         | `AUI Atlas 标准货柜 X 型`                                                                                                                                                                              |
| `cargo_description` | 货柜描述         | `§lAUI Atlas 标准货柜 X 型\n§r§7[Atlas]系列最大规模标准化型号之一，为满足大型工业运输需求而设计。X型货柜采用强化框架结构，可用于大型工程材料、工业设备以及区域级物资调配，是现代天空工业体系的重要组成部分。\n§r§l制造商：Aether Union Industries  \n§r§l系列：Atlas Series \n§r§l接口：SD 标准对接接口` |
| `base_buy_price`    | 基础买入价        |                                                                                                                                                                                                   |
| `base_sell_price`   | 基础卖出价        |                                                                                                                                                                                                   |
| `currency_id`       | 交易物品ID       |                                                                                                                                                                                                   |
| `max_owned`         | 每个玩家的同时最大持有量 | 1                                                                                                                                                                                                 |
| `cargo_level`       | 货柜等级         | `X`                                                                                                                                                                                               |
| `max_integrity`     | 最大完整性        | 100                                                                                                                                                                                               |

##### 货柜类型参数
> 以下为`cargo_type`中的不同货物类型的参数。

| `cargo_type`(货物类型) | `weight`(权重) | `mass`(最终物理质量) | `license_experience`(航运许可经验) | `trade_point_experience`(贸易点繁荣度经验) | `affixes`(词条) |
| ------------------ | ------------ | -------------------- | ---------------------------- | ---------------------------------- | ------------- |
| `agriculture`      |              |                      |                              |                                    |               |
| `textile`          |              |                      |                              |                                    |               |
| `security`         |              |                      |                              |                                    |               |
| `component`        |              |                      |                              |                                    |               |
| `electronics`      |              |                      |                              |                                    |               |
| `supplies`         |              |                      |                              |                                    |               |
| `medical`          |              |                      |                              |                                    |               |
| `luxury`           |              |                      |                              |                                    |               |
| `research_sample`  |              |                      |                              |                                    |               |
