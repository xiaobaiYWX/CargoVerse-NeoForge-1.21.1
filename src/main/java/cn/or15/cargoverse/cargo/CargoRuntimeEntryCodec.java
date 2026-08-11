package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

final class CargoRuntimeEntryCodec {
    private CargoRuntimeEntryCodec() {
    }

    static CompoundTag encode(CargoRuntimeSavedData.Entry entry) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("OwnerId", entry.ownerId());
        tag.putLong("EntryId", entry.entryId());
        tag.putString("RuntimeId", entry.runtimeId());
        tag.putString("CargoDefinitionId", entry.cargoDefinitionId());
        tag.putLong("ShipId", entry.shipId());
        tag.putString("Status", safe(entry.status()));
        tag.putString("InvalidReason", safe(entry.invalidReason()));
        tag.putLong("SpawnGameTime", entry.spawnGameTime());
        tag.putLong("StatusSinceEpochMillis", Math.max(0L, entry.statusSinceEpochMillis()));
        tag.put("AffixState", entry.affixState() == null ? new CompoundTag() : entry.affixState().copy());
        tag.putDouble("Integrity", entry.integrity());
        tag.putDouble("MaxIntegrity", entry.maxIntegrity());
        tag.put("Snapshot", (entry.snapshot() == null ? CargoInstanceSnapshot.EMPTY : entry.snapshot()).toTag());
        tag.putInt("SpawnerX", entry.spawnerX());
        tag.putInt("SpawnerY", entry.spawnerY());
        tag.putInt("SpawnerZ", entry.spawnerZ());
        return tag;
    }

    static CargoRuntimeSavedData.Entry decode(CompoundTag tag) {
        double maxIntegrity = tag.contains("MaxIntegrity", Tag.TAG_DOUBLE)
            ? Math.max(0.0D, tag.getDouble("MaxIntegrity")) : 100.0D;
        double integrity = tag.contains("Integrity", Tag.TAG_DOUBLE)
            ? Math.max(0.0D, Math.min(maxIntegrity, tag.getDouble("Integrity"))) : maxIntegrity;
        return new CargoRuntimeSavedData.Entry(
            tag.getUUID("OwnerId"), tag.getLong("EntryId"),
            safe(SavedDataLimits.string(tag, "RuntimeId")),
            safe(SavedDataLimits.string(tag, "CargoDefinitionId")), tag.getLong("ShipId"),
            safe(SavedDataLimits.string(tag, "Status")), safe(SavedDataLimits.string(tag, "InvalidReason")),
            tag.getLong("SpawnGameTime"),
            tag.contains("StatusSinceEpochMillis", Tag.TAG_LONG)
                ? tag.getLong("StatusSinceEpochMillis") : System.currentTimeMillis(),
            SavedDataLimits.compound(tag, "AffixState"), integrity, maxIntegrity,
            CargoInstanceSnapshot.fromTag(SavedDataLimits.compound(tag, "Snapshot")),
            tag.getInt("SpawnerX"), tag.getInt("SpawnerY"), tag.getInt("SpawnerZ"));
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
