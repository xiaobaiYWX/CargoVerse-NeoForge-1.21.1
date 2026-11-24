package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.content.CargoMeasure;
import cn.or15.cargoverse.cargo.content.CargoSelectors;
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
        recordTrade(level, id, good, value, units, false);
    }

    public static void recordSale(ServerLevel level, String id, String good,
                                  int value, int units) {
        recordTrade(level, id, good, value, units, true);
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
            state.cargoGoodEconomy(), state.supply()));
    }


    private static void recordTrade(ServerLevel level, String id, String good,
                                    int value, int units,
                                    boolean input) {
        if (!TradePointRegistrationService.isActive(level, id)) return;
        var data = TradePointEconomySavedData.get(level);
        if (data == null) return;
        var config = TradePointDefinitionResolver.resolve(level, id);
        var state = TradePointDayProcessor.recoveredState(level, id);
        if ((input ? state.acquisition(good) : state.sale(good)).isEmpty()) return;
        var cargo = CargoDataReloadListener.INSTANCE.get();
        var measure = switch (CargoSelectors.kind(good)) {
            case SOLID -> cargo.good(ResourceLocation.parse(good)).map(option -> option.measure()).orElse(null);
            case LIQUID -> cargo.fluid(ResourceLocation.parse(good)).isPresent() ? CargoMeasure.LIQUID : null;
            case LIVING -> cargo.entityProperties(CargoSelectors.entityId(good)).isPresent() ? CargoMeasure.ENTITIES : null;
        };
        if (measure == null) return;
        data.put(applyCargoTrade(state, config, good, TradePointPricingService.baseUnitPrice(state, good, input),
            value, units, input, level.getGameTime(), measure));
    }

    static TradePointState applyCargoTrade(TradePointState state,
                                           TradePointDefinition config,
                                           String good, double baseValue,
                                           int value, int units,
                                           boolean input,
                                           long time) {
        return applyCargoTrade(state, config, good, baseValue, value, units, input, time, CargoMeasure.ITEMS);
    }
    static TradePointState applyCargoTrade(TradePointState state,TradePointDefinition config,String good,double baseValue,
        int value, int units, boolean input, long time, CargoMeasure measure) {
        units = Math.max(0, units);
        value = Math.max(0, value);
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
        return new TradePointState(state.tradePointId(), state.prosperityLevel(),
            0, state.activity(),
            add(state.totalTradeValue(), value),
            addInt(state.totalCargoBought(), input ? units : 0),
            addInt(state.totalCargoSold(), input ? 0 : units), time,
            state.inactiveDays(),
            Double.isFinite(daily) ? daily : Double.MAX_VALUE,
            state.lastActivityDay(), state.resourceCatalog(),
            state.outputCargoUnits(), dailyAcquisitions,
            state.currentDayShopSales(), economy, state.supply());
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
