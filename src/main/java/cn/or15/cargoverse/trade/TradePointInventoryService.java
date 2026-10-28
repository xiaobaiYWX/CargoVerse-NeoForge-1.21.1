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

    /** Exact native subtraction prevents fractional operation stock from accumulating floating-point drift. */
    public static boolean consumeOutputAmount(ServerLevel level,String point,String good,int amount,
        cn.or15.cargoverse.cargo.content.CargoMeasure measure) {
        if (amount <= 0 || !TradePointRegistrationService.isActive(level,point)) return false;
        var data=TradePointEconomySavedData.get(level); if(data==null) return false;
        var state=TradePointDayProcessor.recoveredState(level,point);
        var sale=state.resourceCatalog().sale(good).orElse(null); if(sale==null) return false;
        if(!sale.createInventory()) return true;
        int available=measure.availableNative(state.outputCargoUnits().getOrDefault(good,0D));
        if(available<amount) return false;
        var outputs=new LinkedHashMap<>(state.outputCargoUnits());
        outputs.put(good,measure.subtractNative(state.outputCargoUnits().getOrDefault(good,0D),amount));
        data.put(state.withOutputInventory(Map.copyOf(outputs))); return true;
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
