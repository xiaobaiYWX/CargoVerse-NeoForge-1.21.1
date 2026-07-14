package cn.or15.vstrade.maintenance;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.cargo.CargoBoxSavedData;
import cn.or15.vstrade.cargo.CargoRuntimeSavedData;
import cn.or15.vstrade.config.VsBridgeConfig;
import cn.or15.vstrade.trade.TradePointEconomySavedData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.HashSet;
import java.util.Set;

public final class SavedDataCleanupManager {
    private static final long TICKS_PER_DAY = 24000L;

    private SavedDataCleanupManager() {
    }

    public static void tick(MinecraftServer server) {
        if (server == null) {
            return;
        }
        int interval = Math.max(1200, VsBridgeConfig.savedDataCleanupIntervalTicks());
        if (server.getTickCount() % interval != 0) {
            return;
        }
        cleanup(server);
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
        for (ServerLevel level : server.getAllLevels()) {
            CargoRuntimeSavedData runtimeData = CargoRuntimeSavedData.get(level);
            removedRuntimeEntries += runtimeData.cleanupOrphans(cargoBoxIds, level.getGameTime(), cargoRetentionTicks);
            runtimeShipIds.addAll(runtimeData.shipIdsSnapshot());
        }
        int removedCargoBoxes = cargoBoxes == null
            ? 0
            : cargoBoxes.cleanupOrphans(runtimeShipIds, gameTime, cargoRetentionTicks);

        if (tradePointResult.removedTradePoints() > 0
            || tradePointResult.removedCargoDefinitionStats() > 0
            || removedRuntimeEntries > 0
            || removedCargoBoxes > 0) {
            VsKubeBridgeMod.LOGGER.info(
                "[Caroverse] SavedData cleanup removed {} trade points, {} cargo economy stats, {} cargo runtime entries and {} cargo metadata entries",
                tradePointResult.removedTradePoints(),
                tradePointResult.removedCargoDefinitionStats(),
                removedRuntimeEntries,
                removedCargoBoxes
            );
        }
    }

    private static long retentionTicks(int days) {
        if (days <= 0) {
            return 0L;
        }
        return Math.multiplyExact((long) days, TICKS_PER_DAY);
    }
}
