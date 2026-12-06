package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.menu.PlayerTradeCoreMenu;
import net.minecraft.world.SimpleMenuProvider;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** Server authority for delegated player-trade-point management access. */
public final class PlayerTradePermissionService {
    public static boolean open(ServerPlayer player,
                               PlayerTradePointBlockEntity core) {
        if (player == null || core == null || core.hasOwner() && !core.isOwner(player)) {
            ownerOnly(player);
            return false;
        }
        if (player.isSpectator() || !PlayerTradeFacilityAccess.requireStatic(player, core.getBlockPos())
            || core.isRemoved() || !core.isWorldUiStructureValid()
            || player.distanceToSqr(core.getBlockPos().getCenter()) > 64) return false;
        player.openMenu(new SimpleMenuProvider((id, inventory, viewer) ->
            new PlayerTradeCoreMenu(id, inventory, core),
            Component.translatable("screen.cargoverse.player_trade_core.title")), core.getBlockPos());
        return true;
    }

    public static void add(ServerPlayer owner,
                           PlayerTradePointBlockEntity core,
                           String playerReference) {
        if (!validateOwner(owner, core)) return;
        Optional<GameProfile> profile = LocalPlayerProfiles.resolve(owner.getServer(),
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

    private static boolean validateOwner(ServerPlayer player,
                                         PlayerTradePointBlockEntity core) {
        if (player != null && core != null && core.isOwner(player)) {
            return core.requireAvailable(player);
        }
        ownerOnly(player);
        return false;
    }

    private static void sendSnapshot(ServerPlayer player,
                                     PlayerTradePointBlockEntity core) {
        if (player.containerMenu instanceof PlayerTradeCoreMenu menu && menu.core() == core) menu.refresh();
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
