package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;
import java.util.Map;

/** Activity counts base-value cargo throughput, never payment prices or click counts. */
public final class TradePointTransactionService {
    private TradePointTransactionService() {
    }

    public static void recordPurchase(ServerLevel level, String id, String good,
                                      int value, int units) {
        recordTrade(level, id, good, value, 0, units, false);
    }

    public static void recordSale(ServerLevel level, String id, String good,
                                  int value, int experience, int units) {
        recordTrade(level, id, good, value, experience, units, true);
    }

    /** Records a direct-VB item-shop purchase without ItemCargoKey throughput. */
    public static void recordShopSale(ServerLevel level, String id,
                                      long paymentValue) {
        recordEquipmentPurchase(level, id, paymentValue);
    }

    public static void recordEquipmentPurchase(ServerLevel level, String id,
                                               long value) {
        if (!TradePointRegistrationService.isActive(level, id)) return;
        var data = TradePointEconomySavedData.get(level);
        if (data == null) return;
        var state = TradePointDayProcessor.recoveredState(level, id);
        data.put(new TradePointState(state.tradePointId(),
            state.prosperityLevel(), state.prosperityExperience(), state.activity(),
            add(state.totalTradeValue(), value), state.totalCargoBought(),
            state.totalCargoSold(), level.getGameTime(), state.inactiveDays(),
            state.currentDayTradeValue(), state.lastActivityDay(),
            state.resourceCatalog(), state.outputCargoUnits(),
            state.currentDayAcquisitionUnits(), state.currentDayShopSales(),
            state.cargoGoodEconomy()));
    }


    private static void recordTrade(ServerLevel level, String id, String good,
                                    int value, int experience, int units,
                                    boolean input) {
        if (!TradePointRegistrationService.isActive(level, id)) return;
        var data = TradePointEconomySavedData.get(level);
        if (data == null) return;
        var config = TradePointDefinitionResolver.resolve(level, id);
        var state = TradePointDayProcessor.recoveredState(level, id);
        var definition = CargoDataReloadListener.INSTANCE.get()
            .good(ResourceLocation.tryParse(good)).orElse(null);
        if (definition == null && CargoDataReloadListener.INSTANCE.get().fluid(ResourceLocation.tryParse(good)).isEmpty() || (input ? state.resourceCatalog().acquisition(good)
            : state.resourceCatalog().sale(good)).isEmpty()) return;
        data.put(applyCargoTrade(state, config, good, TradePointPricingService.baseUnitPrice(state, good, input),
            value, experience, units, input, level.getGameTime(), definition==null?cn.or15.cargoverse.cargo.content.CargoMeasure.LIQUID:definition.measure()));
    }

    static TradePointState applyCargoTrade(TradePointState state,
                                           TradePointDefinition config,
                                           String good, double baseValue,
                                           int value, int experience, int units,
                                           boolean input,
                                           long time) {
        return applyCargoTrade(state,config,good,baseValue,value,experience,units,input,time,
            cn.or15.cargoverse.cargo.content.CargoMeasure.ITEMS);
    }
    static TradePointState applyCargoTrade(TradePointState state,TradePointDefinition config,String good,double baseValue,
        int value,int experience,int units,boolean input,long time,cn.or15.cargoverse.cargo.content.CargoMeasure measure) {
        units = Math.max(0, units);
        value = Math.max(0, value);
        var progress = TradePointProgressionService.addProsperityExperience(
            config, state.prosperityLevel(), state.prosperityExperience(),
            input ? experience : 0);
        Map<String, ItemMarketEconomyState> economy =
            new LinkedHashMap<>(state.cargoGoodEconomy());
        var old = economy.getOrDefault(good,
            ItemMarketEconomyState.empty(good));
        boolean dynamic = config.pricing().dynamicEnabled();
        economy.put(good, new ItemMarketEconomyState(good, old.buyModifier(),
            old.sellModifier(), old.previousBuyModifier(),
            old.previousSellModifier(),
            dynamic && !input ? addInt(old.pendingBuyTrades(), 1)
                : old.pendingBuyTrades(),
            dynamic && input ? addInt(old.pendingSellTrades(), 1)
                : old.pendingSellTrades(),
            addInt(old.boughtCount(), input ? units : 0),
            addInt(old.soldCount(), input ? 0 : units),
            add(old.tradeValue(), value), time));
        double daily = state.currentDayTradeValue()
            + TradePointProgressionService.tradeActivityValue(measure.operations(units), baseValue,
                input, config);
        Map<String, Integer> dailyAcquisitions = input
            ? TradePointAcquisitionLimit.record(state, good, units, measure)
            : state.currentDayAcquisitionUnits();
        return new TradePointState(state.tradePointId(), progress.level(),
            progress.experience(), state.activity(),
            add(state.totalTradeValue(), value),
            addInt(state.totalCargoBought(), input ? units : 0),
            addInt(state.totalCargoSold(), input ? 0 : units), time,
            state.inactiveDays(),
            Double.isFinite(daily) ? daily : Double.MAX_VALUE,
            state.lastActivityDay(), state.resourceCatalog(),
            state.outputCargoUnits(), dailyAcquisitions,
            state.currentDayShopSales(), economy);
    }

    private static long add(long left, long right) {
        long safeLeft = Math.max(0L, left);
        long safeRight = Math.max(0L, right);
        return safeLeft > Long.MAX_VALUE - safeRight
            ? Long.MAX_VALUE : safeLeft + safeRight;
    }

    private static int addInt(int left, int right) {
        return (int)Math.min(Integer.MAX_VALUE, add(left, right));
    }

}
