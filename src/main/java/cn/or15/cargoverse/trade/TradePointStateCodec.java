package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Owns the current NBT representation of all trade-point persistence stores. */
final class TradePointStateCodec {
    private static final int DATA_VERSION = 17;

    private TradePointStateCodec() {
    }

    static Snapshot decode(CompoundTag tag) {
        int version = tag.getInt("DataVersion");
        if (version != DATA_VERSION) {
            throw new IllegalArgumentException("Unsupported trade point economy version: " + version);
        }
        return new Snapshot(decodeStates(tag), decodeRegistrations(tag));
    }

    static CompoundTag encode(CompoundTag tag, Map<String, TradePointState> states,
                              Map<String, TradePointRegistration> registrations) {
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
            ListTag modules = new ListTag();
            entry.getValue().modules().forEach((moduleId, binding) -> {
                CompoundTag module = new CompoundTag();
                module.putString("ModuleId", moduleId);
                module.putInt("MinProsperityLevel", binding.minProsperityLevel());
                module.putString("Definition", binding.definition().toString());
                ListTag selectedOffers = new ListTag();
                binding.selectedOffers().stream().map(StringTag::valueOf)
                    .forEach(selectedOffers::add);
                module.put("SelectedOffers", selectedOffers);
                modules.add(module);
            });
            row.put("Modules", modules);
            registrationRows.add(row);
        });
        tag.put("TradePointDefinitions", registrationRows);

        return tag;
    }

    static ItemMarketEconomyState decodeCargoEconomy(CompoundTag tag) {
        return new ItemMarketEconomyState(ItemCargoKey.normalize(tag.getString("ItemCargoKey")),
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
        requireList(root, "TradePoints");
        ListTag rows = root.getList("TradePoints", Tag.TAG_COMPOUND);
        if (rows.size() > SavedDataLimits.MAX_ENTRIES) {
            throw new IllegalArgumentException("Too many saved trade points");
        }
        for (int index = 0; index < rows.size(); index++) {
            TradePointState state = decodeState(rows.getCompound(index));
            if (state.tradePointId().isBlank() || result.putIfAbsent(state.tradePointId(), state) != null) {
                throw new IllegalArgumentException("Invalid or duplicate trade point at economy row " + index);
            }
        }
        return Collections.unmodifiableMap(result);
    }

    private static TradePointState decodeState(CompoundTag tag) {
        if (!tag.contains("ResourceCatalog", Tag.TAG_COMPOUND)) throw new IllegalArgumentException("Missing resource catalog");
        requireList(tag, "OutputCargoUnits");
        requireList(tag, "CargoGoodEconomy");
        if (tag.contains("CurrentDayAcquisitionUnits")) {
            requireList(tag, "CurrentDayAcquisitionUnits");
        }
        if (tag.contains("CurrentDayShopSales")) {
            requireList(tag, "CurrentDayShopSales");
        }
        if (!tag.contains("LastSettledDay", Tag.TAG_LONG)) throw new IllegalArgumentException("Missing trade day state");
        Map<String, ItemMarketEconomyState> economy = new LinkedHashMap<>();
        if (tag.getList("CargoGoodEconomy",Tag.TAG_COMPOUND).size() > 512)
            throw new IllegalArgumentException("Too many saved cargo economies");
        for (Tag value : tag.getList("CargoGoodEconomy", Tag.TAG_COMPOUND)) {
            if (value instanceof CompoundTag row) {
                ItemMarketEconomyState state = decodeCargoEconomy(row);
                economy.put(ItemCargoKey.normalize(state.cargoGood()), state);
            }
        }
        return new TradePointState(tag.getString("TradePointId"), tag.getInt("ProsperityLevel"),
            tag.getDouble("ProsperityExperience"),
            tag.getLong("TotalTradeValue"), tag.getInt("TotalCargoBought"), tag.getInt("TotalCargoSold"),
            tag.getLong("LastTradeGameTime"), tag.getLong("DailyTradeValue"),
            tag.getLong("LastSettledDay"), TradePointResourceCatalogCodec.decode(tag.getCompound("ResourceCatalog")),
            decodeCargoUnits(tag.getList("OutputCargoUnits", Tag.TAG_COMPOUND)),
            tag.contains("CurrentDayAcquisitionUnits", Tag.TAG_LIST)
                ? decodeDailyAcquisitionUnits(tag.getList(
                    "CurrentDayAcquisitionUnits", Tag.TAG_COMPOUND))
                : Map.of(),
            tag.contains("CurrentDayShopSales", Tag.TAG_LIST)
                ? decodeDailyShopSales(tag.getList(
                    "CurrentDayShopSales", Tag.TAG_COMPOUND))
                : Map.of(), economy, TradePointSupplyProgress.load(tag.getCompound("Supply")));
    }

    private static CompoundTag encodeState(TradePointState state) {
        CompoundTag tag = new CompoundTag();
        tag.putString("TradePointId", TradePointStateSupport.safe(state.tradePointId()));
        tag.putInt("ProsperityLevel", state.prosperityLevel());
        if (!TradePointSupplyProgress.EMPTY.equals(state.supply())) tag.put("Supply", state.supply().save());
        tag.putLong("TotalTradeValue", state.totalTradeValue());
        tag.putInt("TotalCargoBought", state.totalCargoBought());
        tag.putInt("TotalCargoSold", state.totalCargoSold());
        tag.putLong("LastTradeGameTime", state.lastTradeGameTime());
        tag.putLong("DailyTradeValue", state.currentDayTradeValue());
        tag.putLong("LastSettledDay", state.lastSettledDay());
        tag.put("ResourceCatalog", TradePointResourceCatalogCodec.encode(state.resourceCatalog()));
        tag.put("OutputCargoUnits", encodeCargoUnits(state.outputCargoUnits()));
        tag.put("CurrentDayAcquisitionUnits", encodeDailyAcquisitionUnits(
            state.currentDayAcquisitionUnits()));
        tag.put("CurrentDayShopSales", encodeDailyShopSales(
            state.currentDayShopSales()));
        ListTag economyRows = new ListTag();
        state.cargoGoodEconomy().values().stream().map(TradePointStateCodec::encodeCargoEconomy)
            .forEach(economyRows::add);
        tag.put("CargoGoodEconomy", economyRows);
        return tag;
    }

    private static CompoundTag encodeCargoEconomy(ItemMarketEconomyState state) {
        CompoundTag tag = new CompoundTag();
        tag.putString("ItemCargoKey", ItemCargoKey.normalize(state.cargoGood()));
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
        requireList(tag, "TradePointDefinitions");
        ListTag rows = tag.getList("TradePointDefinitions", Tag.TAG_COMPOUND);
        if (rows.size() > SavedDataLimits.MAX_ENTRIES) {
            throw new IllegalArgumentException("Too many saved trade point registrations");
        }
        for (int index = 0; index < rows.size(); index++) {
            CompoundTag row = rows.getCompound(index);
            String id = TradePointStateSupport.safe(row.getString("TradePointId"));
            String definition = TradePointStateSupport.safe(row.getString("DefinitionId"));
            String dimension = TradePointStateSupport.safe(row.getString("DimensionId"));
            BlockPos pos = row.contains("Pos", Tag.TAG_LONG) ? BlockPos.of(row.getLong("Pos")) : null;
            if (id.isBlank() || definition.isBlank() || dimension.isBlank() || pos == null || result.containsKey(id)) {
                throw new IllegalArgumentException("Invalid or duplicate saved trade point registration at row " + index);
            }
            result.put(id, new TradePointRegistration(definition, dimension, pos, decodeModules(row)));
        }
        return Collections.unmodifiableMap(result);
    }

    private static Map<String, TradePointModuleBinding> decodeModules(CompoundTag registration) {
        requireList(registration, "Modules");
        ListTag rows = registration.getList("Modules", Tag.TAG_COMPOUND);
        Map<String, TradePointModuleBinding> result = new LinkedHashMap<>();
        for (int index = 0; index < rows.size(); index++) {
            CompoundTag row = rows.getCompound(index);
            String moduleId = TradePointStateSupport.safe(row.getString("ModuleId"));
            ResourceLocation definition = ResourceLocation.tryParse(row.getString("Definition"));
            int minLevel = row.getInt("MinProsperityLevel");
            if (!moduleId.matches("[a-z0-9_.-]+") || definition == null || minLevel < 0
                || !row.contains("MinProsperityLevel", Tag.TAG_INT) || result.containsKey(moduleId)) {
                throw new IllegalArgumentException("Invalid or duplicate saved trade point module at row " + index);
            }
            if (!(row.get("SelectedOffers") instanceof ListTag offers)
                || (!offers.isEmpty() && offers.getElementType() != Tag.TAG_STRING) || offers.size() > 256) {
                throw new IllegalArgumentException("Invalid saved offer list for trade point module " + moduleId);
            }
            List<String> selectedOffers = new java.util.ArrayList<>();
            for (int offerIndex = 0; offerIndex < offers.size(); offerIndex++) {
                String offer = offers.getString(offerIndex);
                if (!offer.matches("[a-z0-9_.-]+")) {
                    throw new IllegalArgumentException("Invalid saved offer key for trade point module " + moduleId);
                }
                selectedOffers.add(offer);
            }
            result.put(moduleId, new TradePointModuleBinding(minLevel,
                definition, selectedOffers));
        }
        return result;
    }

    static Map<String, Double> decodeCargoUnits(ListTag rows) {
        if (rows.size() > 256) throw new IllegalArgumentException("Too many saved inventory slots");
        Map<String, Double> result = new LinkedHashMap<>();
        for (Tag value : rows) {
            if (value instanceof CompoundTag row) {
                String good = row.getString("ItemCargoKey");
                double units = row.getDouble("Units");
                if (good.equals("none") || !good.equals(ItemCargoKey.normalize(good)) || !row.contains("Units",Tag.TAG_DOUBLE)
                    || !Double.isFinite(units) || units < 0 || result.containsKey(good))
                    throw new IllegalArgumentException("Invalid or duplicate saved inventory slot");
                result.put(good,units);
            }
        }
        return result;
    }

    static Map<String, Integer> decodeDailyAcquisitionUnits(ListTag rows) {
        if (rows.size() > 256) {
            throw new IllegalArgumentException(
                "Too many saved daily acquisition entries");
        }
        Map<String, Integer> result = new LinkedHashMap<>();
        for (Tag value : rows) {
            if (!(value instanceof CompoundTag row)) continue;
            String good = row.getString("ItemCargoKey");
            int units = row.getInt("Units");
            if (good.equals("none") || !good.equals(ItemCargoKey.normalize(good))
                || !row.contains("Units", Tag.TAG_INT) || units <= 0
                || result.putIfAbsent(good, units) != null) {
                throw new IllegalArgumentException(
                    "Invalid or duplicate daily acquisition entry");
            }
        }
        return result;
    }

    static Map<String, Integer> decodeDailyShopSales(ListTag rows) {
        if (rows.size() > 256) {
            throw new IllegalArgumentException("Too many saved daily shop sales");
        }
        Map<String, Integer> result = new LinkedHashMap<>();
        for (Tag value : rows) {
            if (!(value instanceof CompoundTag row)) continue;
            String offer = row.getString("Offer");
            int units = row.getInt("Units");
            if (!offer.matches("[a-z0-9_.-]+")
                || !row.contains("Units", Tag.TAG_INT) || units <= 0
                || result.putIfAbsent(offer, units) != null) {
                throw new IllegalArgumentException(
                    "Invalid or duplicate daily shop sale");
            }
        }
        return result;
    }

    static void requireList(CompoundTag row,String name) {
        if (!(row.get(name) instanceof ListTag list)
            || (!list.isEmpty() && list.getElementType() != Tag.TAG_COMPOUND))
            throw new IllegalArgumentException("Expected compound list: " + name);
    }

    private static ListTag encodeCargoUnits(Map<String, Double> values) {
        ListTag rows = new ListTag();
        values.forEach((type, units) -> {
            CompoundTag row = new CompoundTag();
            row.putString("ItemCargoKey", ItemCargoKey.normalize(type));
            row.putDouble("Units", Math.max(0.0D, units));
            rows.add(row);
        });
        return rows;
    }

    private static ListTag encodeDailyAcquisitionUnits(
        Map<String, Integer> values) {
        ListTag rows = new ListTag();
        values.entrySet().stream().sorted(Map.Entry.comparingByKey())
            .forEach(entry -> {
                CompoundTag row = new CompoundTag();
                row.putString("ItemCargoKey", ItemCargoKey.normalize(entry.getKey()));
                row.putInt("Units", Math.max(0, entry.getValue()));
                rows.add(row);
            });
        return rows;
    }

    private static ListTag encodeDailyShopSales(Map<String, Integer> values) {
        ListTag rows = new ListTag();
        values.entrySet().stream().sorted(Map.Entry.comparingByKey())
            .forEach(entry -> {
                CompoundTag row = new CompoundTag();
                row.putString("Offer", entry.getKey());
                row.putInt("Units", Math.max(0, entry.getValue()));
                rows.add(row);
            });
        return rows;
    }

    record Snapshot(Map<String, TradePointState> states,
                    Map<String, TradePointRegistration> registrations) {
    }
}
