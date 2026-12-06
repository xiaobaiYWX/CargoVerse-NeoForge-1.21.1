# BDS Sentinel 保护货柜 X 型

## 货柜介绍

Sentinel以缓冲、正放和遮光照看铁壁的装备补给。随柜文件包含验收单和部署安排，至于这次为何换防，通常只写在另一份合同里。用于成批部署的装备运输。铁壁宁愿让船长提前安排运力，也不愿在出发前删掉保护环节。

## 型号与承载

| 项目 | 现行值 |
| --- | --- |
| 系列 | Sentinel 保护货柜 |
| 文档型号代号 | `bds/sentinel_x` |
| 规格 | X |
| 运输介质 | solid |
| 容量 | 32768 件 |
| 定义空重 | 255 Kpg |
| 调度点 | 6 |
| 接口 | 统一标准接口；型号代号不再包含接口缩写 |

容量按单件计数，组只决定装卸步长。最大堆叠64时满载为512组；每件 0.01 Kpg 的轻档货物装满后，货重 327.7 Kpg，不含柜体。

实际空重取定义空重与结构质量的较大值。表中数值不是结构实测质量，起吊与满载运输仍需实机验收。

## 保护能力

| 能力 | 配置 ID | 完整参数 |
| --- | --- | --- |
| 缓冲衬垫 | `cargoverse:cushioning` | `{"level":2,"velocity_change_bonus":5}` |
| 朝向保持 | `cargoverse:orientation_control` | `{"level":1}` |
| 遮光结构 | `cargoverse:light_blocking` | `{"level":1,"reduction":15}` |

容量修正：`{}`。运输条件与能力的对应规则见[能力规范](../../../../04数据规范/货柜/能力/README.md)。

## 模板与制作状态

| 项目 | 现行值 |
| --- | --- |
| 模板状态 | 已接入；发布文件存在，无缺失模板 |
| 模板资源 ID | `cargoverse:cargo/bds/sentinel_g2/bds_sentinel_g2_x` |
| 导出相对路径 | `generated/cargoverse/structures/cargo/g2/bds/sentinel/sentinel_x.nbt` |
| 尺寸 X×Y×Z | 12×9×10 格 |
| 发布结构文件 | [NBT](https://github.com/xiaobaiYWX/CargoVerse-NeoForge-1.21.1/blob/main/src/main/resources/data/cargoverse/structure/cargo/bds/sentinel_g2/bds_sentinel_g2_x.nbt) |

G2模板按本系列命名，不使用其他系列作占位。尺寸沿现有模板记录；对接、结构质量和满载表现仍按[实运验收](../../制作与实运验收.md)检查。

## 蓝图获取与制造

铁壁防务贸易港；测试贸易点 A、测试贸易点 B

| 项目 | 当前要求 |
| --- | --- |
| 许可证 | X |
| 制造商声望 | cargoverse:bds／3级 |
| 蓝图打印费 | 1190 VB |
| 施工时间 | 400 tick（20 TPS时20秒） |

材料按实体物品件数消耗，打印阶段不扣材料。蓝图获取仍需满足所列许可证及声望要求。

| 层次 | 材料 | 件数 |
| --- | --- | ---: |
| 主材料 | 铁锭（`minecraft:iron_ingot`） | 256 |
| 辅材料 | 标准紧固件箱（`cargoverse:standard_fasteners`） | 64 |
| 辅材料 | 工业构件箱（`cargoverse:industrial_components`） | 48 |
| 特殊材料 | 缓冲组件（`cargoverse:cushioning_module`） | 16 |
| 特殊材料 | 校准陀螺仪箱（`cargoverse:calibrated_gyroscope`） | 8 |

[产业物资获取与生产](../../../01运输物品/04_产业物资.md) · [共用制造规则](../../../03贸易点/蓝图投放/制造配方与投放总表.md)

## 运行资源对应

文档型号代号用于统一查阅和制作命名，**不是已注册的新资源ID**。本轮未迁移运行资源；指令、配方和数据包引用仍使用下列实际ID。旧名称不表示第二个产品系列或不同接口。

| 资源 | 当前 ID／来源 |
| --- | --- |
| 实际货柜定义 ID | `cargoverse:bds/bastion_mc_x` · [JSON](https://github.com/xiaobaiYWX/CargoVerse-NeoForge-1.21.1/blob/main/src/main/resources/data/cargoverse/cargo_containers/bds/bastion_mc_x.json) |
| 制造配方 ID | `cargoverse:bds/bastion_mc_x` · [JSON](https://github.com/xiaobaiYWX/CargoVerse-NeoForge-1.21.1/blob/main/src/main/resources/data/cargoverse/cargo_manufacturing_recipes/bds/bastion_mc_x.json) |

<details>
<summary>完整现行货柜定义</summary>

```json
{
  "schema_version": 1,
  "template": "cargoverse:cargo/bds/sentinel_g2/bds_sentinel_g2_x",
  "manufacturer": "cargoverse:bds",
  "display_name": "BDS Sentinel 保护货柜 X 型",
  "description": "Sentinel以缓冲、正放和遮光照看铁壁的装备补给。随柜文件包含验收单和部署安排，至于这次为何换防，通常只写在另一份合同里。用于成批部署的装备运输。铁壁宁愿让船长提前安排运力，也不愿在出发前删掉保护环节。",
  "size_class": "X",
  "trade_currency": "cargoverse:void_byte",
  "dispatch_points": 6,
  "capacity": 32768,
  "empty_mass": 255,
  "allowed_cargo_classes": [
    "solid"
  ],
  "tags": [
    "series.bds.sentinel"
  ],
  "cargo_class_capacity_modifiers": {},
  "abilities": {
    "cargoverse:cushioning": {
      "level": 2,
      "velocity_change_bonus": 5
    },
    "cargoverse:orientation_control": {
      "level": 1
    },
    "cargoverse:light_blocking": {
      "level": 1,
      "reduction": 15
    }
  }
}
```

</details>

[本系列](README.md) · [制造商目录](../README.md)
