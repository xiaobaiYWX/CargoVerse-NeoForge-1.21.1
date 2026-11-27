package cn.or15.cargoverse.player;

import cn.or15.cargoverse.player.PlayerCareerStatisticsSavedData.StationTotal;

import java.util.List;

/** Immutable career-statistics snapshot synchronized to the handbook. */
public record PlayerCareerStatisticsViewData(
    Totals totals,
    StationTotal preferredTradePoint,
    List<RecentNaturalTrade> recentVisits
) {
    public static final PlayerCareerStatisticsViewData EMPTY =
        new PlayerCareerStatisticsViewData(new Totals(0.0, 0, 0, 0, 0, 0), null, List.of());

    public PlayerCareerStatisticsViewData {
        recentVisits = List.copyOf(recentVisits);
    }

    /** The map chapter shows the first three entries from the same successful-trade history. */
    public List<RecentNaturalTrade> recentNaturalTrades() {
        return recentVisits.subList(0, Math.min(RecentNaturalTrade.MAX_STATIONS, recentVisits.size()));
    }

    public static PlayerCareerStatisticsViewData from(
        PlayerCareerStatisticsSavedData.Statistics statistics, StationTotal preferred) {
        return new PlayerCareerStatisticsViewData(new Totals(
            statistics.totalTransportMass(), statistics.totalCarriedItems(), statistics.completedLegs(),
            statistics.totalCargoPurchaseSpend(), statistics.totalRevenue(), statistics.visitedTradePointCount()),
            preferred, statistics.recentVisits());
    }

    public record Totals(double totalTransportMass, long totalCarriedItems, long completedLegs,
                         long totalCargoPurchaseSpend, long totalRevenue, int visitedTradePointCount) {
    }
}
