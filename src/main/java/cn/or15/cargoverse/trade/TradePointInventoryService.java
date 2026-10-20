package cn.or15.cargoverse.trade;

import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;
import java.util.Map;

/** Owns atomic reads and mutations of a trade point's shared cargo-unit inventory. */
public final class TradePointInventoryService {
    private TradePointInventoryService() {
    }

    public static double outputUnits(ServerLevel level, String tradePointId, String cargoGood) {
        return availableSaleUnits(TradePointDayProcessor.recoveredState(level, tradePointId), cargoGood);
    }

    static double availableSaleUnits(TradePointState state, String cargoGood) {
        if (state == null) return 0.0D;
        String id = ItemCargoKey.normalize(cargoGood);
        var listing = state.resourceCatalog().sale(id);
        if (listing.isEmpty()) return 0.0D;
        return listing.get().createInventory()
            ? Math.max(0.0D, state.outputCargoUnits().getOrDefault(id, 0.0D))
            : Double.MAX_VALUE;
    }

    public static boolean consumeOutputUnits(ServerLevel level,
                                             String tradePointId,
                                             String cargoGood,
                                             int requiredUnits) {
        if (requiredUnits <= 0) return true;
        if (!TradePointRegistrationService.isActive(level, tradePointId)) return false;
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return false;

        TradePointState state =
            TradePointDayProcessor.recoveredState(level, tradePointId);
        String id = ItemCargoKey.normalize(cargoGood);
        var listing = state.resourceCatalog().sale(id).orElse(null);
        if (listing == null) return false;
        if (!listing.createInventory()) return true;
        double available = state.outputCargoUnits().getOrDefault(id, 0.0D);
        if (available < requiredUnits) return false;

        Map<String, Double> outputs = new LinkedHashMap<>(state.outputCargoUnits());
        outputs.put(id, Math.max(0.0D, available - requiredUnits));
        data.put(state.withOutputInventory(Map.copyOf(outputs)));
        return true;
    }

    /** Restocks only finite sale listings; acquisitions have no inventory. */
    static Map<String, Double> recover(TradePointState state, long days) {
        Map<String, Double> outputs = new LinkedHashMap<>(state.outputCargoUnits());
        state.resourceCatalog().sales().stream()
            .filter(e -> e.createInventory() && e.dailyRestockPerGood() > 0)
            .forEach(e -> {
                String id = e.cargoGood().toString();
                double restored = outputs.getOrDefault(id, 0D)
                    + e.dailyRestockPerGood() * Math.max(0L, days);
                outputs.put(id, Math.min(e.capacityPerGood(), restored));
            });
        return Map.copyOf(outputs);
    }

}
