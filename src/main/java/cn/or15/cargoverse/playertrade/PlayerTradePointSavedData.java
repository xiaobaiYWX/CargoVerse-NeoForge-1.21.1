package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.maintenance.SavedDataLimits;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Persistent position index for player-operated trade-point cores. */
public final class PlayerTradePointSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_player_trade_points";
    private static final int DATA_VERSION = 1;
    private final Map<UUID, Entry> entries = new LinkedHashMap<>();

    public static PlayerTradePointSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(PlayerTradePointSavedData::new,
                PlayerTradePointSavedData::load), DATA_NAME);
    }

    private static PlayerTradePointSavedData load(CompoundTag tag,
                                                   HolderLookup.Provider registries) {
        PlayerTradePointSavedData data = new PlayerTradePointSavedData();
        if (tag.getInt("DataVersion") != DATA_VERSION) return data;
        ListTag rows = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(rows.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            Entry entry = Entry.read(rows.getCompound(i));
            if (entry != null) data.entries.put(entry.id(), entry);
        }
        return data;
    }

    public synchronized void register(UUID id, UUID owner, ServerLevel level,
                                      BlockPos pos) {
        if (id == null || owner == null || level == null || pos == null) return;
        Entry next = new Entry(id, owner,
            level.dimension().location().toString(), pos);
        if (!next.equals(entries.put(id, next))) setDirty();
    }

    public synchronized void remove(UUID id) {
        if (id != null && entries.remove(id) != null) setDirty();
    }

    /**
     * Checks the persistent registry without requiring the core chunk to be
     * loaded. Bound terminals use this to distinguish an unloaded core from a
     * core that has been permanently removed.
     */
    public synchronized boolean contains(UUID id) {
        return id != null && entries.containsKey(id);
    }

    public synchronized PlayerTradePointBlockEntity resolve(ServerLevel level,
                                                             UUID id) {
        Entry entry = id == null ? null : entries.get(id);
        if (entry == null || !entry.dimensionId().equals(
            level.dimension().location().toString())) return null;
        if (!level.getChunkSource().hasChunk(entry.pos().getX() >> 4,
            entry.pos().getZ() >> 4)) return null;
        if (level.getBlockEntity(entry.pos())
            instanceof PlayerTradePointBlockEntity core
            && id.equals(core.tradePointId())) return core;
        return null;
    }

    public synchronized PlayerTradePointBlockEntity nearest(ServerLevel level,
                                                             BlockPos origin,
                                                             UUID owner,
                                                             double maximumDistance) {
        double maximumSquared = maximumDistance * maximumDistance;
        return entries.values().stream()
            .filter(entry -> entry.dimensionId().equals(
                level.dimension().location().toString()))
            .filter(entry -> owner == null || owner.equals(entry.ownerId()))
            .filter(entry -> entry.pos().distSqr(origin) <= maximumSquared)
            .sorted(Comparator.comparingDouble(entry -> entry.pos().distSqr(origin)))
            .map(entry -> resolve(level, entry.id()))
            .filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }

    public synchronized List<Entry> entries() {
        return List.copyOf(entries.values());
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

    public record Entry(UUID id, UUID ownerId, String dimensionId,
                        BlockPos pos) {
        private CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Id", id);
            tag.putUUID("Owner", ownerId);
            tag.putString("Dimension", dimensionId);
            tag.putLong("Pos", pos.asLong());
            return tag;
        }

        private static Entry read(CompoundTag tag) {
            if (!tag.hasUUID("Id") || !tag.hasUUID("Owner")) return null;
            return new Entry(tag.getUUID("Id"), tag.getUUID("Owner"),
                tag.getString("Dimension"), BlockPos.of(tag.getLong("Pos")));
        }
    }
}
