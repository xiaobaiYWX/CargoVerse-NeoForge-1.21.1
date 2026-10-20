package cn.or15.cargoverse.cargo.transport;

import java.util.Collection;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;

/** Per-server publication boundary: a failed compilation never replaces the last complete generation. */
public final class ItemTransportRuleBook {
    private volatile Generation current;

    public Generation snapshot() {
        Generation value = current;
        if (value == null) throw new IllegalStateException("Item transport rules have not loaded");
        return value;
    }

    public synchronized Generation publish(Collection<ItemTransportProfile> profiles,
                                           Set<ResourceLocation> registeredItems,
                                           Function<ResourceLocation, Set<ResourceLocation>> expandedTags) {
        ItemTransportRules compiled = ItemTransportRules.compile(profiles, registeredItems, expandedTags);
        long revision = current == null ? 1 : Math.incrementExact(current.revision());
        Generation replacement = new Generation(revision, compiled);
        current = replacement;
        return replacement;
    }

    public record Generation(long revision, ItemTransportRules rules) {}
}
