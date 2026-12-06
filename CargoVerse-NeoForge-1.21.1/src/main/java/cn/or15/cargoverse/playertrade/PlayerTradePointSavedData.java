package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.maintenance.AuthoritativeSavedData;
import cn.or15.cargoverse.maintenance.SavedDataLimits;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Persistent position index for player-operated trade-point cores. */
public final class PlayerTradePointSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_player_trade_points";
    private static final int DATA_VERSION = 1;
    private static final SavedData.Factory<PlayerTradePointSavedData> FACTORY =
        new SavedData.Factory<>(PlayerTradePointSavedData::new, PlayerTradePointSavedData::load);
    private final Map<UUID, Entry> entries = new LinkedHashMap<>();
    private final Map<Cell,java.util.Set<UUID>> cells=new java.util.HashMap<>();
    private record Cell(String dimension,int x,int y,int z) {}

    public static PlayerTradePointSavedData get(ServerLevel level) {
        return AuthoritativeSavedData.get(level, FACTORY, DATA_NAME);
    }

    static PlayerTradePointSavedData load(CompoundTag tag,
                                          HolderLookup.Provider registries) {
        int version = tag.getInt("DataVersion");
        if (version != DATA_VERSION) {
            throw new IllegalArgumentException("Unsupported player trade point version: " + version);
        }
        if (!(tag.get("Entries") instanceof ListTag rows)
            || (!rows.isEmpty() && rows.getElementType() != Tag.TAG_COMPOUND)
            || rows.size() > SavedDataLimits.MAX_ENTRIES) {
            throw new IllegalArgumentException("Invalid player trade point entries");
        }
        PlayerTradePointSavedData data = new PlayerTradePointSavedData();
        for (int i = 0; i < rows.size(); i++) {
            Entry entry = Entry.read(rows.getCompound(i));
            if (entry == null || data.entries.putIfAbsent(entry.id(), entry) != null) {
                throw new IllegalArgumentException("Invalid or duplicate player trade point at row " + i);
            }
            data.index(entry);
        }
        return data;
    }

    public synchronized boolean register(UUID id, UUID owner, ServerLevel level,
                                      BlockPos pos) {
        return level != null && register(id, owner,
            level.dimension().location().toString(), pos);
    }

    synchronized boolean register(UUID id, UUID owner, String dimension,
                                   BlockPos pos) {
        if (id == null || owner == null || dimension == null || pos == null) return false;
        if (entries.size() >= SavedDataLimits.MAX_ENTRIES && !entries.containsKey(id)) return false;
        Entry next = new Entry(id, owner, dimension, pos.immutable());
        Entry previous = entries.put(id, next);
        if (next.equals(previous)) return true;
        if(previous!=null)unindex(previous);
        index(next);
        setDirty();
        return true;
    }

    public synchronized int countOwned(UUID owner) {
        return owner == null ? 0 : (int) entries.values().stream()
            .filter(entry -> owner.equals(entry.ownerId())).count();
    }

    public synchronized boolean isRegistered(UUID id, UUID owner,
                                             ServerLevel level, BlockPos pos) {
        Entry entry = id == null ? null : entries.get(id);
        return entry != null && entry.ownerId().equals(owner)
            && entry.pos().equals(pos)
            && entry.dimensionId().equals(level.dimension().location().toString());
    }

    public synchronized void remove(UUID id) {
        Entry removed = id == null ? null : entries.remove(id);
        if (removed != null) {
            unindex(removed);
            setDirty();
        }
    }

    /**
     * Checks the persistent registry without requiring the core chunk to be
     * loaded. Bound terminals use this to distinguish an unloaded core from a
     * core that has been permanently removed.
     */
    public synchronized boolean contains(UUID id) {
        return id != null && entries.containsKey(id);
    }

    public synchronized UUID ownerOf(UUID id) {
        Entry entry = id == null ? null : entries.get(id);
        return entry == null ? null : entry.ownerId();
    }

    public synchronized PlayerTradePointBlockEntity resolve(ServerLevel level,
                                                             UUID id) {
        Entry entry = id == null ? null : entries.get(id);
        if (entry == null || !entry.dimensionId().equals(
            level.dimension().location().toString())) return null;
        if (!PlayerTradeFacilityAccess.isStatic(level, entry.pos())) return null;
        if (!level.getChunkSource().hasChunk(entry.pos().getX() >> 4,
            entry.pos().getZ() >> 4)) return null;
        if (level.getBlockEntity(entry.pos())
            instanceof PlayerTradePointBlockEntity core
            && id.equals(core.tradePointId())
            && core.isAvailable()
            && core.isWorldUiStructureValid()) return core;
        return null;
    }

    private static Cell cell(Entry e) {return new Cell(e.dimensionId(),Math.floorDiv(e.pos().getX(),64),Math.floorDiv(e.pos().getY(),64),Math.floorDiv(e.pos().getZ(),64));}
    private void index(Entry e) {cells.computeIfAbsent(cell(e),k->new java.util.HashSet<>()).add(e.id());}
    private void unindex(Entry e) {var key=cell(e);var set=cells.get(key);if(set!=null){set.remove(e.id());if(set.isEmpty())cells.remove(key);}}
    public synchronized List<Entry> nearby(String dimension,BlockPos pos,int radius) {
        var result=new java.util.ArrayList<Entry>();
        for(int x=Math.floorDiv(pos.getX()-radius,64);x<=Math.floorDiv(pos.getX()+radius,64);x++)
            for(int y=Math.floorDiv(pos.getY()-radius,64);y<=Math.floorDiv(pos.getY()+radius,64);y++)
                for(int z=Math.floorDiv(pos.getZ()-radius,64);z<=Math.floorDiv(pos.getZ()+radius,64);z++)
                    for(var id:cells.getOrDefault(new Cell(dimension,x,y,z),java.util.Set.of())) {
                        var entry=entries.get(id);if(entry!=null&&entry.pos().distSqr(pos)<=(double)radius*radius)result.add(entry);
                    }
        result.sort(java.util.Comparator.comparingDouble(e->e.pos().distSqr(pos)));
        return List.copyOf(result);
    }

    public synchronized List<Entry> entries() {
        return List.copyOf(entries.values());
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag,
                                         HolderLookup.Provider registries) {
        tag.putInt("DataVersion", DATA_VERSION);
        ListTag rows = new ListTag();
        entries.values().stream().map(Entry::write).forEach(rows::add);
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
            String dimension = tag.getString("Dimension");
            if (!tag.hasUUID("Id") || !tag.hasUUID("Owner") || !tag.contains("Pos", Tag.TAG_LONG)
                || !dimension.contains(":") || ResourceLocation.tryParse(dimension) == null) return null;
            return new Entry(tag.getUUID("Id"), tag.getUUID("Owner"), dimension, BlockPos.of(tag.getLong("Pos")));
        }
    }
}
