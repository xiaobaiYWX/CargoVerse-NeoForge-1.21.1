package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.data.ItemCargoClassifications;
import cn.or15.cargoverse.trade.CargoClass;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/** Validated direct item-ID map. No condition sets, tag membership expansion or per-tick file reads. */
public final class ItemTransportRules {
    private final ItemTransportSnapshot fallback;
    private final Map<ResourceLocation, ItemTransportSnapshot> items;

    private ItemTransportRules(ItemTransportSnapshot fallback, Map<ResourceLocation, ItemTransportSnapshot> items) {
        this.fallback = fallback;
        this.items = Map.copyOf(items);
    }

    public static ItemTransportRules compile(Collection<ItemPropertyDefinition> properties,
                                             Set<ResourceLocation> registeredItems,
                                             Predicate<ResourceLocation> validDecal) {
        Objects.requireNonNull(validDecal, "validDecal");
        Map<ResourceLocation, ItemTransportSnapshot> snapshots = new TreeMap<>();
        Map<ResourceLocation, ResourceLocation> sources = new TreeMap<>();
        for (ItemPropertyDefinition property : properties) {
            if (!registeredItems.contains(property.item()) || property.item().toString().equals("minecraft:air"))
                throw new IllegalArgumentException("Unknown/non-cargo item " + property.item() + " in " + property.id());
            if (!validDecal.test(property.decal()))
                throw new IllegalArgumentException("Unknown/non-decal block " + property.decal() + " in " + property.id());
            var previous = sources.putIfAbsent(property.item(), property.id());
            if (previous != null) throw new IllegalArgumentException("Duplicate item properties for " + property.item()
                + ": " + previous + " and " + property.id());
            snapshots.put(property.item(), property.snapshot());
        }
        return new ItemTransportRules(ItemPropertyDefinition.fallback(), snapshots);
    }

    public ItemTransportSnapshot resolve(ResourceLocation registeredItemId) {
        Objects.requireNonNull(registeredItemId, "registeredItemId");
        return items.getOrDefault(registeredItemId, fallback);
    }

    public int classifiedItemCount() { return items.size(); }

    /** Compact client metadata: explicit form, admission and four risk bits; never prices or authority. */
    public ItemCargoClassifications classifications() {
        Map<ResourceLocation, CargoClass> overrides = new TreeMap<>();
        Map<ResourceLocation, ItemCargoClassifications.Detail> details = new TreeMap<>();
        items.forEach((item, rules) -> {
            overrides.put(item, rules.cargoClass());
            int mask = 0;
            for (var element : rules.requirements()) {
                mask |= switch (element.getAsJsonObject().get("id").getAsString()) {
                    case "cargoverse:fragile" -> 1;
                    case "cargoverse:moisture_proof" -> 2;
                    case "cargoverse:keep_upright" -> 4;
                    case "cargoverse:flammable" -> 8;
                    default -> 0;
                };
            }
            details.put(item, new ItemCargoClassifications.Detail(rules.admissionPolicy(), mask));
        });
        return new ItemCargoClassifications(fallback.cargoClass(), overrides, details);
    }
}
