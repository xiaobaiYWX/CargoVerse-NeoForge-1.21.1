package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import java.util.UUID;

/** Persistent logical rail attachments. Sable constraint handles remain runtime-only. */
public final class CargoRailAttachmentSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_cargo_rail_attachments";
    private static final int DATA_VERSION = 3;

    private final Map<BlockPos, Attachment> attachments = new LinkedHashMap<>();

    public static CargoRailAttachmentSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(CargoRailAttachmentSavedData::new, CargoRailAttachmentSavedData::load),
            DATA_NAME
        );
    }

    public static CargoRailAttachmentSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        CargoRailAttachmentSavedData data = new CargoRailAttachmentSavedData();
        if (tag.getInt("DataVersion") != DATA_VERSION) return data;
        ListTag rows = tag.getList("Attachments", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(rows.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            Attachment attachment = Attachment.fromTag(rows.getCompound(i));
            if (attachment != null) data.attachments.put(attachment.interfacePos(), attachment);
        }
        return data;
    }

    public synchronized List<Attachment> all() {
        return new ArrayList<>(this.attachments.values());
    }

    public synchronized Attachment find(BlockPos interfacePos) {
        return interfacePos == null ? null : this.attachments.get(interfacePos);
    }

    public synchronized void put(Attachment attachment) {
        if (attachment == null) return;
        if (!this.attachments.containsKey(attachment.interfacePos())
            && this.attachments.size() >= SavedDataLimits.MAX_ENTRIES) return;
        Attachment previous = this.attachments.put(attachment.interfacePos().immutable(), attachment);
        if (!attachment.equals(previous)) setDirty();
    }

    public synchronized void removeInterface(BlockPos interfacePos) {
        if (interfacePos != null && this.attachments.remove(interfacePos) != null) setDirty();
    }

    public synchronized void removeRail(BlockPos railPos) {
        if (railPos == null) return;
        if (this.attachments.values().removeIf(attachment -> attachment.railPos().equals(railPos))) setDirty();
    }

    public synchronized void removePaths(java.util.Collection<UUID> pathIds) {
        if (pathIds == null || pathIds.isEmpty()) return;
        if (this.attachments.values().removeIf(attachment -> pathIds.contains(attachment.pathId()))) {
            setDirty();
        }
    }

    @Override
    public synchronized CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", DATA_VERSION);
        ListTag rows = new ListTag();
        for (Attachment attachment : this.attachments.values()) {
            if (rows.size() >= SavedDataLimits.MAX_ENTRIES) break;
            rows.add(attachment.toTag());
        }
        tag.put("Attachments", rows);
        return tag;
    }

    public record Attachment(UUID cargoId,
                             UUID mainId,
                             UUID pathId,
                             BlockPos interfacePos,
                             BlockPos railPos,
                             Direction.Axis axis) {
        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("CargoId", cargoId);
            tag.putUUID("MainId", mainId);
            tag.putUUID("PathId", pathId);
            tag.putLong("InterfacePos", interfacePos.asLong());
            tag.putLong("RailPos", railPos.asLong());
            tag.putString("Axis", axis.getName());
            return tag;
        }

        static Attachment fromTag(CompoundTag tag) {
            if (!tag.hasUUID("CargoId") || !tag.hasUUID("MainId") || !tag.hasUUID("PathId")) return null;
            Direction.Axis axis = Direction.Axis.byName(tag.getString("Axis"));
            if (axis == null) return null;
            return new Attachment(
                tag.getUUID("CargoId"),
                tag.getUUID("MainId"),
                tag.getUUID("PathId"),
                BlockPos.of(tag.getLong("InterfacePos")),
                BlockPos.of(tag.getLong("RailPos")),
                axis
            );
        }
    }
}
