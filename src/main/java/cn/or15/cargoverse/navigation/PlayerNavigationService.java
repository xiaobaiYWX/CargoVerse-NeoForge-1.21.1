package cn.or15.cargoverse.navigation;

import java.util.UUID;
import java.util.Map;
import java.util.HashMap;
import java.util.WeakHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/** Server-side handbook selection. A guide copies this snapshot explicitly on interaction. */
public final class PlayerNavigationService {
    // Server identity scopes integrated/dedicated sessions; no cross-world static UUID state.
    // Accessed only on the server thread. Targets never hold a reference back to the server.
    private static final Map<MinecraftServer, Map<UUID, NavigationTarget>> SESSIONS = new WeakHashMap<>();

    public static void select(ServerPlayer player, NavigationTarget target) {
        if (target == null) {
            var targets = SESSIONS.get(player.getServer());
            if (targets != null) targets.remove(player.getUUID());
            return;
        }
        if (!player.serverLevel().dimension().location().equals(target.dimension())
            || !player.serverLevel().isInWorldBounds(target.position())) return;
        SESSIONS.computeIfAbsent(player.getServer(), ignored -> new HashMap<>())
            .put(player.getUUID(), target);
    }

    public static NavigationTarget target(ServerLevel level, UUID playerId) {
        if (playerId == null) return null;
        var targets = SESSIONS.get(level.getServer());
        var target = targets == null ? null : targets.get(playerId);
        return target != null && target.dimension().equals(level.dimension().location()) ? target : null;
    }

    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) { clear(event); }
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) { clear(event); }
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) { clear(event); }

    private static void clear(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) select(player, null);
    }

    private PlayerNavigationService() {}
}
