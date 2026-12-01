package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.cargo.transport.ItemAdmissionPolicy;
import cn.or15.cargoverse.cargo.transport.ItemTransportMassTier;
import cn.or15.cargoverse.trade.CargoClass;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/** Display-only item-ID classifications, independent of traded variants and frozen cargo loads. */
public record ItemCargoClassifications(CargoClass defaultClass, Map<ResourceLocation, CargoClass> overrides,
                                      Map<ResourceLocation, Detail> details) {
    public record Detail(ItemAdmissionPolicy admission, int traits, ItemTransportMassTier massTier) {
        public static final Detail DEFAULT = new Detail(ItemAdmissionPolicy.STANDARD, 0, ItemTransportMassTier.LIGHT);

        public Detail {
            Objects.requireNonNull(admission);
            Objects.requireNonNull(massTier);
            if (traits < 0 || (traits & ~cn.or15.cargoverse.cargo.transport.model.TransportPresentation.ALL_TRAITS) != 0)
                throw new IllegalArgumentException("Invalid material trait flags");
        }
    }
    public ItemCargoClassifications(CargoClass defaultClass, Map<ResourceLocation, CargoClass> overrides) {
        this(defaultClass, overrides, Map.of());
    }
    public static final int MAX_ITEMS = 65536;
    public static final int MAX_ID_LENGTH = 256;

    public ItemCargoClassifications {
        requireClass(defaultClass);
        overrides = Map.copyOf(overrides);
        details = Map.copyOf(details);
        if (!overrides.keySet().containsAll(details.keySet()))
            throw new IllegalArgumentException("Detail without item classification");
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
        if (type == null || !type.current()) throw new IllegalArgumentException("Missing/current transport form required");
    }
}
