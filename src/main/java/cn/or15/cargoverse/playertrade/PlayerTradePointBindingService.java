package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.block.PlayerTradeAreaMarkerBlock;
import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.block.PlayerTradePointBlock;
import cn.or15.cargoverse.block.PlayerWarehouseInformationCabinetBlock;
import cn.or15.cargoverse.block.PlayerWarehouseTerminalBlock;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradeAreaMarkerBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.terminalconnection.TerminalConnectionSessionService;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Server authority for connector selection, binding and unbinding. */
public final class PlayerTradePointBindingService {
    public static boolean recognizes(BlockState state) {
        return state.getBlock() instanceof PlayerTradePointBlock
            || state.getBlock() instanceof PlayerCargoTerminalBlock
            || state.getBlock()
                instanceof PlayerWarehouseInformationCabinetBlock
            || state.getBlock() instanceof PlayerWarehouseTerminalBlock
            || state.getBlock() instanceof PlayerTradeBeaconBlock
            || state.getBlock() instanceof PlayerTradeAreaMarkerBlock
            || state.getBlock() instanceof cn.or15.cargoverse.block.PlayerTradeVaultReceiverBlock;
    }

    public static void use(ServerPlayer player, BlockPos clickedPos,
                           BlockState clickedState) {
        if (!PlayerTradeFacilityAccess.requireStatic(player, clickedPos)) return;
        ServerLevel level = player.serverLevel();
        PlayerTradePointBlockEntity core = resolveCore(level, clickedPos,
            clickedState);
        if (core != null) {
            useCore(player, core);
            return;
        }
        BlockEntity target = resolveTarget(level, clickedPos, clickedState);
        if (target == null) {
            message(player, "invalid_target");
            return;
        }
        if (player.isShiftKeyDown()) unbind(player, target);
        else bind(player, target);
    }

    private static void useCore(ServerPlayer player,
                                PlayerTradePointBlockEntity core) {
        if (!core.requireAvailable(player)) return;
        if (!core.isOwner(player)) {
            message(player, "owner_only");
            return;
        }
        if (player.isShiftKeyDown()) {
            core.unbindAllComponents();
            message(player, "all_unbound");
            return;
        }
        TerminalConnectionSessionService.selectPlayer(player, core);
        message(player, "core_selected", core.tradePointDisplayName().isBlank()
            ? core.ownerDisplayName() : core.tradePointDisplayName());
    }

    private static void bind(ServerPlayer player, BlockEntity target) {
        PlayerTradePointBlockEntity core =
            TerminalConnectionSessionService.selectedPlayerCore(player);
        if (core == null) {
            message(player, "no_core_selected");
            return;
        }
        PlayerTradePointBoundComponent component = boundComponent(target);
        if (component == null) {
            message(player, "invalid_target");
            return;
        }
        if (target instanceof PlayerTradeAreaMarkerBlockEntity area
            && !area.isFormed()) {
            message(player, "area_not_formed");
            return;
        }
        if (target instanceof PlayerTradeAreaMarkerBlockEntity area
            && !PlayerTradeFacilityAccess.requireStatic(player, area.cornerSnapshot())) return;
        if (component.tradePointId() != null) {
            message(player, component.tradePointId().equals(core.tradePointId())
                ? "already_bound_current" : "already_bound_other");
            return;
        }
        if (core.componentPosition(component.componentType()) != null) {
            message(player, "component_occupied");
            return;
        }
        if (!withinRange(core, target)) {
            message(player, "too_far");
            return;
        }
        if (!PlayerTradeFacilityAccess.requireStatic(player,
                core.getBlockPos(), target.getBlockPos())) return;
        boolean bound = switch (target) {
            case PlayerCargoTerminalBlockEntity terminal ->
                terminal.bindTo(core);
            case PlayerTradePointAuxiliaryBlockEntity auxiliary ->
                auxiliary.bindTo(core);
            case PlayerTradeAreaMarkerBlockEntity area -> area.bindTo(core);
            case cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity receiver -> receiver.bindTo(core);
            default -> false;
        };
        message(player, bound ? "bound" : target instanceof cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity
            ? "vault_unavailable" : "bind_failed");
    }

    private static void unbind(ServerPlayer player, BlockEntity target) {
        PlayerTradePointBoundComponent component = boundComponent(target);
        if (component == null || component.tradePointId() == null) {
            message(player, "not_bound");
            return;
        }
        UUID ownerId = component.ownerId();
        if (ownerId == null || !ownerId.equals(player.getUUID())) {
            message(player, "owner_only");
            return;
        }
        switch (target) {
            case PlayerCargoTerminalBlockEntity terminal -> terminal.unbind();
            case PlayerTradePointAuxiliaryBlockEntity auxiliary ->
                auxiliary.unbind();
            case PlayerTradeAreaMarkerBlockEntity area -> area.unbind();
            case cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity receiver -> receiver.unbind();
            default -> {
                message(player, "invalid_target");
                return;
            }
        }
        message(player, "unbound");
    }

    private static boolean withinRange(PlayerTradePointBlockEntity core,
                                       BlockEntity target) {
        if (target instanceof PlayerTradeAreaMarkerBlockEntity area) {
            return Arrays.stream(area.cornerSnapshot()).anyMatch(corner ->
                corner.distSqr(core.getBlockPos())
                    <= TerminalConnectionSessionService
                        .PLAYER_BINDING_RANGE_SQUARED);
        }
        return target.getBlockPos().distSqr(core.getBlockPos())
            <= TerminalConnectionSessionService.PLAYER_BINDING_RANGE_SQUARED;
    }

    private static PlayerTradePointBlockEntity resolveCore(ServerLevel level,
        BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof PlayerTradePointBlock)) return null;
        BlockPos controller = PlayerTradePointBlock.controllerPosition(pos,
            state);
        return level.getBlockEntity(controller)
            instanceof PlayerTradePointBlockEntity core ? core : null;
    }

    private static BlockEntity resolveTarget(ServerLevel level, BlockPos pos,
                                              BlockState state) {
        BlockPos controller;
        if (state.getBlock() instanceof PlayerCargoTerminalBlock) {
            controller = PlayerCargoTerminalBlock.controllerPosition(pos, state);
        } else if (state.getBlock()
            instanceof PlayerWarehouseInformationCabinetBlock) {
            controller = PlayerWarehouseInformationCabinetBlock
                .controllerPosition(pos, state);
        } else if (state.getBlock() instanceof PlayerWarehouseTerminalBlock) {
            controller = PlayerWarehouseTerminalBlock.controllerPosition(pos, state);
        } else if (state.getBlock() instanceof PlayerTradeBeaconBlock) {
            controller = PlayerTradeBeaconBlock.controllerPosition(pos, state);
        } else if (state.getBlock() instanceof cn.or15.cargoverse.block.PlayerTradeVaultReceiverBlock) {
            controller = pos;
        } else if (state.getBlock() instanceof PlayerTradeAreaMarkerBlock) {
            controller = pos;
        } else {
            return null;
        }
        return level.getBlockEntity(controller);
    }

    private static PlayerTradePointBoundComponent boundComponent(
        BlockEntity target) {
        return target instanceof PlayerTradePointBoundComponent component
            ? component : null;
    }

    private static void message(ServerPlayer player, String suffix,
                                Object... arguments) {
        player.displayClientMessage(Component.translatable(
            "message.cargoverse.player_trade_connector." + suffix,
            arguments), true);
    }

    private PlayerTradePointBindingService() {}
}
