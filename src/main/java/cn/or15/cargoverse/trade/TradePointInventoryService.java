package cn.or15.cargoverse.trade;

import net.minecraft.server.level.ServerLevel;

import java.util.LinkedHashMap;
import java.util.Map;

/** Owns atomic reads and mutations of a trade point's shared cargo-unit inventory. */
public final class TradePointInventoryService {
    private static final double EPSILON = 1.0E-9D;

    private TradePointInventoryService() {
    }

    public static double outputUnits(ServerLevel level, String tradePointId, String cargoGood) {
        return availableSaleUnits(TradePointDayProcessor.recoveredState(level, tradePointId), cargoGood);
    }

    public static double inputUnits(ServerLevel level, String tradePointId, String cargoGood) {
        return inputUnits(TradePointDayProcessor.recoveredState(level, tradePointId), cargoGood);
    }

    static double inputUnits(TradePointState state, String cargoGood) {
        if (state == null) return 0.0D;
        return Math.max(0.0D,
            state.inputsCargoUnits().getOrDefault(CargoGood.normalize(cargoGood), 0.0D));
    }

    static double outputUnits(TradePointState state, String cargoGood) {
        return availableSaleUnits(state, cargoGood);
    }

    static double availableSaleUnits(TradePointState state, String cargoGood) {
        if (state == null) return 0.0D;
        String id = CargoGood.normalize(cargoGood);
        var listing = state.resourceCatalog().sale(id);
        if (listing.isEmpty()) return 0.0D;
        return listing.get().createInventory()
            ? Math.max(0.0D, state.outputCargoUnits().getOrDefault(id, 0.0D))
            : Double.MAX_VALUE;
    }

    public static boolean hasOutputUnits(ServerLevel level, String tradePointId, String cargoGood, int requiredUnits) {
        return requiredUnits <= 0 || outputUnits(level, tradePointId, cargoGood) >= requiredUnits;
    }

    public static boolean consumeOutputUnits(ServerLevel level, String tradePointId, String cargoGood, int requiredUnits) {
        return consumeOutputUnits(level, tradePointId,
            Map.of(CargoGood.normalize(cargoGood), Math.max(0L, requiredUnits)));
    }

    public static boolean consumeOutputUnits(ServerLevel level, String tradePointId,
                                      Map<String, Long> requiredUnitsByCargoGood) {
        if (requiredUnitsByCargoGood == null || requiredUnitsByCargoGood.isEmpty()) return true;
        if (!TradePointRegistrationService.isActive(level, tradePointId)) return false;
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return false;

        TradePointState state =
            TradePointDayProcessor.recoveredState(level, tradePointId);
        Map<String, Long> requirements = normalizeRequirements(requiredUnitsByCargoGood);
        if (requirements == null) return false;
        if (requirements.isEmpty()) return true;
        for (Map.Entry<String, Long> entry : requirements.entrySet()) {
            var listing = state.resourceCatalog().sale(entry.getKey());
            if (listing.isEmpty() || listing.get().createInventory()
                && state.outputCargoUnits().getOrDefault(entry.getKey(), 0.0D) < entry.getValue()) return false;
        }

        Map<String, Double> outputs = new LinkedHashMap<>(state.outputCargoUnits());
        requirements.forEach((type, units) -> state.resourceCatalog().sale(type)
            .filter(cn.or15.cargoverse.trade.resource.TradePointResourceCatalog.SaleEntry::createInventory)
            .ifPresent(ignored -> outputs.compute(type, (key, current) ->
                Math.max(0.0D, (current == null ? 0.0D : current) - units))));
        data.put(copyStateWithInventories(
            state, state.inputsCargoUnits(), Map.copyOf(outputs)));
        return true;
    }

