package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.network.PlayerTradePointConnectorSelectionPacket;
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

/** Ephemeral core selection owned by a player holding the connector. */
public final class PlayerTradePointConnectorSessionService {
    public static final double BINDING_RANGE = 32.0D;
    public static final double BINDING_RANGE_SQUARED =
        BINDING_RANGE * BINDING_RANGE;
    private static final Map<UUID, Selection> SESSIONS = new HashMap<>();

    public static void select(ServerPlayer player,
                              PlayerTradePointBlockEntity core) {
        Selection selection = new Selection(core.tradePointId(),
            player.level().dimension().location(), core.getBlockPos());
        SESSIONS.put(player.getUUID(), selection);
        PacketDistributor.sendToPlayer(player, selection.packet());
    }

    public static PlayerTradePointBlockEntity selectedCore(
        ServerPlayer player) {
        Selection selection = SESSIONS.get(player.getUUID());
        if (selection == null) return null;
        if (!valid(player, selection)) {
            clear(player);
            return null;
        }
        return PlayerTradePointSavedData.get(player.serverLevel()).resolve(
            player.serverLevel(), selection.coreId());
    }

    public static boolean clear(ServerPlayer player) {
        if (SESSIONS.remove(player.getUUID()) == null) return false;
        PacketDistributor.sendToPlayer(player,
            PlayerTradePointConnectorSelectionPacket.clear());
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

    private static boolean valid(ServerPlayer player, Selection selection) {
        if (!player.getMainHandItem().is(
            ModItems.PLAYER_TRADE_POINT_CONNECTOR.get())) return false;
        ServerLevel level = player.serverLevel();
        if (!level.dimension().location().equals(selection.dimension())) {
            return false;
        }
        PlayerTradePointBlockEntity core = PlayerTradePointSavedData.get(level)
            .resolve(level, selection.coreId());
        return core != null && core.isOwner(player)
            && distanceSquared(player.position(), core.getBlockPos())
                <= BINDING_RANGE_SQUARED;
    }

    public static double distanceSquared(Vec3 point, BlockPos block) {
        return point.distanceToSqr(Vec3.atCenterOf(block));
    }

    private record Selection(UUID coreId, ResourceLocation dimension,
                             BlockPos corePos) {
        private Selection {
            corePos = corePos.immutable();
        }

        private PlayerTradePointConnectorSelectionPacket packet() {
            return new PlayerTradePointConnectorSelectionPacket(true, coreId,
                dimension, corePos);
        }
    }

    private PlayerTradePointConnectorSessionService() {}
}
