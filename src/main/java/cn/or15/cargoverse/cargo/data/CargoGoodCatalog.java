package cn.or15.cargoverse.cargo.data;

import java.util.LinkedHashMap;
import java.util.Map;

/** Builds a bounded catalog off-screen and publishes it only after the final chunk. */
public final class CargoGoodCatalog {
    public static final int MAX_GOODS = 16384;
    public static final int MAX_TEXT_LENGTH = 256;
    private Map<String, String> names = Map.of();
    private Map<String, String> pending;

    public void receive(Map<String, String> chunk, boolean first, boolean last) {
        if (first) pending = new LinkedHashMap<>();
        if (pending == null) return;
        pending.putAll(chunk);
        if (pending.size() > MAX_GOODS) {
            pending = null;
            throw new IllegalArgumentException("Cargo good catalog exceeds limit");
        }
        if (last) {
            names = Map.copyOf(pending);
            pending = null;
        }
    }

    public String displayName(String id) { return names.getOrDefault(id, id); }
    public void clear() { names = Map.of(); pending = null; }
}
