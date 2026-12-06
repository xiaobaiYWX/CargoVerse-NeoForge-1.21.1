package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.worldui.SurfaceRect;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;
import java.util.regex.Pattern;

/** Immutable declaration joining geometry, trusted input and visual feedback. */
public record WorldUiButtonSpec(ResourceLocation definitionId,
                                String surfaceId,
                                String elementId,
                                int canvasWidth,
                                int canvasHeight,
                                SurfaceRect bounds,
                                Placement placement,
                                ResourceLocation actionId,
                                WorldUiButtonAnimationSpec animation,
                                double hoverOutlineThickness,
                                double hoverOutlineOutward) {
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+");

    public WorldUiButtonSpec {
        Objects.requireNonNull(definitionId, "definitionId");
        surfaceId = requireId("surfaceId", surfaceId);
        elementId = requireId("elementId", elementId);
        if (canvasWidth <= 0 || canvasHeight <= 0) {
            throw new IllegalArgumentException("button canvas must be positive");
        }
        Objects.requireNonNull(bounds, "bounds");
        if (bounds.right() > canvasWidth || bounds.bottom() > canvasHeight) {
            throw new IllegalArgumentException("button bounds are outside their canvas");
        }
        Objects.requireNonNull(placement, "placement");
        Objects.requireNonNull(actionId, "actionId");
        animation = animation == null
            ? WorldUiButtonAnimationSpec.DEFAULT : animation;
        double maximumOutline = Math.min(bounds.width(), bounds.height()) * 0.5D;
        if (!Double.isFinite(hoverOutlineThickness)
            || hoverOutlineThickness <= 0.0D
            || hoverOutlineThickness > maximumOutline) {
            throw new IllegalArgumentException(
                "hover outline thickness must fit within button bounds");
        }
        if (!Double.isFinite(hoverOutlineOutward) || hoverOutlineOutward < 0.0D) {
            throw new IllegalArgumentException(
                "hover outline outward offset must be non-negative");
        }
    }

    public WorldUiButtonRegistry.Key registryKey() {
        return new WorldUiButtonRegistry.Key(
            this.definitionId, this.surfaceId, this.elementId);
    }

    private static String requireId(String name, String value) {
        String normalized = Objects.requireNonNull(value, name).trim();
        if (!ID.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid " + name + ": " + value);
        }
        return normalized;
    }

    public enum Placement {
        CONTROL_SURFACE,
        DISPLAY_REGION
    }
}
