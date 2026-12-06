package cn.or15.cargoverse.locator;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Persistent index used to auto-bind locators placed inside generated trade-point structures. */
public final class CargoLocatorSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_cargo_locators";
    private static final int DATA_VERSION = 1;
    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public static CargoLocatorSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(CargoLocatorSavedData::new,
                CargoLocatorSavedData::load), DATA_NAME);
    }

    private static CargoLocatorSavedData load(CompoundTag tag,
                                               HolderLookup.Provider registries) {
        CargoLocatorSavedData data = new CargoLocatorSavedData();
        if (tag.getInt("DataVersion") != DATA_VERSION) return data;
        ListTag rows = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int index = 0; index < Math.min(rows.size(),
            SavedDataLimits.MAX_ENTRIES); index++) {
            Entry entry = Entry.read(rows.getCompound(index));
            if (CargoLocatorId.parse(entry.id()).isPresent()) {
                data.entries.put(entry.id(), entry);
            }
        }
        return data;
    }

    public synchronized void register(Entry entry) {
        if (entry == null || CargoLocatorId.parse(entry.id()).isEmpty()) return;
        Entry current = this.entries.get(entry.id());
        if (entry.equals(current)) return;
        if (current == null && this.entries.size() >= SavedDataLimits.MAX_ENTRIES) {
            return;
        }
        this.entries.put(entry.id(), entry);
        setDirty();
    }

    public synchronized void remove(String id) {
        if (this.entries.remove(safe(id)) != null) setDirty();
    }

    public synchronized List<String> idsFor(CargoLocatorType type,
                                             String dimensionId,
                                             String tradePointId) {
        String safeDimension = safe(dimensionId);
        String safeTradePoint = safe(tradePointId);
        if (safeTradePoint.isBlank()) return List.of();
        return this.entries.values().stream()
            .filter(entry -> entry.type() == type)
            .filter(entry -> safeDimension.equals(entry.dimensionId()))
            .filter(entry -> safeTradePoint.equals(entry.tradePointId()))
            .map(Entry::id).sorted().toList();
    }

    public synchronized List<Entry> entriesFor(CargoLocatorType type,
                                                String dimensionId,
                                                String tradePointId) {
        String safeDimension = safe(dimensionId);
        String safeTradePoint = safe(tradePointId);
        if (safeTradePoint.isBlank()) return List.of();
        return this.entries.values().stream()
            .filter(entry -> entry.type() == type)
            .filter(entry -> safeDimension.equals(entry.dimensionId()))
            .filter(entry -> safeTradePoint.equals(entry.tradePointId()))
            .sorted(Comparator.comparing(Entry::id)).toList();
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag,
                                         HolderLookup.Provider registries) {
        tag.putInt("DataVersion", DATA_VERSION);
        ListTag rows = new ListTag();
        this.entries.values().stream().sorted(Comparator.comparing(Entry::id))
            .limit(SavedDataLimits.MAX_ENTRIES).map(Entry::write)
            .forEach(rows::add);
        tag.put("Entries", rows);
        return tag;
    }

    private static String safe(String value) {
        String normalized = value == null ? "" : value.trim();
        return normalized.length() <= SavedDataLimits.MAX_STRING_LENGTH
            ? normalized : normalized.substring(0,
                SavedDataLimits.MAX_STRING_LENGTH);
    }

    public record Entry(String id, CargoLocatorType type, String dimensionId,
                        BlockPos pos, String tradePointId) {
        public Entry {
            id = safe(id);
            type = type == null ? CargoLocatorType.LOADING : type;
            dimensionId = safe(dimensionId);
            pos = pos == null ? BlockPos.ZERO : pos.immutable();
            tradePointId = safe(tradePointId);
        }

        private CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.putString("Id", this.id);
            tag.putString("Type", this.type.idPrefix());
            tag.putString("Dimension", this.dimensionId);
            tag.putLong("Pos", this.pos.asLong());
            tag.putString("TradePointId", this.tradePointId);
            return tag;
        }

        private static Entry read(CompoundTag tag) {
            return new Entry(tag.getString("Id"),
                CargoLocatorType.fromSerialized(tag.getString("Type")),
                tag.getString("Dimension"), BlockPos.of(tag.getLong("Pos")),
                tag.getString("TradePointId"));
        }
    }
}
