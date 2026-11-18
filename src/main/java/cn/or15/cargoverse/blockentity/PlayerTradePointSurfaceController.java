package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.PlayerTradePointBlock;
import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.WorldUiTargetSnapshot;
import cn.or15.cargoverse.worldui.WorldUiTargetCache;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointSurfaces;
import cn.or15.cargoverse.worldui.terminal.PlayerTradePointWorldUi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** World-surface integration kept outside the core's domain authority. */
public abstract class PlayerTradePointSurfaceController extends BlockEntity
    implements WorldUiController {
    protected PlayerTradePointSurfaceController(BlockEntityType<?> type,
                                                BlockPos pos,
                                                BlockState state) {
        super(type, pos, state);
    }

    public abstract long uiRevision();
    public abstract boolean enableFromWorldUi(ServerPlayer player);
    public abstract boolean pauseFromWorldUi(ServerPlayer player);
    public abstract boolean ejectSettlementFromWorldUi(ServerPlayer player);
    public abstract boolean openPermissionsFromWorldUi(ServerPlayer player);

    @Override public boolean isWorldUiInteractionAllowed(ServerPlayer player) {
        return this instanceof PlayerTradePointBlockEntity core
            && cn.or15.cargoverse.playertrade.PlayerTradeFacilityAccess.requireStatic(player, worldPosition);
    }

    @Override public boolean isWorldUiStructureValid() {
        return level != null && PlayerTradePointBlock.isComplete(level,
            worldPosition, getBlockState());
    }

    @Override public WorldUiTargetSnapshot worldUiTargetSnapshot() {
        BlockState state = getBlockState();
        Direction facing = state.hasProperty(PlayerTradePointBlock.FACING)
            ? state.getValue(PlayerTradePointBlock.FACING) : Direction.NORTH;
        return WorldUiTargetCache.snapshot(this,
            PlayerTradePointWorldUi.DEFINITION_ID, uiRevision(), 0,
            () -> PlayerTradePointSurfaces.create(worldPosition, facing));
    }
}
