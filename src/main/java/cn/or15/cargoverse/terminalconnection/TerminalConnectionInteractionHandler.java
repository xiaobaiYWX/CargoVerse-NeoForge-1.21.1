package cn.or15.cargoverse.terminalconnection;

import cn.or15.cargoverse.playertrade.PlayerTradePointBindingService;
import cn.or15.cargoverse.registry.ModItems;
import cn.or15.cargoverse.trade.TradePointTerminalBindingService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Gives the connection tool priority over terminal surface controls. */
public final class TerminalConnectionInteractionHandler {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(
        PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND
            || !event.getEntity().getMainHandItem().is(
                ModItems.TERMINAL_CONNECTION_TOOL.get())) return;
        var state = event.getLevel().getBlockState(event.getPos());
        boolean playerTerminal = PlayerTradePointBindingService.recognizes(state);
        boolean regularTerminal = TradePointTerminalBindingService.recognizes(state);
        if (!playerTerminal && !regularTerminal) return;
        if (!event.getLevel().isClientSide
            && event.getEntity() instanceof ServerPlayer player) {
            if (playerTerminal) {
                PlayerTradePointBindingService.use(player, event.getPos(), state);
            } else {
                TradePointTerminalBindingService.use(player, event.getPos(), state);
            }
        }
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private TerminalConnectionInteractionHandler() {}
}
