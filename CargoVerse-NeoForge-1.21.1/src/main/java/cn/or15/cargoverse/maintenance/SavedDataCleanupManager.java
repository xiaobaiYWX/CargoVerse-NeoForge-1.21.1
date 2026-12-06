package cn.or15.cargoverse.maintenance;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoRemovalHelper;
import cn.or15.cargoverse.config.CargoVerseConfig;
import cn.or15.cargoverse.trade.TradePointEconomySavedData;
import net.minecraft.server.MinecraftServer;

/** Scheduling only; asset retention and deletion each have a single authority. */
public final class SavedDataCleanupManager {
    private SavedDataCleanupManager() {}

    public static void tick(MinecraftServer server) {
        if (server == null) return;
        if (server.getTickCount() % 20 == 0) {
            CargoAssetMaintenance.observe(server);
            for (var pending : CargoInstanceRepository.get(server.overworld()).pollPendingPhysicalRemovals(64)) {
                CargoRemovalHelper.remove(server.overworld(), pending.containerId());
            }
        }
        if (server.getTickCount() % Math.max(1200, CargoVerseConfig.savedDataCleanupIntervalTicks()) != 0) return;
        var result = TradePointEconomySavedData.get(server.overworld()).cleanup(
            server.overworld().getGameTime(), (long) CargoVerseConfig.tradePointCargoStatsRetentionDays() * 24000L);
        if (result.removedTradePoints() > 0 || result.removedCargoGoodEconomyStates() > 0) {
            CargoVerseMod.LOGGER.info("SavedData cleanup removed {} trade points and {} cargo economy states",
                result.removedTradePoints(), result.removedCargoGoodEconomyStates());
        }
    }
}
