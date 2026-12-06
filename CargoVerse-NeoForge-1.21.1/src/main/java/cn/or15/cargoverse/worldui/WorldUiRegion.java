package cn.or15.cargoverse.worldui;

import net.minecraft.resources.ResourceLocation;

import java.util.Objects;
import java.util.regex.Pattern;

/** One server-authoritative interactive region on a surface. */
public record WorldUiRegion(String elementId, SurfaceRect bounds,
                            ResourceLocation actionId) {
    private static final Pattern ELEMENT_ID = Pattern.compile("[a-z0-9_.-]+");

    public WorldUiRegion {
        Objects.requireNonNull(elementId, "elementId");
        Objects.requireNonNull(bounds, "bounds");
        Objects.requireNonNull(actionId, "actionId");
        if (!ELEMENT_ID.matcher(elementId).matches()) {
            throw new IllegalArgumentException("Invalid World UI element id: " + elementId);
        }
    }
}
