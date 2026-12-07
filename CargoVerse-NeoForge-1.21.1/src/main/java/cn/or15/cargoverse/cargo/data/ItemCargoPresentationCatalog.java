package cn.or15.cargoverse.cargo.data;

import net.minecraft.network.chat.Component;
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
        try {
            if (chunk.size() > MAX_GOODS - pending.size())
                throw new IllegalArgumentException("Cargo good catalog exceeds limit");
            for (var entry : chunk.entrySet()) {
                if (pending.putIfAbsent(entry.getKey(), entry.getValue()) != null)
                    throw new IllegalArgumentException("Duplicate cargo good in snapshot: " + entry.getKey());
            }
            if (last) {
                entries = Map.copyOf(pending);
                pending = null;
            }
        } catch (RuntimeException invalid) {
            pending = null;
            throw invalid;
        }
    }

    public @Nullable Component displayName(String id) {
        var entry = entries.get(id);
        return entry == null ? null : entry.displayName();
    }

    public @Nullable ResourceLocation icon(String id) {
        var entry = entries.get(id);
        return entry == null ? null : entry.icon();
    }

    public void clear() { entries = Map.of(); pending = null; }
}
