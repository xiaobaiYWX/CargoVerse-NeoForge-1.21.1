package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.block.PlayerWarehouseInformationCabinetBlock;
import cn.or15.cargoverse.block.PlayerWarehouseTerminalBlock;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.terminal.PlayerTradeBeaconSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerTradeBeaconWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseInformationCabinetSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseInformationCabinetWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** World UI integration for the public cabinet, management warehouse and beacon. */
public abstract class PlayerTradePointAuxiliarySurfaceController
    extends BlockEntity implements WorldUiController {
    protected PlayerTradePointAuxiliarySurfaceController(BlockEntityType<?> type,
        BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public abstract long uiRevision();

    @Override public boolean isWorldUiInteractionAllowed(
        net.minecraft.server.level.ServerPlayer player) {
        if (this instanceof PlayerTradePointAuxiliaryBlockEntity terminal && terminal.isWarehouseTerminal())
            return terminal.requireWarehouseAccess(player);
        return cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess
            .requireStatic(player, worldPosition);
    }

    @Override public boolean isWorldUiStructureValid() {
        if (level == null) return false;
        BlockState state = getBlockState();
        if (state.getBlock() instanceof PlayerWarehouseTerminalBlock) {
            return PlayerWarehouseTerminalBlock.isComplete(level, worldPosition, state);
        }
        if (state.getBlock() instanceof PlayerTradeBeaconBlock) {
            return PlayerTradeBeaconBlock.isComplete(level, worldPosition,
                state);
        }
        if (state.getBlock() instanceof PlayerWarehouseInformationCabinetBlock) {
            return PlayerWarehouseInformationCabinetBlock.isComplete(level,
                worldPosition, state);
        }
        return false;
    }

    @Override public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        BlockState state = getBlockState();
        if (state.getBlock() instanceof PlayerWarehouseTerminalBlock
            && this instanceof PlayerTradePointAuxiliaryBlockEntity terminal) {
            return WorldUiTargetCache.snapshot(this,
                PlayerWarehouseTerminalWorldUi.DEFINITION_ID,
                uiRevision(), (long) terminal.warehouseRequestedUnits(),
                () -> PlayerWarehouseTerminalSurfaces.create(
                    worldPosition, state.getValue(PlayerWarehouseTerminalBlock.FACING),
                    terminal.warehouseRequestedUnits()));
        }
        if (state.getBlock() instanceof PlayerTradeBeaconBlock) {
            Direction facing = state.getValue(PlayerTradeBeaconBlock.FACING);
            return WorldUiTargetCache.snapshot(this,
                PlayerTradeBeaconWorldUi.DEFINITION_ID, uiRevision(), 0,
                () -> PlayerTradeBeaconSurfaces.create(worldPosition, facing));
        }
        if (state.getBlock() instanceof PlayerWarehouseInformationCabinetBlock) {
            Direction facing = state.getValue(
                PlayerWarehouseInformationCabinetBlock.FACING);
            return WorldUiTargetCache.snapshot(this,
                PlayerWarehouseInformationCabinetWorldUi.DEFINITION_ID, uiRevision(), 0,
                () -> PlayerWarehouseInformationCabinetSurfaces.create(
                    worldPosition, facing));
        }
        throw new IllegalStateException("Unsupported auxiliary terminal");
    }
}
