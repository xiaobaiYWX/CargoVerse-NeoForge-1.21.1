package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.data.ItemCargoClassifications;
import cn.or15.cargoverse.trade.CargoClass;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/** Compiled after tags are ready. Resolution is a map lookup, not a registry/tag scan. */
public final class ItemTransportRules {
    private final ItemTransportSnapshot fallback;
    private final Map<ResourceLocation, ItemTransportSnapshot> items;

    private ItemTransportRules(ItemTransportSnapshot fallback, Map<ResourceLocation, ItemTransportSnapshot> items) {
        this.fallback = fallback;
        this.items = Map.copyOf(items);
    }

    public static ItemTransportRules compile(Collection<ItemTransportProfile> profiles,
                                             Set<ResourceLocation> registeredItems,
                                             Function<ResourceLocation, Set<ResourceLocation>> expandedTag) {
        Objects.requireNonNull(expandedTag, "expandedTag");
        if (profiles.isEmpty()) throw new IllegalArgumentException("Missing item transport profiles");
        Map<ResourceLocation, ItemTransportProfile> definitions = new TreeMap<>();
        ItemTransportProfile fallback = null;
        for (ItemTransportProfile profile : profiles) {
            if (definitions.putIfAbsent(profile.id(), profile) != null) {
                throw new IllegalArgumentException("Duplicate transport profile " + profile.id());
            }
            if (profile.isDefault()) {
                if (fallback != null) throw new IllegalArgumentException("Multiple default transport profiles");
                fallback = profile;
            }
        }
        if (fallback == null) throw new IllegalArgumentException("Missing default transport profile");
        Map<ResourceLocation, ItemTransportProfile> membership = new TreeMap<>();
        Map<ResourceLocation, Set<String>> conflicts = new TreeMap<>();
        for (ItemTransportProfile profile : definitions.values()) {
            if (profile.isDefault()) continue;
            Set<ResourceLocation> members = expandedTag.apply(profile.membershipTag());
            if (members == null) throw new IllegalArgumentException("Missing membership tag " + profile.membershipTag());
            for (ResourceLocation item : new TreeSet<>(members)) {
                if (!registeredItems.contains(item) || "minecraft:air".equals(item.toString())) {
                    throw new IllegalArgumentException("Unknown/non-cargo item " + item + " in " + profile.membershipTag());
                }
                ItemTransportProfile previous = membership.putIfAbsent(item, profile);
                if (previous != null) {
                    Set<String> sources = conflicts.computeIfAbsent(item, ignored -> new TreeSet<>());
                    sources.add(previous.id() + " (#" + previous.membershipTag() + ")");
                    sources.add(profile.id() + " (#" + profile.membershipTag() + ")");
                }
            }
        }
        if (!conflicts.isEmpty()) throw new IllegalArgumentException("Conflicting item transport memberships: " + conflicts);
        Map<ResourceLocation, ItemTransportSnapshot> snapshots = new LinkedHashMap<>();
        membership.forEach((item, profile) -> snapshots.put(item, profile.snapshot()));
        return new ItemTransportRules(fallback.snapshot(), snapshots);
    }

    public ItemTransportSnapshot resolve(ResourceLocation registeredItemId) {
        Objects.requireNonNull(registeredItemId, "registeredItemId");
        return items.getOrDefault(registeredItemId, fallback);
    }

    public int classifiedItemCount() { return items.size(); }

    /** Compact client display snapshot: only non-default item categories, no transport parameters. */
    public ItemCargoClassifications classifications() {
        Map<ResourceLocation, CargoClass> overrides = new TreeMap<>();
        items.forEach((item, rules) -> {
            if (rules.cargoClass() != fallback.cargoClass()) overrides.put(item, rules.cargoClass());
        });
        return new ItemCargoClassifications(fallback.cargoClass(), overrides);
    }
}
