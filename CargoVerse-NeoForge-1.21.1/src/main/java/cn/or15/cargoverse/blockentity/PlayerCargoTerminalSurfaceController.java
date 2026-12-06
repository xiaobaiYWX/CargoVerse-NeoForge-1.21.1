package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.terminal.PlayerCargoUnloaderSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerContainerLoaderSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerCargoTerminalWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** World-UI-only integration layer kept independent from container menus. */
public abstract class PlayerCargoTerminalSurfaceController extends BlockEntity
    implements WorldUiController {
    protected PlayerCargoTerminalSurfaceController(BlockEntityType<?> type,
                                                   BlockPos pos,
                                                   BlockState state) {
        super(type, pos, state);
    }

    public abstract PlayerCargoTerminalType terminalType();
    public abstract long uiRevision();
    public abstract double requestedUnits();

    @Override public boolean isWorldUiInteractionAllowed(
        net.minecraft.server.level.ServerPlayer player) {
        return cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess
            .requireStatic(player, worldPosition);
    }

    @Override public boolean isWorldUiStructureValid() {
        return level != null && PlayerCargoTerminalBlock.isComplete(level,
            worldPosition, getBlockState());
    }

    @Override public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        BlockState state = getBlockState();
        Direction facing = state.hasProperty(PlayerCargoTerminalBlock.FACING)
            ? state.getValue(PlayerCargoTerminalBlock.FACING) : Direction.NORTH;
        return WorldUiTargetCache.snapshot(this,
            PlayerCargoTerminalWorldUi.definitionId(terminalType()), uiRevision(), requestedUnits(),
            () -> terminalType() == PlayerCargoTerminalType.LOADER
                ? PlayerContainerLoaderSurfaces.create(worldPosition, facing,
                    requestedUnits())
                : PlayerCargoUnloaderSurfaces.create(worldPosition, facing,
                    requestedUnits()));
    }
}
