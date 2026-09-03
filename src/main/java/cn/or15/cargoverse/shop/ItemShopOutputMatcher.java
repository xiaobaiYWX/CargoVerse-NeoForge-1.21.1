package cn.or15.cargoverse.shop;

import cn.or15.cargoverse.cargo.data.CargoDataSet;
import cn.or15.cargoverse.cargo.data.CargoGoodDefinition;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Resolves shop output costs against the trade point's existing output rows. */
public final class ItemShopOutputMatcher {
    private static final double EPSILON = 1.0E-9D;

    private ItemShopOutputMatcher() {
    }

    public static Assessment assess(ItemShopDefinition.Offer offer,
                                    CargoDataSet cargo,
                                    Map<ResourceLocation, Double> outputStock,
                                    int quantity) {
        if (offer == null || cargo == null || outputStock == null
            || quantity <= 0) return Assessment.UNAVAILABLE;
        Map<ResourceLocation, Double> remaining = new LinkedHashMap<>();
        outputStock.forEach((id, amount) -> {
            if (id != null) remaining.put(id, finite(amount));
        });
        Map<ResourceLocation, Double> consumption = new LinkedHashMap<>();
        List<CostAssessment> costs = new ArrayList<>();
        boolean sufficient = true;
        for (ItemShopDefinition.OutputCost cost : offer.outputCosts()) {
            List<CargoGoodDefinition> matches = orderedMatches(cost, cargo,
                remaining);
            double available = matches.stream().mapToDouble(good ->
                finite(remaining.get(good.id()))).sum();
            double needed = multiply(cost.amount(), quantity);
            for (CargoGoodDefinition good : matches) {
                if (needed <= EPSILON) break;
                double current = finite(remaining.get(good.id()));
                double taken = Math.min(current, needed);
                if (taken <= 0.0D) continue;
                remaining.put(good.id(), current - taken);
                consumption.merge(good.id(), taken, Double::sum);
                needed -= taken;
            }
            boolean costSatisfied = needed <= EPSILON;
            costs.add(new CostAssessment(available, costSatisfied));
            sufficient &= costSatisfied;
        }
       return new Assessment(sufficient, costs, consumption);
   }

    /** Number of single purchases supportable by the current output stock. */
    public static int purchasableCount(ItemShopDefinition.Offer offer,
                                       CargoDataSet cargo,
                                       Map<ResourceLocation, Double> outputStock) {
        if (offer == null || cargo == null || outputStock == null) return 0;
        int upper = Integer.MAX_VALUE;
        boolean constrained = false;
        Map<ResourceLocation, Double> normalized = new LinkedHashMap<>();
        outputStock.forEach((id, amount) -> {
            if (id != null) normalized.put(id, finite(amount));
        });
        for (ItemShopDefinition.OutputCost cost : offer.outputCosts()) {
            if (cost.amount() <= EPSILON) continue;
            constrained = true;
            double available = orderedMatches(cost, cargo, normalized).stream()
                .mapToDouble(good -> finite(normalized.get(good.id()))).sum();
            long count = (long)Math.floor((available + EPSILON) / cost.amount());
            upper = Math.min(upper, (int)Math.min(Integer.MAX_VALUE,
                Math.max(0L, count)));
        }
        if (!constrained) return Integer.MAX_VALUE;
        int low = 0;
        int high = upper;
        while (low < high) {
            int middle = low + (high - low + 1) / 2;
            if (assess(offer, cargo, normalized, middle).sufficient()) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low;
    }

    private static List<CargoGoodDefinition> orderedMatches(
        ItemShopDefinition.OutputCost cost, CargoDataSet cargo,
        Map<ResourceLocation, Double> outputStock) {
        return outputStock.keySet().stream()
            .map(id -> cargo.good(id).orElse(null))
            .filter(cost::matches)
            .sorted(Comparator.comparingInt(CargoGoodDefinition::techLevel)
                .thenComparingInt(CargoGoodDefinition::baseValue)
                .thenComparing((CargoGoodDefinition good) ->
                    finite(outputStock.get(good.id())), Comparator.reverseOrder())
                .thenComparing(good -> good.id().toString()))
            .toList();
    }

    private static double multiply(double amount, int quantity) {
        double result = amount * quantity;
        return Double.isFinite(result) ? Math.max(0.0D, result)
            : Double.POSITIVE_INFINITY;
    }

    private static double finite(Double amount) {
        return amount != null && Double.isFinite(amount)
            ? Math.max(0.0D, amount) : 0.0D;
    }

    public record CostAssessment(double available, boolean sufficient) {
        public CostAssessment {
            available = Double.isFinite(available)
                ? Math.max(0.0D, available) : 0.0D;
        }
    }

    public record Assessment(boolean sufficient,
                             List<CostAssessment> costs,
                             Map<ResourceLocation, Double> consumption) {
        private static final Assessment UNAVAILABLE =
            new Assessment(false, List.of(), Map.of());

        public Assessment {
            costs = List.copyOf(costs == null ? List.of() : costs);
            consumption = Map.copyOf(consumption == null
                ? Map.of() : consumption);
        }

        public Map<String, Double> persistentConsumption() {
            Map<String, Double> result = new LinkedHashMap<>();
            consumption.forEach((id, amount) -> result.put(id.toString(), amount));
            return Map.copyOf(result);
        }
    }
}
