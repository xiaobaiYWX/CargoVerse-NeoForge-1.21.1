package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import net.minecraft.resources.ResourceLocation;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Resolves recipe material selectors against existing input-stock rows only. */
public final class CargoManufacturingMaterialMatcher {
    private static final double EPSILON = 1.0E-9D;

    private CargoManufacturingMaterialMatcher() {
    }

    public static List<CargoGoodDefinition> orderedMatches(
        CargoManufacturingPlatformDefinition.StockCost cost,
        CargoDataSet cargo,
        Map<ResourceLocation, Double> inputStock
    ) {
        return orderedTypeMatches(cost, cargo, inputStock).stream()
            .filter(good -> finitePositive(inputStock.get(good.id())))
            .toList();
    }

    /**
     * Resolves matching CargoGood types declared by this trade point. A zero
     * balance still represents an existing input-stock type; it only makes the
     * material cost unavailable, not undefined.
     */
    public static List<CargoGoodDefinition> orderedTypeMatches(
        CargoManufacturingPlatformDefinition.StockCost cost,
        CargoDataSet cargo,
        Map<ResourceLocation, Double> inputStock
    ) {
        if (cost == null || cargo == null || inputStock == null
            || inputStock.isEmpty()) return List.of();
        return inputStock.entrySet().stream()
            .map(entry -> cargo.good(entry.getKey()).orElse(null))
            .filter(cost::matches)
            .sorted(Comparator.comparingInt(CargoGoodDefinition::techLevel)
                .thenComparingInt(CargoGoodDefinition::baseValue)
                .thenComparing((CargoGoodDefinition good) ->
                    sortableStock(inputStock.get(good.id())),
                    Comparator.reverseOrder())
                .thenComparing(good -> good.id().toString()))
            .toList();
    }

    /** A recipe is visible only when every stock selector resolves to a real input type. */
    public static boolean hasRequiredStockTypes(
        CargoManufacturingPlatformDefinition.Recipe recipe,
        CargoDataSet cargo,
        Map<ResourceLocation, Double> inputStock
    ) {
        return recipe != null && cargo != null && inputStock != null
            && recipe.stockCosts().stream().allMatch(cost ->
                !orderedTypeMatches(cost, cargo, inputStock).isEmpty());
    }

    /**
     * Builds one deterministic consumption plan for the whole recipe. Costs
     * are evaluated in definition order against a shared working balance, so
     * overlapping selectors can never spend the same stock twice.
     */
    public static StockAssessment assess(
        CargoManufacturingPlatformDefinition.Recipe recipe,
        CargoDataSet cargo,
        Map<ResourceLocation, Double> inputStock
    ) {
        if (recipe == null || cargo == null || inputStock == null) {
            return StockAssessment.UNAVAILABLE;
        }
        Map<ResourceLocation, Double> remainingStock = new LinkedHashMap<>();
        inputStock.forEach((id, amount) -> {
            if (id != null) remainingStock.put(id, sortableStock(amount));
        });
        Map<ResourceLocation, Double> consumption = new LinkedHashMap<>();
        List<CostAssessment> costs = new java.util.ArrayList<>();
        boolean allSufficient = true;
        for (var cost : recipe.stockCosts()) {
            List<CargoGoodDefinition> matches = orderedTypeMatches(
                cost, cargo, remainingStock);
            double available = matches.stream().mapToDouble(good ->
                sortableStock(remainingStock.get(good.id()))).sum();
            double needed = cost.amount();
            for (CargoGoodDefinition good : matches) {
                if (needed <= EPSILON) break;
                double current = sortableStock(remainingStock.get(good.id()));
                double taken = Math.min(current, needed);
                if (taken <= 0.0D) continue;
                remainingStock.put(good.id(), current - taken);
                consumption.merge(good.id(), taken, Double::sum);
                needed -= taken;
            }
            boolean sufficient = needed <= EPSILON;
            costs.add(new CostAssessment(matches, available, sufficient));
            allSufficient &= sufficient;
        }
        return new StockAssessment(allSufficient, costs, consumption);
    }

    private static double sortableStock(Double value) {
        return finitePositive(value) ? value : 0.0D;
    }

    private static boolean finitePositive(Double value) {
        return value != null && Double.isFinite(value) && value > 0.0D;
    }

    public record CostAssessment(List<CargoGoodDefinition> matches,
                                 double availableUnits,
                                 boolean sufficient) {
        public CostAssessment {
            matches = matches == null ? List.of() : List.copyOf(matches);
            availableUnits = Double.isFinite(availableUnits)
                ? Math.max(0.0D, availableUnits) : 0.0D;
        }
    }

    public record StockAssessment(boolean sufficient,
                                  List<CostAssessment> costs,
                                  Map<ResourceLocation, Double> consumption) {
        private static final StockAssessment UNAVAILABLE =
            new StockAssessment(false, List.of(), Map.of());

        public StockAssessment {
            costs = costs == null ? List.of() : List.copyOf(costs);
            consumption = consumption == null ? Map.of()
                : java.util.Collections.unmodifiableMap(
                    new LinkedHashMap<>(consumption));
        }
    }
}
