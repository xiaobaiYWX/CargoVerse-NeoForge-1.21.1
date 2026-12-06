package cn.or15.cargoverse.physics;

import cn.or15.cargoverse.cargo.CargoContainerSavedData;
import cn.or15.cargoverse.cargo.CargoPhysicalState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface CargoPhysicsAdapter {
    AssemblyResult assembleContainer(ServerLevel level,
                                    long cargoBoxId,
                                    CargoPhysicalState entry,
                                    List<BlockPos> blockPositions);

    boolean removeContainer(ServerLevel level, long cargoBoxId, CargoPhysicalState entry);

    /** Observation only: must not request chunks, wake a holding sublevel, or depend on rigid-body validity. */
    boolean isContainerLoaded(ServerLevel level, CargoPhysicalState entry);

    default Map.Entry<Long, CargoPhysicalState> findContainerAt(ServerLevel level, CargoContainerSavedData metadata, BlockPos pos) {
        return metadata == null ? null : metadata.physicalContaining(pos,
            level == null ? "" : level.dimension().location().toString());
    }

    /** World-space position for area checks without reading rigid-body velocities. */
    default Vec3 containerCenter(ServerLevel level, CargoPhysicalState entry) {
        return isContainerLoaded(level, entry) ? Vec3.atCenterOf(entry.center()) : null;
    }

    /** Discovery from the provider's current world bounds, for a manual scan. */
    default List<Long> containersIntersecting(ServerLevel level, AABB bounds) {
        return List.of();
    }

    default Optional<CargoPhysicsState> getState(ServerLevel level, CargoPhysicalState entry) {
        return Optional.empty();
    }

    /**
     * Resolves the actual block storage that owns an assembled cargo structure.
     * Static structures live in the parent level; physics structures may live in
     * a provider-owned embedded level with a translated template origin.
     */
    default Optional<PhysicalBlockAccess> blockAccess(ServerLevel level, CargoPhysicalState entry) {
        if (level == null || entry == null) return Optional.empty();
        if(!entry.dimensionId().isBlank() && !entry.dimensionId().equals(level.dimension().location().toString())) return Optional.empty();
        return Optional.of(new PhysicalBlockAccess(level, entry.origin()));
    }

    /**
     * Reassigns the authored mass-placeholder blocks in the structure's actual
     * storage. Implementations may additionally notify their physics backend
     * after the block-entity values change.
     */
    default Optional<CargoMassPlaceholderHelper.MassAssignment> assignMass(
        ServerLevel level, CargoPhysicalState entry, double targetMass) {
        return assignMass(level, entry, targetMass, 0.0D);
    }

    default Optional<CargoMassPlaceholderHelper.MassAssignment> assignMass(
        ServerLevel level, CargoPhysicalState entry, double containerMass,
        double cargoMass) {
        Optional<PhysicalBlockAccess> optionalAccess = blockAccess(level, entry);
        if (optionalAccess.isEmpty() || entry == null) return Optional.empty();
        long volume = (long) entry.sizeX() * entry.sizeY() * entry.sizeZ();
        if (volume <= 0L || volume > 65_536L) return Optional.empty();
        PhysicalBlockAccess access = optionalAccess.get();
        if(entry.layout().captured()) {
            var anchors=entry.layout().massAnchors().stream().map(access.templateOrigin()::offset).toList();
            var bounds=List.of(access.templateOrigin(),access.templateOrigin().offset(entry.sizeX()-1,entry.sizeY()-1,entry.sizeZ()-1));
            return Optional.of(CargoMassPlaceholderHelper.assign(access.level(),bounds,anchors,containerMass,cargoMass));
        }
        List<BlockPos> positions = new java.util.ArrayList<>((int) volume);
        for (int x = 0; x < entry.sizeX(); x++) {
            for (int y = 0; y < entry.sizeY(); y++) {
                for (int z = 0; z < entry.sizeZ(); z++) {
                    positions.add(access.templateOrigin().offset(x, y, z));
                }
            }
        }
        return Optional.of(CargoMassPlaceholderHelper.assign(
            access.level(), positions, containerMass, cargoMass));
    }

    default boolean hasPhysicsStructureInArea(ServerLevel level, BlockPos origin, Vec3i size) {
        return false;
    }

    record AssemblyResult(boolean assembled, String provider, String physicsId, int runtimeId, String message) {
        public static AssemblyResult skipped(String message) {
            return new AssemblyResult(false, "", "", 0, message == null ? "" : message);
        }

        public static AssemblyResult success(String provider, String physicsId, int runtimeId) {
            return new AssemblyResult(true, provider == null ? "" : provider, physicsId == null ? "" : physicsId, runtimeId, "ok");
        }
    }

    record CargoPhysicsState(
        double posX,
        double posY,
        double posZ,
        double velX,
        double velY,
        double velZ,
        double angVelX,
        double angVelY,
        double angVelZ,
        double rotX,
        double rotY,
        double rotZ,
        double rotW
    ) {
    }

    record PhysicalBlockAccess(ServerLevelAccessor level, BlockPos templateOrigin) {
    }
}
