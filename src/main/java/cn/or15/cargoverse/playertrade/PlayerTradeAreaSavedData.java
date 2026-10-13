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

/** Persistent registry for formed four-marker operation areas. */
public final class PlayerTradeAreaSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_player_trade_areas";
    private static final int DATA_VERSION = 1;
    private final Map<UUID, Entry> entries = new LinkedHashMap<>();

    public static PlayerTradeAreaSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(PlayerTradeAreaSavedData::new,
                PlayerTradeAreaSavedData::load), DATA_NAME);
    }

    private static PlayerTradeAreaSavedData load(CompoundTag tag,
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
        ServerLevel level, BlockPos[] corners) {
        if (areaId == null || type == null || level == null
            || corners == null || corners.length != 4) return;
        Entry next = new Entry(areaId, null, type,
            level.dimension().location().toString(), copy(corners));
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
                        String dimensionId, BlockPos[] corners) {
        public AABB bounds() {
            int minX = Arrays.stream(corners).mapToInt(BlockPos::getX).min()
                .orElse(0);
            int maxX = Arrays.stream(corners).mapToInt(BlockPos::getX).max()
                .orElse(0);
            int minY = Arrays.stream(corners).mapToInt(BlockPos::getY).min()
                .orElse(0);
            int minZ = Arrays.stream(corners).mapToInt(BlockPos::getZ).min()
                .orElse(0);
            int maxZ = Arrays.stream(corners).mapToInt(BlockPos::getZ).max()
                .orElse(0);
            int side = Math.max(0, maxX - minX);
            int height = (side + 1) / 2;
            return new AABB(minX + 0.5D, minY, minZ + 0.5D,
                maxX + 0.5D, minY + height, maxZ + 0.5D);
        }

        private CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("AreaId", areaId);
            if (coreId != null) tag.putUUID("CoreId", coreId);
            tag.putString("Type", type.name());
            tag.putString("Dimension", dimensionId);
            tag.putLongArray("Corners", Arrays.stream(corners)
                .mapToLong(BlockPos::asLong).toArray());
            return tag;
        }

        private static Entry read(CompoundTag tag) {
            if (!tag.hasUUID("AreaId")) return null;
            PlayerTradeAreaType type;
            try {
                type = PlayerTradeAreaType.valueOf(tag.getString("Type"));
            } catch (IllegalArgumentException exception) {
                return null;
            }
            long[] encoded = tag.getLongArray("Corners");
            if (encoded.length != 4) return null;
            BlockPos[] corners = Arrays.stream(encoded).mapToObj(BlockPos::of)
                .toArray(BlockPos[]::new);
            return new Entry(tag.getUUID("AreaId"), tag.hasUUID("CoreId")
                ? tag.getUUID("CoreId") : null,
                type, tag.getString("Dimension"), corners);
        }

        private Entry withCore(UUID nextCoreId) {
            return new Entry(areaId, nextCoreId, type, dimensionId,
                copy(corners));
        }
    }
}
