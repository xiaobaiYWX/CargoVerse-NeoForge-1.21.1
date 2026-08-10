package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Owns the current NBT representation of all trade-point persistence stores. */
final class TradePointStateCodec {
    static final int DATA_VERSION = 6;

    private TradePointStateCodec() {
    }

    static Snapshot decode(CompoundTag tag) {
        int version = tag.getInt("DataVersion");
        if (version != DATA_VERSION) {
            return new Snapshot(Map.of(), Map.of(), Map.of());
        }
        return new Snapshot(decodeStates(tag), decodeRegistrations(tag), decodeDynamicStates(tag));
    }

    static CompoundTag encode(CompoundTag tag, Map<String, TradePointState> states,
                              Map<String, TradePointRegistration> registrations,
                              Map<String, TradePointDynamicState> dynamicStates) {
        tag.putInt("DataVersion", DATA_VERSION);
        ListTag stateRows = new ListTag();
        states.values().stream().limit(SavedDataLimits.MAX_ENTRIES)
            .map(TradePointStateCodec::encodeState).forEach(stateRows::add);
        tag.put("TradePoints", stateRows);

        ListTag registrationRows = new ListTag();
        registrations.entrySet().stream().limit(SavedDataLimits.MAX_ENTRIES).forEach(entry -> {
            CompoundTag row = new CompoundTag();
            row.putString("TradePointId", TradePointStateSupport.safe(entry.getKey()));
            row.putString("DefinitionId", TradePointStateSupport.safe(entry.getValue().definitionId()));
            row.putString("DimensionId", TradePointStateSupport.safe(entry.getValue().dimensionId()));
            row.putLong("Pos", entry.getValue().pos().asLong());
            registrationRows.add(row);
        });
        tag.put("TradePointDefinitions", registrationRows);

        ListTag dynamicRows = new ListTag();
        dynamicStates.values().stream().limit(SavedDataLimits.MAX_ENTRIES)
            .map(TradePointStateCodec::encodeDynamicState).forEach(dynamicRows::add);
        tag.put("TradePointDynamicStates", dynamicRows);
        return tag;
    }

    static CargoTypeEconomyState decodeCargoEconomy(CompoundTag tag) {
        return new CargoTypeEconomyState(CargoType.normalize(tag.getString("CargoType")),
            tag.contains("BuyModifier", Tag.TAG_DOUBLE) ? tag.getDouble("BuyModifier") : 1.0D,
            tag.contains("SellModifier", Tag.TAG_DOUBLE) ? tag.getDouble("SellModifier") : 1.0D,
            tag.contains("PreviousBuyModifier", Tag.TAG_DOUBLE) ? tag.getDouble("PreviousBuyModifier") : 1.0D,
            tag.contains("PreviousSellModifier", Tag.TAG_DOUBLE) ? tag.getDouble("PreviousSellModifier") : 1.0D,
            tag.getInt("PendingBuyTrades"), tag.getInt("PendingSellTrades"),
            tag.getInt("BoughtCount"), tag.getInt("SoldCount"),
            tag.getLong("TradeValue"), tag.getLong("LastTradeGameTime"));
    }

    private static Map<String, TradePointState> decodeStates(CompoundTag root) {
        Map<String, TradePointState> result = new LinkedHashMap<>();
        ListTag rows = root.getList("TradePoints", Tag.TAG_COMPOUND);
        for (int index = 0; index < Math.min(rows.size(), SavedDataLimits.MAX_ENTRIES); index++) {
            if (!(rows.get(index) instanceof CompoundTag row)) continue;
            TradePointState state = decodeState(row);
            if (!state.tradePointId().isBlank()) result.put(state.tradePointId(), state);
        }
        return Collections.unmodifiableMap(result);
    }

