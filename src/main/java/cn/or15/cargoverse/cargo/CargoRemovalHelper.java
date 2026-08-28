package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class CargoRemovalHelper {
    private CargoRemovalHelper() {
    }

    public static boolean remove(ServerLevel level, long cargoBoxId) {
        if (level == null || cargoBoxId <= 0L) {
            return false;
        }

        CargoInstanceRepository repository = CargoInstanceRepository.get(level);
        CargoContainerInstance instance = repository.findById(cargoBoxId);
        CargoPhysicalState entry = instance == null ? null : instance.physical();
        if (instance == null) return true;
        if (entry == null) {
            repository.remove(cargoBoxId);
            return true;
        }

        if (CargoPhysicsAdapters.current().removeContainer(level, cargoBoxId, entry)) {
            repository.remove(cargoBoxId);
            return true;
        }

        if (entry.physicsProvider() != null && !entry.physicsProvider().isBlank()) {
            return false;
        }

        BlockPos origin = entry.origin() == null ? BlockPos.ZERO : entry.origin();
        for (int x = 0; x < Math.max(0, entry.sizeX()); x++) {
            for (int y = 0; y < Math.max(0, entry.sizeY()); y++) {
                for (int z = 0; z < Math.max(0, entry.sizeZ()); z++) {
                    BlockPos pos = origin.offset(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
        repository.remove(cargoBoxId);
        return true;
    }
}
