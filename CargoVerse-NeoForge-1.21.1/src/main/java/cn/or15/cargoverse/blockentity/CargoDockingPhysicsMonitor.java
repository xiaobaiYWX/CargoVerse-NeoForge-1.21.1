package cn.or15.cargoverse.blockentity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Short, command-driven peak load sampling for one Sable structure. */
public final class CargoDockingPhysicsMonitor {
    private static final Map<ServerLevel, Map<UUID, Session>> SESSIONS = new WeakHashMap<>();

    private CargoDockingPhysicsMonitor() {
    }

    public static void start(ServerPlayer player, UUID structureId, int seconds) {
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();
        long durationTicks = Math.multiplyExact((long) seconds, 20L);
        SESSIONS.computeIfAbsent(level, ignored -> new HashMap<>()).put(
            player.getUUID(), new Session(structureId, now + 20L, now + durationTicks));
        player.sendSystemMessage(Component.literal(
            "开始监控接口负载，持续 " + seconds + " 秒。"));
    }

    static void sample(ServerLevel level, CargoDockingConnectorGroupManager.LoadTarget target,
                       CargoDockingCapacity.Sample load) {
        if (level == null || target == null || load == null || !load.valid()) return;
        Map<UUID, Session> sessions = SESSIONS.get(level);
        if (sessions == null || sessions.isEmpty()) return;
        for (Session session : sessions.values()) {
            if (!target.involves(session.structureId)) continue;
            session.peakLinearLoad = Math.max(session.peakLinearLoad, load.linearLoad());
            session.peakAngularLoad = Math.max(session.peakAngularLoad, load.angularLoad());
            session.peakRatio = Math.max(session.peakRatio, load.ratio());
        }
    }

    static boolean active(ServerLevel level) {
        Map<UUID, Session> sessions = SESSIONS.get(level);
        return sessions != null && !sessions.isEmpty();
    }

    static void tick(ServerLevel level) {
        Map<UUID, Session> sessions = SESSIONS.get(level);
        if (sessions == null || sessions.isEmpty()) return;
        long now = level.getGameTime();
        var iterator = sessions.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Session> entry = iterator.next();
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(entry.getKey());
            Session session = entry.getValue();
            if (player == null || player.serverLevel() != level) {
                iterator.remove();
                continue;
            }
            if (now >= session.nextReportTick) {
                player.sendSystemMessage(Component.literal(String.format(
                    java.util.Locale.ROOT,
                    "线性载荷=%.3f，角向载荷=%.3f，参考负载率=%.2f%%",
                    session.peakLinearLoad, session.peakAngularLoad, session.peakRatio * 100.0D)));
                session.peakLinearLoad = 0.0D;
                session.peakAngularLoad = 0.0D;
                session.peakRatio = 0.0D;
                session.nextReportTick += 20L;
            }
            if (now >= session.endTick) {
                player.sendSystemMessage(Component.literal("接口负载监控结束。"));
                iterator.remove();
            }
        }
        if (sessions.isEmpty()) SESSIONS.remove(level);
    }

    private static final class Session {
        private final UUID structureId;
        private long nextReportTick;
        private final long endTick;
        private double peakLinearLoad;
        private double peakAngularLoad;
        private double peakRatio;

        private Session(UUID structureId, long nextReportTick, long endTick) {
            this.structureId = structureId;
            this.nextReportTick = nextReportTick;
            this.endTick = endTick;
        }
    }
}
