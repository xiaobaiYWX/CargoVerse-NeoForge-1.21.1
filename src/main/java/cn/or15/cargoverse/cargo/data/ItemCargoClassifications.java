package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.trade.CargoClass;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/** Display-only item-ID classifications, independent of traded variants and frozen cargo loads. */
public record ItemCargoClassifications(CargoClass defaultClass, Map<ResourceLocation, CargoClass> overrides) {
    public static final int MAX_ITEMS = 65536;
    public static final int MAX_ID_LENGTH = 256;

    public ItemCargoClassifications {
        requireClass(defaultClass);
        overrides = Map.copyOf(overrides);
        if (overrides.size() > MAX_ITEMS) throw new IllegalArgumentException("Too many item classifications");
        overrides.forEach((id, type) -> {
            if (id.toString().length() > MAX_ID_LENGTH || id.toString().equals("minecraft:air"))
                throw new IllegalArgumentException("Invalid classification item ID");
            requireClass(type);
        });
    }

    public CargoClass resolve(ResourceLocation itemId) {
        return overrides.getOrDefault(Objects.requireNonNull(itemId), defaultClass);
    }

    public static void requireClass(CargoClass type) {
        if (type == null || type == CargoClass.NONE) throw new IllegalArgumentException("Missing transport classification");
    }
}
