package cn.or15.cargoverse.cargo;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

public final class CargoProtectionHandler {
    private CargoProtectionHandler() {
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (isCargoBlock(event.getLevel(), event.getPos())
            && !canBypassProtection(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (isCargoBlock(event.getLevel(), event.getPos())
            && !canBypassProtection(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        // Inspection must run before cargo protection cancels block and item use.
        // One handler owns both paths; event subscriber registration order cannot suppress the PDA.
        if (CargoInfoAccess.isHoldingPda(event.getEntity())) {
            boolean opened = event.getLevel().isClientSide;
            if (event.getEntity() instanceof ServerPlayer player) {
                opened = CargoInspectionService.open(player, event.getPos());
            }
            event.setCanceled(true);
            event.setCancellationResult(opened
                ? InteractionResult.sidedSuccess(event.getLevel().isClientSide) : InteractionResult.FAIL);
            return;
        }
        if (event.getLevel().isClientSide
            || canBypassProtection(event.getEntity())
            || !isCargoBlock(event.getLevel(), event.getPos())) {
            return;
        }
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide
            || canBypassProtection(event.getEntity())
            || !isCargoBlock(event.getLevel(), event.getPos())) {
            return;
        }
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (CargoInfoAccess.isHoldingPda(event.getEntity())) return;
        if (event.getLevel().isClientSide || canBypassProtection(event.getEntity())) {
            return;
        }
        HitResult hit = event.getEntity().pick(event.getEntity().blockInteractionRange(), 1.0F, false);
        if (!(hit instanceof BlockHitResult blockHit)
            || !isCargoBlock(event.getLevel(), blockHit.getBlockPos())) {
            return;
        }
        event.setCancellationResult(InteractionResult.FAIL);
        event.setCanceled(true);
    }

    public static boolean canBypassProtection(Entity entity) {
        return entity instanceof ServerPlayer player
            && CargoVerseAdminModeSavedData.get(player.serverLevel()).isEnabled(player.getUUID());
    }

    public static boolean canBypassProtection(Player player) {
        return player instanceof ServerPlayer serverPlayer
            && CargoVerseAdminModeSavedData.get(serverPlayer.serverLevel()).isEnabled(serverPlayer.getUUID());
    }

    public static boolean isCargoBlock(ServerLevel level, BlockPos pos) {
        return isCargoBlock((LevelAccessor) level, pos);
    }

    public static boolean isCargoBlock(LevelAccessor level, BlockPos pos) {
        if (level instanceof ServerSubLevel subLevel) {
            return subLevel.getUserDataTag() != null
                && subLevel.getUserDataTag().contains("VsTradeCargoBoxId");
        }
        if (!(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        return pos != null && CargoInstanceRepository.get(serverLevel).findAt(pos) != null;
    }
}
