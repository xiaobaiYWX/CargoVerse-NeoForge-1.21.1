package cn.or15.cargoverse.locator;

import java.util.Locale;

/** Business role of a cargo locator block. */
public enum CargoLocatorType {
    LOADING("load", "container_loading_point"),
    UNLOADING("unload", "container_unloading_point"),
    SPAWN("spawn", "container_spawn_point"),
    SPECIAL_ORDER("special_order", "special_order_checkpoint");

    private final String idPrefix;
    private final String blockId;

    CargoLocatorType(String idPrefix, String blockId) {
        this.idPrefix = idPrefix;
        this.blockId = blockId;
    }

    public String idPrefix() {
        return this.idPrefix;
    }

    public String blockId() {
        return this.blockId;
    }

    public String translationKey() {
        return "block.cargoverse." + this.blockId;
    }

    public static CargoLocatorType fromSerialized(String value) {
        String normalized = value == null ? "" : value.trim()
            .toLowerCase(Locale.ROOT);
        for (CargoLocatorType type : values()) {
            if (type.name().toLowerCase(Locale.ROOT).equals(normalized)
                || type.idPrefix.equals(normalized)
                || type.blockId.equals(normalized)) return type;
        }
        return LOADING;
    }
}
