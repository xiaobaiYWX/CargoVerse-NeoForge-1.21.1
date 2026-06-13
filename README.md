# Cargo Trade System 1.21.1

NeoForge 1.21.1 cargo trading module for the Skylands pack.

This project now uses datapack cargo definitions as the single source of truth. FTB Quests tasks only reference a cargo definition ID; cargo templates, prices, ownership limits, integrity and affixes are maintained in JSON files under `data/<namespace>/cargo_definitions`.

## Datapack Layout

Cargo definitions:

```text
data/<namespace>/cargo_definitions/<path>.json
```

Structure templates:

```text
data/<namespace>/structures/<path>.nbt
```

Trade templates and market economy data remain separate:

```text
data/<namespace>/trade_sell_templates/<path>.json
data/<namespace>/trade_buy_templates/<path>.json
data/<namespace>/market_economy/<path>.json
```

Trade templates only apply cargo-type price multipliers. Currency, base prices, integrity and affixes come from the cargo definition and runtime cargo instance.

Example sell or buy template:

```json
{
  "preferred_cargo_types": {
    "general": 1.0,
    "cold_chain": 1.2,
    "fragile": 0.8
  }
}
```

The template ID is the datapack file ID, such as `vs_trade:north_port_food_basic`. Each key in `preferred_cargo_types` matches a cargo definition `cargo_type`. Missing cargo types use multiplier `1.0`.

The old standalone affix datapack path has been removed:

```text
data/<namespace>/cargo_affixes
```

Do not add new files there. Affixes are defined inline inside each cargo definition.

## Cargo Definition

Example:

```json
{
  "template": "vs_trade:cargo/example_small",
  "display_name": "示例货柜",
  "cargo_type": "general",
  "base_buy_price": 16,
  "base_sell_price": 12,
  "currency_id": "minecraft:emerald",
  "max_owned": 1,
  "max_integrity": 100,
  "affixes": [
    {
      "id": "time_limit",
      "time_tick": 24000
    },
    {
      "id": "moisture_proof",
      "damage_per_second": 1.0
    }
  ],
  "offset": {
    "x": 0,
    "y": 1,
    "z": 0
  },
  "tags": [
    "cargo"
  ]
}
```

Fields:

- `template`: required structure template ID.
- `display_name`: cargo display name.
- `cargo_type`: free-form category string for UI/filtering.
- `base_buy_price`: price paid by players when buying this cargo.
- `base_sell_price`: base buyback price paid to players when selling this cargo.
- `currency_id`: item ID used as currency.
- `max_owned`: max active instances per player/team. Defaults to `1`.
- `max_integrity`: maximum cargo integrity. Defaults to `100`.
- `affixes`: inline affix definitions.
- `offset`: structure placement offset from the terminal spawn point.
- `tags`: optional cargo tags.

## Integrity

Each spawned cargo instance stores:

- `Integrity`
- `MaxIntegrity`

Continuous or cumulative affixes reduce shared integrity instead of keeping their own damage counters. When integrity reaches `0`, the cargo is marked invalid and is removed from further active affix checks.

Buyback payout is scaled by integrity:

```text
final buyback = normal buyback * current integrity / max integrity
```

The normal buyback value is calculated from base sell price, buy-template cargo-type multiplier and market multiplier before integrity scaling. Trade templates no longer define currency, fixed offsets, required affixes or affix bonus multipliers.

## Supported Affixes

### time_limit

Marks the cargo invalid after a fixed time.

```json
{
  "id": "time_limit",
  "time_tick": 24000
}
```

Parameters:

- `time_tick`: lifetime in game ticks.

Invalid reason:

- `time_limit`

### moisture_proof

Water immediately destroys the cargo. Rain exposure reduces integrity over time.

```json
{
  "id": "moisture_proof",
  "damage_per_second": 1.0
}
```

Rain exposure checks the cargo center plus bounding box corners. The cargo is exposed if the center is raining, or if at least two sampled corners are raining.

Parameters:

- `damage_per_second`: integrity lost per second while exposed to rain.

Invalid reasons:

- `water_damage`
- `rain_damage`

### cold_proof

Reduces integrity while the cargo is in a biome cold enough for snow.

```json
{
  "id": "cold_proof",
  "damage_per_second": 1.0
}
```

Parameters:

- `damage_per_second`: integrity lost per second in snow-temperature biomes.

Invalid reason:

- `cold_damage`

### keep_upright

Reduces integrity while the cargo is tipped or upside down.

```json
{
  "id": "keep_upright",
  "damage_per_second": 1.0
}
```

Optional tuning:

```json
{
  "id": "keep_upright",
  "damage_per_second": 1.0,
  "min_up_dot": 0.5
}
```

Parameters:

- `damage_per_second`: integrity lost per second while tipped.
- `min_up_dot`: minimum allowed dot product between cargo up and world up. Defaults to `0.5`.

Invalid reason:

- `tipped_damage`

### fragile

Reduces integrity when cargo velocity changes too sharply between checks.

```json
{
  "id": "fragile",
  "speed_delta_threshold": 3.0,
  "damage_amount": 5.0
}
```

Parameters:

- `speed_delta_threshold`: minimum velocity delta required to trigger damage.
- `damage_amount`: integrity lost each time the threshold is reached.

Invalid reason:

- `impact_damage`

## Runtime Inspection

Use the `货运清单` item on a cargo instance to inspect runtime data. It shows:

- cargo ID and definition ID
- template ID
- owner/team
- integrity
- position and physics provider
- affixes and key affix state summaries

The HUD intentionally sends short summaries instead of raw NBT so packet encoding remains safe.

## Maintenance Notes

- Add new cargo by creating a new JSON file in `data/<namespace>/cargo_definitions`.
- Add new affix behavior by implementing a `CargoAffixHandler`, registering it in `CargoAffixHandlers`, and adding an inline parse branch in `CargoDefinition`.
- Keep affix text in language files, not cargo definition JSON.
- Do not reintroduce `data/<namespace>/cargo_affixes`; that was the old standalone affix system.
- Continuous affixes should remove themselves from practical work by marking cargo invalid as soon as shared integrity reaches `0`.
- Prefer short, stable affix state summaries for the cargo info HUD. Do not send full NBT through `CargoInfoResponsePacket`.
