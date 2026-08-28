package cn.or15.cargoverse.trade.production;

import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Immutable result of one draw. It describes one batch and never changes inventory itself. */
public record ResolvedProductionLine(ResourceLocation poolId, String lineId, String displayName,
                                     ProductionLineDefinition.Output output, List<Input> inputs) {
    public ResolvedProductionLine {
        java.util.Objects.requireNonNull(poolId);
        java.util.Objects.requireNonNull(output);
        if (lineId == null || !lineId.matches("[a-z0-9_.-]+") || displayName == null || displayName.isBlank())
            throw new IllegalArgumentException("Invalid resolved line identity");
        inputs = List.copyOf(inputs);
        if (inputs.size() > ProductionLineDefinition.MAX_INPUTS) throw new IllegalArgumentException("Too many bound inputs");
        double total = 0;
        for (var input : inputs) {
            if (!Double.isFinite(input.amount()) || !Double.isFinite(input.consumptionRate()) || input.amount() < 0
                || input.consumptionRate() < 0 || input.amount() != output.amount()*input.consumptionRate()
                || (input.consumptionRate() > 0 && input.amount() == 0)
                || cn.or15.cargoverse.trade.CargoGood.NONE.id().equals(cn.or15.cargoverse.trade.CargoGood.normalize(input.cargoGood().toString())))
                throw new IllegalArgumentException("Invalid bound input");
            total += input.amount();
        }
        if (!Double.isFinite(total)) throw new IllegalArgumentException("Bound input amount overflow");
    }

    /** Duplicate good selections are cumulative, not overwritten or silently deduplicated. */
    public Map<ResourceLocation, Double> inputAmounts() {
        Map<ResourceLocation, Double> amounts = new LinkedHashMap<>();
        for (Input input : inputs) {
            if (input.amount() > 0) amounts.merge(input.cargoGood(), input.amount(), Double::sum);
        }
        return Collections.unmodifiableMap(amounts);
    }

    public record Input(ResourceLocation cargoGood, double consumptionRate, double amount) {}
}
