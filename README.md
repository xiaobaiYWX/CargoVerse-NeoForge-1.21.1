# Caroverse 1.21.1

NeoForge 1.21.1 cargo trading module for the Skylands pack.

This project uses datapacks as the source of truth for cargo definitions, trade points, shop definitions, sale definitions, and buyback definitions. FTB Quests is optional; when installed, it provides purchase-cargo and sell-cargo count tasks that reference a cargo definition ID.

## Datapack Layout

Cargo definitions:

```text
data/<namespace>/cargo_definitions/<path>.json
```

Trade point definitions:

```text
data/<namespace>/trade_points/<path>.json
```

Buy terminal sale definitions:

```text
data/<namespace>/cargo_sale_definitions/<path>.json
```

Sell terminal buyback definitions:

```text
data/<namespace>/cargo_buyback_definitions/<path>.json
```

Shop terminal definitions:

```text
data/<namespace>/shop_definitions/<path>.json
```

Structure templates:

```text
data/<namespace>/structures/<path>.nbt
```

The old standalone paths have been removed:

```text
data/<namespace>/market_economy
data/<namespace>/cargo_affixes
```

Do not add new files there. Trade point economy is configured in `trade_points`, and affixes are defined inline inside each cargo definition.

## Cargo Definition

Example:

```json
{
  "template": "cargoverse:cargo/example_small",
  "display_name": "Example Cargo",
  "cargo_type": "AGRICULTURE",
  "cargo_level": "S",
  "base_buy_price": 16,
  "base_sell_price": 12,
  "license_experience": 25,
  "trade_point_experience": 10,
  "currency_id": "minecraft:emerald",
  "max_owned": 1,
  "max_integrity": 100,
  "affixes": [
    {
      "id": "time_limit",
      "time_tick": 24000
    }
  ],
  "tags": [
    "cargo"
  ]
}
```

Fields:

- `template`: required structure template ID.
- `display_name`: cargo display name.
- `cargo_type`: fixed cargo type such as `AGRICULTURE`, `ORE`, `COMPONENT`, or `none`.
- `cargo_level`: cargo size/grade: `S`, `M`, `L`, `X`, `XL`, or `SP`.
- `base_buy_price`: price paid by players when buying this cargo.
- `base_sell_price`: base buyback price paid to players when selling this cargo.
- `license_experience`: shipping permit experience awarded on sale.
- `trade_point_experience`: prosperity experience awarded to the trade point on sale. Defaults to `10`.
- `currency_id`: item ID used as currency.
- `max_owned`: max active instances per player/team. Defaults to `1`.
- `max_integrity`: maximum cargo integrity. Defaults to `100`.
- `affixes`: inline affix definitions.
- `tags`: optional cargo tags.

## Trade Points

Terminals bind to trade points through `marketId`. Terminals with the same `marketId` share prosperity, activity, supply state, trade stats, and price fluctuations.

Key systems:

- Prosperity uses levels `0~5` and unlocks cargo or shop items through `required_prosperity`.
- Activity uses recent trade counts and modifies restock time.
- Supply is stored per `cargo_type` and modifies display count and stock.
- High/low sensitivity cargo types modify prices, prosperity experience, and supply growth.

## Terminals

Buy terminals use:

```text
data/<namespace>/cargo_sale_definitions/<path>.json
```

Sell terminals use:

```text
data/<namespace>/cargo_buyback_definitions/<path>.json
```

Shop terminals use:

```text
data/<namespace>/shop_definitions/<path>.json
```

Only local tuning such as spawn offset and scan range remains in terminal admin GUIs. Cargo pools, display counts, stock, weights, and prosperity gates live in datapack definitions.

## Integrity

Each spawned cargo instance stores shared integrity. Continuous or cumulative affixes reduce shared integrity instead of keeping separate damage counters. When integrity reaches `0`, the cargo is marked invalid and is removed from further active affix checks.

Buyback payout is scaled by integrity after normal buyback price is calculated from base sell price, dynamic market modifier, cargo type modifier, and integrity reward rules.

## Supported Inline Affixes

Current inline affix IDs:

- `time_limit`
- `moisture_proof`
- `cold_proof`
- `keep_upright`
- `fragile`

Keep affix text in language files, not cargo definition JSON.

## Runtime Inspection

Use the cargo info item on a cargo instance to inspect runtime data. It shows cargo ID, definition ID, owner, integrity, position, physics provider, affixes, and short affix state summaries.

The HUD intentionally sends short summaries instead of raw NBT so packet encoding remains safe.

## Maintenance Notes

- Add new cargo by creating a JSON file in `data/<namespace>/cargo_definitions`.
- Add cargo to buy terminals through `cargo_sale_definitions`.
- Add cargo to sell terminals through `cargo_buyback_definitions`.
- Bind related terminals with the same complete `marketId`, for example `cargoverse:default`.
- Add new affix behavior by implementing a `CargoAffixHandler`, registering it in `CargoAffixHandlers`, and adding an inline parse branch in `CargoDefinition`.
- Prefer short, stable affix state summaries for the cargo info HUD. Do not send full NBT through `CargoInfoResponsePacket`.
