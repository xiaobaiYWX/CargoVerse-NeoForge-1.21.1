package cn.or15.cargoverse.cargo;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import cn.or15.cargoverse.maintenance.SavedDataLimits;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.LongPredicate;

public class CargoRuntimeSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_cargo_runtime";

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final CargoRuntimeIndex index = new CargoRuntimeIndex();
    private final CargoRuntimeOrphanTracker orphanTracker = new CargoRuntimeOrphanTracker();

    static CargoRuntimeSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(CargoRuntimeSavedData::new, CargoRuntimeSavedData::load), DATA_NAME);
    }

    public static CargoRuntimeSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        return load(tag);
    }

    public static CargoRuntimeSavedData load(CompoundTag tag) {
        CargoRuntimeSavedData data = new CargoRuntimeSavedData();
        ListTag list = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            Tag element = list.get(i);
            if (!(element instanceof CompoundTag entryTag)) {
                continue;
            }
            Entry entry = CargoRuntimeEntryCodec.decode(entryTag);
            data.putInternal(entry);
        }
        data.orphanTracker.load(tag.getList("OrphanedEntries", Tag.TAG_COMPOUND), data.entries::containsKey);
        return data;
    }

    public void putEntry(Entry entry) {
        if (entry == null) {
            return;
        }
        putInternal(entry);
        setDirty();
    }

    public Entry findByShipId(UUID ownerId, long shipId) {
        Entry entry = findByShipId(shipId);
        return entry != null && Objects.equals(ownerId, entry.ownerId()) ? entry : null;
    }

    public Entry findByShipId(long shipId) {
        return index.find(shipId);
    }

    public int countActiveByCargoDefinition(UUID ownerId, String cargoDefinitionId) {
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        if (safeCargoDefinitionId.isBlank()) {
            return 0;
        }
        int count = 0;
        for (Entry entry : entriesOwnedBy(ownerId)) {
            if (safeCargoDefinitionId.equals(entry.cargoDefinitionId())
                && entry.isActive()) {
                count++;
            }
        }
        return count;
    }

    public List<Entry> entriesOwnedBy(UUID ownerId) {
        return index.ownedBy(ownerId);
    }

    public List<Entry> scheduledAffixEntries() {
        return index.scheduledAffixes();
    }

    public List<Entry> invalidEntries() {
        return index.invalid();
    }

    public List<Entry> burningEntries() {
        return index.burning();
    }

    public List<Entry> cleanupCandidates(int budget) {
        return index.pollCleanupCandidates(budget);
    }

    public long affixScheduleVersion() {
        return index.scheduleVersion();
    }

    public int cleanupOrphans(LongPredicate hasPhysicalCargo, long gameTime, long retentionTicks, int budget) {
        if (retentionTicks <= 0L || budget <= 0) return 0;
        int removed = 0;
        boolean changed = false;
        for (String entryKey : orphanTracker.poll(budget)) {
            Entry entry = entries.get(entryKey);
            if (entry == null) continue;
            boolean missingMetadata = entry.shipId() > 0L
                && (hasPhysicalCargo == null || !hasPhysicalCargo.test(entry.shipId()));
            boolean detachedInactive = entry.shipId() <= 0L && !entry.isActive();
            if (!missingMetadata && !detachedInactive) {
                changed |= orphanTracker.clearOrphanMark(entryKey);
                continue;
            }
            Long orphanedSince = orphanTracker.orphanedSince(entryKey);
            if (orphanedSince == null) {
                orphanedSince = Math.max(0L, gameTime);
                orphanTracker.markOrphaned(entryKey, orphanedSince);
                changed = true;
            }
            if (!expired(gameTime, orphanedSince, retentionTicks)) continue;
            entries.remove(entryKey);
            orphanTracker.remove(entryKey);
            index.remove(entry);
            removed++;
        }
        if (changed || removed > 0) {
            setDirty();
        }
        return removed;
    }

    public void clearByShipId(UUID ownerId, long shipId) {
        Entry entry = findByShipId(ownerId, shipId);
        if (entry == null) {
            return;
        }
        if (entries.remove(key(entry.ownerId(), entry.entryId())) != null) {
            String entryKey = key(entry.ownerId(), entry.entryId());
            orphanTracker.remove(entryKey);
            index.remove(entry);
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", SavedDataLimits.FORMAT_VERSION);
        ListTag list = new ListTag();
        for (Entry entry : entries.values()) {
            if (list.size() >= SavedDataLimits.MAX_ENTRIES) break;
            list.add(CargoRuntimeEntryCodec.encode(entry));
        }
        tag.put("Entries", list);
        tag.put("OrphanedEntries", orphanTracker.save());
        return tag;
    }

    private static String key(UUID ownerId, long entryId) {
        return ownerId + ":" + entryId;
    }

    private void putInternal(Entry entry) {
        String key = key(entry.ownerId(), entry.entryId());
        if (!entries.containsKey(key) && entries.size() >= SavedDataLimits.MAX_ENTRIES) return;
        Entry previous = entries.put(key, entry);
        orphanTracker.track(key);
        index.put(previous, entry);
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean expired(long gameTime, long sinceGameTime, long retentionTicks) {
        return gameTime >= sinceGameTime && gameTime - sinceGameTime >= retentionTicks;
    }

    public record Entry(
        UUID ownerId,
        long entryId,
        String runtimeId,
        String cargoDefinitionId,
        long shipId,
        String status,
        String invalidReason,
        long spawnGameTime,
        long statusSinceEpochMillis,
        CompoundTag affixState,
        double integrity,
        double maxIntegrity,
        CargoInstanceSnapshot snapshot,
        int spawnerX,
        int spawnerY,
        int spawnerZ
    ) {
        public boolean isActive() {
            return status == null || status.isBlank() || "active".equalsIgnoreCase(status);
        }

        public boolean isInvalid() {
            return "invalid".equalsIgnoreCase(status);
        }

        public Entry withStatus(String status, String invalidReason) {
            return new Entry(ownerId, entryId, runtimeId, cargoDefinitionId, shipId, safe(status), safe(invalidReason), spawnGameTime, statusSinceEpochMillis, affixState == null ? new CompoundTag() : affixState.copy(), integrity, maxIntegrity, snapshot, spawnerX, spawnerY, spawnerZ);
        }

        public Entry withStatusSinceEpochMillis(long epochMillis) {
            return new Entry(ownerId, entryId, runtimeId, cargoDefinitionId, shipId, status, invalidReason, spawnGameTime, Math.max(0L, epochMillis), affixState == null ? new CompoundTag() : affixState.copy(), integrity, maxIntegrity, snapshot, spawnerX, spawnerY, spawnerZ);
        }

        public Entry withAffixState(CompoundTag affixState) {
            return new Entry(ownerId, entryId, runtimeId, cargoDefinitionId, shipId, status, invalidReason, spawnGameTime, statusSinceEpochMillis, affixState == null ? new CompoundTag() : affixState.copy(), integrity, maxIntegrity, snapshot, spawnerX, spawnerY, spawnerZ);
        }

        public Entry withIntegrity(double integrity, double maxIntegrity) {
            double safeMax = Math.max(0.0D, maxIntegrity);
            double safeIntegrity = Math.max(0.0D, Math.min(safeMax, integrity));
            return new Entry(ownerId, entryId, runtimeId, cargoDefinitionId, shipId, status, invalidReason, spawnGameTime, statusSinceEpochMillis, affixState == null ? new CompoundTag() : affixState.copy(), safeIntegrity, safeMax, snapshot, spawnerX, spawnerY, spawnerZ);
        }

        public Entry withSnapshot(CargoInstanceSnapshot snapshot) {
            CargoInstanceSnapshot safeSnapshot = snapshot == null ? CargoInstanceSnapshot.EMPTY : snapshot;
            double resolvedMaxIntegrity = safeSnapshot.maxIntegrity();
            double resolvedIntegrity = resolvedMaxIntegrity <= 0.0D
                ? 0.0D
                : maxIntegrity <= 0.0D ? resolvedMaxIntegrity : Math.min(resolvedMaxIntegrity, integrity);
            return new Entry(ownerId, entryId, runtimeId, cargoDefinitionId, shipId,
                status, invalidReason, spawnGameTime, statusSinceEpochMillis,
                affixState == null ? new CompoundTag() : affixState.copy(), resolvedIntegrity, resolvedMaxIntegrity,
                safeSnapshot, spawnerX, spawnerY, spawnerZ);
        }

        public double integrityRatio() {
            return maxIntegrity <= 0.0D ? -1.0D : Math.max(0.0D, Math.min(1.0D, integrity / maxIntegrity));
        }

    }
}


