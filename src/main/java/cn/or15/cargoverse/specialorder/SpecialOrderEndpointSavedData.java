package cn.or15.cargoverse.specialorder;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import cn.or15.cargoverse.locator.CargoLocatorId;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Persistent endpoint index; entries survive chunk unloads and never force-load chunks. */
public final class SpecialOrderEndpointSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_special_order_endpoints";
    private static final int DATA_VERSION = 1;
    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public static SpecialOrderEndpointSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(SpecialOrderEndpointSavedData::new,
                SpecialOrderEndpointSavedData::load), DATA_NAME);
    }

    private static SpecialOrderEndpointSavedData load(CompoundTag tag,
                                                       HolderLookup.Provider registries) {
        SpecialOrderEndpointSavedData data = new SpecialOrderEndpointSavedData();
        if (tag.getInt("DataVersion") != DATA_VERSION) return data;
        ListTag rows = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(rows.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            Entry entry = Entry.read(rows.getCompound(i));
            if (!entry.id().isBlank() && !entry.tradePointId().isBlank()) {
                data.entries.put(entry.id(), entry);
            }
        }
        return data;
    }

    public synchronized void register(Entry entry) {
        if (entry == null || entry.id().isBlank()
            || entry.tradePointId().isBlank()) return;
        Entry previous = entries.get(entry.id());
        if (entry.equals(previous)) return;
        if (previous == null && entries.size() >= SavedDataLimits.MAX_ENTRIES) return;
        entries.put(entry.id(), entry);
        setDirty();
    }

    public synchronized void remove(String id) {
        if (entries.remove(safe(id)) != null) setDirty();
    }

    public synchronized List<Entry> forTradePoint(String tradePointId,
                                                  SpecialOrderEndpointType type) {
        String point = TradePointIds.normalize(tradePointId);
        return entries.values().stream()
            .filter(entry -> entry.tradePointId().equals(point))
            .filter(entry -> entry.type() == type)
            .toList();
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag,
                                         HolderLookup.Provider registries) {
        tag.putInt("DataVersion", DATA_VERSION);
        ListTag rows = new ListTag();
        entries.values().stream().limit(SavedDataLimits.MAX_ENTRIES)
            .map(Entry::write).forEach(rows::add);
        tag.put("Entries", rows);
        return tag;
    }

    public record Entry(String id, SpecialOrderEndpointType type,
                        String dimensionId, BlockPos pos,
                        String tradePointId, String checkpointBindings) {
        public Entry {
            id = safe(id);
            type = type == null ? SpecialOrderEndpointType.ACCEPTANCE : type;
            dimensionId = safe(dimensionId);
            pos = pos == null ? BlockPos.ZERO : pos.immutable();
            tradePointId = TradePointIds.normalize(tradePointId);
            checkpointBindings = safeBindings(checkpointBindings);
        }

        public Entry(String id, SpecialOrderEndpointType type,
                     String dimensionId, BlockPos pos, String tradePointId) {
            this(id, type, dimensionId, pos, tradePointId, "");
        }

        private CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Id", id);
            tag.putString("Type", type.name());
            tag.putString("Dimension", dimensionId);
            tag.putLong("Pos", pos.asLong());
            tag.putString("TradePointId", tradePointId);
            tag.putString("CheckpointBindings", checkpointBindings);
            return tag;
        }

        private static Entry read(CompoundTag tag) {
            SpecialOrderEndpointType type;
            try {
                type = SpecialOrderEndpointType.valueOf(tag.getString("Type"));
            } catch (IllegalArgumentException exception) {
                type = SpecialOrderEndpointType.ACCEPTANCE;
            }
            return new Entry(tag.getString("Id"), type,
                tag.getString("Dimension"), BlockPos.of(tag.getLong("Pos")),
                tag.getString("TradePointId"), tag.getString("CheckpointBindings"));
        }
    }

    private static String safe(String value) {
        String result = value == null ? "" : value.trim();
        return result.length() <= SavedDataLimits.MAX_STRING_LENGTH ? result
            : result.substring(0, SavedDataLimits.MAX_STRING_LENGTH);
    }

    private static String safeBindings(String value) {
        String result = value == null ? "" : value.trim();
        return result.length() <= CargoLocatorId.MAX_BINDING_TEXT_LENGTH ? result
            : result.substring(0, CargoLocatorId.MAX_BINDING_TEXT_LENGTH);
    }
}
