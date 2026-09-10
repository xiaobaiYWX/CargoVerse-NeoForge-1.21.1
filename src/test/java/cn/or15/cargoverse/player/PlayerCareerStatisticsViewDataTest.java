package cn.or15.cargoverse.player;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class PlayerCareerStatisticsViewDataTest {
    @Test
    void exposesTheFirstStatisticsBatchForTheHandbook() {
        var statistics = new PlayerCareerStatisticsSavedData.Statistics(
            100L, 250.0D, 75L, 180.0D, 2L, 721_238L, 400_000L,
            20.0D, 500_000L, Set.of("test:a", "test:b"),
            Map.of("agriculture",
                new PlayerCareerStatisticsSavedData.CargoClassTotal(
                    80L, 200.0D)), java.util.List.of(
                        new PlayerCareerStatisticsSavedData.RecentDelivery(
                            1_700_000_000_000L,
                            "cargoverse:agriculture/wheat", 120L)));

        var view = PlayerCareerStatisticsViewData.from(statistics);

        var totals = view.totals();
        assertEquals(100L, totals.totalCarriedUnits());
        assertEquals(250.0D, totals.totalTransportMass());
        assertEquals(75L, totals.totalDeliveredUnits());
        assertEquals(180.0D, totals.totalDeliveredMass());
        assertEquals(2L, totals.completedLegs());
        assertEquals(0.2D, totals.averageCargoLossRatio());
        assertEquals(721_238L, totals.totalRevenue());
        assertEquals(400_000L, totals.totalCargoPurchaseSpend());
        assertEquals(321_238L, totals.netTransportRevenue());
        assertEquals(500_000L, totals.highestSingleRevenue());
        assertEquals(2, totals.visitedTradePointCount());
        var favorite = view.favoriteCargoClass();
        assertEquals("agriculture", favorite.cargoClassId());
        assertEquals(80L, favorite.carriedUnits());
        assertEquals(200.0D, favorite.transportMass());
        assertEquals(1, view.recentDeliveries().size());
        assertEquals("cargoverse:agriculture/wheat",
            view.recentDeliveries().getFirst().cargoGoodId());
        assertEquals(120L, view.recentDeliveries().getFirst().netProfit());
    }
}
