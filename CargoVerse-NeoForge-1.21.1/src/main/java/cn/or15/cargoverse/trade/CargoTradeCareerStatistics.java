package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData;
import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData.TradeKind;
import cn.or15.cargoverse.player.RecentNaturalTrade;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.UUID;

/** Records natural-station transactions within their existing compensation scope. */
final class CargoTradeCareerStatistics {
    private CargoTradeCareerStatistics() {
    }

    static void record(ServerLevel level, PlayerCareerStatisticsSavedData statistics, UUID playerId,
                       PlayerShippingStyleSavedData.CompletedLeg leg, String tradePointId,
                       long amount, TradeKind kind, long completedAt) {
        var economy = TradePointEconomySavedData.get(level);
        var station = economy == null ? null : economy.registrationFor(tradePointId);
        if (station == null) return;
        var dimension = ResourceLocation.tryParse(station.dimensionId());
        if (dimension == null) return;
        var definition = TradePointDefinitionReloadListener.INSTANCE.get(station.definitionId());
        var state = economy.currentState(tradePointId);
        int prosperity = state == null ? 0 : state.prosperityLevel();
        if (leg != null) statistics.recordCompletedLeg(playerId, leg.carriedItems(), leg.transportMass());
        statistics.recordTrade(playerId, new RecentNaturalTrade(tradePointId,
            definition.displayName(), dimension, station.pos(), completedAt), prosperity, amount, kind);
    }
}
