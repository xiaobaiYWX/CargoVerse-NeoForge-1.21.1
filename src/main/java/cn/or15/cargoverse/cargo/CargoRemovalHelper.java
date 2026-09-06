package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public final class CargoRemovalHelper {
    private CargoRemovalHelper() {
    }

    /** Accept deletion of the entire asset, retaining physical identity until deletion succeeds. */
    public static void request(ServerLevel callerLevel, long containerId) {
        enqueue(callerLevel, containerId);
        remove(callerLevel, containerId);
    }

    public static void enqueue(ServerLevel callerLevel, long containerId) {
        CargoInstanceRepository.get(callerLevel).queuePhysicalRemoval(containerId);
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

        // The repository is server-wide: never use the caller's dimension for physical deletion.
        level = targetLevel(level.getServer(), entry);
        if (level == null) return false;
        repository = CargoInstanceRepository.get(level);

        if (!entry.physicsProvider().isBlank()) {
            if (!CargoPhysicsAdapters.current().removeContainer(level, cargoBoxId, entry)) return false;
            repository.remove(cargoBoxId);
            return true;
        }

        BlockPos origin = entry.origin();
        if (entry.sizeX() <= 0 || entry.sizeY() <= 0 || entry.sizeZ() <= 0
            || (long) entry.sizeX() * entry.sizeY() > 65_536L / entry.sizeZ()) return false;
        for (int x = 0; x < entry.sizeX(); x++) {
            for (int y = 0; y < entry.sizeY(); y++) {
                for (int z = 0; z < entry.sizeZ(); z++) {
                    BlockPos pos = origin.offset(x, y, z);
                    if (!level.getBlockState(pos).isAir()
                        && !level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)) {
                        return false;
                    }
                }
            }
        }
        repository.remove(cargoBoxId);
        return true;
    }

    public static ServerLevel targetLevel(MinecraftServer server, CargoPhysicalState physical) {
        ResourceKey<Level> key = dimensionKey(physical == null ? null : physical.dimensionId());
        return key == null ? null : server.getLevel(key);
    }

    static ResourceKey<Level> dimensionKey(String dimensionId) {
        if (dimensionId == null || dimensionId.isBlank()) return null;
        ResourceLocation id = ResourceLocation.tryParse(dimensionId);
        return id == null ? null : ResourceKey.create(Registries.DIMENSION, id);
    }
}
