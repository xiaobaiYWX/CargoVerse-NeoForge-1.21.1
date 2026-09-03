package cn.or15.cargoverse.client.gui.instrument;

import net.minecraft.network.chat.Component;

import java.util.Objects;

/** User-facing purpose owned by one configured instrument instance. */
public record InstrumentInfo(Component title, Component description) {
    private static final String PREFIX = "instrument.cargoverse.info.";

    public InstrumentInfo {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(description, "description");
    }

    public static InstrumentInfo localized(String purpose) {
        Objects.requireNonNull(purpose, "purpose");
        if (!purpose.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("Invalid instrument purpose: " + purpose);
        }
        return new InstrumentInfo(
            Component.translatable(PREFIX + purpose + ".title"),
            Component.translatable(PREFIX + "description"));
    }
}
