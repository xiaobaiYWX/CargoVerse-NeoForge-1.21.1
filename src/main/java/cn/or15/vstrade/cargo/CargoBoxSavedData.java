package cn.or15.vstrade.cargo;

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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class CargoBoxSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_cargo_boxes";

    private final Map<Long, CargoBoxEntry> entries = new HashMap<>();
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
        for (Tag entry : list) {
            if (!(entry instanceof CompoundTag compound)) {
                continue;
            }
            long cargoBoxId = compound.contains("CargoBoxId", Tag.TAG_LONG) ? compound.getLong("CargoBoxId") : compound.getLong("ShipId");
            data.entries.put(cargoBoxId, CargoBoxEntry.fromTag(compound));
            data.nextCargoBoxId = Math.max(data.nextCargoBoxId, cargoBoxId + 1L);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("NextCargoBoxId", this.nextCargoBoxId);
        ListTag list = new ListTag();
        for (Map.Entry<Long, CargoBoxEntry> entry : this.entries.entrySet()) {
            list.add(entry.getValue().toTag(entry.getKey()));
        }
        tag.put("Entries", list);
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

    public Map<String, Object> getAsMap(long cargoBoxId) {
        CargoBoxEntry entry = get(cargoBoxId);
        return entry == null ? null : entry.toMap(cargoBoxId);
    }

    public void put(long cargoBoxId, CargoBoxEntry entry) {
        if (entry == null) {
            this.entries.remove(cargoBoxId);
        } else {
            this.entries.put(cargoBoxId, entry);
        }
        setDirty();
    }

    public void clear(long cargoBoxId) {
        if (this.entries.remove(cargoBoxId) != null) {
            setDirty();
        }
    }

    public List<Map.Entry<Long, CargoBoxEntry>> entriesSnapshot() {
        return new ArrayList<>(this.entries.entrySet());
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
        for (Map.Entry<Long, CargoBoxEntry> entry : this.entries.entrySet()) {
            CargoBoxEntry cargo = entry.getValue();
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
            return entry;
        }
        return null;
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
        String ownerTeamId,
        String presetId,
        String customName,
        String cargoType,
        String cargoLevel,
        String missionId,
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
                tag.getString("RuntimeId"),
                tag.getString("OwnerTeamId"),
                tag.getString("PresetId"),
                tag.getString("CustomName"),
                tag.getString("CargoType"),
                CargoLevel.normalize(tag.getString("CargoLevel")),
                tag.getString("MissionId"),
                tag.getString("AffixIdsRaw"),
                tag.getString("Status"),
                tag.getString("InvalidReason"),
                tag.getString("PhysicsProvider"),
                tag.getString("PhysicsId"),
                tag.getInt("PhysicsRuntimeId"),
                tag.getString("TemplateId"),
                new BlockPos(tag.getInt("OriginX"), tag.getInt("OriginY"), tag.getInt("OriginZ")),
                tag.getInt("SizeX"),
                tag.getInt("SizeY"),
                tag.getInt("SizeZ"),
                tag.getInt("BlockCount"),
                tag.getLong("CreatedGameTime"),
                tag.getString("PurchaseCurrencyId"),
                tag.getInt("PurchasePrice")
            );
        }

        public CompoundTag toTag(long cargoBoxId) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("CargoBoxId", cargoBoxId);
            tag.putLong("ShipId", cargoBoxId);
            tag.putString("RuntimeId", safe(this.runtimeId));
            tag.putString("OwnerTeamId", safe(this.ownerTeamId));
            tag.putString("PresetId", safe(this.presetId));
            tag.putString("CustomName", safe(this.customName));
            tag.putString("CargoType", safe(this.cargoType));
            tag.putString("CargoLevel", CargoLevel.normalize(this.cargoLevel));
            tag.putString("MissionId", safe(this.missionId));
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

        public Map<String, Object> toMap(long cargoBoxId) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("cargoBoxId", cargoBoxId);
            map.put("shipId", cargoBoxId);
            map.put("runtimeId", this.runtimeId);
            map.put("ownerTeamId", this.ownerTeamId);
            map.put("presetId", this.presetId);
            map.put("customName", this.customName);
            map.put("cargoType", this.cargoType);
            map.put("cargoLevel", CargoLevel.normalize(this.cargoLevel));
            map.put("missionId", this.missionId);
            map.put("affixIdsRaw", this.affixIdsRaw);
            map.put("status", this.status);
            map.put("invalidReason", this.invalidReason);
            map.put("physicsProvider", this.physicsProvider);
            map.put("physicsId", this.physicsId);
            map.put("physicsRuntimeId", this.physicsRuntimeId);
            map.put("templateId", this.templateId);
            map.put("originX", this.origin == null ? 0 : this.origin.getX());
            map.put("originY", this.origin == null ? 0 : this.origin.getY());
            map.put("originZ", this.origin == null ? 0 : this.origin.getZ());
            map.put("sizeX", this.sizeX);
            map.put("sizeY", this.sizeY);
            map.put("sizeZ", this.sizeZ);
            map.put("blockCount", this.blockCount);
            map.put("createdGameTime", this.createdGameTime);
            map.put("purchaseCurrencyId", this.purchaseCurrencyId);
            map.put("purchasePrice", this.purchasePrice);
            return map;
        }

        public BlockPos center() {
            BlockPos safeOrigin = this.origin == null ? BlockPos.ZERO : this.origin;
            return safeOrigin.offset(Math.max(0, this.sizeX - 1) / 2, Math.max(0, this.sizeY - 1) / 2, Math.max(0, this.sizeZ - 1) / 2);
        }

        public CargoBoxEntry withRuntimeState(String affixIdsRaw, String status, String invalidReason) {
            return new CargoBoxEntry(runtimeId, ownerTeamId, presetId, customName, cargoType, cargoLevel, missionId, affixIdsRaw, status, invalidReason, physicsProvider, physicsId, physicsRuntimeId, templateId, origin, sizeX, sizeY, sizeZ, blockCount, createdGameTime, purchaseCurrencyId, purchasePrice);
        }

        public CargoBoxEntry withPhysicsState(String physicsProvider, String physicsId, int physicsRuntimeId) {
            return new CargoBoxEntry(runtimeId, ownerTeamId, presetId, customName, cargoType, cargoLevel, missionId, affixIdsRaw, status, invalidReason, physicsProvider, physicsId, physicsRuntimeId, templateId, origin, sizeX, sizeY, sizeZ, blockCount, createdGameTime, purchaseCurrencyId, purchasePrice);
        }

        public CargoBoxEntry withPurchasePrice(String currencyId, int price) {
            return new CargoBoxEntry(runtimeId, ownerTeamId, presetId, customName, cargoType, cargoLevel, missionId, affixIdsRaw, status, invalidReason, physicsProvider, physicsId, physicsRuntimeId, templateId, origin, sizeX, sizeY, sizeZ, blockCount, createdGameTime, safe(currencyId), Math.max(0, price));
        }

        private static String safe(String value) {
            return value == null ? "" : value;
        }
    }
}

