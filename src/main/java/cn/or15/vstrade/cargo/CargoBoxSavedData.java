package cn.or15.vstrade.cargo;

import cn.or15.vstrade.trade.CargoType;
import cn.or15.vstrade.maintenance.SavedDataLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import net.minecraft.world.level.ChunkPos;

public class CargoBoxSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_cargo_boxes";

    private final Map<Long, CargoBoxEntry> entries = new HashMap<>();
    private final Map<Long, Set<Long>> cargoIdsByChunk = new HashMap<>();
    private final Map<Long, Long> orphanedSinceGameTime = new HashMap<>();
    private final Set<Long> pendingRemovals = new HashSet<>();
    private long nextCargoBoxId = 1L;

    public static CargoBoxSavedData get(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        MinecraftServer server = serverLevel.getServer();
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(CargoBoxSavedData::new, CargoBoxSavedData::load), DATA_NAME);
    }

    public static CargoBoxSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        return load(tag);
    }

    public static CargoBoxSavedData load(CompoundTag tag) {
        CargoBoxSavedData data = new CargoBoxSavedData();
        data.nextCargoBoxId = Math.max(1L, tag.getLong("NextCargoBoxId"));
        ListTag list = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            Tag entry = list.get(i);
            if (!(entry instanceof CompoundTag compound)) {
                continue;
            }
            long cargoBoxId = compound.contains("CargoBoxId", Tag.TAG_LONG) ? compound.getLong("CargoBoxId") : compound.getLong("ShipId");
            data.entries.put(cargoBoxId, CargoBoxEntry.fromTag(compound));
            data.index(cargoBoxId, data.entries.get(cargoBoxId));
            data.nextCargoBoxId = Math.max(data.nextCargoBoxId, cargoBoxId + 1L);
        }
        ListTag orphanList = tag.getList("OrphanedEntries", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(orphanList.size(), SavedDataLimits.MAX_ORPHANS); i++) {
            Tag element = orphanList.get(i);
            if (element instanceof CompoundTag row) {
                long cargoBoxId = row.getLong("CargoBoxId");
                if (cargoBoxId > 0L && data.entries.containsKey(cargoBoxId)) {
                    data.orphanedSinceGameTime.put(cargoBoxId, Math.max(0L, row.getLong("SinceGameTime")));
                }
            }
        }
        long[] pendingRemovalIds = tag.getLongArray("PendingRemovals");
        for (int i = 0; i < Math.min(pendingRemovalIds.length, SavedDataLimits.MAX_ENTRIES); i++) {
            long cargoBoxId = pendingRemovalIds[i];
            if (cargoBoxId > 0L && data.entries.containsKey(cargoBoxId)) {
                data.pendingRemovals.add(cargoBoxId);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", SavedDataLimits.FORMAT_VERSION);
        tag.putLong("NextCargoBoxId", this.nextCargoBoxId);
        ListTag list = new ListTag();
        for (Map.Entry<Long, CargoBoxEntry> entry : this.entries.entrySet()) {
            if (list.size() >= SavedDataLimits.MAX_ENTRIES) break;
            list.add(entry.getValue().toTag(entry.getKey()));
        }
        tag.put("Entries", list);
        ListTag orphanList = new ListTag();
        for (Map.Entry<Long, Long> entry : orphanedSinceGameTime.entrySet()) {
            if (orphanList.size() >= SavedDataLimits.MAX_ORPHANS) break;
            CompoundTag row = new CompoundTag();
            row.putLong("CargoBoxId", entry.getKey());
            row.putLong("SinceGameTime", Math.max(0L, entry.getValue()));
            orphanList.add(row);
        }
        tag.put("OrphanedEntries", orphanList);
        tag.putLongArray("PendingRemovals", this.pendingRemovals.stream()
            .limit(SavedDataLimits.MAX_ENTRIES)
            .mapToLong(Long::longValue)
            .toArray());
        return tag;
    }

    public long allocateId() {
        long id = this.nextCargoBoxId++;
        setDirty();
        return id;
    }

    public CargoBoxEntry get(long cargoBoxId) {
        return this.entries.get(cargoBoxId);
    }

    public void put(long cargoBoxId, CargoBoxEntry entry) {
        CargoBoxEntry previous = this.entries.get(cargoBoxId);
        if (previous == null && entry != null && this.entries.size() >= SavedDataLimits.MAX_ENTRIES) return;
        if (previous != null) {
            unindex(cargoBoxId, previous);
        }
        if (entry == null) {
            this.entries.remove(cargoBoxId);
            this.orphanedSinceGameTime.remove(cargoBoxId);
            this.pendingRemovals.remove(cargoBoxId);
        } else {
            this.entries.put(cargoBoxId, entry);
            index(cargoBoxId, entry);
        }
        setDirty();
    }

    public void clear(long cargoBoxId) {
        CargoBoxEntry removed = this.entries.remove(cargoBoxId);
        if (removed != null) {
            this.orphanedSinceGameTime.remove(cargoBoxId);
            this.pendingRemovals.remove(cargoBoxId);
            unindex(cargoBoxId, removed);
            setDirty();
        }
    }

    public List<Map.Entry<Long, CargoBoxEntry>> entriesSnapshot() {
        return new ArrayList<>(this.entries.entrySet());
    }

    public Set<Long> cargoBoxIdsSnapshot() {
        return new HashSet<>(this.entries.keySet());
    }

    public void queueRemoval(long cargoBoxId) {
        if (cargoBoxId > 0L && this.entries.containsKey(cargoBoxId) && this.pendingRemovals.add(cargoBoxId)) {
            setDirty();
        }
    }

    public Set<Long> pendingRemovalsSnapshot() {
        return new HashSet<>(this.pendingRemovals);
    }

    public int cleanupOrphans(Set<Long> runtimeShipIds, long gameTime, long retentionTicks) {
        if (retentionTicks <= 0L) {
            return 0;
        }
        Set<Long> validIds = runtimeShipIds == null ? Set.of() : runtimeShipIds;
        int removed = 0;
        boolean changed = false;
        var iterator = this.entries.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Long, CargoBoxEntry> candidate = iterator.next();
            if (this.pendingRemovals.contains(candidate.getKey())) {
                changed |= orphanedSinceGameTime.remove(candidate.getKey()) != null;
                continue;
            }
            if (validIds.contains(candidate.getKey())) {
                changed |= orphanedSinceGameTime.remove(candidate.getKey()) != null;
                continue;
            }
            Long orphanedSince = orphanedSinceGameTime.get(candidate.getKey());
            if (orphanedSince == null) {
                orphanedSince = Math.max(0L, gameTime);
                orphanedSinceGameTime.put(candidate.getKey(), orphanedSince);
                changed = true;
            }
            if (!expired(gameTime, orphanedSince, retentionTicks)) {
                continue;
            }
            unindex(candidate.getKey(), candidate.getValue());
            iterator.remove();
            orphanedSinceGameTime.remove(candidate.getKey());
            removed++;
        }
        if (changed || removed > 0) {
            setDirty();
        }
        return removed;
    }

    public List<Map.Entry<Long, CargoBoxEntry>> entriesInBox(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        List<Map.Entry<Long, CargoBoxEntry>> out = new ArrayList<>();
        for (Map.Entry<Long, CargoBoxEntry> entry : this.entries.entrySet()) {
            BlockPos center = entry.getValue().center();
            if (center.getX() + 0.5D < minX || center.getX() + 0.5D > maxX) {
                continue;
            }
            if (center.getY() + 0.5D < minY || center.getY() + 0.5D > maxY) {
                continue;
            }
            if (center.getZ() + 0.5D < minZ || center.getZ() + 0.5D > maxZ) {
                continue;
            }
            out.add(entry);
        }
        return out;
    }

    public Map.Entry<Long, CargoBoxEntry> entryContaining(BlockPos pos) {
        if (pos == null) {
            return null;
        }
        Set<Long> candidates = this.cargoIdsByChunk.get(ChunkPos.asLong(pos));
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        for (long cargoBoxId : candidates) {
            CargoBoxEntry cargo = this.entries.get(cargoBoxId);
            if (cargo == null) {
                continue;
            }
            BlockPos origin = cargo.origin() == null ? BlockPos.ZERO : cargo.origin();
            if (pos.getX() < origin.getX() || pos.getY() < origin.getY() || pos.getZ() < origin.getZ()) {
                continue;
            }
            if (pos.getX() >= origin.getX() + Math.max(0, cargo.sizeX())) {
                continue;
            }
            if (pos.getY() >= origin.getY() + Math.max(0, cargo.sizeY())) {
                continue;
            }
            if (pos.getZ() >= origin.getZ() + Math.max(0, cargo.sizeZ())) {
                continue;
            }
            return Map.entry(cargoBoxId, cargo);
        }
        return null;
    }

    private void index(long cargoBoxId, CargoBoxEntry entry) {
        forEachOccupiedChunk(entry, chunkKey -> this.cargoIdsByChunk.computeIfAbsent(chunkKey, ignored -> new HashSet<>()).add(cargoBoxId));
    }

    private void unindex(long cargoBoxId, CargoBoxEntry entry) {
        forEachOccupiedChunk(entry, chunkKey -> {
            Set<Long> ids = this.cargoIdsByChunk.get(chunkKey);
            if (ids != null) {
                ids.remove(cargoBoxId);
                if (ids.isEmpty()) {
                    this.cargoIdsByChunk.remove(chunkKey);
                }
            }
        });
    }

    private static void forEachOccupiedChunk(CargoBoxEntry entry, java.util.function.LongConsumer consumer) {
        BlockPos origin = entry == null || entry.origin() == null ? BlockPos.ZERO : entry.origin();
        int maxX = origin.getX() + Math.max(1, entry == null ? 1 : entry.sizeX()) - 1;
        int maxZ = origin.getZ() + Math.max(1, entry == null ? 1 : entry.sizeZ()) - 1;
        for (int chunkX = origin.getX() >> 4; chunkX <= maxX >> 4; chunkX++) {
            for (int chunkZ = origin.getZ() >> 4; chunkZ <= maxZ >> 4; chunkZ++) {
                consumer.accept(ChunkPos.asLong(chunkX, chunkZ));
            }
        }
    }

    private static boolean expired(long gameTime, long sinceGameTime, long retentionTicks) {
        return gameTime >= sinceGameTime && gameTime - sinceGameTime >= retentionTicks;
    }

    public void updateRuntimeState(long cargoBoxId, String affixIdsRaw, String status, String invalidReason) {
        CargoBoxEntry current = this.entries.get(cargoBoxId);
        if (current == null) {
            return;
        }
        this.entries.put(
            cargoBoxId,
            current.withRuntimeState(
                affixIdsRaw == null ? "" : affixIdsRaw,
                status == null ? "" : status,
                invalidReason == null ? "" : invalidReason
            )
        );
        setDirty();
    }

    public void updatePurchasePrice(long cargoBoxId, String currencyId, int price) {
        CargoBoxEntry current = this.entries.get(cargoBoxId);
        if (current == null) {
            return;
        }
        this.entries.put(cargoBoxId, current.withPurchasePrice(currencyId, price));
        setDirty();
    }

    public String resolveDisplayName(long cargoBoxId, String fallback) {
        CargoBoxEntry entry = get(cargoBoxId);
        if (entry == null || entry.customName().isBlank()) {
            return fallback;
        }
        return entry.customName();
    }

    public record CargoBoxEntry(
        String runtimeId,
        String ownerId,
        String presetId,
        String customName,
        String cargoType,
        String cargoLevel,
        String affixIdsRaw,
        String status,
        String invalidReason,
        String physicsProvider,
        String physicsId,
        int physicsRuntimeId,
        String templateId,
        BlockPos origin,
        int sizeX,
        int sizeY,
        int sizeZ,
        int blockCount,
        long createdGameTime,
        String purchaseCurrencyId,
        int purchasePrice
    ) {
        public static CargoBoxEntry fromTag(CompoundTag tag) {
            return new CargoBoxEntry(
                SavedDataLimits.string(tag, "RuntimeId"), SavedDataLimits.string(tag, "OwnerId"), SavedDataLimits.string(tag, "PresetId"),
                SavedDataLimits.string(tag, "CustomName"), CargoType.normalize(SavedDataLimits.string(tag, "CargoType")),
                CargoLevel.normalize(SavedDataLimits.string(tag, "CargoLevel")), SavedDataLimits.string(tag, "AffixIdsRaw"),
                SavedDataLimits.string(tag, "Status"), SavedDataLimits.string(tag, "InvalidReason"), SavedDataLimits.string(tag, "PhysicsProvider"), SavedDataLimits.string(tag, "PhysicsId"),
                tag.getInt("PhysicsRuntimeId"),
                SavedDataLimits.string(tag, "TemplateId"),
                new BlockPos(tag.getInt("OriginX"), tag.getInt("OriginY"), tag.getInt("OriginZ")),
                tag.getInt("SizeX"),
                tag.getInt("SizeY"),
                tag.getInt("SizeZ"),
                tag.getInt("BlockCount"),
                tag.getLong("CreatedGameTime"),
                SavedDataLimits.string(tag, "PurchaseCurrencyId"),
                tag.getInt("PurchasePrice")
            );
        }

        public CompoundTag toTag(long cargoBoxId) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("CargoBoxId", cargoBoxId);
            tag.putLong("ShipId", cargoBoxId);
            tag.putString("RuntimeId", safe(this.runtimeId));
            tag.putString("OwnerId", safe(this.ownerId));
            tag.putString("PresetId", safe(this.presetId));
            tag.putString("CustomName", safe(this.customName));
            tag.putString("CargoType", CargoType.normalize(this.cargoType));
            tag.putString("CargoLevel", CargoLevel.normalize(this.cargoLevel));
            tag.putString("AffixIdsRaw", safe(this.affixIdsRaw));
            tag.putString("Status", safe(this.status));
            tag.putString("InvalidReason", safe(this.invalidReason));
            tag.putString("PhysicsProvider", safe(this.physicsProvider));
            tag.putString("PhysicsId", safe(this.physicsId));
            tag.putInt("PhysicsRuntimeId", this.physicsRuntimeId);
            tag.putString("TemplateId", safe(this.templateId));
            tag.putInt("OriginX", this.origin == null ? 0 : this.origin.getX());
            tag.putInt("OriginY", this.origin == null ? 0 : this.origin.getY());
            tag.putInt("OriginZ", this.origin == null ? 0 : this.origin.getZ());
            tag.putInt("SizeX", this.sizeX);
            tag.putInt("SizeY", this.sizeY);
            tag.putInt("SizeZ", this.sizeZ);
            tag.putInt("BlockCount", this.blockCount);
            tag.putLong("CreatedGameTime", this.createdGameTime);
            tag.putString("PurchaseCurrencyId", safe(this.purchaseCurrencyId));
            tag.putInt("PurchasePrice", Math.max(0, this.purchasePrice));
            return tag;
        }

        public BlockPos center() {
            BlockPos safeOrigin = this.origin == null ? BlockPos.ZERO : this.origin;
            return safeOrigin.offset(Math.max(0, this.sizeX - 1) / 2, Math.max(0, this.sizeY - 1) / 2, Math.max(0, this.sizeZ - 1) / 2);
        }

        public CargoBoxEntry withRuntimeState(String affixIdsRaw, String status, String invalidReason) {
            return new CargoBoxEntry(runtimeId, ownerId, presetId, customName, cargoType, cargoLevel, affixIdsRaw, status, invalidReason, physicsProvider, physicsId, physicsRuntimeId, templateId, origin, sizeX, sizeY, sizeZ, blockCount, createdGameTime, purchaseCurrencyId, purchasePrice);
        }

        public CargoBoxEntry withPhysicsState(String physicsProvider, String physicsId, int physicsRuntimeId) {
            return new CargoBoxEntry(runtimeId, ownerId, presetId, customName, cargoType, cargoLevel, affixIdsRaw, status, invalidReason, physicsProvider, physicsId, physicsRuntimeId, templateId, origin, sizeX, sizeY, sizeZ, blockCount, createdGameTime, purchaseCurrencyId, purchasePrice);
        }

        public CargoBoxEntry withPurchasePrice(String currencyId, int price) {
            return new CargoBoxEntry(runtimeId, ownerId, presetId, customName, cargoType, cargoLevel, affixIdsRaw, status, invalidReason, physicsProvider, physicsId, physicsRuntimeId, templateId, origin, sizeX, sizeY, sizeZ, blockCount, createdGameTime, safe(currencyId), Math.max(0, price));
        }

        private static String safe(String value) {
            return value == null ? "" : value;
        }
    }
}

