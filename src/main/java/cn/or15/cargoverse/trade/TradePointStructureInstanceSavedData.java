package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.maintenance.AuthoritativeSavedData;
import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.Map;

public final class TradePointStructureInstanceSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_trade_point_structure_instances";
    private static final int DATA_VERSION = 1;
    private static final SavedData.Factory<TradePointStructureInstanceSavedData> FACTORY =
        new SavedData.Factory<>(TradePointStructureInstanceSavedData::new, TradePointStructureInstanceSavedData::load);

    private final Map<String, Instance> instances = new LinkedHashMap<>();
    private final Map<InstanceKey, String> instanceIdsByLocation =
        new LinkedHashMap<>();

    public static TradePointStructureInstanceSavedData get(ServerLevel level) {
        return AuthoritativeSavedData.get(level, FACTORY, DATA_NAME);
    }

    public static TradePointStructureInstanceSavedData load(
        CompoundTag tag,
        HolderLookup.Provider registries
    ) {
        TradePointStructureInstanceSavedData data = new TradePointStructureInstanceSavedData();
        if (tag.getInt("DataVersion") != DATA_VERSION) {
            throw new IllegalArgumentException("Unsupported trade-point structure ledger version " + tag.getInt("DataVersion"));
        }
        if (!(tag.get("Instances") instanceof ListTag rows)
            || (!rows.isEmpty() && rows.getElementType() != Tag.TAG_COMPOUND)
            || rows.size() > SavedDataLimits.MAX_ENTRIES) {
            throw new IllegalArgumentException("Invalid trade-point structure instance list");
        }
        for (int i = 0; i < rows.size(); i++) {
            CompoundTag row = rows.getCompound(i);
            Instance instance = Instance.fromTag(row);
            if (instance.instanceId().isBlank() || !row.contains("Origin", Tag.TAG_LONG)
                || data.instances.putIfAbsent(instance.instanceId(), instance) != null) {
                throw new IllegalArgumentException("Invalid or duplicate trade-point structure instance at row " + i);
            }
            data.index(instance);
        }
        return data;
    }

    public synchronized void register(
        String instanceId,
        String definitionId,
        String structureId,
        String dimensionId,
        BlockPos origin
    ) {
        String safeId = safe(instanceId);
        if (safeId.isBlank() || origin == null) {
            return;
        }
        Instance current = this.instances.get(safeId);
        Instance updated = new Instance(
            safeId,
            current == null ? safe(definitionId) : current.definitionId(),
            safe(structureId),
            safe(dimensionId),
            origin.immutable(),
            current == null ? null : current.mainTerminalPos()
        );
        if (!updated.equals(current)) {
            if (current == null && this.instances.size() >= SavedDataLimits.MAX_ENTRIES) {
                return;
            }
            if (current != null) unindex(current);
            this.instances.put(safeId, updated);
            index(updated);
            setDirty();
        }
    }

    public synchronized void setMainTerminal(String instanceId, BlockPos pos) {
        String safeId = safe(instanceId);
        Instance current = this.instances.get(safeId);
        if (current == null || pos == null || pos.equals(current.mainTerminalPos())) {
            return;
        }
        this.instances.put(safeId, current.withMainTerminal(pos));
        setDirty();
    }

    public synchronized void updateDefinition(String instanceId, String definitionId) {
        String safeId = safe(instanceId);
        Instance current = this.instances.get(safeId);
        String safeDefinitionId = safe(definitionId);
        if (current == null
            || safeDefinitionId.isBlank()
            || safeDefinitionId.equals(current.definitionId())) {
            return;
        }
        this.instances.put(
            safeId,
            new Instance(
                current.instanceId(),
                safeDefinitionId,
                current.structureId(),
                current.dimensionId(),
                current.origin(),
                current.mainTerminalPos()
            )
        );
        setDirty();
    }

    public synchronized Instance get(String instanceId) {
        return this.instances.get(safe(instanceId));
    }


    public synchronized Instance find(String structureId, String dimensionId,
                                      BlockPos origin) {
        String safeStructure = safe(structureId);
        String safeDimension = safe(dimensionId);
        if (safeStructure.isBlank() || safeDimension.isBlank() || origin == null) {
            return null;
        }
        String instanceId = this.instanceIdsByLocation.get(new InstanceKey(
            safeDimension, safeStructure, origin.asLong()));
        return instanceId == null ? null : this.instances.get(instanceId);
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", DATA_VERSION);
        ListTag rows = new ListTag();
        for (Instance instance : this.instances.values()) {
            if (rows.size() >= SavedDataLimits.MAX_ENTRIES) {
                break;
            }
            rows.add(instance.toTag());
        }
        tag.put("Instances", rows);
        return tag;
    }

    private static String safe(String value) {
        String safe = value == null ? "" : value.trim();
        return safe.length() <= SavedDataLimits.MAX_STRING_LENGTH
            ? safe
            : safe.substring(0, SavedDataLimits.MAX_STRING_LENGTH);
    }

    private void index(Instance instance) {
        InstanceKey key = InstanceKey.of(instance);
        if (key != null) this.instanceIdsByLocation.putIfAbsent(
            key, instance.instanceId());
    }

    private void unindex(Instance instance) {
        InstanceKey key = InstanceKey.of(instance);
        if (key != null) this.instanceIdsByLocation.remove(key,
            instance.instanceId());
    }

    private record InstanceKey(String dimensionId, String structureId,
                               long origin) {
        private static InstanceKey of(Instance instance) {
            if (instance == null || instance.origin() == null
                || instance.dimensionId().isBlank()
                || instance.structureId().isBlank()) return null;
            return new InstanceKey(instance.dimensionId(), instance.structureId(),
                instance.origin().asLong());
        }
    }

    public record Instance(
        String instanceId,
        String definitionId,
        String structureId,
        String dimensionId,
        BlockPos origin,
        BlockPos mainTerminalPos
    ) {
        private static Instance fromTag(CompoundTag tag) {
            return new Instance(
                safe(tag.getString("InstanceId")),
                safe(tag.getString("DefinitionId")),
                safe(tag.getString("StructureId")),
                safe(tag.getString("DimensionId")),
                BlockPos.of(tag.getLong("Origin")),
                tag.contains("MainTerminalPos", Tag.TAG_LONG)
                    ? BlockPos.of(tag.getLong("MainTerminalPos"))
                    : null
            );
        }

        private Instance withMainTerminal(BlockPos pos) {
            return new Instance(
                this.instanceId,
                this.definitionId,
                this.structureId,
                this.dimensionId,
                this.origin,
                pos.immutable()
            );
        }

        private CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("InstanceId", safe(this.instanceId));
            tag.putString("DefinitionId", safe(this.definitionId));
            tag.putString("StructureId", safe(this.structureId));
            tag.putString("DimensionId", safe(this.dimensionId));
            tag.putLong("Origin", this.origin.asLong());
            if (this.mainTerminalPos != null) {
                tag.putLong("MainTerminalPos", this.mainTerminalPos.asLong());
            }
            return tag;
        }
    }
}
