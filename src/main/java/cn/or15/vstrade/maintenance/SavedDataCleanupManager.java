package cn.or15.vstrade.maintenance;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoRuntimeSavedData;
import cn.or15.vstrade.cargo.CargoRemovalHelper;
import cn.or15.vstrade.cargo.CargoInstanceRepository;
import cn.or15.vstrade.config.VsBridgeConfig;
import cn.or15.vstrade.trade.TradePointEconomySavedData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.HashSet;
import java.util.Set;

public final class SavedDataCleanupManager {
    private static final long TICKS_PER_DAY = 24000L;
    private static final long MILLIS_PER_DAY = 86_400_000L;
    private static final int PENDING_REMOVAL_INTERVAL_TICKS = 20;
    private static final int MAX_PENDING_REMOVALS_PER_PASS = 64;

    private SavedDataCleanupManager() {
    }

    public static void tick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        if (server.getTickCount() % PENDING_REMOVAL_INTERVAL_TICKS == 0) {
            retryPendingCargoRemovals(server);
        }
        int interval = Math.max(1200, VsBridgeConfig.savedDataCleanupIntervalTicks());
        if (server.getTickCount() % interval != 0) {
            return;
        }
        cleanup(server);
    }

    private static void retryPendingCargoRemovals(MinecraftServer server) {
        CargoBoxSavedData cargoBoxes = CargoBoxSavedData.get(server.overworld());
        if (cargoBoxes == null) return;
        int attempted = 0;
        for (long cargoBoxId : cargoBoxes.pendingRemovalsSnapshot()) {
            if (attempted++ >= MAX_PENDING_REMOVALS_PER_PASS) break;
            for (ServerLevel level : server.getAllLevels()) {
                if (CargoRemovalHelper.remove(level, cargoBoxId)) {
                    break;
                }
            }
        }
    }

    private static void cleanup(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        long gameTime = overworld.getGameTime();

        TradePointEconomySavedData.CleanupResult tradePointResult = new TradePointEconomySavedData.CleanupResult(0, 0);
        TradePointEconomySavedData tradePointData = TradePointEconomySavedData.get(overworld);
        if (tradePointData != null) {
            tradePointResult = tradePointData.cleanup(
                gameTime,
                retentionTicks(VsBridgeConfig.tradePointCargoStatsRetentionDays())
            );
        }

        CargoBoxSavedData cargoBoxes = CargoBoxSavedData.get(overworld);
        Set<Long> cargoBoxIds = cargoBoxes == null ? Set.of() : cargoBoxes.cargoBoxIdsSnapshot();
        long cargoRetentionTicks = retentionTicks(VsBridgeConfig.cargoOrphanRetentionDays());
        Set<Long> runtimeShipIds = new HashSet<>();
        int removedRuntimeEntries = 0;
        int removedExpiredCargo = 0;
        for (ServerLevel level : server.getAllLevels()) {
            CargoRuntimeSavedData runtimeData = CargoRuntimeSavedData.get(level);
            removedExpiredCargo += cleanupExpiredCargo(
                server,
                CargoInstanceRepository.get(level),
                retentionMillis(VsBridgeConfig.invalidCargoRetentionDays()),
                retentionMillis(VsBridgeConfig.inactiveCargoRetentionDays())
            );
            removedRuntimeEntries += runtimeData.cleanupOrphans(cargoBoxIds, level.getGameTime(), cargoRetentionTicks);
            runtimeShipIds.addAll(runtimeData.shipIdsSnapshot());
        }
        int removedCargoBoxes = cargoBoxes == null
            ? 0
            : cargoBoxes.cleanupOrphans(runtimeShipIds, gameTime, cargoRetentionTicks);

        if (tradePointResult.removedTradePoints() > 0
            || tradePointResult.removedCargoTypeEconomyStates() > 0
            || removedExpiredCargo > 0
            || removedRuntimeEntries > 0
            || removedCargoBoxes > 0) {
            VsKubeBridgeMod.LOGGER.info(
                "[Caroverse] SavedData cleanup removed {} trade points, {} cargo economy stats, {} expired cargo, {} cargo runtime entries and {} cargo metadata entries",
                tradePointResult.removedTradePoints(),
                tradePointResult.removedCargoTypeEconomyStates(),
                removedExpiredCargo,
                removedRuntimeEntries,
                removedCargoBoxes
            );
        }
    }

    private static int cleanupExpiredCargo(MinecraftServer server,
                                           CargoInstanceRepository repository,
                                           long invalidRetentionMillis,
                                           long inactiveRetentionMillis) {
        long now = System.currentTimeMillis();
        int removed = 0;
        for (CargoInstanceRepository.CargoInstance instance : repository.all()) {
            CargoRuntimeSavedData.Entry entry = instance.runtime();
            long retentionMillis;
            if (entry.isInvalid()) {
                retentionMillis = invalidRetentionMillis;
            } else if (!entry.isActive()) {
                retentionMillis = inactiveRetentionMillis;
            } else {
                continue;
            }
            if (retentionMillis <= 0L
                || now < entry.statusSinceEpochMillis()
                || now - entry.statusSinceEpochMillis() < retentionMillis) {
                continue;
            }
            if (entry.shipId() > 0L) {
                boolean removedPhysical = false;
                for (ServerLevel level : server.getAllLevels()) {
                    if (CargoRemovalHelper.remove(level, entry.shipId())) {
                        removedPhysical = true;
                        break;
                    }
                }
                if (!removedPhysical) {
                    continue;
                }
                repository.clearOwned(entry.ownerId(), entry.shipId());
                removed++;
            }
        }
        return removed;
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
