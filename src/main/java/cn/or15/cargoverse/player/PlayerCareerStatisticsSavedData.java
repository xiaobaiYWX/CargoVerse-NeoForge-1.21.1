package cn.or15.cargoverse.player;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import cn.or15.cargoverse.trade.CargoClass;
import cn.or15.cargoverse.trade.ItemCargoKey;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Lifetime shipping statistics that survive license cancellation. */
public final class PlayerCareerStatisticsSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_player_career_statistics";
    public static final int MAX_RECENT_DELIVERIES = 8;

    private final Map<UUID, Statistics> statisticsByPlayer =
        new LinkedHashMap<>();

    public static PlayerCareerStatisticsSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(PlayerCareerStatisticsSavedData::new,
                PlayerCareerStatisticsSavedData::load), DATA_NAME);
    }

    public static PlayerCareerStatisticsSavedData load(
        CompoundTag tag, HolderLookup.Provider registries) {
        PlayerCareerStatisticsSavedData data =
            new PlayerCareerStatisticsSavedData();
        ListTag players = tag.getList("Players", Tag.TAG_COMPOUND);
        for (int index = 0; index < Math.min(players.size(),
            SavedDataLimits.MAX_ENTRIES); index++) {
            CompoundTag row = players.getCompound(index);
            if (!row.hasUUID("PlayerId")) continue;
            data.statisticsByPlayer.put(row.getUUID("PlayerId"),
                Statistics.fromTag(row));
        }
        return data;
    }

    public Statistics statistics(UUID playerId) {
        return playerId == null ? Statistics.EMPTY
            : statisticsByPlayer.getOrDefault(playerId, Statistics.EMPTY);
    }

    public void recordCompletedLeg(UUID playerId, String originTradePointId,
                                   String destinationTradePointId,
                                   String cargoClassId, long carriedUnits,
                                   double unitMass,
                                   double lostUnits) {
        if (playerId == null || carriedUnits <= 0L) return;
        put(playerId, statistics(playerId).withCompletedLeg(
            originTradePointId, destinationTradePointId, cargoClassId,
            carriedUnits, unitMass, lostUnits));
    }

    public void recordCargoDelivery(UUID playerId, String tradePointId,
                                    String cargoGoodId, long deliveredUnits,
                                    double unitMass, long revenue,
                                    long acquisitionCost,
                                    long completedAtEpochMillis) {
        if (playerId == null || deliveredUnits <= 0L) return;
        put(playerId, statistics(playerId).withDelivery(tradePointId,
            cargoGoodId, deliveredUnits, unitMass, revenue, acquisitionCost,
            completedAtEpochMillis));
    }

    public void recordCargoPurchase(UUID playerId, String tradePointId,
                                    long expenditure) {
        if (playerId == null || expenditure < 0L) return;
        put(playerId, statistics(playerId).withPurchase(tradePointId,
            expenditure));
    }

    public void recordCargoLoss(UUID playerId, double lostUnits) {
        if (playerId == null || !Double.isFinite(lostUnits)
            || lostUnits <= 0.0D) return;
        put(playerId, statistics(playerId).withLoss(lostUnits));
    }

    /** Captures the whole player row for an enclosing trade transaction. */
    public Runnable compensationFor(UUID playerId) {
        boolean present = playerId != null
            && statisticsByPlayer.containsKey(playerId);
        Statistics previous = statistics(playerId);
        return () -> {
            if (playerId == null) return;
            if (present) statisticsByPlayer.put(playerId, previous);
            else statisticsByPlayer.remove(playerId);
            setDirty();
        };
    }

    @Override
    public CompoundTag save(CompoundTag tag,
                            HolderLookup.Provider registries) {
        tag.putInt("DataVersion", SavedDataLimits.FORMAT_VERSION);
        ListTag players = new ListTag();
        for (Map.Entry<UUID, Statistics> entry
            : statisticsByPlayer.entrySet()) {
            if (players.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag row = entry.getValue().toTag();
            row.putUUID("PlayerId", entry.getKey());
            players.add(row);
        }
        tag.put("Players", players);
        return tag;
    }

    private void put(UUID playerId, Statistics statistics) {
        if (!statisticsByPlayer.containsKey(playerId)
            && statisticsByPlayer.size() >= SavedDataLimits.MAX_ENTRIES) {
            return;
        }
        statisticsByPlayer.put(playerId, statistics);
        setDirty();
    }

    private static Set<String> withVisited(Set<String> current,
                                           String... pointIds) {
        LinkedHashSet<String> result = new LinkedHashSet<>(current);
        if (pointIds != null) {
            for (String raw : pointIds) {
                String pointId = TradePointIds.normalize(raw);
                if (!pointId.isBlank()
                    && result.size() < SavedDataLimits.MAX_ENTRIES) {
                    result.add(pointId);
                }
            }
        }
        return result;
    }

    private static Map<String, CargoClassTotal> withCargoClassTotal(
        Map<String, CargoClassTotal> current, String rawCargoClassId,
        long carriedUnits, double transportMass) {
        CargoClass cargoClass = CargoClass.from(rawCargoClassId);
        if (cargoClass == CargoClass.NONE) return current;
        LinkedHashMap<String, CargoClassTotal> result =
            new LinkedHashMap<>(current);
        CargoClassTotal old = result.getOrDefault(cargoClass.id(),
            CargoClassTotal.EMPTY);
        result.put(cargoClass.id(), new CargoClassTotal(
            add(old.carriedUnits(), carriedUnits),
            add(old.transportMass(), transportMass)));
        return result;
    }

    private static List<RecentDelivery> withRecentDelivery(
        List<RecentDelivery> current, String rawCargoGoodId, long netProfit,
        long completedAtEpochMillis) {
        String cargoGoodId = ItemCargoKey.normalize(rawCargoGoodId);
        if (ItemCargoKey.NONE.id().equals(cargoGoodId)) return current;
        ArrayList<RecentDelivery> result = new ArrayList<>(
            MAX_RECENT_DELIVERIES);
        result.add(new RecentDelivery(completedAtEpochMillis, cargoGoodId,
            netProfit));
        if (current != null) {
            current.stream().limit(MAX_RECENT_DELIVERIES - 1L)
                .forEach(result::add);
        }
        return result;
    }

    private static long add(long left, long right) {
        long safeLeft = Math.max(0L, left);
        long safeRight = Math.max(0L, right);
        return safeLeft > Long.MAX_VALUE - safeRight
            ? Long.MAX_VALUE : safeLeft + safeRight;
    }

    private static double add(double left, double right) {
        double result = finite(left) + finite(right);
        return Double.isFinite(result) ? result : Double.MAX_VALUE;
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }

    public record Statistics(long totalCarriedUnits,
                             double totalTransportMass,
                             long totalDeliveredUnits,
                             double totalDeliveredMass,
                             long completedLegs,
                             long totalRevenue,
                             long totalCargoPurchaseSpend,
                             double totalLostUnits,
                             long highestSingleRevenue,
                             Set<String> visitedTradePoints,
                             Map<String, CargoClassTotal> cargoClassTotals,
                             List<RecentDelivery> recentDeliveries) {
        public static final Statistics EMPTY = new Statistics(0L, 0.0D, 0L,
            0.0D, 0L, 0L, 0L, 0.0D, 0L, Set.of(), Map.of(), List.of());

        public Statistics {
            totalCarriedUnits = Math.max(0L, totalCarriedUnits);
            totalTransportMass = finite(totalTransportMass);
            totalDeliveredUnits = Math.max(0L, totalDeliveredUnits);
            totalDeliveredMass = finite(totalDeliveredMass);
            completedLegs = Math.max(0L, completedLegs);
            totalRevenue = Math.max(0L, totalRevenue);
            totalCargoPurchaseSpend = Math.max(0L,
                totalCargoPurchaseSpend);
            totalLostUnits = finite(totalLostUnits);
            highestSingleRevenue = Math.max(0L, highestSingleRevenue);
            visitedTradePoints = visitedTradePoints == null ? Set.of()
                : Set.copyOf(new LinkedHashSet<>(visitedTradePoints));
            LinkedHashMap<String, CargoClassTotal> safeTotals =
                new LinkedHashMap<>();
            if (cargoClassTotals != null) {
                for (CargoClass cargoClass : CargoClass.values()) {
                    if (cargoClass == CargoClass.NONE) continue;
                    CargoClassTotal total = cargoClassTotals.get(
                        cargoClass.id());
                    if (total != null && total.carriedUnits() > 0L) {
                        safeTotals.put(cargoClass.id(), total);
                    }
                }
            }
            cargoClassTotals = Map.copyOf(safeTotals);
            recentDeliveries = recentDeliveries == null ? List.of()
                : List.copyOf(recentDeliveries.stream()
                    .filter(java.util.Objects::nonNull)
                    .limit(MAX_RECENT_DELIVERIES).toList());
        }

        Statistics withCompletedLeg(String originTradePointId,
                                    String destinationTradePointId,
                                    String cargoClassId, long carriedUnits,
                                    double unitMass, double lostUnits) {
            double mass = carriedUnits * finite(unitMass);
            return new Statistics(add(totalCarriedUnits, carriedUnits),
                add(totalTransportMass, mass), totalDeliveredUnits,
                totalDeliveredMass, add(completedLegs, 1L), totalRevenue,
                totalCargoPurchaseSpend, add(totalLostUnits, lostUnits),
                highestSingleRevenue, withVisited(visitedTradePoints,
                originTradePointId, destinationTradePointId),
                withCargoClassTotal(cargoClassTotals, cargoClassId,
                    carriedUnits, mass), recentDeliveries);
        }

        Statistics withDelivery(String tradePointId, String cargoGoodId,
                                long deliveredUnits, double unitMass,
                                long revenue, long acquisitionCost,
                                long completedAtEpochMillis) {
            long safeRevenue = Math.max(0L, revenue);
            return new Statistics(totalCarriedUnits, totalTransportMass,
                add(totalDeliveredUnits, deliveredUnits),
                add(totalDeliveredMass, deliveredUnits * finite(unitMass)),
                completedLegs, add(totalRevenue, safeRevenue),
                totalCargoPurchaseSpend, totalLostUnits,
                Math.max(highestSingleRevenue, safeRevenue),
                withVisited(visitedTradePoints, tradePointId),
                cargoClassTotals, withRecentDelivery(recentDeliveries,
                    cargoGoodId, safeRevenue - Math.max(0L, acquisitionCost),
                    completedAtEpochMillis));
        }

        Statistics withPurchase(String tradePointId, long expenditure) {
            return new Statistics(totalCarriedUnits, totalTransportMass,
                totalDeliveredUnits, totalDeliveredMass, completedLegs,
                totalRevenue, add(totalCargoPurchaseSpend, expenditure),
                totalLostUnits, highestSingleRevenue,
                withVisited(visitedTradePoints, tradePointId),
                cargoClassTotals, recentDeliveries);
        }

        Statistics withLoss(double lostUnits) {
            return new Statistics(totalCarriedUnits, totalTransportMass,
                totalDeliveredUnits, totalDeliveredMass, completedLegs,
                totalRevenue, totalCargoPurchaseSpend,
                add(totalLostUnits, lostUnits), highestSingleRevenue,
                visitedTradePoints, cargoClassTotals, recentDeliveries);
        }

        public long netTransportRevenue() {
            return totalRevenue - totalCargoPurchaseSpend;
        }

        public int visitedTradePointCount() {
            return visitedTradePoints.size();
        }

        public double averageCargoLossRatio() {
            if (totalCarriedUnits <= 0L) return 0.0D;
            return Math.max(0.0D, Math.min(1.0D,
                totalLostUnits / totalCarriedUnits));
        }

        public String favoriteCargoClassId() {
            String favorite = CargoClass.NONE.id();
            CargoClassTotal favoriteTotal = CargoClassTotal.EMPTY;
            for (CargoClass cargoClass : CargoClass.values()) {
                if (cargoClass == CargoClass.NONE) continue;
                CargoClassTotal candidate = cargoClassTotals.get(
                    cargoClass.id());
                if (candidate != null && (candidate.carriedUnits()
                    > favoriteTotal.carriedUnits()
                    || candidate.carriedUnits() == favoriteTotal.carriedUnits()
                    && candidate.transportMass()
                    > favoriteTotal.transportMass())) {
                    favorite = cargoClass.id();
                    favoriteTotal = candidate;
                }
            }
            return favorite;
        }

        public CargoClassTotal favoriteCargoClassTotal() {
            return cargoClassTotals.getOrDefault(favoriteCargoClassId(),
                CargoClassTotal.EMPTY);
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putLong("TotalCarriedUnits", totalCarriedUnits);
            tag.putDouble("TotalTransportMass", totalTransportMass);
            tag.putLong("TotalDeliveredUnits", totalDeliveredUnits);
            tag.putDouble("TotalDeliveredMass", totalDeliveredMass);
            tag.putLong("CompletedLegs", completedLegs);
            tag.putLong("TotalRevenue", totalRevenue);
            tag.putLong("TotalCargoPurchaseSpend", totalCargoPurchaseSpend);
            tag.putDouble("TotalLostUnits", totalLostUnits);
            tag.putLong("HighestSingleRevenue", highestSingleRevenue);
            ListTag points = new ListTag();
            visitedTradePoints.stream().limit(SavedDataLimits.MAX_ENTRIES)
                .map(StringTag::valueOf).forEach(points::add);
            tag.put("VisitedTradePoints", points);
            ListTag cargoClasses = new ListTag();
            for (CargoClass cargoClass : CargoClass.values()) {
                CargoClassTotal total = cargoClassTotals.get(cargoClass.id());
                if (total == null) continue;
                CompoundTag row = new CompoundTag();
                row.putString("CargoClass", cargoClass.id());
                row.putLong("CarriedUnits", total.carriedUnits());
                row.putDouble("TransportMass", total.transportMass());
                cargoClasses.add(row);
            }
            tag.put("CargoClassTotals", cargoClasses);
            ListTag recent = new ListTag();
            recentDeliveries.stream().limit(MAX_RECENT_DELIVERIES)
                .map(RecentDelivery::toTag).forEach(recent::add);
            tag.put("RecentDeliveries", recent);
            return tag;
        }

        static Statistics fromTag(CompoundTag tag) {
            LinkedHashSet<String> points = new LinkedHashSet<>();
            ListTag pointTags = tag.getList("VisitedTradePoints",
                Tag.TAG_STRING);
            for (int index = 0; index < Math.min(pointTags.size(),
                SavedDataLimits.MAX_ENTRIES); index++) {
                String pointId = TradePointIds.normalize(
                    pointTags.getString(index));
                if (!pointId.isBlank()) points.add(pointId);
            }
            LinkedHashMap<String, CargoClassTotal> cargoClassTotals =
                new LinkedHashMap<>();
            ListTag cargoClassTags = tag.getList("CargoClassTotals",
                Tag.TAG_COMPOUND);
            for (int index = 0; index < Math.min(cargoClassTags.size(),
                CargoClass.values().length); index++) {
                CompoundTag row = cargoClassTags.getCompound(index);
                CargoClass cargoClass = CargoClass.from(
                    row.getString("CargoClass"));
                if (cargoClass == CargoClass.NONE) continue;
                CargoClassTotal total = new CargoClassTotal(
                    row.getLong("CarriedUnits"),
                    row.getDouble("TransportMass"));
                if (total.carriedUnits() > 0L) {
                    cargoClassTotals.put(cargoClass.id(), total);
                }
            }
            ArrayList<RecentDelivery> recentDeliveries = new ArrayList<>();
            ListTag recentTags = tag.getList("RecentDeliveries",
                Tag.TAG_COMPOUND);
            for (int index = 0; index < Math.min(recentTags.size(),
                MAX_RECENT_DELIVERIES); index++) {
                RecentDelivery delivery = RecentDelivery.fromTag(
                    recentTags.getCompound(index));
                if (!ItemCargoKey.NONE.id().equals(delivery.cargoGoodId())) {
                    recentDeliveries.add(delivery);
                }
            }
            return new Statistics(tag.getLong("TotalCarriedUnits"),
                tag.getDouble("TotalTransportMass"),
                tag.getLong("TotalDeliveredUnits"),
                tag.getDouble("TotalDeliveredMass"),
                tag.getLong("CompletedLegs"), tag.getLong("TotalRevenue"),
                tag.getLong("TotalCargoPurchaseSpend"),
                tag.getDouble("TotalLostUnits"),
                tag.getLong("HighestSingleRevenue"), points,
                cargoClassTotals, recentDeliveries);
        }
    }

    public record CargoClassTotal(long carriedUnits, double transportMass) {
        public static final CargoClassTotal EMPTY =
            new CargoClassTotal(0L, 0.0D);

        public CargoClassTotal {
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

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putLong("CompletedAt", completedAtEpochMillis);
            tag.putString("ItemCargoKey", cargoGoodId);
            tag.putLong("NetProfit", netProfit);
            return tag;
        }

        static RecentDelivery fromTag(CompoundTag tag) {
            return new RecentDelivery(tag.getLong("CompletedAt"),
                tag.getString("ItemCargoKey"), tag.getLong("NetProfit"));
        }
    }
}
