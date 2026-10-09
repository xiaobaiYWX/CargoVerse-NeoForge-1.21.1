package cn.or15.cargoverse.ship;

import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Server-side obstruction check shared by every locator-backed cargo spawn. */
public final class CargoSpawnAreaValidator {
    private CargoSpawnAreaValidator() {
    }

    /**
     * Resolves the exact template volume whose bottom-face center is anchored
     * at {@code bottomCenter}. For even template widths, the anchor belongs to
     * the positive half and the extra block extends toward the negative axis.
     */
    public static BlockVolume templateVolume(BlockPos bottomCenter,
                                             Vec3i templateSize) {
        if (bottomCenter == null || !validSize(templateSize)) {
            return BlockVolume.INVALID;
        }
        BlockPos origin = bottomCenter.offset(-templateSize.getX() / 2, 0,
            -templateSize.getZ() / 2);
        return new BlockVolume(origin, templateSize);
    }

    public static Result validateTemplate(ServerLevel level,
                                          BlockPos bottomCenter,
                                          Vec3i templateSize) {
        BlockVolume volume = templateVolume(bottomCenter, templateSize);
        return validate(level, volume.origin(), volume.size());
    }

    public static Result validate(ServerLevel level, BlockPos origin,
                                  Vec3i size) {
        if (level == null || origin == null || !validSize(size)) {
            return new Result(Status.INVALID_AREA, BlockPos.ZERO,
                Component.empty());
        }
        BlockPos end = origin.offset(size.getX() - 1, size.getY() - 1,
            size.getZ() - 1);
        for (BlockPos pos : BlockPos.betweenClosed(origin, end)) {
            if (!level.isInWorldBounds(pos)
                || !level.getWorldBorder().isWithinBounds(pos)) {
                return new Result(Status.OUT_OF_BOUNDS, pos.immutable(),
                    Component.empty());
            }
        }
        for (int chunkX = origin.getX() >> 4;
             chunkX <= end.getX() >> 4; chunkX++) {
            for (int chunkZ = origin.getZ() >> 4;
                 chunkZ <= end.getZ() >> 4; chunkZ++) {
                if (!level.getChunkSource().hasChunk(chunkX, chunkZ)) {
                    return new Result(Status.UNLOADED, origin,
                        Component.empty());
                }
            }
        }
        if (CargoPhysicsAdapters.current().hasPhysicsStructureInArea(level,
            origin, size)) {
            return new Result(Status.PHYSICS_STRUCTURE, origin,
                Component.empty());
        }
        for (BlockPos pos : BlockPos.betweenClosed(origin, end)) {
            BlockState state = level.getBlockState(pos);
            if (!state.isAir()) {
                return new Result(Status.BLOCKED, pos.immutable(),
                    state.getBlock().getName());
            }
        }
        return Result.CLEAR;
    }

    private static boolean validSize(Vec3i size) {
        return size != null && size.getX() > 0 && size.getY() > 0
            && size.getZ() > 0;
    }

    public enum Status {
        CLEAR,
        INVALID_AREA,
        UNLOADED,
        OUT_OF_BOUNDS,
        PHYSICS_STRUCTURE,
        BLOCKED
    }

    public record Result(Status status, BlockPos obstructionPosition,
                         Component obstructionName) {
        private static final Result CLEAR = new Result(Status.CLEAR,
            BlockPos.ZERO, Component.empty());

        public Result {
            status = status == null ? Status.INVALID_AREA : status;
            obstructionPosition = obstructionPosition == null
                ? BlockPos.ZERO : obstructionPosition.immutable();
            obstructionName = obstructionName == null
                ? Component.empty() : obstructionName;
        }

        public boolean clear() {
            return status == Status.CLEAR;
        }

        public String failureCode() {
            return switch (status) {
                case PHYSICS_STRUCTURE -> "spawn_area_physics_structure";
                case BLOCKED -> "spawn_area_blocked";
                case UNLOADED -> "spawn_area_unloaded";
                case OUT_OF_BOUNDS -> "spawn_area_out_of_bounds";
                case INVALID_AREA -> "spawn_area_invalid";
                case CLEAR -> "";
            };
        }

        public Component message() {
            if (status == Status.CLEAR) return Component.empty();
            if (status == Status.BLOCKED) {
                return Component.translatable(
                    "message.cargoverse.cargo_spawn.spawn_area_blocked",
                    obstructionName, obstructionPosition.getX(),
                    obstructionPosition.getY(), obstructionPosition.getZ());
            }
            return Component.translatable(
                "message.cargoverse.cargo_spawn." + failureCode());
        }
    }

    public record BlockVolume(BlockPos origin, Vec3i size) {
        private static final BlockVolume INVALID = new BlockVolume(
            BlockPos.ZERO, Vec3i.ZERO);

        public BlockVolume {
            origin = origin == null ? BlockPos.ZERO : origin.immutable();
            size = size == null ? Vec3i.ZERO : size;
        }

        public BlockPos end() {
            if (!validSize(size)) return origin;
            return origin.offset(size.getX() - 1, size.getY() - 1,
                size.getZ() - 1);
        }
    }
}
