package cn.or15.cargoverse.terminalconnection;

import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointInformationCabinetBlockEntity;
import cn.or15.cargoverse.network.TerminalConnectionSelectionPacket;
import cn.or15.cargoverse.playertrade.PlayerTradePointSavedData;
import cn.or15.cargoverse.registry.ModItems;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server-authoritative controller selections held by the connection tool. */
public final class TerminalConnectionSessionService {
    public static final double PLAYER_BINDING_RANGE = 32.0D;
    public static final double PLAYER_BINDING_RANGE_SQUARED =
        PLAYER_BINDING_RANGE * PLAYER_BINDING_RANGE;
    public static final double REGULAR_BINDING_RANGE = 128.0D;
    public static final double REGULAR_BINDING_RANGE_SQUARED =
        REGULAR_BINDING_RANGE * REGULAR_BINDING_RANGE;
    private static final Map<UUID, Selection> SESSIONS = new HashMap<>();

    public static void selectPlayer(ServerPlayer player,
                                    PlayerTradePointBlockEntity core) {
        if (core == null || !core.requireAvailable(player)) return;
        select(player, new Selection(SelectionKind.PLAYER,
            core.tradePointId().toString(), player.level().dimension().location(),
            core.getBlockPos()));
    }

    public static PlayerTradePointBlockEntity selectedPlayerCore(
        ServerPlayer player) {
        Selection selection = selected(player, SelectionKind.PLAYER);
        if (selection == null) return null;
        try {
            return PlayerTradePointSavedData.get(player.serverLevel()).resolve(
                player.serverLevel(), UUID.fromString(selection.coreId()));
        } catch (IllegalArgumentException ignored) {
            clear(player);
            return null;
        }
    }

    public static void selectRegular(ServerPlayer player,
        TradePointInformationCabinetBlockEntity core) {
        select(player, new Selection(SelectionKind.REGULAR,
            core.tradePointId(), player.level().dimension().location(),
            core.getBlockPos()));
    }

    public static TradePointInformationCabinetBlockEntity selectedRegularCore(
        ServerPlayer player) {
        Selection selection = selected(player, SelectionKind.REGULAR);
        if (selection == null) return null;
        return player.serverLevel().getBlockEntity(selection.corePos())
            instanceof TradePointInformationCabinetBlockEntity core
            && selection.coreId().equals(core.tradePointId()) ? core : null;
    }

    public static boolean clear(ServerPlayer player) {
        if (SESSIONS.remove(player.getUUID()) == null) return false;
        PacketDistributor.sendToPlayer(player,
            TerminalConnectionSelectionPacket.clear());
        return true;
    }

    public static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Selection selection = SESSIONS.get(player.getUUID());
            if (selection != null && !valid(player, selection)) clear(player);
        }
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        SESSIONS.remove(event.getEntity().getUUID());
    }

    public static void onPlayerChangedDimension(
        PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) clear(player);
    }

    public static double distanceSquared(Vec3 point, BlockPos block) {
        return point.distanceToSqr(Vec3.atCenterOf(block));
    }

    private static void select(ServerPlayer player, Selection selection) {
        SESSIONS.put(player.getUUID(), selection);
        PacketDistributor.sendToPlayer(player, selection.packet());
    }

    private static Selection selected(ServerPlayer player,
                                      SelectionKind expectedKind) {
        Selection selection = SESSIONS.get(player.getUUID());
        if (selection == null || selection.kind() != expectedKind) return null;
        if (!valid(player, selection)) {
            clear(player);
            return null;
        }
        return selection;
    }

    private static boolean valid(ServerPlayer player, Selection selection) {
        if (!player.getMainHandItem().is(ModItems.TERMINAL_CONNECTION_TOOL.get())) {
            return false;
        }
        ServerLevel level = player.serverLevel();
        if (!level.dimension().location().equals(selection.dimension())) {
            return false;
        }
        if (selection.kind() == SelectionKind.PLAYER) {
            PlayerTradePointBlockEntity core;
            try {
                core = PlayerTradePointSavedData.get(level).resolve(level,
                    UUID.fromString(selection.coreId()));
            } catch (IllegalArgumentException ignored) {
                return false;
            }
            return core != null && core.isOwner(player)
                && distanceSquared(player.position(), core.getBlockPos())
                    <= PLAYER_BINDING_RANGE_SQUARED;
        }
        if (!CargoVerseAdminModeSavedData.get(level)
            .isEnabled(player.getUUID())) return false;
        if (!(level.getBlockEntity(selection.corePos())
            instanceof TradePointInformationCabinetBlockEntity core)) return false;
        return selection.coreId().equals(core.tradePointId())
            && !core.isStructureLocked()
            && distanceSquared(player.position(), core.getBlockPos())
                <= REGULAR_BINDING_RANGE_SQUARED;
    }

    private enum SelectionKind { PLAYER, REGULAR }

    private record Selection(SelectionKind kind, String coreId,
                             ResourceLocation dimension, BlockPos corePos) {
        private Selection {
            corePos = corePos.immutable();
        }

        private TerminalConnectionSelectionPacket packet() {
            return new TerminalConnectionSelectionPacket(true, dimension,
                corePos);
        }
    }

    private TerminalConnectionSessionService() {}
}