    private static TradePointState decodeState(CompoundTag tag) {
        Map<String, CargoTypeEconomyState> economy = new LinkedHashMap<>();
        for (Tag value : tag.getList("CargoTypeEconomy", Tag.TAG_COMPOUND)) {
            if (value instanceof CompoundTag row) {
                CargoTypeEconomyState state = decodeCargoEconomy(row);
                economy.put(CargoType.normalize(state.cargoType()), state);
            }
        }
        return new TradePointState(tag.getString("TradePointId"), tag.getInt("ProsperityLevel"),
            tag.getDouble("ProsperityExperience"), tag.getDouble("Activity"),
            tag.getLong("TotalTradeValue"), tag.getInt("TotalCargoBought"), tag.getInt("TotalCargoSold"),
            tag.getLong("LastTradeGameTime"), tag.getInt("InactiveDays"), tag.getLong("PendingTradeValue"),
            tag.getInt("PendingTradeCount"), tag.getInt("PendingCargoBought"), tag.getInt("PendingCargoSold"),
            tag.getLong("LastProcessedDay"), tag.getIntArray("RecentDailyTradeCounts"),
            decodeCargoUnits(tag.getList("InputsCargoUnits", Tag.TAG_COMPOUND)),
            decodeCargoUnits(tag.getList("OutputCargoUnits", Tag.TAG_COMPOUND)), economy);
    }

    private static CompoundTag encodeState(TradePointState state) {
        CompoundTag tag = new CompoundTag();
        tag.putString("TradePointId", TradePointStateSupport.safe(state.tradePointId()));
        tag.putInt("ProsperityLevel", state.prosperityLevel());
        tag.putDouble("ProsperityExperience", state.prosperityExperience());
        tag.putDouble("Activity", state.activity());
        tag.putLong("TotalTradeValue", state.totalTradeValue());
        tag.putInt("TotalCargoBought", state.totalCargoBought());
        tag.putInt("TotalCargoSold", state.totalCargoSold());
        tag.putLong("LastTradeGameTime", state.lastTradeGameTime());
        tag.putInt("InactiveDays", state.inactiveDays());
        tag.putLong("PendingTradeValue", state.pendingTradeValue());
        tag.putInt("PendingTradeCount", state.pendingTradeCount());
        tag.putInt("PendingCargoBought", state.pendingCargoBought());
        tag.putInt("PendingCargoSold", state.pendingCargoSold());
        tag.putLong("LastProcessedDay", state.lastProcessedDay());
        tag.putIntArray("RecentDailyTradeCounts", state.recentDailyTradeCounts());
        tag.put("InputsCargoUnits", encodeCargoUnits(state.inputsCargoUnits()));
        tag.put("OutputCargoUnits", encodeCargoUnits(state.outputCargoUnits()));
        ListTag economyRows = new ListTag();
        state.cargoTypeEconomy().values().stream().map(TradePointStateCodec::encodeCargoEconomy)
            .forEach(economyRows::add);
        tag.put("CargoTypeEconomy", economyRows);
        return tag;
    }

    private static CompoundTag encodeCargoEconomy(CargoTypeEconomyState state) {
        CompoundTag tag = new CompoundTag();
        tag.putString("CargoType", CargoType.normalize(state.cargoType()));
        tag.putDouble("BuyModifier", state.buyModifier());
        tag.putDouble("SellModifier", state.sellModifier());
        tag.putDouble("PreviousBuyModifier", state.previousBuyModifier());
        tag.putDouble("PreviousSellModifier", state.previousSellModifier());
        tag.putInt("PendingBuyTrades", state.pendingBuyTrades());
        tag.putInt("PendingSellTrades", state.pendingSellTrades());
        tag.putInt("BoughtCount", state.boughtCount());
        tag.putInt("SoldCount", state.soldCount());
        tag.putLong("TradeValue", state.tradeValue());
        tag.putLong("LastTradeGameTime", state.lastTradeGameTime());
        return tag;
    }

