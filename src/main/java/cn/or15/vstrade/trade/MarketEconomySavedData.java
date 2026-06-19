package cn.or15.vstrade.trade;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.Map;

public class MarketEconomySavedData extends SavedData {
    private static final String DATA_NAME = "create_cargoverse_market_economy";

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public static MarketEconomySavedData get(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        MinecraftServer server = serverLevel.getServer();
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(MarketEconomySavedData::new, MarketEconomySavedData::load), DATA_NAME);
    }

    public static MarketEconomySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        return load(tag);
    }

    public static MarketEconomySavedData load(CompoundTag tag) {
        MarketEconomySavedData data = new MarketEconomySavedData();
        ListTag list = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (Tag element : list) {
            if (!(element instanceof CompoundTag row)) {
                continue;
            }
            Entry entry = Entry.fromTag(row);
            data.entries.put(key(entry.marketId(), entry.cargoDefinitionId()), entry);
        }
        return data;
    }

    public Entry getOrCreate(String marketId, String cargoDefinitionId, long gameTime, MarketEconomyConfig config) {
        String safeMarketId = safe(marketId);
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        String key = key(safeMarketId, safeCargoDefinitionId);
        Entry entry = this.entries.get(key);
        if (entry == null) {
            entry = new Entry(safeMarketId, safeCargoDefinitionId, 1.0D, 1.0D, 1.0D, 1.0D, 0, 0, dayIndex(gameTime, config.ticksPerDay()));
            this.entries.put(key, entry);
            setDirty();
        }
        return entry;
    }

    public void put(Entry entry) {
        if (entry == null) {
            return;
        }
        this.entries.put(key(entry.marketId(), entry.cargoDefinitionId()), entry);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Entry entry : this.entries.values()) {
            list.add(entry.toTag());
        }
        tag.put("Entries", list);
        return tag;
    }

    static long dayIndex(long gameTime, long ticksPerDay) {
        long safeTicksPerDay = Math.max(1L, ticksPerDay);
        return Math.max(0L, gameTime / safeTicksPerDay);
    }

    private static String key(String marketId, String cargoDefinitionId) {
        return safe(marketId) + "::" + safe(cargoDefinitionId);
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    public record Entry(
        String marketId,
        String cargoDefinitionId,
        double buyModifier,
        double sellModifier,
        double previousBuyModifier,
        double previousSellModifier,
        int pendingBuyTrades,
        int pendingSellTrades,
        long lastProcessedDay
    ) {
        static Entry fromTag(CompoundTag tag) {
            return new Entry(
                tag.getString("MarketId"),
                tag.getString("CargoDefinitionId"),
                tag.contains("BuyModifier", Tag.TAG_DOUBLE) ? tag.getDouble("BuyModifier") : 1.0D,
                tag.contains("SellModifier", Tag.TAG_DOUBLE) ? tag.getDouble("SellModifier") : 1.0D,
                tag.contains("PreviousBuyModifier", Tag.TAG_DOUBLE) ? tag.getDouble("PreviousBuyModifier") : 1.0D,
                tag.contains("PreviousSellModifier", Tag.TAG_DOUBLE) ? tag.getDouble("PreviousSellModifier") : 1.0D,
                tag.contains("PendingBuyTrades", Tag.TAG_INT) ? tag.getInt("PendingBuyTrades") : 0,
                tag.contains("PendingSellTrades", Tag.TAG_INT) ? tag.getInt("PendingSellTrades") : 0,
                tag.getLong("LastProcessedDay")
            );
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("MarketId", marketId == null ? "" : marketId);
            tag.putString("CargoDefinitionId", cargoDefinitionId == null ? "" : cargoDefinitionId);
            tag.putDouble("BuyModifier", buyModifier);
            tag.putDouble("SellModifier", sellModifier);
            tag.putDouble("PreviousBuyModifier", previousBuyModifier);
            tag.putDouble("PreviousSellModifier", previousSellModifier);
            tag.putInt("PendingBuyTrades", pendingBuyTrades);
            tag.putInt("PendingSellTrades", pendingSellTrades);
            tag.putLong("LastProcessedDay", lastProcessedDay);
            return tag;
        }
    }
}


