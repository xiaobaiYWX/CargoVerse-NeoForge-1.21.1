package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.navigation.NavigationTarget;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/** Per-editor state: never writes the handbook's personal navigation session. */
final class TradeMapInstrumentSelection {
    private NavigationTarget cachedTarget;
    private TradeMapSelectableMarker.Reference reference;

    void select(TradeMapSelectableMarker marker, ResourceLocation dimension, Consumer<NavigationTarget> update) {
        cachedTarget = new NavigationTarget(dimension, marker.position(), marker.mapName().getString());
        reference = marker.reference();
        update.accept(cachedTarget);
    }

    TradeMapSelectableMarker.Reference reference(NavigationTarget target,
        Function<NavigationTarget, TradeMapSelectableMarker.Reference> lookup) {
        if (!Objects.equals(cachedTarget, target)) {
            cachedTarget = target;
            // Resolve an existing persisted snapshot only when the destination changes, not each frame.
            reference = target == null ? null : lookup.apply(target);
        }
        return reference;
    }
}
