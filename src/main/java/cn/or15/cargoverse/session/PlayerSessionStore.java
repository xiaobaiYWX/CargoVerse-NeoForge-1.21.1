package cn.or15.cargoverse.session;

import com.google.common.collect.MapMaker;
import java.util.Map;
import java.util.function.BiPredicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Ephemeral state belongs to a player connection, never to an account in another world.
 * Values must not retain the player, server or level; controller references must be weak.
 * Domain authorization, deadlines and durable data remain outside this store.
 */
public final class PlayerSessionStore<T> {
    private final Map<ServerPlayer, T> sessions = new MapMaker().weakKeys().makeMap();

    public synchronized T get(ServerPlayer player) { return sessions.get(player); }
    public synchronized void put(ServerPlayer player, T value) { sessions.put(player, value); }
    public synchronized T remove(ServerPlayer player) { return sessions.remove(player); }

    public synchronized void removeIf(MinecraftServer server, BiPredicate<ServerPlayer, T> invalid) {
        sessions.entrySet().removeIf(entry -> entry.getKey().getServer() == server
            && invalid.test(entry.getKey(), entry.getValue()));
    }

    public synchronized void clearServer(MinecraftServer server) {
        sessions.keySet().removeIf(player -> player.getServer() == server);
    }

    public void registerGameEvents(IEventBus bus) {
        bus.addListener(this::logout);
        bus.addListener(this::changeDimension);
        bus.addListener(this::stop);
    }

    private void logout(PlayerEvent.PlayerLoggedOutEvent event) { remove(event); }
    private void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) { remove(event); }
    private void remove(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) remove(player);
    }
    private void stop(ServerStoppedEvent event) { clearServer(event.getServer()); }
}
