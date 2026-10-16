package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.block.NavigationGuideBlock;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Vanilla otherwise bypasses block interaction while sneaking with an item in hand. */
public final class NavigationGuideInteractionHandler {
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getEntity().isShiftKeyDown() || event.getEntity().isSpectator()
            || !(event.getLevel().getBlockState(event.getPos()).getBlock() instanceof NavigationGuideBlock)) return;
        NavigationGuideBlock.openSettings(event.getLevel(), event.getPos(), event.getEntity());
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }

    private NavigationGuideInteractionHandler() {}
}
