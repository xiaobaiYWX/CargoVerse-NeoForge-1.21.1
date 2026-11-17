package cn.or15.cargoverse.block;

import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Cached local collision pieces of both authored player trade terminal hulls. */
final class PlayerCargoTerminalShapes {
    private static final VoxelShape[][][] CACHE = create();
    static VoxelShape get(PlayerCargoTerminalType type, PlayerCargoTerminalBlock.Part part, Direction facing) {
        return CACHE[type.ordinal()][part.ordinal()][facing.get2DDataValue()];
    }
    private static VoxelShape[][][] create() {
        var parts = PlayerCargoTerminalBlock.Part.values();
        var types = PlayerCargoTerminalType.values();
        var result = new VoxelShape[types.length][parts.length][4];
        for (var type : types) for (var part : parts) for (var facing : Direction.Plane.HORIZONTAL) {
            var local = part.position(BlockPos.ZERO, Direction.NORTH);
            var offset = part.position(BlockPos.ZERO, facing);
            result[type.ordinal()][part.ordinal()][facing.get2DDataValue()] = type == PlayerCargoTerminalType.LOADER
                ? ContainerLoaderShapes.cell(local,offset,facing) : CargoUnloaderShapes.cell(local,offset,facing);
        }
        return result;
    }
    private PlayerCargoTerminalShapes() {}
}
