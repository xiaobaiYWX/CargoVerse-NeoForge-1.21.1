package cn.or15.vstrade.cargo;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class ShipTaskRuntimeSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_ship_task_runtime";

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public static ShipTaskRuntimeSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(ShipTaskRuntimeSavedData::new, ShipTaskRuntimeSavedData::load), DATA_NAME);
    }

    public static ShipTaskRuntimeSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        return load(tag);
    }

    public static ShipTaskRuntimeSavedData load(CompoundTag tag) {
        ShipTaskRuntimeSavedData data = new ShipTaskRuntimeSavedData();
        ListTag list = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (Tag element : list) {
            if (!(element instanceof CompoundTag entryTag)) {
                continue;
            }
            Entry entry = Entry.fromTag(entryTag);
            data.entries.put(key(entry.teamId(), entry.taskId()), entry);
        }
        return data;
    }

    public void put(UUID teamId,
                    long taskId,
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
                    int spawnerX,
                    int spawnerY,
                    int spawnerZ) {
        Entry entry = new Entry(
            teamId,
            taskId,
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
            affixState == null ? new CompoundTag() : affixState.copy(),
            Math.max(0.0D, integrity),
            Math.max(1.0D, maxIntegrity),
            spawnerX,
            spawnerY,
            spawnerZ
        );
        entries.put(key(teamId, taskId), entry);
        setDirty();
    }

    public void putEntry(Entry entry) {
        if (entry == null) {
            return;
        }
        entries.put(key(entry.teamId(), entry.taskId()), entry);
        setDirty();
    }

    public Entry get(UUID teamId, long taskId) {
        return entries.get(key(teamId, taskId));
    }

    public Entry findByTask(UUID teamId, long taskId) {
        return get(teamId, taskId);
    }

    public Entry findByRuntimeId(UUID teamId, String runtimeId) {
        String safeRuntimeId = safe(runtimeId);
        if (safeRuntimeId.isBlank()) {
            return null;
        }
        for (Entry entry : entries.values()) {
            if (Objects.equals(teamId, entry.teamId()) && safeRuntimeId.equals(entry.runtimeId())) {
                return entry;
            }
        }
        return null;
    }

    public Entry findByShipId(UUID teamId, long shipId) {
        if (shipId <= 0L) {
            return null;
        }
        for (Entry entry : entries.values()) {
            if (Objects.equals(teamId, entry.teamId()) && shipId == entry.shipId()) {
                return entry;
            }
        }
        return null;
    }

    public Entry findByRuntimeId(String runtimeId) {
        String safeRuntimeId = safe(runtimeId);
        if (safeRuntimeId.isBlank()) {
            return null;
        }
        for (Entry entry : entries.values()) {
            if (safeRuntimeId.equals(entry.runtimeId())) {
                return entry;
            }
        }
        return null;
    }

    public Entry findByShipId(long shipId) {
        if (shipId <= 0L) {
            return null;
        }
        for (Entry entry : entries.values()) {
            if (shipId == entry.shipId()) {
                return entry;
            }
        }
        return null;
    }

    public Entry findByCargoDefinitionAndPreset(UUID teamId, String cargoDefinitionId, String cargoPresetId) {
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        String safePresetId = safe(cargoPresetId);
        for (Entry entry : entries.values()) {
            if (!Objects.equals(teamId, entry.teamId())) {
                continue;
            }
            if (!safeCargoDefinitionId.equals(entry.cargoDefinitionId())) {
                continue;
            }
            if (!safePresetId.equals(entry.cargoPresetId())) {
                continue;
            }
            return entry;
        }
        return null;
    }

    public Entry findByCargoDefinition(UUID teamId, String cargoDefinitionId) {
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        if (safeCargoDefinitionId.isBlank()) {
            return null;
        }
        for (Entry entry : entries.values()) {
            if (!Objects.equals(teamId, entry.teamId())) {
                continue;
            }
            if (!safeCargoDefinitionId.equals(entry.cargoDefinitionId())) {
                continue;
            }
            return entry;
        }
        return null;
    }

    public int countActiveByCargoDefinition(UUID teamId, String cargoDefinitionId) {
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        if (safeCargoDefinitionId.isBlank()) {
            return 0;
        }
        int count = 0;
        for (Entry entry : entries.values()) {
            if (Objects.equals(teamId, entry.teamId())
                && safeCargoDefinitionId.equals(entry.cargoDefinitionId())
                && entry.isActive()
                && entry.shipId() > 0L) {
                count++;
            }
        }
        return count;
    }

    public List<Entry> findAllByCargoDefinitionAndPreset(UUID teamId, String cargoDefinitionId, String cargoPresetId) {
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        String safePresetId = safe(cargoPresetId);
        List<Entry> results = new ArrayList<>();
        for (Entry entry : entries.values()) {
            if (!Objects.equals(teamId, entry.teamId())) {
                continue;
            }
            if (!safeCargoDefinitionId.equals(entry.cargoDefinitionId())) {
                continue;
            }
            if (!safePresetId.equals(entry.cargoPresetId())) {
                continue;
            }
            results.add(entry);
        }
        return results;
    }

    public List<Entry> findAllAtSpawner(int spawnerX, int spawnerY, int spawnerZ) {
        List<Entry> results = new ArrayList<>();
        for (Entry entry : entries.values()) {
            if (entry.spawnerX() == spawnerX && entry.spawnerY() == spawnerY && entry.spawnerZ() == spawnerZ) {
                results.add(entry);
            }
        }
        return results;
    }

    public List<Entry> allEntries() {
        return new ArrayList<>(entries.values());
    }

    public void clear(UUID teamId, long taskId) {
        if (entries.remove(key(teamId, taskId)) != null) {
            setDirty();
        }
    }

    public void clearByShipId(UUID teamId, long shipId) {
        if (shipId <= 0L) {
            return;
        }
        boolean changed = entries.entrySet().removeIf(entry -> {
            Entry value = entry.getValue();
            return Objects.equals(teamId, value.teamId()) && shipId == value.shipId();
        });
        if (changed) {
            setDirty();
        }
    }

    public void clearByCargoDefinitionAndPreset(UUID teamId, String cargoDefinitionId, String cargoPresetId) {
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        String safePresetId = safe(cargoPresetId);
        boolean changed = entries.entrySet().removeIf(entry -> {
            Entry value = entry.getValue();
            return Objects.equals(teamId, value.teamId())
                && safeCargoDefinitionId.equals(value.cargoDefinitionId())
                && safePresetId.equals(value.cargoPresetId());
        });
        if (changed) {
            setDirty();
        }
    }

    public void clearByCargoDefinition(UUID teamId, String cargoDefinitionId) {
        String safeCargoDefinitionId = safe(cargoDefinitionId);
        if (safeCargoDefinitionId.isBlank()) {
            return;
        }
        boolean changed = entries.entrySet().removeIf(entry -> {
            Entry value = entry.getValue();
            return Objects.equals(teamId, value.teamId())
                && safeCargoDefinitionId.equals(value.cargoDefinitionId());
        });
        if (changed) {
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Entry entry : entries.values()) {
            list.add(entry.toTag());
        }
        tag.put("Entries", list);
        return tag;
    }

    private static String key(UUID teamId, long taskId) {
        return teamId + ":" + taskId;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    public record Entry(
        UUID teamId,
        long taskId,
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
            return new Entry(teamId, taskId, runtimeId, cargoDefinitionId, cargoLevel, cargoPresetId, affixIdsRaw, shipId, spawnedCargoName, safe(status), safe(invalidReason), spawnGameTime, affixState == null ? new CompoundTag() : affixState.copy(), integrity, maxIntegrity, spawnerX, spawnerY, spawnerZ);
        }

        public Entry withAffixState(CompoundTag affixState) {
            return new Entry(teamId, taskId, runtimeId, cargoDefinitionId, cargoLevel, cargoPresetId, affixIdsRaw, shipId, spawnedCargoName, status, invalidReason, spawnGameTime, affixState == null ? new CompoundTag() : affixState.copy(), integrity, maxIntegrity, spawnerX, spawnerY, spawnerZ);
        }

        public Entry withIntegrity(double integrity, double maxIntegrity) {
            double safeMax = Math.max(1.0D, maxIntegrity);
            double safeIntegrity = Math.max(0.0D, Math.min(safeMax, integrity));
            return new Entry(teamId, taskId, runtimeId, cargoDefinitionId, cargoLevel, cargoPresetId, affixIdsRaw, shipId, spawnedCargoName, status, invalidReason, spawnGameTime, affixState == null ? new CompoundTag() : affixState.copy(), safeIntegrity, safeMax, spawnerX, spawnerY, spawnerZ);
        }

        public double integrityRatio() {
            return maxIntegrity <= 0.0D ? 0.0D : Math.max(0.0D, Math.min(1.0D, integrity / maxIntegrity));
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("TeamId", teamId);
            tag.putLong("TaskId", taskId);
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
            tag.put("AffixState", affixState == null ? new CompoundTag() : affixState.copy());
            tag.putDouble("Integrity", integrity);
            tag.putDouble("MaxIntegrity", maxIntegrity);
            tag.putInt("SpawnerX", spawnerX);
            tag.putInt("SpawnerY", spawnerY);
            tag.putInt("SpawnerZ", spawnerZ);
            return tag;
        }

        static Entry fromTag(CompoundTag tag) {
            double maxIntegrity = tag.contains("MaxIntegrity", Tag.TAG_DOUBLE)
                ? Math.max(1.0D, tag.getDouble("MaxIntegrity"))
                : 100.0D;
            double integrity = tag.contains("Integrity", Tag.TAG_DOUBLE)
                ? Math.max(0.0D, Math.min(maxIntegrity, tag.getDouble("Integrity")))
                : maxIntegrity;
            return new Entry(
                tag.getUUID("TeamId"),
                tag.getLong("TaskId"),
                safe(tag.getString("RuntimeId")),
                safe(tag.getString("CargoDefinitionId")),
                cn.or15.vstrade.cargo.CargoLevel.normalize(tag.getString("CargoLevel")),
                safe(tag.getString("CargoPresetId")),
                safe(tag.getString("AffixIdsRaw")),
                tag.getLong("ShipId"),
                safe(tag.getString("SpawnedCargoName")),
                safe(tag.getString("Status")),
                safe(tag.getString("InvalidReason")),
                tag.getLong("SpawnGameTime"),
                tag.contains("AffixState", Tag.TAG_COMPOUND) ? tag.getCompound("AffixState").copy() : new CompoundTag(),
                integrity,
                maxIntegrity,
                tag.getInt("SpawnerX"),
                tag.getInt("SpawnerY"),
                tag.getInt("SpawnerZ")
            );
        }
    }
}


