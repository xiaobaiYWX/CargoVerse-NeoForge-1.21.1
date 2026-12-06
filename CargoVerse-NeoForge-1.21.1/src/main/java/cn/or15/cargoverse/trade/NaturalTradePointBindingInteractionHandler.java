package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.menu.NaturalTradePointBindingMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Routes administrative setup gestures before terminal surface controls. */
public final class NaturalTradePointBindingInteractionHandler {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(
        PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND
            || !(event.getEntity() instanceof ServerPlayer player)
            || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return;
        var state = event.getLevel().getBlockState(event.getPos());
        if (!TradePointTerminalBindingService.recognizes(state)) return;
        var terminal = TradePointTerminalBindingService.resolve(player, event.getPos(), state);
        if (terminal == null) return;
        NaturalTradePointBindingMenu.open(player, terminal);
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private NaturalTradePointBindingInteractionHandler() {}
}
