package cn.or15.vstrade.cargo;

import cn.or15.vstrade.registry.ModBlocks;
import net.minecraft.world.level.block.state.BlockState;

public final class CargoBallastMarkerResolver {
    private CargoBallastMarkerResolver() {
    }

    public static BlockState resolve(BlockState state, double extraMass) {
        if (state == null || !state.is(ModBlocks.BALLAST_BLOCK_MARKER.get())) return state;
        return switch ((int) Math.round(extraMass)) {
            case 5 -> ModBlocks.BALLAST_BLOCK_5KPS.get().defaultBlockState();
            case 10 -> ModBlocks.BALLAST_BLOCK_10KPS.get().defaultBlockState();
            case 15 -> ModBlocks.BALLAST_BLOCK_15KPS.get().defaultBlockState();
            case 20 -> ModBlocks.BALLAST_BLOCK_20KPS.get().defaultBlockState();
            case 25 -> ModBlocks.BALLAST_BLOCK_25KPS.get().defaultBlockState();
            default -> ModBlocks.BALLAST_BLOCK_MARKER.get().defaultBlockState();
        };
    }
}
