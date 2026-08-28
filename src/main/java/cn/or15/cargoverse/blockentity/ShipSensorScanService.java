package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoPhysicalState;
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
            CargoContainerInstance instance = repository.findById(indexed.containerId());
            if (instance == null) continue;
            result.add(fromCargo(instance, indexed.entry(), indexed.physicsState(),
                centerX, centerY, centerZ));
        }
        result.sort(Comparator.comparingDouble(ShipSensorScanResult::distance)
            .thenComparingLong(ShipSensorScanResult::shipId));
        return List.copyOf(result);
    }

    private static ShipSensorScanResult fromCargo(CargoContainerInstance asset,
                                                   CargoPhysicalState metadata,
                                                   CargoPhysicsAdapter.CargoPhysicsState physicsState,
                                                   double centerX, double centerY, double centerZ) {
        BlockPos boxCenter = metadata.center();
        double posX = physicsState == null ? boxCenter.getX() + 0.5D : physicsState.posX();
        double posY = physicsState == null ? boxCenter.getY() + 0.5D : physicsState.posY();
        double posZ = physicsState == null ? boxCenter.getZ() + 0.5D : physicsState.posZ();
        double dx = posX - centerX;
        double dy = posY - centerY;
        double dz = posZ - centerZ;
        String definitionId = asset.containerDefinitionId();
        String displayName = asset.container().displayName().isBlank() ? definitionId : asset.container().displayName();
        return new ShipSensorScanResult(
            asset.containerId(), displayName, definitionId, asset.instanceId(), String.valueOf(asset.ownerId()),
            definitionId, asset.hasCargo() ? asset.load().cargoGood() : "none", asset.container().sizeClass(),
            Math.sqrt(dx * dx + dy * dy + dz * dz),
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
