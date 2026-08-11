package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.cargo.CargoBoxSavedData;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoInstanceSnapshot;
import cn.or15.cargoverse.cargo.CargoRuntimeSavedData;
import cn.or15.cargoverse.cargo.CargoSpatialIndex;
import cn.or15.cargoverse.physics.CargoPhysicsAdapter;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class ShipSensorScanService {
    private ShipSensorScanService() {
    }

    static List<ShipSensorScanResult> scan(ServerLevel level, BlockPos origin,
                                           int widthX, int widthY, int widthZ,
                                           int offsetX, int offsetY, int offsetZ) {
        double centerX = origin.getX() + 0.5D + offsetX;
        double centerZ = origin.getZ() + 0.5D + offsetZ;
        double minY = origin.getY() + offsetY;
        double centerY = minY + widthZ / 2.0D;
        double minX = centerX - widthX / 2.0D;
        double maxX = centerX + widthX / 2.0D;
        double minZ = centerZ - widthY / 2.0D;
        double maxZ = centerZ + widthY / 2.0D;
        double maxY = minY + widthZ;

        List<ShipSensorScanResult> result = new ArrayList<>();
        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        for (CargoSpatialIndex.IndexedCargo indexed : repository.queryPhysicalBounds(minX, minY, minZ, maxX, maxY, maxZ)) {
            CargoInstanceRepository.CargoInstance instance = repository.findByShipId(indexed.cargoBoxId());
            if (instance == null || instance.runtime() == null) continue;
            result.add(fromCargo(indexed.cargoBoxId(), indexed.entry(), instance.runtime(), indexed.physicsState(),
                centerX, centerY, centerZ));
        }
        result.sort(Comparator.comparingDouble(ShipSensorScanResult::distance)
            .thenComparingLong(ShipSensorScanResult::shipId));
        return List.copyOf(result);
    }

    private static ShipSensorScanResult fromCargo(long cargoBoxId,
                                                   CargoBoxSavedData.CargoBoxEntry metadata,
                                                   CargoRuntimeSavedData.Entry runtime,
                                                   CargoPhysicsAdapter.CargoPhysicsState physicsState,
                                                   double centerX, double centerY, double centerZ) {
        BlockPos boxCenter = metadata.center();
        double posX = physicsState == null ? boxCenter.getX() + 0.5D : physicsState.posX();
        double posY = physicsState == null ? boxCenter.getY() + 0.5D : physicsState.posY();
        double posZ = physicsState == null ? boxCenter.getZ() + 0.5D : physicsState.posZ();
        double dx = posX - centerX;
        double dy = posY - centerY;
        double dz = posZ - centerZ;
        CargoInstanceSnapshot snapshot = runtime.snapshot();
        String definitionId = runtime.cargoDefinitionId();
        String displayName = snapshot.displayName().isBlank() ? definitionId : snapshot.displayName();
        return new ShipSensorScanResult(
            cargoBoxId, displayName, definitionId, runtime.runtimeId(), String.valueOf(runtime.ownerId()),
            definitionId, snapshot.cargoType(), snapshot.cargoLevel(), Math.sqrt(dx * dx + dy * dy + dz * dz),
            posX, posY, posZ,
            physicsState == null ? 0.0D : physicsState.velX(),
            physicsState == null ? 0.0D : physicsState.velY(),
            physicsState == null ? 0.0D : physicsState.velZ(),
            physicsState == null ? 0.0D : physicsState.angVelX(),
            physicsState == null ? 0.0D : physicsState.angVelY(),
            physicsState == null ? 0.0D : physicsState.angVelZ(),
            physicsState == null ? 0.0D : physicsState.rotX(),
            physicsState == null ? 0.0D : physicsState.rotY(),
            physicsState == null ? 0.0D : physicsState.rotZ(),
            physicsState == null ? 1.0D : physicsState.rotW());
    }
}
