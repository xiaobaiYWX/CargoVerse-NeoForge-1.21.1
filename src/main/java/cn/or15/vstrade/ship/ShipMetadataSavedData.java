package cn.or15.vstrade.ship;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class ShipMetadataSavedData extends SavedData {
    private static final String DATA_NAME = "vs_trade_ship_metadata";

    private final Map<Long, ShipMetadataEntry> entries = new HashMap<>();

    public static ShipMetadataSavedData get(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        MinecraftServer server = serverLevel.getServer();
        return server.overworld().getDataStorage().computeIfAbsent(ShipMetadataSavedData::load, ShipMetadataSavedData::new, DATA_NAME);
    }

    public static ShipMetadataSavedData load(CompoundTag tag) {
        ShipMetadataSavedData data = new ShipMetadataSavedData();
        ListTag list = tag.getList("Entries", Tag.TAG_COMPOUND);
        for (Tag entry : list) {
            if (!(entry instanceof CompoundTag compound)) {
                continue;
            }
            long shipId = compound.getLong("ShipId");
            data.entries.put(shipId, ShipMetadataEntry.fromTag(compound));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Map.Entry<Long, ShipMetadataEntry> entry : this.entries.entrySet()) {
            CompoundTag row = entry.getValue().toTag(entry.getKey());
            list.add(row);
        }
        tag.put("Entries", list);
        return tag;
    }

    public ShipMetadataEntry get(long shipId) {
        return this.entries.get(shipId);
    }

    public Map<String, Object> getAsMap(long shipId) {
        ShipMetadataEntry entry = get(shipId);
        return entry == null ? null : entry.toMap(shipId);
    }

    public void put(long shipId, ShipMetadataEntry entry) {
        if (entry == null) {
            this.entries.remove(shipId);
        } else {
            this.entries.put(shipId, entry);
        }
        setDirty();
    }

    public void clear(long shipId) {
        if (this.entries.remove(shipId) != null) {
            setDirty();
        }
    }

    public void updateRuntimeState(long shipId, String affixIdsRaw, String status, String invalidReason) {
        ShipMetadataEntry current = this.entries.get(shipId);
        if (current == null) {
            return;
        }
        this.entries.put(
            shipId,
            new ShipMetadataEntry(
                current.runtimeId(),
                current.ownerTeamId(),
                current.presetId(),
                current.customName(),
                current.cargoType(),
                current.missionId(),
                affixIdsRaw == null ? "" : affixIdsRaw,
                status == null ? "" : status,
                invalidReason == null ? "" : invalidReason
            )
        );
        setDirty();
    }

    public String resolveDisplayName(long shipId, String fallback) {
        ShipMetadataEntry entry = get(shipId);
        if (entry == null || entry.customName().isBlank()) {
            return fallback;
        }
        return entry.customName();
    }

    public record ShipMetadataEntry(
        String runtimeId,
        String ownerTeamId,
        String presetId,
        String customName,
        String cargoType,
        String missionId,
        String affixIdsRaw,
        String status,
        String invalidReason
    ) {
        public static ShipMetadataEntry fromTag(CompoundTag tag) {
            return new ShipMetadataEntry(
                tag.getString("RuntimeId"),
                tag.getString("OwnerTeamId"),
                tag.getString("PresetId"),
                tag.getString("CustomName"),
                tag.getString("CargoType"),
                tag.getString("MissionId"),
                tag.getString("AffixIdsRaw"),
                tag.getString("Status"),
                tag.getString("InvalidReason")
            );
        }

        public CompoundTag toTag(long shipId) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("ShipId", shipId);
            tag.putString("RuntimeId", this.runtimeId == null ? "" : this.runtimeId);
            tag.putString("OwnerTeamId", this.ownerTeamId == null ? "" : this.ownerTeamId);
            tag.putString("PresetId", this.presetId == null ? "" : this.presetId);
            tag.putString("CustomName", this.customName == null ? "" : this.customName);
            tag.putString("CargoType", this.cargoType == null ? "" : this.cargoType);
            tag.putString("MissionId", this.missionId == null ? "" : this.missionId);
            tag.putString("AffixIdsRaw", this.affixIdsRaw == null ? "" : this.affixIdsRaw);
            tag.putString("Status", this.status == null ? "" : this.status);
            tag.putString("InvalidReason", this.invalidReason == null ? "" : this.invalidReason);
            return tag;
        }

        public Map<String, Object> toMap(long shipId) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("shipId", shipId);
            map.put("runtimeId", this.runtimeId);
            map.put("ownerTeamId", this.ownerTeamId);
            map.put("presetId", this.presetId);
            map.put("customName", this.customName);
            map.put("cargoType", this.cargoType);
            map.put("missionId", this.missionId);
            map.put("affixIdsRaw", this.affixIdsRaw);
            map.put("status", this.status);
            map.put("invalidReason", this.invalidReason);
            return map;
        }
    }
}

