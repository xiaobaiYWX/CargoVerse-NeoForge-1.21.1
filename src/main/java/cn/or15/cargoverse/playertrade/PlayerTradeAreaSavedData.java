package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;

/** Persistent overlap and unloaded-membership index for terminal-owned operation areas. */
public final class PlayerTradeAreaSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_player_trade_areas";
    private static final int DATA_VERSION = 2;
    private final Map<UUID, Entry> entries = new LinkedHashMap<>();

    public static PlayerTradeAreaSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(PlayerTradeAreaSavedData::new,
                PlayerTradeAreaSavedData::load), DATA_NAME);
    }

    static PlayerTradeAreaSavedData load(CompoundTag tag,
        HolderLookup.Provider registries) {
        PlayerTradeAreaSavedData data = new PlayerTradeAreaSavedData();
        if (tag.getInt("DataVersion") != DATA_VERSION) return data;
        ListTag rows = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(rows.size(), SavedDataLimits.MAX_ENTRIES);
             i++) {
            Entry entry = Entry.read(rows.getCompound(i));
            if (entry != null) data.entries.put(entry.areaId(), entry);
        }
        return data;
    }

    public synchronized void register(UUID areaId, PlayerTradeAreaType type,
        ServerLevel level, BlockPos terminal, BlockPos[] corners) {
        if (areaId == null || type == null || (type == PlayerTradeAreaType.LOADING || type == PlayerTradeAreaType.UNLOADING) || level == null
            || terminal == null || !PlayerTradeAreaGeometry.isSquare(corners)) return;
        Entry next = new Entry(areaId, null, type,
            level.dimension().location().toString(), terminal.immutable(), copy(corners));
        if (!next.equals(entries.put(areaId, next))) setDirty();
    }

    public synchronized Entry entry(UUID areaId) {
        return areaId == null ? null : entries.get(areaId);
    }

    public synchronized boolean bind(UUID areaId, UUID coreId) {
        Entry current = entry(areaId);
        if (current == null || coreId == null || current.coreId() != null) {
            return false;
        }
        entries.put(areaId, current.withCore(coreId));
        setDirty();
        return true;
    }

    public synchronized void unbind(UUID areaId, UUID expectedCoreId) {
        Entry current = entry(areaId);
        if (current == null || current.coreId() == null
            || expectedCoreId != null
                && !expectedCoreId.equals(current.coreId())) return;
        entries.put(areaId, current.withCore(null));
        setDirty();
    }

    public synchronized boolean contains(UUID areaId) {
        return areaId != null && entries.containsKey(areaId);
    }

    public synchronized void remove(UUID areaId) {
        if (areaId != null && entries.remove(areaId) != null) setDirty();
    }

    public synchronized void unbindByCore(UUID coreId) {
        if (coreId == null) return;
        boolean changed = false;
        for (Map.Entry<UUID, Entry> row : entries.entrySet()) {
            if (!coreId.equals(row.getValue().coreId())) continue;
            row.setValue(row.getValue().withCore(null));
            changed = true;
        }
        if (changed) setDirty();
    }

    public synchronized boolean overlaps(ServerLevel level, AABB candidate) {
        String dimension = level.dimension().location().toString();
        // A forced controller deletion must not reserve a ghost volume forever.
        // Only inspect overlapping entries whose controller chunk is already loaded.
        for (var entry : java.util.List.copyOf(entries.values())) if (dimension.equals(entry.dimensionId())
            && candidate.intersects(entry.bounds()) && PlayerTradeLogisticsEndpoints.loaded(level, entry.terminal())) {
            if (!(level.getBlockEntity(entry.terminal()) instanceof PlayerTradeAreaController terminal)
                || !entry.areaId().equals(terminal.areaId())) PlayerTradeAreaFormationService.dissolve(level, entry.areaId());
        }
        return entries.values().stream()
            .filter(entry -> dimension.equals(entry.dimensionId()))
            .map(Entry::bounds).anyMatch(candidate::intersects);
    }

    @Override public synchronized CompoundTag save(CompoundTag tag,
        HolderLookup.Provider registries) {
        tag.putInt("DataVersion", DATA_VERSION);
        ListTag rows = new ListTag();
        entries.values().stream().limit(SavedDataLimits.MAX_ENTRIES)
            .map(Entry::write).forEach(rows::add);
        tag.put("Entries", rows);
        return tag;
    }

    private static BlockPos[] copy(BlockPos[] corners) {
        return Arrays.stream(corners).map(BlockPos::immutable)
            .toArray(BlockPos[]::new);
    }

    public record Entry(UUID areaId, UUID coreId, PlayerTradeAreaType type,
                        String dimensionId, BlockPos terminal, BlockPos[] corners) {
        public Entry { terminal = terminal.immutable(); corners = copy(corners); }
        @Override public BlockPos[] corners() { return copy(corners); }
        public AABB bounds() {
            return PlayerTradeAreaGeometry.bounds(corners);
        }

        private CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("AreaId", areaId);
            if (coreId != null) tag.putUUID("CoreId", coreId);
            tag.putString("Type", type.name());
            tag.putString("Dimension", dimensionId);
            tag.putLong("Terminal", terminal.asLong());
            tag.putLongArray("Corners", Arrays.stream(corners)
                .mapToLong(BlockPos::asLong).toArray());
            return tag;
        }

        private static Entry read(CompoundTag tag) {
            if (!tag.hasUUID("AreaId") || !tag.contains("Terminal")) return null;
            PlayerTradeAreaType type;
            try {
                type = PlayerTradeAreaType.valueOf(tag.getString("Type"));
            } catch (IllegalArgumentException exception) {
                return null;
            }
            if ((type == PlayerTradeAreaType.LOADING || type == PlayerTradeAreaType.UNLOADING)) return null;
            long[] encoded = tag.getLongArray("Corners");
            if (encoded.length != 4) return null;
            BlockPos[] corners = Arrays.stream(encoded).mapToObj(BlockPos::of)
                .toArray(BlockPos[]::new);
            if (!PlayerTradeAreaGeometry.isSquare(corners)) return null;
            return new Entry(tag.getUUID("AreaId"), tag.hasUUID("CoreId")
                ? tag.getUUID("CoreId") : null,
                type, tag.getString("Dimension"), BlockPos.of(tag.getLong("Terminal")), corners);
        }

        private Entry withCore(UUID nextCoreId) {
            return new Entry(areaId, nextCoreId, type, dimensionId, terminal, corners);
        }
    }
}