    /**
     * Atomically consumes fractional output stock used by data-driven shop
     * offers and returns an exact rollback receipt.
     */
    public static OutputConsumptionResult consumeOutputAmounts(
        ServerLevel level, String tradePointId,
        Map<String, Double> requiredAmountsByCargoGood
    ) {
        if (level == null || !TradePointRegistrationService.isActive(
            level, tradePointId)) return OutputConsumptionResult.failure();
        Map<String, Double> requirements = normalizeInputRequirements(
            requiredAmountsByCargoGood);
        if (requirements == null) return OutputConsumptionResult.failure();
        if (requirements.isEmpty()) {
            return OutputConsumptionResult.success(OutputConsumptionReceipt.EMPTY);
        }
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return OutputConsumptionResult.failure();
        TradePointState previous = TradePointDayProcessor.recoveredState(
            level, tradePointId);
        Map<String, Double> outputs = new LinkedHashMap<>(
            previous.outputCargoUnits());
        for (Map.Entry<String, Double> entry : requirements.entrySet()) {
            var listing = previous.resourceCatalog().sale(entry.getKey());
            if (listing.isEmpty() || listing.get().createInventory()
                && outputs.getOrDefault(entry.getKey(), 0.0D) + EPSILON < entry.getValue()) {
                return OutputConsumptionResult.failure();
            }
        }
        requirements.forEach((id, amount) -> previous.resourceCatalog().sale(id)
            .filter(cn.or15.cargoverse.trade.resource.TradePointResourceCatalog.SaleEntry::createInventory)
            .ifPresent(ignored -> outputs.put(id,
                Math.max(0.0D, outputs.getOrDefault(id, 0.0D) - amount))));
        data.put(previous.withInventories(previous.inputsCargoUnits(),
            Map.copyOf(outputs)));
        return OutputConsumptionResult.success(
            new OutputConsumptionReceipt(data, previous));
    }

    /**
     * Atomically consumes a precomputed manufacturing material plan from
     * input stock and returns an exact rollback receipt.
     */
    public static InputConsumptionResult consumeInputUnits(
        ServerLevel level, String tradePointId,
        Map<String, Double> requiredUnitsByCargoGood
    ) {
        if (level == null || !TradePointRegistrationService.isActive(
            level, tradePointId)) return InputConsumptionResult.failure();
        Map<String, Double> requirements = normalizeInputRequirements(
            requiredUnitsByCargoGood);
        if (requirements == null) return InputConsumptionResult.failure();
        if (requirements.isEmpty()) {
            return InputConsumptionResult.success(InputConsumptionReceipt.EMPTY);
        }
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return InputConsumptionResult.failure();
        TradePointState previous = TradePointDayProcessor.recoveredState(
            level, tradePointId);
        TradePointState consumed = applyInputConsumption(previous, requirements);
        if (consumed == null) return InputConsumptionResult.failure();
        data.put(consumed);
        return InputConsumptionResult.success(
            new InputConsumptionReceipt(data, previous));
    }

    static TradePointState applyInputConsumption(
        TradePointState state, Map<String, Double> requirements
    ) {
        if (state == null || requirements == null) return null;
        if (requirements.isEmpty()) return state;
        Map<String, Double> inputs = new LinkedHashMap<>(
            state.inputsCargoUnits());
        for (Map.Entry<String, Double> entry : requirements.entrySet()) {
            String cargoGood = CargoGood.normalize(entry.getKey());
            double required = entry.getValue() == null ? 0.0D : entry.getValue();
            if (cargoGood.isBlank() || !Double.isFinite(required)
                || required <= 0.0D || !inputs.containsKey(cargoGood)
                || inputs.getOrDefault(cargoGood, 0.0D) + EPSILON < required) {
                return null;
            }
        }
        requirements.forEach((id, required) -> {
            String cargoGood = CargoGood.normalize(id);
            inputs.put(cargoGood, Math.max(0.0D,
                inputs.getOrDefault(cargoGood, 0.0D) - required));
        });
        return state.withInventories(Map.copyOf(inputs),
            state.outputCargoUnits());
    }

    /** Compensating action for a transaction that consumed stock but failed before committing. */
    public static void restoreOutputUnits(ServerLevel level, String tradePointId, String cargoGood, int units) {
        if (level == null || units <= 0 || !TradePointRegistrationService.isActive(level, tradePointId)) return;
        TradePointEconomySavedData data = TradePointEconomySavedData.get(level);
        if (data == null) return;
        String type = CargoGood.normalize(cargoGood);

        TradePointState state = TradePointDayProcessor.recoveredState(level, tradePointId);
        Map<String, Double> outputs = new LinkedHashMap<>(state.outputCargoUnits());
        var listing = state.resourceCatalog().sale(type).orElse(null);
        if (listing == null || !listing.createInventory()) return;
        outputs.put(type, Math.min(listing.capacityPerGood(), outputs.getOrDefault(type, 0.0D) + units));
        data.put(copyStateWithInventories(state, state.inputsCargoUnits(), Map.copyOf(outputs)));
    }

