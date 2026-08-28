package cn.or15.cargoverse.trade;

import net.minecraft.resources.ResourceLocation;

/** A namespaced data-pack good identity, never a fixed enumeration of goods. */
public record CargoGood(String id) {
    public static final CargoGood NONE = new CargoGood("none");

    public CargoGood { id = normalize(id); }

    /** Normalizes syntax only; existence is checked against the authoritative data set. */
    public static String normalize(String raw) {
        String value = raw == null ? "" : raw.trim();
        if (!value.contains(":") || value.length() > 256) return "none";
        ResourceLocation parsed = ResourceLocation.tryParse(value);
        if (parsed == null) return "none";
        int separator = parsed.getPath().indexOf('/');
        return separator <= 0 || separator == parsed.getPath().length() - 1 ? "none" : parsed.toString();
    }

    public static CargoGood from(String raw) { return new CargoGood(raw); }

    public static CargoClass cargoClass(String raw) {
        String normalized = normalize(raw);
        if ("none".equals(normalized)) return CargoClass.NONE;
        String path = ResourceLocation.parse(normalized).getPath();
        return CargoClass.from(path.substring(0, path.indexOf('/')));
    }
}
