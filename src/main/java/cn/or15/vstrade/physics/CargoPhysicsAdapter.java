package cn.or15.vstrade.physics;

import cn.or15.vstrade.cargo.CargoBoxSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface CargoPhysicsAdapter {
    AssemblyResult assembleCargoBox(ServerLevel level,
                                    long cargoBoxId,
                                    CargoBoxSavedData.CargoBoxEntry entry,
                                    List<BlockPos> blockPositions,
                                    double targetMass);

    boolean removeCargoBox(ServerLevel level, CargoBoxSavedData.CargoBoxEntry entry);

    default Map.Entry<Long, CargoBoxSavedData.CargoBoxEntry> findCargoBoxAt(ServerLevel level, CargoBoxSavedData metadata, BlockPos pos) {
        return metadata == null ? null : metadata.entryContaining(pos);
    }

    default Optional<CargoPhysicsState> getState(ServerLevel level, CargoBoxSavedData.CargoBoxEntry entry) {
        return Optional.empty();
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
}
