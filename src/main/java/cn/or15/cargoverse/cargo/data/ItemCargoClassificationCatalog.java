package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.trade.CargoClass;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Atomic full replacement on login/reload; no guessed fallback until the server snapshot arrives. */
public final class ItemCargoClassificationCatalog {
    private ItemCargoClassifications current;
    private CargoClass pendingDefault;
    private Map<ResourceLocation, CargoClass> pending;

    public void receive(ItemCargoClassifications chunk, boolean first, boolean last) {
        if (first) {
            pending = new LinkedHashMap<>();
            pendingDefault = chunk.defaultClass();
        }
        if (pending == null) return;
        try {
            if (pendingDefault != chunk.defaultClass())
                throw new IllegalArgumentException("Classification default changed within a snapshot");
            for (var entry : chunk.overrides().entrySet()) {
                if (pending.putIfAbsent(entry.getKey(), entry.getValue()) != null)
                    throw new IllegalArgumentException("Duplicate classification item");
            }
            if (pending.size() > ItemCargoClassifications.MAX_ITEMS)
                throw new IllegalArgumentException("Item classifications exceed limit");
            if (last) {
                current = new ItemCargoClassifications(pendingDefault, pending);
                resetPending();
            }
        } catch (RuntimeException invalid) {
            resetPending();
            throw invalid;
        }
    }

    public @Nullable CargoClass resolve(ResourceLocation itemId) {
        return current == null ? null : current.resolve(itemId);
    }

    public void clear() {
        current = null;
        resetPending();
    }

    private void resetPending() {
        pending = null;
        pendingDefault = null;
    }
}
