package cn.or15.vstrade.cargo;

import cn.or15.vstrade.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class CargoProtectionHandler {
    private CargoProtectionHandler() {
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        if (isCargoBlock(level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        if (isCargoBlock(level, event.getPos()) || touchesCargoBlock(level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!event.getItemStack().is(Items.SLIME_BALL)) {
            return;
        }

        if (isCargoBlock(level, event.getPos()) || touchesCargoBlock(level, event.getPos())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    private static boolean isCargoBlock(ServerLevel level, BlockPos pos) {
        CargoBoxSavedData metadata = CargoBoxSavedData.get(level);
        return CargoPhysicsAdapters.current().findCargoBoxAt(level, metadata, pos) != null;
    }

    private static boolean touchesCargoBlock(ServerLevel level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (isCargoBlock(level, pos.relative(direction))) {
                return true;
            }
        }
        return false;
    }
}
