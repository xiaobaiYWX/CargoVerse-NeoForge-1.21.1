package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.network.OpenPlayerTradePermissionsPacket;
import com.mojang.authlib.GameProfile;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Server authority for delegated player-trade-point management access. */
public final class PlayerTradePermissionService {
    public static boolean open(ServerPlayer player,
                               PlayerTradePointBlockEntity core) {
        if (player == null || core == null || !core.isOwner(player)) {
            ownerOnly(player);
            return false;
        }
        sendSnapshot(player, core);
        return true;
    }

    public static void add(ServerPlayer owner,
                           PlayerTradePointBlockEntity core,
                           String playerReference) {
        if (!validateOwner(owner, core)) return;
        Optional<GameProfile> profile = resolveProfile(owner.getServer(),
            playerReference);
        if (profile.isEmpty()) {
            message(owner, "player_not_found");
            sendSnapshot(owner, core);
            return;
        }
        GameProfile target = profile.get();
        if (target.getId().equals(core.ownerId())) {
            message(owner, "owner_already_allowed");
        } else if (core.addManager(target.getId(), target.getName())) {
            message(owner, "added", target.getName());
        } else {
            message(owner, "list_full");
        }
        sendSnapshot(owner, core);
    }

    public static void remove(ServerPlayer owner,
                              PlayerTradePointBlockEntity core,
                              UUID playerId) {
        if (!validateOwner(owner, core)) return;
        PlayerTradeManager manager = core.managerSnapshot().stream()
            .filter(entry -> entry.playerId().equals(playerId))
            .findFirst().orElse(null);
        if (manager == null || !core.removeManager(playerId)) {
            message(owner, "not_authorized");
        } else {
            message(owner, "removed", manager.playerName());
        }
        sendSnapshot(owner, core);
    }

    private static Optional<GameProfile> resolveProfile(MinecraftServer server,
                                                         String reference) {
        if (server == null) return Optional.empty();
        String normalized = PlayerTradeManager.normalizeName(reference);
        if (normalized.isBlank()) return Optional.empty();
        try {
            UUID playerId = UUID.fromString(normalized);
            ServerPlayer online = server.getPlayerList().getPlayer(playerId);
            if (online != null) return Optional.of(online.getGameProfile());
            return server.getProfileCache() == null ? Optional.empty()
                : server.getProfileCache().get(playerId);
        } catch (IllegalArgumentException ignored) {
            ServerPlayer online = server.getPlayerList()
                .getPlayerByName(normalized);
            if (online != null) return Optional.of(online.getGameProfile());
            return server.getProfileCache() == null ? Optional.empty()
                : server.getProfileCache().get(normalized);
        }
    }

    private static boolean validateOwner(ServerPlayer player,
                                         PlayerTradePointBlockEntity core) {
        if (player != null && core != null && core.isOwner(player)) return true;
        ownerOnly(player);
        return false;
    }

    private static void sendSnapshot(ServerPlayer player,
                                     PlayerTradePointBlockEntity core) {
        var managers = core.managerSnapshot().stream()
            .sorted(Comparator.comparing(PlayerTradeManager::playerName,
                String.CASE_INSENSITIVE_ORDER))
            .toList();
        PacketDistributor.sendToPlayer(player,
            new OpenPlayerTradePermissionsPacket(core.getBlockPos(), managers));
    }

    private static void ownerOnly(ServerPlayer player) {
        if (player != null) player.displayClientMessage(Component.translatable(
            "message.cargoverse.player_trade_point.owner_only"), true);
    }

    private static void message(ServerPlayer player, String suffix,
                                Object... arguments) {
        player.displayClientMessage(Component.translatable(
            "message.cargoverse.player_trade_permissions." + suffix,
            arguments), true);
    }

    private PlayerTradePermissionService() {}
}
