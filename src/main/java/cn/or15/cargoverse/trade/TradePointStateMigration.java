package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.Map;

/** Converts legacy trade-point rows into the current immutable state model. */
final class TradePointStateMigration {
    private TradePointStateMigration() {
    }

    static Map<String, TradePointState> decodeStates(CompoundTag root, int dataVersion) {
        if (dataVersion < 5) return Map.of();
        Map<String, TradePointState> result = new LinkedHashMap<>();
        ListTag rows = root.getList("TradePoints", Tag.TAG_COMPOUND);
        for (int index = 0; index < Math.min(rows.size(), SavedDataLimits.MAX_ENTRIES); index++) {
            if (!(rows.get(index) instanceof CompoundTag row)) continue;
            TradePointState state = decodeState(row);
            result.put(TradePointStateSupport.safe(state.tradePointId()), state);
        }
        return Collections.unmodifiableMap(result);
    }

    private static TradePointState decodeState(CompoundTag tag) {
        Map<String, LegacyCargoTypeStats> legacy = new LinkedHashMap<>();
        for (Tag value : tag.getList("CargoTypeStats", Tag.TAG_COMPOUND)) {
            if (value instanceof CompoundTag row) {
                LegacyCargoTypeStats stats = new LegacyCargoTypeStats(
                    CargoType.normalize(row.getString("CargoType")), row.getInt("BoughtCount"),
                    row.getInt("SoldCount"), row.getLong("TradeValue"), row.getLong("LastTradeGameTime"));
                legacy.put(stats.cargoType(), stats);
            }
        }

        Map<String, CargoTypeEconomyState> economy = new LinkedHashMap<>();
        ListTag economyRows = tag.contains("CargoTypeEconomy", Tag.TAG_LIST)
            ? tag.getList("CargoTypeEconomy", Tag.TAG_COMPOUND)
            : tag.getList("CargoDefinitionStats", Tag.TAG_COMPOUND);
        for (Tag value : economyRows) {
            if (value instanceof CompoundTag row) {
                CargoTypeEconomyState state = TradePointStateCodec.decodeCargoEconomy(row);
                economy.put(CargoType.normalize(state.cargoType()), state);
            }
        }
        legacy.forEach((type, old) -> economy.computeIfAbsent(type, ignored ->
            CargoTypeEconomyState.empty(type).withTotals(
                old.boughtCount(), old.soldCount(), old.tradeValue(), old.lastTradeGameTime())));

        return new TradePointState(tag.getString("TradePointId"),
            tag.contains("ProsperityLevel", Tag.TAG_INT) ? tag.getInt("ProsperityLevel") : 0,
            tag.contains("ProsperityExperience", Tag.TAG_DOUBLE) ? tag.getDouble("ProsperityExperience") : 0.0D,
            tag.contains("Activity", Tag.TAG_DOUBLE) ? tag.getDouble("Activity") : 0.0D,
            tag.getLong("TotalTradeValue"), tag.getInt("TotalCargoBought"), tag.getInt("TotalCargoSold"),
            tag.getLong("LastTradeGameTime"), tag.getInt("InactiveDays"), tag.getLong("PendingTradeValue"),
            tag.getInt("PendingTradeCount"), tag.getInt("PendingCargoBought"), tag.getInt("PendingCargoSold"),
            tag.getLong("LastProcessedDay"), tag.getIntArray("RecentDailyTradeCounts"),
            TradePointStateCodec.decodeCargoUnits(tag.getList("InputsCargoUnits", Tag.TAG_COMPOUND)),
            TradePointStateCodec.decodeCargoUnits(tag.getList("OutputCargoUnits", Tag.TAG_COMPOUND)), economy);
    }

    private record LegacyCargoTypeStats(String cargoType, int boughtCount, int soldCount,
                                        long tradeValue, long lastTradeGameTime) {
    }
}
