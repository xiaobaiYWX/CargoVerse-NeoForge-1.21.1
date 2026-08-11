package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/** Stable identity for a heavy connection point on a moving Sable structure. */
record RotaryDockingEndpointIdentity(UUID structureId, BlockPos localPos) {
    private static final String STRUCTURE_ID = "StructureId";
    private static final String LOCAL_POS = "LocalPos";

    RotaryDockingEndpointIdentity {
        if (structureId == null) throw new IllegalArgumentException("structureId cannot be null");
        if (localPos == null) throw new IllegalArgumentException("localPos cannot be null");
        localPos = localPos.immutable();
    }

    static RotaryDockingEndpointIdentity from(HeavyConnectionPointBlockEntity point) {
        if (!(point.dockingSubLevel() instanceof ServerSubLevel subLevel)
            || subLevel.getUniqueId() == null) return null;
        BlockPos center = subLevel.getPlot().getCenterBlock();
        return new RotaryDockingEndpointIdentity(subLevel.getUniqueId(),
            point.getBlockPos().subtract(center));
    }

    Resolution resolve(ServerLevel level) {
        if (!(SubLevelContainer.getContainer(level).getSubLevel(this.structureId)
            instanceof ServerSubLevel subLevel)) return new Resolution(Status.WAITING, null);
        BlockPos absolute = subLevel.getPlot().getCenterBlock().offset(this.localPos);
        if (!level.isLoaded(absolute)) return new Resolution(Status.WAITING, null);
        if (level.getBlockEntity(absolute) instanceof HeavyConnectionPointBlockEntity point
            && this.equals(from(point))) return new Resolution(Status.FOUND, point);
        if (level.getBlockState(absolute)
            .is(cn.or15.cargoverse.registry.ModBlocks.HEAVY_CONNECTION_POINT.get())) {
            return new Resolution(Status.WAITING, null);
        }
        return new Resolution(Status.INVALID, null);
    }

    CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID(STRUCTURE_ID, this.structureId);
        tag.putLong(LOCAL_POS, this.localPos.asLong());
        return tag;
    }

    static RotaryDockingEndpointIdentity fromTag(CompoundTag tag) {
        if (tag == null || !tag.hasUUID(STRUCTURE_ID) || !tag.contains(LOCAL_POS)) return null;
        return new RotaryDockingEndpointIdentity(tag.getUUID(STRUCTURE_ID),
            BlockPos.of(tag.getLong(LOCAL_POS)));
    }

    enum Status {
        FOUND,
        WAITING,
        INVALID
    }

    record Resolution(Status status, HeavyConnectionPointBlockEntity point) {
    }
}
