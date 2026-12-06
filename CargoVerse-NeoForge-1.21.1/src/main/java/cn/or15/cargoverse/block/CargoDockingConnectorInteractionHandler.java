package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.CargoDockingPortBlockEntity;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class CargoDockingConnectorInteractionHandler {
    private CargoDockingConnectorInteractionHandler() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide
            || !event.getEntity().isShiftKeyDown()
            || !event.getEntity().getMainHandItem().isEmpty()
            || !event.getEntity().getOffhandItem().isEmpty()
            || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof CargoDockingConnectorBlock)
            || !(event.getLevel().getBlockEntity(event.getPos()) instanceof CargoDockingPortBlockEntity)) {
            return;
        }

        CargoDockingConnectorBlock.openFrequencyMenu(event.getLevel(), event.getPos(), event.getEntity());
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }
}
