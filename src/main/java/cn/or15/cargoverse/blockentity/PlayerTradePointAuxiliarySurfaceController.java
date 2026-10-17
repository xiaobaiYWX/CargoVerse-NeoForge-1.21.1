package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerWarehouseTerminalBlock;
import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.block.PlayerWarehouseInformationCabinetBlock;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseTerminalWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerTradeBeaconSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerTradeBeaconWorldUi;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseInformationCabinetSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerWarehouseInformationCabinetWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** World UI integration shared by the warehouse terminal and beacon tower. */
public abstract class PlayerTradePointAuxiliarySurfaceController
    extends BlockEntity implements WorldUiController {
    protected PlayerTradePointAuxiliarySurfaceController(BlockEntityType<?> type,
        BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public abstract long uiRevision();

    @Override public boolean isWorldUiStructureValid() {
        if (level == null) return false;
        BlockState state = getBlockState();
        if (state.getBlock() instanceof PlayerTradeBeaconBlock) {
            return PlayerTradeBeaconBlock.isComplete(level, worldPosition,
                state);
        }
        if (state.getBlock() instanceof PlayerWarehouseInformationCabinetBlock) {
            return PlayerWarehouseInformationCabinetBlock.isComplete(level,
                worldPosition, state);
        }
        return state.getBlock() instanceof PlayerWarehouseTerminalBlock
            && PlayerWarehouseTerminalBlock.isComplete(level, worldPosition,
                state);
    }

    @Override public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        BlockState state = getBlockState();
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
        Direction facing = state.hasProperty(PlayerWarehouseTerminalBlock.FACING)
            ? state.getValue(PlayerWarehouseTerminalBlock.FACING)
            : Direction.NORTH;
        double requestedUnits = this instanceof PlayerTradePointAuxiliaryBlockEntity terminal
            ? terminal.warehouseRequestedUnits() : 1.0D;
        return WorldUiTargetCache.snapshot(this,
            PlayerWarehouseTerminalWorldUi.DEFINITION_ID, uiRevision(), requestedUnits,
            () -> PlayerWarehouseTerminalSurfaces.create(worldPosition, facing, requestedUnits));
    }
}
