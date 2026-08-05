package cn.or15.vstrade.cargo;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import cn.or15.vstrade.maintenance.SavedDataLimits;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class CargoRuntimeSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_cargo_runtime";

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final Map<Long, Entry> entriesByShipId = new LinkedHashMap<>();
    private final Map<Long, Entry> scheduledAffixEntries = new LinkedHashMap<>();
    private final Map<Long, Entry> invalidEntries = new LinkedHashMap<>();
    private final Map<Long, Entry> burningEntries = new LinkedHashMap<>();
    private final Map<String, Long> orphanedSinceGameTime = new LinkedHashMap<>();
    private long affixScheduleVersion;
    private int snapshotSchemaVersion;

    public static CargoRuntimeSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(CargoRuntimeSavedData::new, CargoRuntimeSavedData::load), DATA_NAME);
    }

    public static CargoRuntimeSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        return load(tag);
    }

    public static CargoRuntimeSavedData load(CompoundTag tag) {
        CargoRuntimeSavedData data = new CargoRuntimeSavedData();
        data.snapshotSchemaVersion = Math.max(0, tag.getInt("SnapshotSchemaVersion"));
        ListTag list = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            Tag element = list.get(i);
            if (!(element instanceof CompoundTag entryTag)) {
                continue;
            }
            Entry entry = Entry.fromTag(entryTag);
            data.putInternal(entry);
        }
        ListTag orphanList = tag.getList("OrphanedEntries", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(orphanList.size(), SavedDataLimits.MAX_ORPHANS); i++) {
            Tag element = orphanList.get(i);
            if (element instanceof CompoundTag row) {
                String entryKey = safe(row.getString("EntryKey"));
                if (!entryKey.isBlank() && data.entries.containsKey(entryKey)) {
                    data.orphanedSinceGameTime.put(entryKey, Math.max(0L, row.getLong("SinceGameTime")));
                }
            }
        }
        return data;
    }

    public void put(UUID ownerId,
                    long entryId,
                    String runtimeId,
                    String cargoDefinitionId,
                    String cargoLevel,
                    String cargoPresetId,
                    String affixIdsRaw,
                    long shipId,
                    String spawnedCargoName,
                    String status,
                    String invalidReason,
                    long spawnGameTime,
                    CompoundTag affixState,
                    double integrity,
                    double maxIntegrity,
                    CargoInstanceSnapshot snapshot,
                    int spawnerX,
                    int spawnerY,
                    int spawnerZ) {
        Entry entry = new Entry(
            ownerId,
            entryId,
            safe(runtimeId),
            safe(cargoDefinitionId),
            cn.or15.vstrade.cargo.CargoLevel.normalize(cargoLevel),
            safe(cargoPresetId),
            safe(affixIdsRaw),
            shipId,
            safe(spawnedCargoName),
            safe(status),
            safe(invalidReason),
            spawnGameTime,
            System.currentTimeMillis(),
            affixState == null ? new CompoundTag() : affixState.copy(),
            Math.max(0.0D, integrity),
            Math.max(0.0D, maxIntegrity),
            snapshot == null ? CargoInstanceSnapshot.EMPTY : snapshot,
            spawnerX,
            spawnerY,
            spawnerZ
        );
        putInternal(entry);
        setDirty();
    }

    public void putEntry(Entry entry) {
        if (entry == null) {
            return;
        }
        putInternal(entry);
        setDirty();
    }

    public Entry get(UUID ownerId, long entryId) {
        return entries.get(key(ownerId, entryId));
    }

    public Entry findByEntry(UUID ownerId, long entryId) {
        return get(ownerId, entryId);
    }

    public Entry findByShipId(UUID ownerId, long shipId) {
        Entry entry = findByShipId(shipId);
        return entry != null && Objects.equals(ownerId, entry.ownerId()) ? entry : null;
    }

    public Entry findByShipId(long shipId) {
        return shipId <= 0L ? null : entriesByShipId.get(shipId);
    }

    public int countActiveByCargoDefinition(UUID ownerId, String cargoDefinitionId) {
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        if (safeCargoDefinitionId.isBlank()) {
            return 0;
        }
        int count = 0;
        for (Entry entry : entries.values()) {
            if (Objects.equals(ownerId, entry.ownerId())
                && safeCargoDefinitionId.equals(entry.cargoDefinitionId())
                && entry.isActive()
                && entry.shipId() > 0L) {
                count++;
            }
        }
        return count;
    }

    public List<Entry> allEntries() {
        return new ArrayList<>(entries.values());
    }

    public List<Entry> scheduledAffixEntries() {
        return new ArrayList<>(scheduledAffixEntries.values());
    }

    public List<Entry> invalidEntries() {
        return new ArrayList<>(invalidEntries.values());
    }

    public List<Entry> burningEntries() {
        return new ArrayList<>(burningEntries.values());
    }

    public long affixScheduleVersion() {
        return affixScheduleVersion;
    }

    public int snapshotSchemaVersion() { return snapshotSchemaVersion; }

    public void markSnapshotSchemaVersion(int version) {
        int safe = Math.max(0, version);
        if (safe > this.snapshotSchemaVersion) {
            this.snapshotSchemaVersion = safe;
            setDirty();
        }
    }

    public Set<Long> shipIdsSnapshot() {
        return new HashSet<>(entriesByShipId.keySet());
    }

    public int cleanupOrphans(Set<Long> validCargoBoxIds, long gameTime, long retentionTicks) {
        if (retentionTicks <= 0L) {
            return 0;
        }
        Set<Long> validIds = validCargoBoxIds == null ? Set.of() : validCargoBoxIds;
        int removed = 0;
        boolean changed = false;
        var iterator = entries.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Entry> candidate = iterator.next();
            Entry entry = candidate.getValue();
            boolean missingMetadata = entry.shipId() > 0L && !validIds.contains(entry.shipId());
            boolean detachedInactive = entry.shipId() <= 0L && !entry.isActive();
            if (!missingMetadata && !detachedInactive) {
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
            iterator.remove();
            orphanedSinceGameTime.remove(candidate.getKey());
            if (entry.shipId() > 0L) {
                entriesByShipId.remove(entry.shipId(), entry);
                invalidEntries.remove(entry.shipId(), entry);
                burningEntries.remove(entry.shipId(), entry);
                if (scheduledAffixEntries.remove(entry.shipId()) != null) {
                    affixScheduleVersion++;
                }
            }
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
            orphanedSinceGameTime.remove(key(entry.ownerId(), entry.entryId()));
            entriesByShipId.remove(shipId);
            invalidEntries.remove(shipId);
            burningEntries.remove(shipId);
            if (scheduledAffixEntries.remove(shipId) != null) {
                affixScheduleVersion++;
            }
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", SavedDataLimits.FORMAT_VERSION);
        tag.putInt("SnapshotSchemaVersion", snapshotSchemaVersion);
        ListTag list = new ListTag();
        for (Entry entry : entries.values()) {
            if (list.size() >= SavedDataLimits.MAX_ENTRIES) break;
            list.add(entry.toTag());
        }
        tag.put("Entries", list);
        ListTag orphanList = new ListTag();
        for (Map.Entry<String, Long> entry : orphanedSinceGameTime.entrySet()) {
            if (orphanList.size() >= SavedDataLimits.MAX_ORPHANS) break;
            CompoundTag row = new CompoundTag();
            row.putString("EntryKey", entry.getKey());
            row.putLong("SinceGameTime", Math.max(0L, entry.getValue()));
            orphanList.add(row);
        }
        tag.put("OrphanedEntries", orphanList);
        return tag;
    }

    private static String key(UUID ownerId, long entryId) {
        return ownerId + ":" + entryId;
    }

    private void putInternal(Entry entry) {
        String key = key(entry.ownerId(), entry.entryId());
        if (!entries.containsKey(key) && entries.size() >= SavedDataLimits.MAX_ENTRIES) return;
        Entry previous = entries.put(key, entry);
        if (previous != null && previous.shipId() > 0L && previous.shipId() != entry.shipId()) {
            entriesByShipId.remove(previous.shipId(), previous);
            invalidEntries.remove(previous.shipId(), previous);
            burningEntries.remove(previous.shipId(), previous);
        }
        if (entry.shipId() > 0L) {
            entriesByShipId.put(entry.shipId(), entry);
            if (entry.isInvalid()) {
                invalidEntries.put(entry.shipId(), entry);
            } else {
                invalidEntries.remove(entry.shipId());
            }
            if (isBurning(entry)) {
                burningEntries.put(entry.shipId(), entry);
            } else {
                burningEntries.remove(entry.shipId());
            }
        }
        updateAffixScheduleIndex(previous, entry);
    }

    private void updateAffixScheduleIndex(Entry previous, Entry current) {
        boolean previousScheduled = isAffixScheduled(previous);
        boolean currentScheduled = isAffixScheduled(current);
        boolean identityChanged = previousScheduled != currentScheduled
            || (previousScheduled && currentScheduled && (
                previous.shipId() != current.shipId()
                    || !Objects.equals(previous.cargoDefinitionId(), current.cargoDefinitionId())
                    || !Objects.equals(previous.snapshot().affixIdsRaw(), current.snapshot().affixIdsRaw())
            ));

        if (previousScheduled && (identityChanged || !currentScheduled)) {
            scheduledAffixEntries.remove(previous.shipId());
        }
        if (currentScheduled) {
            scheduledAffixEntries.put(current.shipId(), current);
        }
        if (identityChanged) {
            affixScheduleVersion++;
        }
    }

    private static boolean isAffixScheduled(Entry entry) {
        return entry != null
            && entry.shipId() > 0L
            && entry.isActive()
            && !entry.snapshot().affixIdsRaw().isBlank();
    }

    private static boolean isBurning(Entry entry) {
        if (entry == null || !entry.isActive() || entry.affixState() == null) return false;
        String key = "cargoverse:flammable";
        return entry.affixState().contains(key, Tag.TAG_COMPOUND)
            && entry.affixState().getCompound(key).getBoolean("burning");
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
        String cargoLevel,
        String cargoPresetId,
        String affixIdsRaw,
        long shipId,
        String spawnedCargoName,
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
            return new Entry(ownerId, entryId, runtimeId, cargoDefinitionId, cargoLevel, cargoPresetId, affixIdsRaw, shipId, spawnedCargoName, safe(status), safe(invalidReason), spawnGameTime, statusSinceEpochMillis, affixState == null ? new CompoundTag() : affixState.copy(), integrity, maxIntegrity, snapshot, spawnerX, spawnerY, spawnerZ);
        }

        public Entry withStatusSinceEpochMillis(long epochMillis) {
            return new Entry(ownerId, entryId, runtimeId, cargoDefinitionId, cargoLevel, cargoPresetId, affixIdsRaw, shipId, spawnedCargoName, status, invalidReason, spawnGameTime, Math.max(0L, epochMillis), affixState == null ? new CompoundTag() : affixState.copy(), integrity, maxIntegrity, snapshot, spawnerX, spawnerY, spawnerZ);
        }

        public Entry withAffixState(CompoundTag affixState) {
            return new Entry(ownerId, entryId, runtimeId, cargoDefinitionId, cargoLevel, cargoPresetId, affixIdsRaw, shipId, spawnedCargoName, status, invalidReason, spawnGameTime, statusSinceEpochMillis, affixState == null ? new CompoundTag() : affixState.copy(), integrity, maxIntegrity, snapshot, spawnerX, spawnerY, spawnerZ);
        }

        public Entry withIntegrity(double integrity, double maxIntegrity) {
            double safeMax = Math.max(0.0D, maxIntegrity);
            double safeIntegrity = Math.max(0.0D, Math.min(safeMax, integrity));
            return new Entry(ownerId, entryId, runtimeId, cargoDefinitionId, cargoLevel, cargoPresetId, affixIdsRaw, shipId, spawnedCargoName, status, invalidReason, spawnGameTime, statusSinceEpochMillis, affixState == null ? new CompoundTag() : affixState.copy(), safeIntegrity, safeMax, snapshot, spawnerX, spawnerY, spawnerZ);
        }

        public Entry withSnapshot(CargoInstanceSnapshot snapshot) {
            CargoInstanceSnapshot safeSnapshot = snapshot == null ? CargoInstanceSnapshot.EMPTY : snapshot;
            double resolvedMaxIntegrity = safeSnapshot.maxIntegrity();
            double resolvedIntegrity = resolvedMaxIntegrity <= 0.0D
                ? 0.0D
                : maxIntegrity <= 0.0D ? resolvedMaxIntegrity : Math.min(resolvedMaxIntegrity, integrity);
            return new Entry(ownerId, entryId, runtimeId, cargoDefinitionId, safeSnapshot.cargoLevel(), cargoPresetId,
                safeSnapshot.affixIdsRaw(), shipId, firstNonBlank(safeSnapshot.displayName(), spawnedCargoName),
                status, invalidReason, spawnGameTime, statusSinceEpochMillis,
                affixState == null ? new CompoundTag() : affixState.copy(), resolvedIntegrity, resolvedMaxIntegrity,
                safeSnapshot, spawnerX, spawnerY, spawnerZ);
        }

        public double integrityRatio() {
            return maxIntegrity <= 0.0D ? -1.0D : Math.max(0.0D, Math.min(1.0D, integrity / maxIntegrity));
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("OwnerId", ownerId);
            tag.putLong("EntryId", entryId);
            tag.putString("RuntimeId", runtimeId);
            tag.putString("CargoDefinitionId", cargoDefinitionId);
            tag.putString("CargoLevel", cn.or15.vstrade.cargo.CargoLevel.normalize(cargoLevel));
            tag.putString("CargoPresetId", cargoPresetId);
            tag.putString("AffixIdsRaw", affixIdsRaw);
            tag.putLong("ShipId", shipId);
            tag.putString("SpawnedCargoName", spawnedCargoName);
            tag.putString("Status", status == null ? "" : status);
            tag.putString("InvalidReason", invalidReason == null ? "" : invalidReason);
            tag.putLong("SpawnGameTime", spawnGameTime);
            tag.putLong("StatusSinceEpochMillis", Math.max(0L, statusSinceEpochMillis));
            tag.put("AffixState", affixState == null ? new CompoundTag() : affixState.copy());
            tag.putDouble("Integrity", integrity);
            tag.putDouble("MaxIntegrity", maxIntegrity);
            tag.put("Snapshot", (snapshot == null ? CargoInstanceSnapshot.EMPTY : snapshot).toTag());
            tag.putInt("SpawnerX", spawnerX);
            tag.putInt("SpawnerY", spawnerY);
            tag.putInt("SpawnerZ", spawnerZ);
            return tag;
        }

        static Entry fromTag(CompoundTag tag) {
            double maxIntegrity = tag.contains("MaxIntegrity", Tag.TAG_DOUBLE)
                ? Math.max(0.0D, tag.getDouble("MaxIntegrity"))
                : 100.0D;
            double integrity = tag.contains("Integrity", Tag.TAG_DOUBLE)
                ? Math.max(0.0D, Math.min(maxIntegrity, tag.getDouble("Integrity")))
                : maxIntegrity;
            return new Entry(
                tag.getUUID("OwnerId"),
                tag.getLong("EntryId"),
                safe(SavedDataLimits.string(tag, "RuntimeId")), safe(SavedDataLimits.string(tag, "CargoDefinitionId")),
                cn.or15.vstrade.cargo.CargoLevel.normalize(SavedDataLimits.string(tag, "CargoLevel")),
                safe(SavedDataLimits.string(tag, "CargoPresetId")), safe(SavedDataLimits.string(tag, "AffixIdsRaw")),
                tag.getLong("ShipId"),
                safe(SavedDataLimits.string(tag, "SpawnedCargoName")), safe(SavedDataLimits.string(tag, "Status")), safe(SavedDataLimits.string(tag, "InvalidReason")),
                tag.getLong("SpawnGameTime"),
                tag.contains("StatusSinceEpochMillis", Tag.TAG_LONG) ? tag.getLong("StatusSinceEpochMillis") : System.currentTimeMillis(),
                SavedDataLimits.compound(tag, "AffixState"),
                integrity,
                maxIntegrity,
                CargoInstanceSnapshot.fromTag(SavedDataLimits.compound(tag, "Snapshot")),
                tag.getInt("SpawnerX"),
                tag.getInt("SpawnerY"),
                tag.getInt("SpawnerZ")
            );
        }


        private static String firstNonBlank(String first, String second) {
            return first != null && !first.isBlank() ? first : safe(second);
        }
    }
}


