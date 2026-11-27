package cn.or15.cargoverse.player;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Lifetime shipping statistics that survive license cancellation. */
public final class PlayerCareerStatisticsSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_player_career_statistics";
    public static final int MAX_RECENT_VISITS = 9;

    private final Map<UUID, Statistics> statisticsByPlayer = new LinkedHashMap<>();

    public static PlayerCareerStatisticsSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(PlayerCareerStatisticsSavedData::new,
                PlayerCareerStatisticsSavedData::load), DATA_NAME);
    }

    public static PlayerCareerStatisticsSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new PlayerCareerStatisticsSavedData();
        var players = tag.getList("Players", Tag.TAG_COMPOUND);
        for (int index = 0; index < Math.min(players.size(), SavedDataLimits.MAX_ENTRIES); index++) {
            var row = players.getCompound(index);
            if (row.hasUUID("PlayerId")) {
                data.statisticsByPlayer.put(row.getUUID("PlayerId"), Statistics.fromTag(row));
            }
        }
        return data;
    }

    public Statistics statistics(UUID playerId) {
        return playerId == null ? Statistics.EMPTY
            : statisticsByPlayer.getOrDefault(playerId, Statistics.EMPTY);
    }

    public void recordCompletedLeg(UUID playerId, long carriedItems, double transportMass) {
        if (playerId == null) return;
        put(playerId, statistics(playerId).withCompletedLeg(carriedItems, transportMass));
    }

    public void recordTrade(UUID playerId, RecentNaturalTrade station, int prosperityLevel,
                            long amount, TradeKind kind) {
        if (playerId == null || amount < 0) return;
        put(playerId, statistics(playerId).withTrade(station, prosperityLevel, amount, kind));
    }

    /** Captures the whole player row for an enclosing trade transaction. */
    public Runnable compensationFor(UUID playerId) {
        Statistics previous = statisticsByPlayer.get(playerId);
        return () -> {
            if (playerId == null) return;
            if (previous != null) statisticsByPlayer.put(playerId, previous);
            else statisticsByPlayer.remove(playerId);
            setDirty();
        };
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", SavedDataLimits.FORMAT_VERSION);
        var players = new ListTag();
        for (var entry : statisticsByPlayer.entrySet()) {
            if (players.size() >= SavedDataLimits.MAX_ENTRIES) break;
            var row = entry.getValue().toTag();
            row.putUUID("PlayerId", entry.getKey());
            players.add(row);
        }
        tag.put("Players", players);
        return tag;
    }

    private void put(UUID playerId, Statistics statistics) {
        if (!statisticsByPlayer.containsKey(playerId)
            && statisticsByPlayer.size() >= SavedDataLimits.MAX_ENTRIES) return;
        statisticsByPlayer.put(playerId, statistics);
        setDirty();
    }

    private static long add(long left, long right) {
        long amount = Math.max(0, right);
        return left > Long.MAX_VALUE - amount ? Long.MAX_VALUE : left + amount;
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? Math.max(0.0, value) : 0.0;
    }

    public enum TradeKind {
        CARGO_PURCHASE,
        CARGO_SALE,
        VENDING_PURCHASE
    }

    /** A negative amount marks a visit imported without per-station turnover. */
    public record StationTotal(String tradePointId, String name, int prosperityLevel, long amount) {
        public StationTotal {
            tradePointId = TradePointIds.normalize(tradePointId);
            name = RecentNaturalTrade.normalizeName(name, tradePointId);
            prosperityLevel = Math.clamp(prosperityLevel, 0, 5);
            amount = Math.max(-1, amount);
        }

        private CompoundTag toTag() {
            var tag = new CompoundTag();
            tag.putString("TradePointId", tradePointId);
            tag.putString("Name", name);
            tag.putInt("ProsperityLevel", prosperityLevel);
            tag.putLong("Amount", amount);
            return tag;
        }

        private static StationTotal fromTag(CompoundTag tag) {
            return new StationTotal(tag.getString("TradePointId"), tag.getString("Name"),
                tag.getInt("ProsperityLevel"), tag.getLong("Amount"));
        }
    }

    public record Statistics(double totalTransportMass, long totalCarriedItems, long completedLegs,
                             long totalCargoPurchaseSpend, long totalRevenue,
                             Map<String, StationTotal> stations, List<RecentNaturalTrade> recentVisits) {
        private static final Statistics EMPTY =
            new Statistics(0.0, 0, 0, 0, 0, Map.of(), List.of());

        public Statistics {
            totalTransportMass = finite(totalTransportMass);
            totalCarriedItems = Math.max(0, totalCarriedItems);
            completedLegs = Math.max(0, completedLegs);
            totalCargoPurchaseSpend = Math.max(0, totalCargoPurchaseSpend);
            totalRevenue = Math.max(0, totalRevenue);
            stations = Map.copyOf(stations);
            recentVisits = List.copyOf(recentVisits);
        }

        Statistics withCompletedLeg(long carriedItems, double mass) {
            double totalMass = totalTransportMass + finite(mass);
            return new Statistics(Math.min(totalMass, Double.MAX_VALUE),
                add(totalCarriedItems, carriedItems), add(completedLegs, 1),
                totalCargoPurchaseSpend, totalRevenue, stations, recentVisits);
        }

        Statistics withTrade(RecentNaturalTrade trade, int prosperityLevel, long amount, TradeKind kind) {
            String id = trade.tradePointId();
            var nextStations = new LinkedHashMap<>(stations);
            var nextVisits = new ArrayList<RecentNaturalTrade>(MAX_RECENT_VISITS);
            var previous = stations.get(id);
            if (previous != null || stations.size() < SavedDataLimits.MAX_ENTRIES) {
                long volume = add(previous == null ? 0 : Math.max(0, previous.amount()), amount);
                nextStations.put(id, new StationTotal(id, trade.stationName(), prosperityLevel, volume));
                nextVisits.add(trade);
            }
            recentVisits.stream().filter(visit -> !visit.tradePointId().equals(id))
                .limit(MAX_RECENT_VISITS - nextVisits.size()).forEach(nextVisits::add);
            long spend = kind == TradeKind.CARGO_PURCHASE ? add(totalCargoPurchaseSpend, amount) : totalCargoPurchaseSpend;
            long revenue = kind == TradeKind.CARGO_SALE ? add(totalRevenue, amount) : totalRevenue;
            return new Statistics(totalTransportMass, totalCarriedItems, completedLegs,
                spend, revenue, nextStations, nextVisits);
        }

        public int visitedTradePointCount() {
            return stations.size();
        }

        public StationTotal preferredTradePoint() {
            return stations.values().stream().filter(station -> station.amount() >= 0)
                .min(Comparator.comparingLong(StationTotal::amount).reversed()
                    .thenComparing(StationTotal::tradePointId)).orElse(null);
        }

        private CompoundTag toTag() {
            var tag = new CompoundTag();
            tag.putDouble("TotalTransportMass", totalTransportMass);
            tag.putLong("TotalCarriedItems", totalCarriedItems);
            tag.putLong("CompletedLegs", completedLegs);
            tag.putLong("TotalCargoPurchaseSpend", totalCargoPurchaseSpend);
            tag.putLong("TotalRevenue", totalRevenue);
            var stationTags = new ListTag();
            stations.values().forEach(station -> stationTags.add(station.toTag()));
            tag.put("Stations", stationTags);
            var visits = new ListTag();
            recentVisits.forEach(visit -> visits.add(visit.toTag()));
            tag.put("RecentNaturalTrades", visits);
            return tag;
        }

        private static Statistics fromTag(CompoundTag tag) {
            var stations = new LinkedHashMap<String, StationTotal>();
            var entries = tag.getList("Stations", Tag.TAG_COMPOUND);
            for (int index = 0; index < Math.min(entries.size(), SavedDataLimits.MAX_ENTRIES); index++) {
                var station = StationTotal.fromTag(entries.getCompound(index));
                if (!station.tradePointId().isBlank()) stations.putIfAbsent(station.tradePointId(), station);
            }
            var visits = new LinkedHashMap<String, RecentNaturalTrade>();
            var visitTags = tag.getList("RecentNaturalTrades", Tag.TAG_COMPOUND);
            for (int index = 0; index < Math.min(visitTags.size(), MAX_RECENT_VISITS); index++) {
                var visit = RecentNaturalTrade.fromTag(visitTags.getCompound(index));
                if (visit == null) continue;
                String id = visit.tradePointId();
                addLegacyStation(stations, id, visit.stationName());
                if (stations.containsKey(id)) visits.putIfAbsent(id, visit);
            }
            var oldVisits = tag.getList("VisitedTradePoints", Tag.TAG_STRING);
            for (int index = 0; index < Math.min(oldVisits.size(), SavedDataLimits.MAX_ENTRIES); index++) {
                String id = TradePointIds.normalize(oldVisits.getString(index));
                if (!id.isBlank()) addLegacyStation(stations, id, id);
            }
            long items = tag.contains("TotalCarriedItems", Tag.TAG_LONG)
                ? tag.getLong("TotalCarriedItems") : legacySolidUnits(tag);
            return new Statistics(tag.getDouble("TotalTransportMass"), items, tag.getLong("CompletedLegs"),
                tag.getLong("TotalCargoPurchaseSpend"), tag.getLong("TotalRevenue"),
                stations, List.copyOf(visits.values()));
        }

        private static void addLegacyStation(Map<String, StationTotal> stations, String id, String name) {
            if (stations.size() < SavedDataLimits.MAX_ENTRIES) {
                stations.putIfAbsent(id, new StationTotal(id, name, 0, -1));
            }
        }

        private static long legacySolidUnits(CompoundTag tag) {
            var classes = tag.getList("CargoClassTotals", Tag.TAG_COMPOUND);
            for (int index = 0; index < Math.min(classes.size(), SavedDataLimits.MAX_ENTRIES); index++) {
                var row = classes.getCompound(index);
                if ("solid".equals(row.getString("CargoClass"))) return row.getLong("CarriedUnits");
            }
            return 0;
        }
    }
}
