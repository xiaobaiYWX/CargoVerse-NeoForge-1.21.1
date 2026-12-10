package cn.or15.cargoverse.trade;

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BuiltinProsperitySupplyTest {
    @Test
    void manufacturerStagesHaveSharedBasicsAndDoNotLeakIntoGroundStations() throws Exception {
        var files = TradePointTestData.stationFiles();
        var stations = files.definitions();
        var supplies = files.supplies();
        assertEquals(stations.keySet(), supplies.keySet());
        Set<String> manufacturers = new HashSet<>();
        for (var entry : stations.entrySet()) {
            if (!entry.getKey().getPath().contains("/sky_station/")) continue;
            var station = entry.getValue().getAsJsonObject();
            String manufacturer = station.get("manufacturer").getAsString();
            assertTrue(manufacturers.add(manufacturer), manufacturer);
            String supplyId = entry.getKey().toString();
            var supply = supplies.get(entry.getKey()).getAsJsonObject();
            assertEquals(1, supply.get("schema_version").getAsInt());
            var stages = supply.getAsJsonArray("stages");
            assertEquals(5, stages.size());
            for (int level = 0; level < stages.size(); level++) {
                var stage = stages.get(level).getAsJsonArray();
                assertEquals(4, stage.size(), supplyId);
                Set<String> identities = new HashSet<>(), demandIds = new HashSet<>();
                int quantity = 0;
                double reputation = 0;
                for (var value : stage) {
                    var demand = value.getAsJsonObject();
                    assertTrue(identities.add(identity(demand)), supplyId);
                    assertTrue(demandIds.add(demand.get("id").getAsString()), supplyId);
                    assertTrue(demand.get("quantity").getAsInt() > 0);
                    quantity += demand.get("quantity").getAsInt();
                    reputation += demand.get("reputation").getAsDouble();
                }
                assertTrue(identities.contains("solid:cargoverse:industrial_components"));
                assertTrue(identities.contains("solid:cargoverse:standard_fasteners"));
                assertEquals(32 << level, quantity);
                int[] rewards = manufacturer.equals("cargoverse:hri")
                    ? new int[]{14, 28, 32, 42, 56} : new int[]{14, 26, 34, 42, 56};
                assertEquals(rewards[level], reputation);
            }
        }
        assertEquals(8, manufacturers.size());
    }

    @Test
    void everySkyStationCanReachMaximumWithoutBuyingFutureLevelMaterials() throws Exception {
        var files = TradePointTestData.stationFiles();
        var stations = new HashMap<>(files.definitions());
        stations.keySet().removeIf(id -> id.getPath().contains("/test_station/"));
        var supplies = files.supplies();
        var trades = files.trades();
        Map<net.minecraft.resources.ResourceLocation, Integer> levels = new HashMap<>();
        stations.keySet().forEach(id -> levels.put(id, 0));
        // Ground stations stay at level zero: the large-station network must bootstrap
        // without assuming upgraded outposts or creative/test-only suppliers.
        boolean advanced;
        do {
            Set<String> available = new HashSet<>();
            for (var entry : stations.entrySet()) {
                var trade = trades.get(entry.getKey()).getAsJsonObject();
                for (var value : trade.getAsJsonArray("sales")) {
                    var sale = value.getAsJsonObject();
                    int unlock = sale.has("min_prosperity_level") ? sale.get("min_prosperity_level").getAsInt() : 0;
                    if (unlock <= levels.get(entry.getKey())) available.add(identity(sale));
                }
            }
            advanced = false;
            for (var entry : stations.entrySet()) {
                if (!entry.getKey().getPath().contains("/sky_station/")) continue;
                var stages = supplies.get(entry.getKey()).getAsJsonObject().getAsJsonArray("stages");
                int level = levels.get(entry.getKey());
                if (level >= stages.size()) continue;
                boolean reachable = true;
                for (var demand : stages.get(level).getAsJsonArray()) {
                    reachable &= available.contains(identity(demand.getAsJsonObject()));
                }
                if (reachable) { levels.put(entry.getKey(), level + 1); advanced = true; }
            }
        } while (advanced);
        for (var entry : stations.entrySet()) {
            if (entry.getKey().getPath().contains("/sky_station/")) {
                assertEquals(5, levels.get(entry.getKey()), "Unreachable upgrade chain: " + entry.getKey());
            }
        }
    }

    private static String identity(JsonObject row) {
        String type = row.has("type") ? row.get("type").getAsString() : "solid";
        String field = type.equals("liquid") ? "fluid" : type.equals("living") ? "entity" : "item";
        return type + ":" + row.get(field).getAsString()
            + (row.has("components") ? row.get("components").toString() : "");
    }


}
