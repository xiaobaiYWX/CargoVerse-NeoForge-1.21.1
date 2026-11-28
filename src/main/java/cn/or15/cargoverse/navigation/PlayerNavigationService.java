package cn.or15.cargoverse.navigation;

import cn.or15.cargoverse.network.PlayerNavigationPacket;
import cn.or15.cargoverse.player.PlayerShippingProfileSavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.UUID;

/** The guide copies the player's saved waypoint on interaction. */
public final class PlayerNavigationService {
    public static void select(ServerPlayer player, PlayerNavigationWaypoint waypoint) {
        var level = player.serverLevel();
        if (waypoint != null && !usableIn(level, waypoint.target())) return;
        PlayerShippingProfileSavedData.get(level).setNavigationWaypoint(player.getUUID(), waypoint);
    }

    public static NavigationTarget target(ServerLevel level, UUID playerId) {
        var waypoint = PlayerShippingProfileSavedData.get(level).navigationWaypoint(playerId);
        return waypoint != null && usableIn(level, waypoint.target()) ? waypoint.target() : null;
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var waypoint = PlayerShippingProfileSavedData.get(player.serverLevel()).navigationWaypoint(player.getUUID());
        if (waypoint != null) {
            PacketDistributor.sendToPlayer(player, new PlayerNavigationPacket(waypoint.target().dimension(), waypoint));
        }
    }

    private static boolean usableIn(ServerLevel level, NavigationTarget target) {
        return level.dimension().location().equals(target.dimension()) && level.isInWorldBounds(target.position());
    }

    private PlayerNavigationService() {}
}
