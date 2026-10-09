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
        data.put(state.withOutputInventory(Map.copyOf(outputs)));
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
        Map<String, Double> requirements = normalizeAmounts(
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
        data.put(previous.withOutputInventory(
            Map.copyOf(outputs)));
        return OutputConsumptionResult.success(
            new OutputConsumptionReceipt(data, previous));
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
        data.put(state.withOutputInventory(Map.copyOf(outputs)));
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

    private static Map<String, Double> normalizeAmounts(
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