    private static Map<String, TradePointRegistration> decodeRegistrations(CompoundTag tag) {
        Map<String, TradePointRegistration> result = new LinkedHashMap<>();
        ListTag rows = tag.getList("TradePointDefinitions", Tag.TAG_COMPOUND);
        for (int index = 0; index < Math.min(rows.size(), SavedDataLimits.MAX_ENTRIES); index++) {
            if (!(rows.get(index) instanceof CompoundTag row)) continue;
            String id = TradePointStateSupport.safe(row.getString("TradePointId"));
            String definition = TradePointStateSupport.safe(row.getString("DefinitionId"));
            String dimension = TradePointStateSupport.safe(row.getString("DimensionId"));
            BlockPos pos = row.contains("Pos", Tag.TAG_LONG) ? BlockPos.of(row.getLong("Pos")) : null;
            if (!id.isBlank() && !definition.isBlank() && !dimension.isBlank() && pos != null) {
                result.put(id, new TradePointRegistration(definition, dimension, pos));
            }
        }
        return Collections.unmodifiableMap(result);
    }

    private static Map<String, TradePointDynamicState> decodeDynamicStates(CompoundTag tag) {
        Map<String, TradePointDynamicState> result = new LinkedHashMap<>();
        ListTag rows = tag.getList("TradePointDynamicStates", Tag.TAG_COMPOUND);
        for (int index = 0; index < Math.min(rows.size(), SavedDataLimits.MAX_ENTRIES); index++) {
            if (!(rows.get(index) instanceof CompoundTag row)) continue;
            TradePointDynamicState state = decodeDynamicState(row);
            if (!state.tradePointId().isBlank()) result.put(state.tradePointId(), state);
        }
        return Collections.unmodifiableMap(result);
    }

    private static TradePointDynamicState decodeDynamicState(CompoundTag tag) {
        List<TradePointSaleSlot> slots = new ArrayList<>();
        for (Tag value : tag.getList("SaleSlots", Tag.TAG_COMPOUND)) {
            if (value instanceof CompoundTag row) slots.add(new TradePointSaleSlot(
                row.getString("CargoDefinitionId"), row.getString("CargoType"),
                row.getInt("RequiredProsperity"), row.getBoolean("AlwaysAvailable")));
        }
        return new TradePointDynamicState(tag.getString("TradePointId"), tag.getInt("DefinitionSignature"),
            tag.getInt("MaximumListCount"), tag.getDouble("OutputMultiplier"), slots);
    }

    private static CompoundTag encodeDynamicState(TradePointDynamicState state) {
        CompoundTag tag = new CompoundTag();
        tag.putString("TradePointId", state.tradePointId());
        tag.putInt("DefinitionSignature", state.definitionSignature());
        tag.putInt("MaximumListCount", state.maximumListCount());
        tag.putDouble("OutputMultiplier", state.outputMultiplier());
        ListTag slots = new ListTag();
        for (TradePointSaleSlot slot : state.saleSlots()) {
            CompoundTag row = new CompoundTag();
            row.putString("CargoDefinitionId", slot.cargoDefinitionId());
            row.putString("CargoType", slot.cargoType());
            row.putInt("RequiredProsperity", slot.requiredProsperity());
            row.putBoolean("AlwaysAvailable", slot.alwaysAvailable());
            slots.add(row);
        }
        tag.put("SaleSlots", slots);
        return tag;
    }

    static Map<String, Double> decodeCargoUnits(ListTag rows) {
        Map<String, Double> result = new LinkedHashMap<>();
        for (Tag value : rows) {
            if (value instanceof CompoundTag row) {
                result.put(CargoType.normalize(row.getString("CargoType")),
                    Math.max(0.0D, row.getDouble("Units")));
            }
        }
        return result;
    }

    private static ListTag encodeCargoUnits(Map<String, Double> values) {
        ListTag rows = new ListTag();
        values.forEach((type, units) -> {
            CompoundTag row = new CompoundTag();
            row.putString("CargoType", CargoType.normalize(type));
            row.putDouble("Units", Math.max(0.0D, units));
            rows.add(row);
        });
        return rows;
    }

    record Snapshot(Map<String, TradePointState> states,
                    Map<String, TradePointRegistration> registrations,
                    Map<String, TradePointDynamicState> dynamicStates) {
    }
}
