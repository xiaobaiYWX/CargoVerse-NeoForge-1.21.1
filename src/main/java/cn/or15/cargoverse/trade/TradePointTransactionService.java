package cn.or15.cargoverse.trade;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Activity counts base-value cargo throughput, never payment prices or click counts. */
public final class TradePointTransactionService {
    private TradePointTransactionService() {
    }

    public static void recordPurchase(ServerLevel level, String id, String good,
                                      int value, int units) {
        recordTrade(level, id, good, value, 0, units, false, false);
    }

    public static void recordSale(ServerLevel level, String id, String good,
                                  int value, int experience, int units) {
        recordTrade(level, id, good, value, experience, units, true, true);
    }

    /**
     * Records one vending-machine purchase after its output stock was consumed.
     * The consumed cargo map is authoritative: every concrete CargoGood receives
     * its actual throughput and a proportional share of the player's payment.
     */
    public static void recordShopSale(ServerLevel level, String id,
                                      Map<String, Double> consumedCargo,
                                      long paymentValue) {
        if (!TradePointRegistrationService.isActive(level, id)) {
            throw new IllegalStateException("Trade point is not active: " + id);
        }
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) {
            throw new IllegalStateException("Trade point economy storage is unavailable");
        }

        TradePointDefinition config = TradePointDefinitionResolver.resolve(level, id);
        TradePointState state = TradePointDayProcessor.recoveredState(level, id);
        List<ConsumedCargo> consumed = normalizeConsumption(consumedCargo, state);
        Map<String, CargoGoodEconomyState> economy =
            new LinkedHashMap<>(state.cargoGoodEconomy());
        long normalizedPayment = Math.max(0L, paymentValue);
        long remainingPayment = normalizedPayment;
        double totalWeight = consumed.stream().mapToDouble(ConsumedCargo::valueWeight).sum();
        double dailyValue = state.currentDayTradeValue();
        double totalAmount = 0.0D;

        for (int index = 0; index < consumed.size(); index++) {
            ConsumedCargo cargo = consumed.get(index);
            boolean last = index == consumed.size() - 1;
            long allocatedPayment = last
                ? remainingPayment
                : allocatedPayment(normalizedPayment, remainingPayment,
                    cargo.valueWeight(), totalWeight);
            remainingPayment -= allocatedPayment;
            totalAmount += cargo.amount();
            dailyValue += TradePointProgressionService.tradeActivityValue(
                cargo.amount(), cargo.definition().baseValue(), false, config);

            CargoGoodEconomyState old = economy.getOrDefault(cargo.id(),
                CargoGoodEconomyState.empty(cargo.id()));
            boolean dynamic = config.pricing().dynamicEnabled();
            economy.put(cargo.id(), new CargoGoodEconomyState(cargo.id(),
                old.buyModifier(), old.sellModifier(),
                old.previousBuyModifier(), old.previousSellModifier(),
                dynamic ? addInt(old.pendingBuyTrades(), 1)
                    : old.pendingBuyTrades(),
                old.pendingSellTrades(), old.boughtCount(),
                addInt(old.soldCount(), roundedUnits(cargo.amount())),
                add(old.tradeValue(), allocatedPayment), level.getGameTime()));
        }

