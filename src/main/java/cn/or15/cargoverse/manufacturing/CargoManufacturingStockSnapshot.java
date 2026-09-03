package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.trade.TradePointState;
import net.minecraft.resources.ResourceLocation;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Canonical typed view of a trade point's persisted input-stock map. */
public record CargoManufacturingStockSnapshot(
    Map<ResourceLocation, Double> amounts
) {
    public static final CargoManufacturingStockSnapshot EMPTY =
        new CargoManufacturingStockSnapshot(Map.of());

    public CargoManufacturingStockSnapshot {
        Map<ResourceLocation, Double> normalized = new LinkedHashMap<>();
        if (amounts != null) amounts.forEach((id, amount) -> {
            if (id != null) normalized.put(id, finite(amount));
        });
        amounts = Collections.unmodifiableMap(normalized);
    }

    public static CargoManufacturingStockSnapshot from(TradePointState state) {
        if (state == null) return EMPTY;
        Map<ResourceLocation, Double> amounts = new LinkedHashMap<>();
        state.inputsCargoUnits().forEach((id, amount) -> {
            ResourceLocation parsed = ResourceLocation.tryParse(id);
            if (parsed != null) amounts.put(parsed, amount);
        });
        return amounts.isEmpty() ? EMPTY
            : new CargoManufacturingStockSnapshot(amounts);
    }

    public static Map<String, Double> toPersistentUnits(
        Map<ResourceLocation, Double> amounts
    ) {
        Map<String, Double> result = new LinkedHashMap<>();
        if (amounts != null) amounts.forEach((id, amount) -> {
            if (id != null && finite(amount) > 0.0D) {
                result.put(id.toString(), finite(amount));
            }
        });
        return Collections.unmodifiableMap(result);
    }

    private static double finite(Double value) {
        return value != null && Double.isFinite(value)
            ? Math.max(0.0D, value) : 0.0D;
    }
}
