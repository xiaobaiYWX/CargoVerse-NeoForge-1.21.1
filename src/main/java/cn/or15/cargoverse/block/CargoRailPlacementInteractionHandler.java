package cn.or15.cargoverse.block;

import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.blockentity.CargoRailBlockEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Prevents BlockItem fallback placement when an existing rail starts a connection session. */
public final class CargoRailPlacementInteractionHandler {
    private CargoRailPlacementInteractionHandler() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        var state = event.getLevel().getBlockState(event.getPos());
        boolean centerBlock = state.getBlock() instanceof CargoRailBlock;
        boolean sideBlock = state.getBlock() instanceof CargoRailSideBlock;
        if (!centerBlock && !sideBlock) return;

        // Create's wrench behaviour can consume crouch-use before Block#useItemOn.
        // Handle connection clearing at the event boundary on both logical sides.
        if (event.getEntity().isShiftKeyDown()
            && CargoRailBlock.isCreateWrench(event.getEntity().getMainHandItem())) {
            var centerPos = sideBlock ? CargoRailSideBlock.center(event.getPos(), state) : event.getPos();
            var centerState = event.getLevel().getBlockState(centerPos);
            if (!(event.getLevel().getBlockEntity(centerPos) instanceof CargoRailBlockEntity rail)
                || !rail.hasPath()) return;
            CargoRailBlock.clearNodeConnections(event.getLevel(), centerPos, centerState);
            event.setUseBlock(TriState.FALSE);
            event.setUseItem(TriState.FALSE);
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        if (event.getLevel().isClientSide
            || !event.getEntity().getMainHandItem().is(ModItems.CARGO_RAIL.get())) return;
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }
}