    /** Applies exact per-day restock and consumption. Sale and acquisition stocks never transfer between each other. */
    static Recovery recover(TradePointState state, long days) {
        Map<String,Double> inputs = new LinkedHashMap<>(state.inputsCargoUnits());
        Map<String,Double> outputs = new LinkedHashMap<>(state.outputCargoUnits());
        state.resourceCatalog().sales().stream().filter(e -> e.createInventory() && e.dailyRestockPerGood() > 0).forEach(e -> {
            String id = e.cargoGood().toString();
            outputs.put(id, Math.min(e.capacityPerGood(), safeChange(outputs.getOrDefault(id, 0D), e.dailyRestockPerGood(), days, true)));
        });
        state.resourceCatalog().acquisitions().stream().filter(e -> e.createInventory() && e.dailyConsumptionPerGood() > 0).forEach(e -> {
            String id = e.cargoGood().toString();
            inputs.put(id, Math.max(0, safeChange(inputs.getOrDefault(id, 0D), e.dailyConsumptionPerGood(), days, false)));
        });
        return new Recovery(Map.copyOf(inputs),Map.copyOf(outputs));
    }
    private static double safeChange(double current, double perDay, long days, boolean add) {
        double delta = perDay * Math.max(0L, days);
        if (!Double.isFinite(delta)) return add ? Double.MAX_VALUE : 0;
        return add ? current + delta : current - delta;
    }
    static TradePointState copyStateWithInventories(TradePointState state,Map<String,Double> inputs,Map<String,Double> outputs) {
        return state.withInventories(inputs,outputs);
    }
    record Recovery(Map<String,Double> inputs,Map<String,Double> outputs) {}
    private static Map<String, Long> normalizeRequirements(Map<String, Long> source) {
        Map<String, Long> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Long> entry : source.entrySet()) {
            long units = entry.getValue() == null ? 0L : Math.max(0L, entry.getValue());
            if (units == 0L) continue;
            String type = CargoGood.normalize(entry.getKey());
            try {
                normalized.put(type, Math.addExact(normalized.getOrDefault(type, 0L), units));
            } catch (ArithmeticException ignored) {
                return null;
            }
        }
        return normalized;
    }

    private static Map<String, Double> normalizeInputRequirements(
        Map<String, Double> source
    ) {
        if (source == null) return null;
        Map<String, Double> normalized = new LinkedHashMap<>();
        for (Map.Entry<String, Double> entry : source.entrySet()) {
            String type = CargoGood.normalize(entry.getKey());
            Double amount = entry.getValue();
            if (type.isBlank() || amount == null || !Double.isFinite(amount)
                || amount < 0.0D) return null;
            if (amount == 0.0D) continue;
            double merged = normalized.getOrDefault(type, 0.0D) + amount;
            if (!Double.isFinite(merged)) return null;
            normalized.put(type, merged);
        }
        return normalized;
    }

    public record InputConsumptionResult(boolean success,
                                         InputConsumptionReceipt receipt) {
        static InputConsumptionResult success(InputConsumptionReceipt receipt) {
            return new InputConsumptionResult(true,
                receipt == null ? InputConsumptionReceipt.EMPTY : receipt);
        }

        static InputConsumptionResult failure() {
            return new InputConsumptionResult(false,
                InputConsumptionReceipt.EMPTY);
        }
    }

    public static final class InputConsumptionReceipt {
        private static final InputConsumptionReceipt EMPTY =
            new InputConsumptionReceipt(null, null);
        private final TradePointEconomySavedData data;
        private final TradePointState previous;
        private boolean closed;

        private InputConsumptionReceipt(TradePointEconomySavedData data,
                                        TradePointState previous) {
            this.data = data;
            this.previous = previous;
        }

        public void complete() {
            this.closed = true;
        }

        public void restore() {
            if (this.closed) return;
            this.closed = true;
            if (this.data != null && this.previous != null) {
                this.data.put(this.previous);
            }
        }
    }

    public record OutputConsumptionResult(boolean success,
                                           OutputConsumptionReceipt receipt) {
        static OutputConsumptionResult success(OutputConsumptionReceipt receipt) {
            return new OutputConsumptionResult(true,
                receipt == null ? OutputConsumptionReceipt.EMPTY : receipt);
        }

        static OutputConsumptionResult failure() {
            return new OutputConsumptionResult(false,
                OutputConsumptionReceipt.EMPTY);
        }
    }

    public static final class OutputConsumptionReceipt {
        private static final OutputConsumptionReceipt EMPTY =
            new OutputConsumptionReceipt(null, null);
        private final TradePointEconomySavedData data;
        private final TradePointState previous;
        private boolean closed;

        private OutputConsumptionReceipt(TradePointEconomySavedData data,
                                         TradePointState previous) {
            this.data = data;
            this.previous = previous;
        }

        public void complete() {
            this.closed = true;
        }

        public void restore() {
            if (this.closed) return;
            this.closed = true;
            if (this.data != null && this.previous != null) {
                this.data.put(this.previous);
            }
        }
    }
}
