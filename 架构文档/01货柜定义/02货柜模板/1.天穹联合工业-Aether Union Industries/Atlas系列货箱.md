
| 产品系列     | 规格      | 接口  | 定位     | 特点             |
| -------- | ------- | --- | ------ | -------------- |
| Atlas 系列 | S/M/L/X | SD  | 通用标准货柜 | 最普及；最低成本；最高兼容性 |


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

| `cargo_type`(货物类型) | `weight`(权重) | `extra_mass`(额外替换质量) | `license_experience`(航运许可经验) | `trade_point_experience`(贸易点繁荣度经验) | `affixes`(词条) |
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
# AUI-Atlas-SD-M

#### AUI Atlas 标准货柜 M 型

> Atlas 系列的主力型号，也是天穹联合工业销量最高的标准货柜。M 型货柜在容量、重量和通用性之间取得平衡，被广泛应用于商业运输、资源贸易以及工业补给任务。

**制造商：** Aether Union Industries  
**系列：** Atlas Series  
**接口：** SD 标准对接接口

| 代码                       | 名称                                                             | 参数                                                                                                                                                                                  |
| ------------------------ | -------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `template`               | 货柜结构ID                                                         | `cargoverse:aui_atlas_sd_M`                                                                                                                                                         |
| `display_name`           | 显示名称                                                           | `AUI Atlas 标准货柜 M 型`                                                                                                                                                                |
| `cargo_description`      | 货柜描述                                                           | `§lAUI Atlas 标准货柜 M 型\n§r§7面向大型运输飞艇设计的标准化货柜。M型[Atlas]在保持标准接口兼容性的同时扩大了载货空间，是矿产运输、工业原料供应以及区域贸易网络中的核心运输单元。\n§r§l制造商：Aether Union Industries  \n§r§l系列：Atlas Series \n§r§l接口：SD 标准对接接口` |
| `cargo_type`             | 该模板允许出现的货物类型集合；可在同一货柜定义中为每种类型配置权重、经验、额外质量和词条。<br>[[02_货柜定义系统]] | `agriculture`<br>`livestock`<br>`ore`<br>`wood`<br>`stone`<br>`textile`<br>`security`<br>`component`<br>`machinery`<br>`electronics`<br>`construction`<br>`supplies`<br>`luxury`    |
| `cargo_level`            | 货柜等级                                                           | `M`                                                                                                                                                                                 |
| `license_experience`     | 提供的基础许可证经验                                                     |                                                                                                                                                                                     |
| `trade_point_experience` | 提供的基础繁荣度经验                                                     |                                                                                                                                                                                     |
| `base_buy_price`         | 基础买入价                                                          |                                                                                                                                                                                     |
| `base_sell_price`        | 基础卖出价                                                          |                                                                                                                                                                                     |
| `currency_id`            | 交易物品ID                                                         |                                                                                                                                                                                     |
| `max_owned`              | 每个玩家的同时最大持有量                                                   |                                                                                                                                                                                     |
| `max_integrity`          | 最大完整性                                                          |                                                                                                                                                                                     |
| `affixes`                | 词条,该项根据货物种类手动定义,详情见[[04_词条与完整度系统]]                             |                                                                                                                                                                                     |

---
# AUI-Atlas-SD-L
#### AUI Atlas 标准货柜 L 型

> 面向大型运输飞艇设计的标准化货柜。L 型 Atlas 在保持标准接口兼容性的同时扩大了载货空间，是矿产运输、工业原料供应以及区域贸易网络中的核心运输单元。

**制造商：** Aether Union Industries  
**系列：** Atlas Series  
**接口：** SD 标准对接接口

