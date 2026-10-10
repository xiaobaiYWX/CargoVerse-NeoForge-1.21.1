package cn.or15.cargoverse.specialorder;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Persistent active-contract authority. Generated offers themselves remain deterministic and ephemeral. */
public final class SpecialOrderSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_special_orders";
    private static final int DATA_VERSION = 2;
    private final Map<UUID, Assignment> active = new LinkedHashMap<>();
    private final Map<UUID, Long> consumed = new LinkedHashMap<>();

    public static SpecialOrderSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(SpecialOrderSavedData::new,
                SpecialOrderSavedData::load), DATA_NAME);
    }

    private static SpecialOrderSavedData load(CompoundTag tag,
                                              HolderLookup.Provider registries) {
        SpecialOrderSavedData data = new SpecialOrderSavedData();
        int version = tag.getInt("DataVersion");
        if (version < 1 || version > DATA_VERSION) return data;
        ListTag rows = tag.getList("Active", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(rows.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            Assignment assignment = Assignment.read(rows.getCompound(i));
            if (assignment != null) data.active.put(assignment.id(), assignment);
        }
        ListTag consumedRows = tag.getList("Consumed", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(consumedRows.size(),
            SavedDataLimits.MAX_ENTRIES); i++) {
            CompoundTag row = consumedRows.getCompound(i);
            if (row.hasUUID("Id")) {
                data.consumed.put(row.getUUID("Id"),
                    Math.max(0L, row.getLong("Day")));
            }
        }
        return data;
    }

    public synchronized List<Assignment> activeFor(UUID playerId) {
        return active.values().stream()
            .filter(value -> value.playerId().equals(playerId)).toList();
    }

    public synchronized List<Assignment> active() {
        return List.copyOf(active.values());
    }

    public synchronized Assignment get(UUID id) {
        return active.get(id);
    }

    public synchronized boolean add(Assignment assignment) {
        if (assignment == null || active.containsKey(assignment.id())
            || consumed.containsKey(assignment.id())
            || active.size() >= SavedDataLimits.MAX_ENTRIES) return false;
        active.put(assignment.id(), assignment);
        consumed.put(assignment.id(), assignment.acceptedGameTime() / 24_000L);
        setDirty();
        return true;
    }

    public synchronized boolean isConsumed(UUID id) {
        return consumed.containsKey(id);
    }

    public synchronized void pruneConsumed(long currentDay) {
        long oldest = Math.max(0L, currentDay - 60L);
        if (consumed.entrySet().removeIf(entry -> entry.getValue() < oldest)) {
            setDirty();
        }
    }

    public synchronized Assignment remove(UUID id) {
        Assignment removed = active.remove(id);
        if (removed != null) setDirty();
        return removed;
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag,
                                         HolderLookup.Provider registries) {
        tag.putInt("DataVersion", DATA_VERSION);
        ListTag rows = new ListTag();
        active.values().stream().limit(SavedDataLimits.MAX_ENTRIES)
            .map(Assignment::write).forEach(rows::add);
        tag.put("Active", rows);
        ListTag consumedRows = new ListTag();
        consumed.entrySet().stream().limit(SavedDataLimits.MAX_ENTRIES)
            .forEach(entry -> {
                CompoundTag row = new CompoundTag();
                row.putUUID("Id", entry.getKey());
                row.putLong("Day", entry.getValue());
                consumedRows.add(row);
            });
        tag.put("Consumed", consumedRows);
        return tag;
    }

    public record Assignment(UUID id, ResourceLocation definitionId,
                             UUID playerId, String sourceTradePointId,
                             String destinationTradePointId,
                             ResourceLocation manufacturerId,
                             String dimensionId,
                             BlockPos destinationCheckpoint,
                             long containerId, long acceptedGameTime,
                             long deadlineGameTime, double difficulty,
                             List<SpecialOrderConstraintSpec> constraints,
                             int voidBytes,
                             int licenseExperience,
                             int manufacturerReputation,
                             List<SpecialOrderDefinition.ResolvedItemReward> itemRewards) {
        public Assignment {
            sourceTradePointId = safe(sourceTradePointId);
            destinationTradePointId = safe(destinationTradePointId);
            dimensionId = safe(dimensionId);
            destinationCheckpoint = destinationCheckpoint.immutable();
            constraints = List.copyOf(constraints);
            itemRewards = List.copyOf(itemRewards);
        }

        private CompoundTag write() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Id", id);
            tag.putString("Definition", definitionId.toString());
            tag.putUUID("Player", playerId);
            tag.putString("Source", sourceTradePointId);
            tag.putString("Destination", destinationTradePointId);
            tag.putString("Manufacturer", manufacturerId == null ? ""
                : manufacturerId.toString());
            tag.putString("Dimension", dimensionId);
            tag.putLong("DestinationCheckpoint", destinationCheckpoint.asLong());
            tag.putLong("Container", containerId);
            tag.putLong("Accepted", acceptedGameTime);
            tag.putLong("Deadline", deadlineGameTime);
            tag.putDouble("Difficulty", difficulty);
            ListTag constraintRows = new ListTag();
            constraints.stream().map(SpecialOrderConstraintSpec::write)
                .forEach(constraintRows::add);
            tag.put("Constraints", constraintRows);
            tag.putInt("VoidBytes", voidBytes);
            tag.putInt("LicenseExperience", licenseExperience);
            tag.putInt("ManufacturerReputation", manufacturerReputation);
            ListTag itemRows = new ListTag();
            for (SpecialOrderDefinition.ResolvedItemReward reward : itemRewards) {
                CompoundTag row = new CompoundTag();
                row.putString("Item", reward.item().toString());
                row.putInt("Count", reward.count());
                itemRows.add(row);
            }
            tag.put("ItemRewards", itemRows);
            return tag;
        }

        private static Assignment read(CompoundTag tag) {
            if (!tag.hasUUID("Id") || !tag.hasUUID("Player")) return null;
            ResourceLocation definition = ResourceLocation.tryParse(
                tag.getString("Definition"));
            if (definition == null) return null;
            ResourceLocation manufacturer = ResourceLocation.tryParse(
                tag.getString("Manufacturer"));
            List<SpecialOrderConstraintSpec> constraints = new java.util.ArrayList<>();
            ListTag constraintRows = tag.getList("Constraints", Tag.TAG_COMPOUND);
            for (int index = 0; index < constraintRows.size(); index++) {
                SpecialOrderConstraintSpec constraint = SpecialOrderConstraintSpec
                    .read(constraintRows.getCompound(index));
                if (constraint != null) constraints.add(constraint);
            }
            List<SpecialOrderDefinition.ResolvedItemReward> itemRewards =
                new java.util.ArrayList<>();
            ListTag itemRows = tag.getList("ItemRewards", Tag.TAG_COMPOUND);
            for (int index = 0; index < itemRows.size(); index++) {
                CompoundTag row = itemRows.getCompound(index);
                ResourceLocation item = ResourceLocation.tryParse(row.getString("Item"));
                int count = Math.max(0, row.getInt("Count"));
                if (item != null && count > 0) {
                    itemRewards.add(new SpecialOrderDefinition.ResolvedItemReward(
                        item, count));
                }
            }
            return new Assignment(tag.getUUID("Id"), definition,
                tag.getUUID("Player"), tag.getString("Source"),
                tag.getString("Destination"), manufacturer,
                tag.getString("Dimension"), BlockPos.of(
                    tag.getLong("DestinationCheckpoint")),
                Math.max(0L, tag.getLong("Container")),
                Math.max(0L, tag.getLong("Accepted")),
                Math.max(0L, tag.getLong("Deadline")),
                Double.isFinite(tag.getDouble("Difficulty"))
                    ? Math.max(0.0D, tag.getDouble("Difficulty")) : 0.0D,
                constraints,
                Math.max(0, tag.getInt("VoidBytes")),
                Math.max(0, tag.getInt("LicenseExperience")),
                Math.max(0, tag.getInt("ManufacturerReputation")),
                itemRewards);
        }
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
