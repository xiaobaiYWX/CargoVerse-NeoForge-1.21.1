package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.block.PlayerBioPackerBlock;
import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.block.PlayerTradePointBlock;
import cn.or15.cargoverse.block.PlayerTradeVaultReceiverBlock;
import cn.or15.cargoverse.block.PlayerWarehouseInformationCabinetBlock;
import cn.or15.cargoverse.block.PlayerWarehouseTerminalBlock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Physical member resolution only. A terminal is an endpoint, never a shortcut through its footprint. */
public final class PlayerTradeLogisticsEndpoints {
    public static boolean accepts(BlockState state) {
        var block = state.getBlock();
        return block instanceof PlayerBioPackerBlock || block instanceof PlayerTradePointBlock || block instanceof PlayerCargoTerminalBlock
            || block instanceof PlayerWarehouseInformationCabinetBlock || block instanceof PlayerWarehouseTerminalBlock
            || block instanceof PlayerTradeBeaconBlock || block instanceof PlayerTradeVaultReceiverBlock;
    }
    /** Outward normal of the painted inlet, measured at its actual multiblock member. */
    public static boolean connects(BlockState state, Direction outward) {
        if (!outward.getAxis().isHorizontal()) return false;
        var block = state.getBlock();
        if (block instanceof PlayerBioPackerBlock)
            return state.getValue(PlayerBioPackerBlock.PART) == PlayerBioPackerBlock.Part.CONTROLLER
                && outward == state.getValue(PlayerBioPackerBlock.FACING);
        if (block instanceof PlayerTradePointBlock)
            return state.getValue(PlayerTradePointBlock.PART) == PlayerTradePointBlock.Part.BOTTOM_RIGHT
                && outward == state.getValue(PlayerTradePointBlock.FACING).getOpposite();
        if (block instanceof PlayerCargoTerminalBlock terminal) {
            var inlet = terminal.terminalType() == PlayerCargoTerminalType.UNLOADER
                ? PlayerCargoTerminalBlock.Part.BOTTOM_BACK_RIGHT : PlayerCargoTerminalBlock.Part.BOTTOM_BACK_CENTER;
            return state.getValue(PlayerCargoTerminalBlock.PART) == inlet
                && outward == state.getValue(PlayerCargoTerminalBlock.FACING).getOpposite();
        }
        if (block instanceof PlayerWarehouseTerminalBlock)
            return state.getValue(PlayerWarehouseTerminalBlock.PART) == PlayerWarehouseTerminalBlock.Part.BOTTOM_BACK_CENTER
                && outward == state.getValue(PlayerWarehouseTerminalBlock.FACING).getOpposite();
        if (block instanceof PlayerWarehouseInformationCabinetBlock)
            return state.getValue(PlayerWarehouseInformationCabinetBlock.PART) == PlayerWarehouseInformationCabinetBlock.Part.BOTTOM_LEFT
                && outward == state.getValue(PlayerWarehouseInformationCabinetBlock.FACING).getOpposite();
        if (block instanceof PlayerTradeBeaconBlock)
            return state.getValue(PlayerTradeBeaconBlock.PART) == PlayerTradeBeaconBlock.Part.BOTTOM_LEFT
                && outward == state.getValue(PlayerTradeBeaconBlock.FACING).getOpposite();
        if (block instanceof PlayerTradeVaultReceiverBlock)
            return outward == state.getValue(PlayerTradeVaultReceiverBlock.FACING);
        return false;
    }
    /** Bounded footprint, used for approvals even when the connector hits another member. */
    public static List<BlockPos> members(BlockPos root, BlockState state) {
        var block = state.getBlock();
        if (block instanceof PlayerBioPackerBlock) return java.util.Arrays.stream(PlayerBioPackerBlock.Part.values())
            .map(part -> part.position(root, state.getValue(PlayerBioPackerBlock.FACING))).toList();
        if (block instanceof PlayerTradePointBlock) return coreMembers(root, state);
        if (block instanceof PlayerCargoTerminalBlock terminal) return terminal.parts().stream()
            .map(part -> part.position(root, state.getValue(PlayerCargoTerminalBlock.FACING))).toList();
        if (block instanceof PlayerWarehouseTerminalBlock) return java.util.Arrays.stream(PlayerWarehouseTerminalBlock.Part.values())
            .map(part -> part.position(root, state.getValue(PlayerWarehouseTerminalBlock.FACING))).toList();
        if (block instanceof PlayerWarehouseInformationCabinetBlock) return java.util.Arrays.stream(PlayerWarehouseInformationCabinetBlock.Part.values())
            .map(part -> part.position(root, state.getValue(PlayerWarehouseInformationCabinetBlock.FACING))).toList();
        if (block instanceof PlayerTradeBeaconBlock) return java.util.Arrays.stream(PlayerTradeBeaconBlock.Part.values())
            .map(part -> part.position(root, state.getValue(PlayerTradeBeaconBlock.FACING))).toList();
        return List.of(root);
    }
    public static BlockPos controller(BlockPos pos, BlockState state) {
        var block = state.getBlock();
        if (block instanceof PlayerBioPackerBlock) return PlayerBioPackerBlock.controllerPosition(pos, state);
        if (block instanceof PlayerTradePointBlock) return PlayerTradePointBlock.controllerPosition(pos, state);
        if (block instanceof PlayerCargoTerminalBlock) return PlayerCargoTerminalBlock.controllerPosition(pos, state);
        if (block instanceof PlayerWarehouseTerminalBlock) return PlayerWarehouseTerminalBlock.controllerPosition(pos, state);
        if (block instanceof PlayerWarehouseInformationCabinetBlock) return PlayerWarehouseInformationCabinetBlock.controllerPosition(pos, state);
        if (block instanceof PlayerTradeBeaconBlock) return PlayerTradeBeaconBlock.controllerPosition(pos, state);
        return pos;
    }
    public static BlockEntity resolve(ServerLevel level, BlockPos pos) {
        if (!loaded(level, pos) || !PlayerTradeFacilityAccess.isStatic(level, pos)) return null;
        var state = level.getBlockState(pos);
        if (!accepts(state)) return null;
        var root = controller(pos, state);
        if (!loaded(level, root) || !PlayerTradeFacilityAccess.isStatic(level, root)) return null;
        return level.getBlockEntity(root);
    }
    public static List<BlockPos> coreMembers(BlockPos pos, BlockState state) {
        Direction facing = state.getValue(PlayerTradePointBlock.FACING);
        return java.util.Arrays.stream(PlayerTradePointBlock.Part.values()).map(part -> part.position(pos, facing)).toList();
    }
    public static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4);
    }
    private PlayerTradeLogisticsEndpoints() {}
}
