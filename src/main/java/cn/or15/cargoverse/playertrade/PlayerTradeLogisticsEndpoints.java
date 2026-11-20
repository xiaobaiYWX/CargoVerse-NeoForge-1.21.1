package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.AutomaticCargoUnloaderBlock;
import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.block.EnclosureCoreBlock;
import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.block.PlayerTradePointBlock;
import cn.or15.cargoverse.block.LogisticsTunnelEntranceBlock;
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
        return block instanceof EnclosureCoreBlock || block instanceof PlayerTradePointBlock || block instanceof PlayerCargoTerminalBlock
            || block instanceof PlayerWarehouseInformationCabinetBlock || block instanceof PlayerWarehouseTerminalBlock
            || block instanceof PlayerTradeBeaconBlock || block instanceof LogisticsTunnelEntranceBlock;
    }
    public static boolean connects(BlockState state,Direction outward) {
        return outward.getAxis().isHorizontal()&&state.getBlock() instanceof LogisticsTunnelEntranceBlock
            &&outward==state.getValue(LogisticsTunnelEntranceBlock.FACING);
    }
    /** Outward normal of the painted adapter socket; terminals do not connect to pipes directly. */
    public static boolean mountsEntrance(BlockState state, Direction outward) {
        if (!outward.getAxis().isHorizontal()) return false;
        var block = state.getBlock();
        if (block instanceof PlayerCargoTerminalBlock terminal) {
            boolean mirrored = terminal.terminalType() == PlayerCargoTerminalType.LOADER;
            var member = mirrored ? PlayerCargoTerminalBlock.Part.BOTTOM_BACK_RIGHT : PlayerCargoTerminalBlock.Part.BOTTOM_BACK_LEFT;
            var facing = state.getValue(PlayerCargoTerminalBlock.FACING);
            return state.getValue(PlayerCargoTerminalBlock.PART) == member
                && outward == (mirrored ? facing.getClockWise() : facing.getCounterClockWise());
        }
        if (block instanceof PlayerWarehouseTerminalBlock)
            return state.getValue(PlayerWarehouseTerminalBlock.PART) == PlayerWarehouseTerminalBlock.Part.BOTTOM_BACK_CENTER
                && outward == state.getValue(PlayerWarehouseTerminalBlock.FACING).getOpposite();
        if (block instanceof AutomaticCargoUnloaderBlock)
            return !state.getValue(AutomaticCargoUnloaderBlock.AUXILIARY)
                && outward == state.getValue(AutomaticCargoUnloaderBlock.FACING);
        if (block instanceof EnclosureCoreBlock) return EnclosureCoreBlock.storageSocket(state,outward);
        return false;
    }
    /** Bounded footprint, used for approvals even when the connector hits another member. */
    public static List<BlockPos> members(BlockPos root, BlockState state) {
        var block = state.getBlock();
        if (block instanceof EnclosureCoreBlock) return java.util.Arrays.stream(EnclosureCoreBlock.Part.values())
            .map(part->part.position(root,state.getValue(EnclosureCoreBlock.FACING))).toList();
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
        if (block instanceof EnclosureCoreBlock) return EnclosureCoreBlock.controllerPosition(pos,state);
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
        // hasChunk also reports a chunk whose FULL completion callback is still running.
        // Only getChunkNow guarantees that subsequent world reads will not wait on it.
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }
    private PlayerTradeLogisticsEndpoints() {}
}