        data.put(new TradePointState(state.tradePointId(),
            state.prosperityLevel(), state.prosperityExperience(),
            state.activity(), add(state.totalTradeValue(), normalizedPayment),
            state.totalCargoBought(),
            addInt(state.totalCargoSold(), roundedUnits(totalAmount)),
            level.getGameTime(), state.inactiveDays(),
            Double.isFinite(dailyValue) ? dailyValue : Double.MAX_VALUE,
            state.lastActivityDay(), state.resourceCatalog(),
            state.inputsCargoUnits(), state.outputCargoUnits(), economy));
    }

    public static void recordEquipmentPurchase(ServerLevel level, String id,
                                               int value) {
        if (!TradePointRegistrationService.isActive(level, id)) return;
        var data = TradePointEconomySavedData.get(level);
        if (data == null) return;
        var state = TradePointDayProcessor.recoveredState(level, id);
        data.put(new TradePointState(state.tradePointId(),
            state.prosperityLevel(), state.prosperityExperience(), state.activity(),
            add(state.totalTradeValue(), value), state.totalCargoBought(),
            state.totalCargoSold(), level.getGameTime(), state.inactiveDays(),
            state.currentDayTradeValue(), state.lastActivityDay(),
            state.resourceCatalog(), state.inputsCargoUnits(),
            state.outputCargoUnits(), state.cargoGoodEconomy()));
    }

    private static List<ConsumedCargo> normalizeConsumption(
        Map<String, Double> consumption, TradePointState state) {
        Map<String, Double> merged = new LinkedHashMap<>();
        if (consumption != null) {
            consumption.forEach((rawId, rawAmount) -> {
                ResourceLocation parsed = rawId == null
                    ? null : ResourceLocation.tryParse(rawId);
                if (parsed == null || rawAmount == null
                    || !Double.isFinite(rawAmount) || rawAmount <= 0.0D) {
                    throw new IllegalArgumentException(
                        "Invalid vending cargo consumption: " + rawId + "=" + rawAmount);
                }
                String cargoId = parsed.toString();
                if (state.resourceCatalog().sale(cargoId).isEmpty()) {
                    throw new IllegalStateException(
                        "Vending consumed cargo outside the trade point output stock: "
                            + cargoId);
                }
                merged.merge(cargoId, rawAmount, Double::sum);
            });
        }
        return merged.entrySet().stream()
            .sorted(Map.Entry.comparingByKey())
            .map(entry -> {
                ResourceLocation cargoId = ResourceLocation.tryParse(entry.getKey());
                CargoGoodDefinition definition = CargoDataReloadListener.INSTANCE
                    .get().good(cargoId).orElseThrow(() ->
                        new IllegalStateException(
                            "Unknown CargoGood consumed by vending: " + entry.getKey()));
                return new ConsumedCargo(entry.getKey(), entry.getValue(),
                    definition);
            })
            .toList();
    }

    private static long allocatedPayment(long totalPayment, long remainingPayment,
                                         double weight, double totalWeight) {
        if (remainingPayment <= 0L || totalWeight <= 0.0D
            || weight <= 0.0D) return 0L;
        double share = totalPayment * (weight / totalWeight);
        if (!Double.isFinite(share)) return remainingPayment;
        return Math.min(remainingPayment, Math.max(0L, Math.round(share)));
    }

    private static void recordTrade(ServerLevel level, String id, String good,
                                    int value, int experience, int units,
                                    boolean input, boolean addStock) {
        if (!TradePointRegistrationService.isActive(level, id)) return;
        var data = TradePointEconomySavedData.get(level);
        if (data == null) return;
        var config = TradePointDefinitionResolver.resolve(level, id);
        var state = TradePointDayProcessor.recoveredState(level, id);
        var definition = CargoDataReloadListener.INSTANCE.get()
            .good(ResourceLocation.tryParse(good)).orElse(null);
        if (definition == null || (input ? state.resourceCatalog().acquisition(good)
            : state.resourceCatalog().sale(good)).isEmpty()) return;
        data.put(applyCargoTrade(state, config, good, definition.baseValue(),
            value, experience, units, input, addStock, level.getGameTime()));
    }

    static TradePointState applyCargoTrade(TradePointState state,
                                           TradePointDefinition config,
                                           String good, double baseValue,
                                           int value, int experience, int units,
                                           boolean input, boolean addStock,
                                           long time) {
        units = Math.max(0, units);
        value = Math.max(0, value);
        var progress = TradePointProgressionService.addProsperityExperience(
            config, state.prosperityLevel(), state.prosperityExperience(),
            input ? experience : 0);
        Map<String, Double> inputs =
            new LinkedHashMap<>(state.inputsCargoUnits());
        if (addStock && input) {
            int addedUnits = units;
            state.resourceCatalog().acquisition(good).filter(entry -> entry.createInventory()).ifPresent(entry ->
                inputs.put(good, Math.min(entry.capacityPerGood(), inputs.getOrDefault(good, 0D) + addedUnits)));
        }
        Map<String, CargoGoodEconomyState> economy =
            new LinkedHashMap<>(state.cargoGoodEconomy());
        var old = economy.getOrDefault(good,
            CargoGoodEconomyState.empty(good));
        boolean dynamic = config.pricing().dynamicEnabled();
        economy.put(good, new CargoGoodEconomyState(good, old.buyModifier(),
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
            + TradePointProgressionService.tradeActivityValue(units, baseValue,
                input, config);
        return new TradePointState(state.tradePointId(), progress.level(),
            progress.experience(), state.activity(),
            add(state.totalTradeValue(), value),
            addInt(state.totalCargoBought(), input ? units : 0),
            addInt(state.totalCargoSold(), input ? 0 : units), time,
            state.inactiveDays(),
            Double.isFinite(daily) ? daily : Double.MAX_VALUE,
            state.lastActivityDay(), state.resourceCatalog(), inputs,
            state.outputCargoUnits(), economy);
    }

    private static int roundedUnits(double amount) {
        if (!Double.isFinite(amount) || amount <= 0.0D) return 0;
        return (int)Math.min(Integer.MAX_VALUE, Math.round(amount));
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

    private record ConsumedCargo(String id, double amount,
                                 CargoGoodDefinition definition) {
        private double valueWeight() {
            double result = amount * Math.max(0, definition.baseValue());
            return Double.isFinite(result) ? result : Double.MAX_VALUE;
        }
    }
}
