package cn.or15.cargoverse.maintenance;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.CargoRemovalHelper;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoContainerInstance;
import cn.or15.cargoverse.cargo.CargoContainerSavedData;
import cn.or15.cargoverse.config.CargoVerseConfig;
import cn.or15.cargoverse.trade.TradePointEconomySavedData;
import cn.or15.cargoverse.trade.TradePointCleanupResult;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class SavedDataCleanupManager {
    private static final long TICKS_PER_DAY = 24000L;
    private static final long MILLIS_PER_DAY = 86_400_000L;
    private static final int PENDING_REMOVAL_INTERVAL_TICKS = 20;
    private static final int MAX_PENDING_REMOVALS_PER_PASS = 64;
    private static final int MAX_STATUS_CLEANUPS_PER_LEVEL = 128;
    private static final Map<MinecraftServer, Integer> LEGACY_DIMENSION_CURSORS = new WeakHashMap<>();

    private SavedDataCleanupManager() {
    }

    public static void tick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        if (server.getTickCount() % PENDING_REMOVAL_INTERVAL_TICKS == 0) {
            retryPendingCargoRemovals(server);
        }
        int interval = Math.max(1200, CargoVerseConfig.savedDataCleanupIntervalTicks());
        if (server.getTickCount() % interval != 0) {
            return;
        }
        cleanup(server);
    }

    private static void retryPendingCargoRemovals(MinecraftServer server) {
        CargoInstanceRepository repository = CargoInstanceRepository.get(server.overworld());
        List<ServerLevel> levels = new ArrayList<>();
        server.getAllLevels().forEach(levels::add);
        int legacyCursor = LEGACY_DIMENSION_CURSORS.getOrDefault(server, 0);
        for (CargoContainerSavedData.CargoPhysicalRemoval pending
            : repository.pollPendingPhysicalRemovals(MAX_PENDING_REMOVALS_PER_PASS)) {
            ServerLevel target = resolvePendingLevel(server, levels, pending, legacyCursor);
            if (target != null) CargoRemovalHelper.remove(target, pending.containerId());
        }
        if (!levels.isEmpty()) LEGACY_DIMENSION_CURSORS.put(server, (legacyCursor + 1) % levels.size());
    }

    private static void cleanup(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        long gameTime = overworld.getGameTime();
        TradePointCleanupResult tradePointResult = new TradePointCleanupResult(0, 0);
        TradePointEconomySavedData tradePointData = TradePointEconomySavedData.get(overworld);
        if (tradePointData != null) {
            tradePointResult = tradePointData.cleanup(
                gameTime,
                retentionTicks(CargoVerseConfig.tradePointCargoStatsRetentionDays())
            );
        }

        int removedExpiredCargo = 0;
        for (ServerLevel level : server.getAllLevels()) {
            CargoInstanceRepository repository = CargoInstanceRepository.get(level);
            removedExpiredCargo += cleanupExpiredCargo(
                level,
                repository,
                retentionMillis(CargoVerseConfig.invalidCargoRetentionDays()),
                retentionMillis(CargoVerseConfig.inactiveCargoRetentionDays())
            );
        }

        if (tradePointResult.removedTradePoints() > 0
            || tradePointResult.removedCargoGoodEconomyStates() > 0
            || removedExpiredCargo > 0
            ) {
            CargoVerseMod.LOGGER.info(
                "[CargoVerse] SavedData cleanup removed {} trade points, {} cargo economy stats, {} expired cargo, {} cargo runtime entries and {} cargo metadata entries",
                tradePointResult.removedTradePoints(),
                tradePointResult.removedCargoGoodEconomyStates(),
                removedExpiredCargo,
                0,
                0
            );
        }
    }

    private static int cleanupExpiredCargo(ServerLevel level,
                                           CargoInstanceRepository repository,
                                           long invalidRetentionMillis,
                                           long inactiveRetentionMillis) {
        long now = System.currentTimeMillis();
        int removed = 0;
        for (CargoContainerInstance instance
            : repository.cleanupCandidates(MAX_STATUS_CLEANUPS_PER_LEVEL)) {
            long retentionMillis;
            if (instance.isInvalid() || instance.hasCargo() && instance.load().isInvalid()) {
                retentionMillis = invalidRetentionMillis;
            } else if (!instance.isActive()) {
                retentionMillis = inactiveRetentionMillis;
            } else {
                continue;
            }
            if (retentionMillis <= 0L
                || now < instance.statusSinceEpochMillis()
                || now - instance.statusSinceEpochMillis() < retentionMillis) {
                continue;
            }
            if (instance.containerId() > 0L) {
                boolean removedPhysical = instance.physical() == null
                    || CargoRemovalHelper.remove(level, instance.containerId());
                if (!removedPhysical && instance.physical() != null
                    && "sable".equals(instance.physical().physicsProvider())) {
                    repository.queuePhysicalRemoval(instance.containerId());
                    removedPhysical = true;
                }
                if (!removedPhysical) continue;
                removed++;
            }
        }
        return removed;
    }

    private static ServerLevel resolvePendingLevel(MinecraftServer server, List<ServerLevel> levels,
                                                   CargoContainerSavedData.CargoPhysicalRemoval pending,
                                                   int legacyCursor) {
        ResourceLocation dimensionId = ResourceLocation.tryParse(pending.dimensionId());
        if (dimensionId != null) {
            return server.getLevel(ResourceKey.create(Registries.DIMENSION, dimensionId));
        }
        return levels.isEmpty() ? null : levels.get(Math.floorMod(legacyCursor, levels.size()));
    }

    private static long retentionTicks(int days) {
        if (days <= 0) {
            return 0L;
        }
        return Math.multiplyExact((long) days, TICKS_PER_DAY);
    }

    private static long retentionMillis(int days) {
        if (days <= 0) {
            return 0L;
        }
        return Math.multiplyExact((long) days, MILLIS_PER_DAY);
    }
}
