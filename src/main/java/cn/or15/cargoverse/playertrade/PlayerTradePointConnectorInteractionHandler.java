package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Gives the connector priority over terminal surface controls. */
public final class PlayerTradePointConnectorInteractionHandler {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(
        PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND
            || !event.getEntity().getMainHandItem().is(
                ModItems.PLAYER_TRADE_POINT_CONNECTOR.get())) return;
        var state = event.getLevel().getBlockState(event.getPos());
        if (!PlayerTradePointBindingService.recognizes(state)) return;
        if (!event.getLevel().isClientSide
            && event.getEntity() instanceof ServerPlayer player) {
            PlayerTradePointBindingService.use(player, event.getPos(), state);
        }
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private PlayerTradePointConnectorInteractionHandler() {}
}
