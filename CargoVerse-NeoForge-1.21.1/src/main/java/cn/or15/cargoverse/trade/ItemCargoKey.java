package cn.or15.cargoverse.trade;
import net.minecraft.resources.ResourceLocation;
/** Opaque exact-item UI selector; never infers classification from an ID path. */
public record ItemCargoKey(String id) {
    public static final ItemCargoKey NONE = new ItemCargoKey("none");
    public ItemCargoKey { id = normalize(id); }
    public static String normalize(String raw) {
        if (raw == null || raw.length() > 256 || !raw.contains(":")) return "none";
        var id = ResourceLocation.tryParse(raw.trim());
        return id == null ? "none" : id.toString();
    }
    public static ItemCargoKey from(String raw) { return new ItemCargoKey(raw); }
}
