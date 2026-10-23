package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.block.PlayerTradeAreaMarkerBlock;
import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.block.PlayerTradePointBlock;
import cn.or15.cargoverse.block.PlayerWarehouseInformationCabinetBlock;
import cn.or15.cargoverse.block.PlayerWarehouseTerminalBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Enforces player-terminal ownership even for instant creative breaking. */
public final class PlayerTradeTerminalProtectionHandler {
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)
            || !(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
            || !PlayerTradeFacilityAccess.isFacility(level.getBlockState(event.getPos()))) return;
        // Sneaking with a block places an adjacent block, not a facility operation.
        if (player.isShiftKeyDown() && player.getItemInHand(event.getHand()).getItem()
            instanceof net.minecraft.world.item.BlockItem) return;
        if (PlayerTradeFacilityAccess.requireStatic(player, event.getPos())) return;
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (denyTunnel(level, event.getPos(), event.getPlayer())) { event.setCanceled(true); return; }
        BlockEntity target = resolve(level, event.getPos(),
            level.getBlockState(event.getPos()));
        if (target == null) return;

        String denial = denialReason(target, event.getPlayer().getUUID());
        if (denial == null) return;
        event.setCanceled(true);
        deny(event.getPlayer(), denial);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (denyTunnel(level, event.getPos(), event.getEntity())) { event.setCanceled(true); return; }
        BlockEntity target = resolve(level, event.getPos(),
            level.getBlockState(event.getPos()));
        if (target == null) return;
        String denial = denialReason(target, event.getEntity().getUUID());
        if (denial == null) return;
        event.setCanceled(true);
        deny(event.getEntity(), denial);
    }

    private static void deny(net.minecraft.world.entity.player.Player player,
                             String reason) {
        player.displayClientMessage(Component.translatable(
            "message.cargoverse.player_trade_terminal." + reason), true);
    }
    private static boolean denyTunnel(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.Player player) {
        if (!(level.getBlockState(pos).getBlock() instanceof cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock)) return false;
        var coreId = PlayerTradeLogisticsNetwork.get(level).ownerAt(pos);
        var owner = PlayerTradePointSavedData.get(level).ownerOf(coreId);
        if (owner == null || owner.equals(player.getUUID())) return false;
        deny(player, "owner_only"); return true;
    }

    private static String denialReason(BlockEntity target, UUID playerId) {
        if (target instanceof PlayerTradePointBlockEntity core) {
            if (core.hasOwner() && !core.ownerId().equals(playerId)) return "owner_only";
            return null;
        }
        if (!(target instanceof PlayerTradePointBoundComponent component)) {
            return null;
        }
        UUID ownerId = component.ownerId();
        return ownerId != null && !ownerId.equals(playerId)
            ? "owner_only" : null;
    }

    private static BlockEntity resolve(ServerLevel level, BlockPos pos,
                                       BlockState state) {
        BlockPos controller;
        if (state.getBlock() instanceof PlayerTradePointBlock) {
            controller = PlayerTradePointBlock.controllerPosition(pos, state);
        } else if (state.getBlock() instanceof PlayerCargoTerminalBlock) {
            controller = PlayerCargoTerminalBlock.controllerPosition(pos,
                state);
        } else if (state.getBlock()
            instanceof PlayerWarehouseInformationCabinetBlock) {
            controller = PlayerWarehouseInformationCabinetBlock
                .controllerPosition(pos, state);
        } else if (state.getBlock() instanceof PlayerWarehouseTerminalBlock) {
            controller = PlayerWarehouseTerminalBlock.controllerPosition(pos, state);
        } else if (state.getBlock() instanceof PlayerTradeBeaconBlock) {
            controller = PlayerTradeBeaconBlock.controllerPosition(pos,
                state);
        } else if (state.getBlock() instanceof cn.or15.cargoverse.block.PlayerTradeVaultReceiverBlock) {
            controller = pos;
        } else if (state.getBlock() instanceof PlayerTradeAreaMarkerBlock) {
            controller = pos;
        } else {
            return null;
        }
        return level.getBlockEntity(controller);
    }

    private PlayerTradeTerminalProtectionHandler() {}
}
