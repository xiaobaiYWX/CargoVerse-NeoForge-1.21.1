package cn.or15.cargoverse.cargo.data;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;

/** Builds a bounded catalog off-screen and publishes it only after the final chunk. */
public final class ItemCargoPresentationCatalog {
    public static final int MAX_GOODS = 16384;
    public static final int MAX_TEXT_LENGTH = 256;
    private Map<String, ItemCargoPresentation> entries = Map.of();
    private Map<String, ItemCargoPresentation> pending;

    public void receive(Map<String, ItemCargoPresentation> chunk, boolean first, boolean last) {
        if (first) pending = new LinkedHashMap<>();
        if (pending == null) return;
        pending.putAll(chunk);
        if (pending.size() > MAX_GOODS) {
            pending = null;
            throw new IllegalArgumentException("Cargo good catalog exceeds limit");
        }
        if (last) {
            entries = Map.copyOf(pending);
            pending = null;
        }
    }

    public String displayName(String id) {
        var entry = entries.get(id);
        return entry == null ? id : entry.displayName();
    }

    public @Nullable ResourceLocation icon(String id) {
        var entry = entries.get(id);
        return entry == null ? null : entry.icon();
    }

    public void clear() { entries = Map.of(); pending = null; }
}
