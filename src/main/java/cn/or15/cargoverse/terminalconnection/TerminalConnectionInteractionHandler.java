package cn.or15.cargoverse.terminalconnection;

import cn.or15.cargoverse.menu.NaturalTradePointBindingMenu;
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

/** Routes administrative setup gestures before terminal surface controls. */
public final class TerminalConnectionInteractionHandler {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(
        PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        var state = event.getLevel().getBlockState(event.getPos());
        if (TradePointTerminalBindingService.recognizes(state)
            && event.getEntity() instanceof ServerPlayer player
            && player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
            var terminal = TradePointTerminalBindingService.resolve(player, event.getPos(), state);
            if (terminal == null) return;
            NaturalTradePointBindingMenu.open(player, terminal);
        } else if (event.getEntity().getMainHandItem().is(ModItems.TERMINAL_CONNECTION_TOOL.get())
            && PlayerTradePointBindingService.recognizes(state)) {
            if (event.getEntity() instanceof ServerPlayer player) {
                PlayerTradePointBindingService.use(player, event.getPos(), state);
            }
        } else {
            return;
        }
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private TerminalConnectionInteractionHandler() {}
}