| 代码                       | 名称                                                                              | 参数                                                                                                                                                                                  |
| ------------------------ | ------------------------------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `template`               | 货柜结构ID                                                                          | `cargoverse:aui_atlas_sd_L`                                                                                                                                                         |
| `display_name`           | 显示名称                                                                            | `AUI Atlas 标准货柜 L 型`                                                                                                                                                                |
| `cargo_description`      | 货柜描述                                                                            | `§lAUI Atlas 标准货柜 L 型\n§r§7面向大型运输飞艇设计的标准化货柜。L型[Atlas]在保持标准接口兼容性的同时扩大了载货空间，是矿产运输、工业原料供应以及区域贸易网络中的核心运输单元。\n§r§l制造商：Aether Union Industries  \n§r§l系列：Atlas Series \n§r§l接口：SD 标准对接接口` |
| `cargo_type`             | 该模板允许出现的货物类型集合；可在同一货柜定义中为每种类型配置权重、经验、额外质量和词条。<br>[[02_货柜定义系统]] | `agriculture`<br>`livestock`<br>`ore`<br>`wood`<br>`stone`<br>`textile`<br>`security`<br>`component`<br>`machinery`<br>`electronics`<br>`construction`<br>`supplies`<br>`luxury`    |
| `cargo_level`            | 货柜等级                                                                            | `L`                                                                                                                                                                                 |
| `license_experience`     | 提供的基础许可证经验                                                                      |                                                                                                                                                                                     |
| `trade_point_experience` | 提供的基础繁荣度经验                                                                      |                                                                                                                                                                                     |
| `base_buy_price`         | 基础买入价                                                                           |                                                                                                                                                                                     |
| `base_sell_price`        | 基础卖出价                                                                           |                                                                                                                                                                                     |
| `currency_id`            | 交易物品ID                                                                          |                                                                                                                                                                                     |
| `max_owned`              | 每个玩家的同时最大持有量                                                                    |                                                                                                                                                                                     |
| `max_integrity`          | 最大完整性                                                                           |                                                                                                                                                                                     |
| `affixes`                | 词条,该项根据货物种类手动定义,详情见[[04_词条与完整度系统]]                                              |                                                                                                                                                                                     |

---
# AUI-Atlas-SD-X
#### AUI Atlas 重型标准货柜 X 型

> Atlas 系列最大规模标准化型号之一，为满足大型工业运输需求而设计。X 型货柜采用强化框架结构，可用于大型工程材料、工业设备以及区域级物资调配，是现代天空工业体系的重要组成部分。

**制造商：** Aether Union Industries  
**系列：** Atlas Series  
**接口：** SD 标准对接接口

| 代码                       | 名称                                                             | 参数                                                                                                                                                                                                |
| ------------------------ | -------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `template`               | 货柜结构ID                                                         | `cargoverse:aui_atlas_sd_X`                                                                                                                                                                       |
| `display_name`           | 显示名称                                                           | `AUI Atlas 标准货柜 X 型`                                                                                                                                                                              |
| `cargo_description`      | 货柜描述                                                           | `§lAUI Atlas 标准货柜 X 型\n§r§7[Atlas]系列最大规模标准化型号之一，为满足大型工业运输需求而设计。X型货柜采用强化框架结构，可用于大型工程材料、工业设备以及区域级物资调配，是现代天空工业体系的重要组成部分。\n§r§l制造商：Aether Union Industries  \n§r§l系列：Atlas Series \n§r§l接口：SD 标准对接接口` |
| `cargo_type`             | 该模板允许出现的货物类型集合；可在同一货柜定义中为每种类型配置权重、经验、额外质量和词条。<br>[[02_货柜定义系统]] | `agriculture`<br>`livestock`<br>`ore`<br>`wood`<br>`stone`<br>`textile`<br>`security`<br>`component`<br>`machinery`<br>`electronics`<br>`construction`<br>`supplies`<br>`luxury`                  |
| `cargo_level`            | 货柜等级                                                           | `X`                                                                                                                                                                                               |
| `license_experience`     | 提供的基础许可证经验                                                     |                                                                                                                                                                                                   |
| `trade_point_experience` | 提供的基础繁荣度经验                                                     |                                                                                                                                                                                                   |
| `base_buy_price`         | 基础买入价                                                          |                                                                                                                                                                                                   |
| `base_sell_price`        | 基础卖出价                                                          |                                                                                                                                                                                                   |
| `currency_id`            | 交易物品ID                                                         |                                                                                                                                                                                                   |
| `max_owned`              | 每个玩家的同时最大持有量                                                   |                                                                                                                                                                                                   |
| `max_integrity`          | 最大完整性                                                          |                                                                                                                                                                                                   |
| `affixes`                | 词条,该项根据货物种类手动定义,详情见[[04_词条与完整度系统]]                             |                                                                                                                                                                                                   |
