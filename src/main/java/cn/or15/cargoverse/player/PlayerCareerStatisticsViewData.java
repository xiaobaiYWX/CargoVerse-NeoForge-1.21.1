package cn.or15.cargoverse.player;

import cn.or15.cargoverse.trade.CargoClass;
import cn.or15.cargoverse.trade.ItemCargoKey;

import java.util.List;
import java.util.Objects;

/** Immutable career-statistics snapshot synchronized to the handbook. */
public record PlayerCareerStatisticsViewData(
    Totals totals,
    FavoriteCargoClass favoriteCargoClass,
    List<RecentDelivery> recentDeliveries
) {
    public static final int MAX_RECENT_DELIVERIES =
        PlayerCareerStatisticsSavedData.MAX_RECENT_DELIVERIES;
    public static final PlayerCareerStatisticsViewData EMPTY =
        new PlayerCareerStatisticsViewData(Totals.EMPTY,
            FavoriteCargoClass.EMPTY, List.of());

    public PlayerCareerStatisticsViewData {
        totals = Objects.requireNonNullElse(totals, Totals.EMPTY);
        favoriteCargoClass = Objects.requireNonNullElse(favoriteCargoClass,
            FavoriteCargoClass.EMPTY);
        recentDeliveries = recentDeliveries == null ? List.of()
            : List.copyOf(recentDeliveries.stream()
                .filter(Objects::nonNull).limit(MAX_RECENT_DELIVERIES)
                .toList());
    }

    public static PlayerCareerStatisticsViewData from(
        PlayerCareerStatisticsSavedData.Statistics statistics) {
        if (statistics == null) return EMPTY;
        var favorite = statistics.favoriteCargoClassTotal();
        return new PlayerCareerStatisticsViewData(new Totals(
            statistics.totalCarriedUnits(), statistics.totalTransportMass(),
            statistics.totalDeliveredUnits(), statistics.totalDeliveredMass(),
            statistics.completedLegs(), statistics.averageCargoLossRatio(),
            statistics.totalRevenue(), statistics.totalCargoPurchaseSpend(),
            statistics.netTransportRevenue(),
            statistics.highestSingleRevenue(),
            statistics.visitedTradePointCount()), new FavoriteCargoClass(
                statistics.favoriteCargoClassId(), favorite.carriedUnits(),
                favorite.transportMass()), statistics.recentDeliveries()
                    .stream().map(RecentDelivery::from).toList());
    }

    public record Totals(long totalCarriedUnits,
                         double totalTransportMass,
                         long totalDeliveredUnits,
                         double totalDeliveredMass,
                         long completedLegs,
                         double averageCargoLossRatio,
                         long totalRevenue,
                         long totalCargoPurchaseSpend,
                         long netTransportRevenue,
                         long highestSingleRevenue,
                         int visitedTradePointCount) {
        public static final Totals EMPTY = new Totals(0L, 0.0D, 0L, 0.0D,
            0L, 0.0D, 0L, 0L, 0L, 0L, 0);

        public Totals {
            totalCarriedUnits = Math.max(0L, totalCarriedUnits);
            totalTransportMass = finite(totalTransportMass);
            totalDeliveredUnits = Math.max(0L, totalDeliveredUnits);
            totalDeliveredMass = finite(totalDeliveredMass);
            completedLegs = Math.max(0L, completedLegs);
            averageCargoLossRatio = Math.max(0.0D, Math.min(1.0D,
                finite(averageCargoLossRatio)));
            totalRevenue = Math.max(0L, totalRevenue);
            totalCargoPurchaseSpend = Math.max(0L,
                totalCargoPurchaseSpend);
            highestSingleRevenue = Math.max(0L, highestSingleRevenue);
            visitedTradePointCount = Math.max(0, visitedTradePointCount);
        }
    }

    public record FavoriteCargoClass(String cargoClassId,
                                     long carriedUnits,
                                     double transportMass) {
        public static final FavoriteCargoClass EMPTY =
            new FavoriteCargoClass(CargoClass.NONE.id(), 0L, 0.0D);

        public FavoriteCargoClass {
            cargoClassId = CargoClass.from(cargoClassId).id();
            carriedUnits = Math.max(0L, carriedUnits);
            transportMass = finite(transportMass);
        }
    }

    public record RecentDelivery(long completedAtEpochMillis,
                                 String cargoGoodId, long netProfit) {
        public RecentDelivery {
            completedAtEpochMillis = Math.max(0L, completedAtEpochMillis);
            cargoGoodId = ItemCargoKey.normalize(cargoGoodId);
        }

        private static RecentDelivery from(
            PlayerCareerStatisticsSavedData.RecentDelivery delivery) {
            return new RecentDelivery(delivery.completedAtEpochMillis(),
                delivery.cargoGoodId(), delivery.netProfit());
        }
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }
}
