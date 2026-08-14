package cn.or15.cargoverse.blockentity;

import java.util.Locale;

/** Visual-only state of a passive cargo docking port. Never changes its block state. */
enum CargoDockingPortVisualState {
    NORMAL,
    READY,
    CLOSING;

    String serializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    static CargoDockingPortVisualState fromSerialized(String serializedName) {
        if (serializedName == null || serializedName.isBlank()) return READY;
        try {
            return valueOf(serializedName.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return READY;
        }
    }
}
