package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.CargoLoad;
import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData;

import java.util.UUID;

/** Translates committed cargo trades into career-statistics events. */
final class CargoTradeCareerStatistics {
    private CargoTradeCareerStatistics() {
    }

    static void recordPurchase(PlayerCareerStatisticsSavedData statistics,
                               UUID playerId,
                               PlayerShippingStyleSavedData.CompletedLeg leg,
                               String tradePointId, long purchasePrice) {
        recordCompletedLeg(statistics, playerId, leg);
        statistics.recordCargoPurchase(playerId, tradePointId, purchasePrice);
    }

    static void recordDelivery(PlayerCareerStatisticsSavedData statistics,
                               UUID playerId,
                               PlayerShippingStyleSavedData.CompletedLeg leg,
                               String tradePointId, CargoLoad deliveredLoad,
                               CargoLoad remainingLoad, long deliveredUnits,
                               long revenue, long completedAtEpochMillis) {
        recordCompletedLeg(statistics, playerId, leg);
        CargoLoad before = deliveredLoad == null ? CargoLoad.EMPTY
            : deliveredLoad;
        CargoLoad after = remainingLoad == null ? CargoLoad.EMPTY
            : remainingLoad;
        long deliveredCost = Math.max(0L,
            (long) before.acquisitionCost() - after.acquisitionCost());
        statistics.recordCargoDelivery(playerId, tradePointId,
            before.cargoGood(), deliveredUnits, before.content().transport().massFor(Math.toIntExact(deliveredUnits))/(double)deliveredUnits,
            revenue, deliveredCost, completedAtEpochMillis);
    }

    private static void recordCompletedLeg(
        PlayerCareerStatisticsSavedData statistics, UUID playerId,
        PlayerShippingStyleSavedData.CompletedLeg leg) {
        if (leg == null) return;
        statistics.recordCompletedLeg(playerId, leg.originTradePointId(),
            leg.destinationTradePointId(), leg.cargoClassId(),
            leg.carriedUnits(), leg.unitMass(), leg.lostUnits());
    }
}
