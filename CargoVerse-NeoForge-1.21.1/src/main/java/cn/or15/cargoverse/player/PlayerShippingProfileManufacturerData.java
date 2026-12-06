package cn.or15.cargoverse.player;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/** One discovered manufacturer entry rendered by chapter three. */
public record PlayerShippingProfileManufacturerData(
    String manufacturerId,
    String code,
    Component description,
    int reputationLevel,
    Component relationship,
    double reputationPoints,
    double nextLevelPoints,
    boolean maximumLevel
) {
    public static final int MAX_MANUFACTURERS = 64;
    public static final int MAX_COMPONENT_JSON_LENGTH = 4096;

    public PlayerShippingProfileManufacturerData {
        manufacturerId = normalize(manufacturerId,
            PlayerShippingProfileViewData.MAX_TEXT_LENGTH);
        if (ResourceLocation.tryParse(manufacturerId) == null) {
            throw new IllegalArgumentException("Invalid manufacturer id: "
                + manufacturerId);
        }
        code = normalize(code, PlayerShippingProfileViewData.MAX_TEXT_LENGTH);
        description = Objects.requireNonNullElse(description,
            Component.empty()).copy();
        relationship = Objects.requireNonNullElse(relationship,
            Component.empty()).copy();
        reputationLevel = Math.max(0, reputationLevel);
        reputationPoints = finiteNonNegative(reputationPoints);
        nextLevelPoints = finiteNonNegative(nextLevelPoints);
    }

    private static String normalize(String value, int maximum) {
        String safe = value == null ? "" : value.strip();
        return safe.length() <= maximum ? safe : safe.substring(0, maximum);
    }

    private static double finiteNonNegative(double value) {
        return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
    }
}
