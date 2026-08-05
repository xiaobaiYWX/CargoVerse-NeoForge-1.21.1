package cn.or15.vstrade.cargo;

import cn.or15.vstrade.physics.CargoPhysicsAdapters;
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

        CargoBoxSavedData metadata = CargoBoxSavedData.get(level);
        CargoBoxSavedData.CargoBoxEntry entry = metadata == null ? null : metadata.get(cargoBoxId);
        if (entry == null) {
            return false;
        }

        if (CargoPhysicsAdapters.current().removeCargoBox(level, cargoBoxId, entry)) {
            metadata.clear(cargoBoxId);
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
        metadata.clear(cargoBoxId);
        return true;
    }
}
