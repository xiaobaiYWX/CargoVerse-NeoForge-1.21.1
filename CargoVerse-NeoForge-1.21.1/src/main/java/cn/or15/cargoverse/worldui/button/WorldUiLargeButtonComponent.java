package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.WorldUiController;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Four-color momentary button with a component-owned top label plane. */
public record WorldUiLargeButtonComponent(
    Map<WorldUiLargeButtonColor, ResourceLocation> models,
    int canvasWidth,
    int canvasHeight,
    double worldWidthMcpx,
    double worldHeightMcpx,
    Vec3 localPressDirection,
    WorldUiButtonAnimationSpec animation,
    Vec3 labelCenterMcpx,
    double labelWidthMcpx,
    double labelHeightMcpx,
    WorldUiButtonModelFrame modelFrame) {
    public WorldUiLargeButtonComponent {
        Objects.requireNonNull(models, "models");
        EnumMap<WorldUiLargeButtonColor, ResourceLocation> copy =
            new EnumMap<>(WorldUiLargeButtonColor.class);
        copy.putAll(models);
        for (WorldUiLargeButtonColor color : WorldUiLargeButtonColor.values()) {
            Objects.requireNonNull(copy.get(color), "missing model for " + color);
        }
        models = Map.copyOf(copy);
        if (canvasWidth <= 0 || canvasHeight <= 0) {
            throw new IllegalArgumentException("large button canvas must be positive");
        }
        requirePositive("worldWidthMcpx", worldWidthMcpx);
        requirePositive("worldHeightMcpx", worldHeightMcpx);
        localPressDirection = Objects.requireNonNull(localPressDirection,
            "localPressDirection");
        if (localPressDirection.lengthSqr() <= 1.0E-12D) {
            throw new IllegalArgumentException("press direction must be non-zero");
        }
        localPressDirection = localPressDirection.normalize();
        Objects.requireNonNull(animation, "animation");
        labelCenterMcpx = Objects.requireNonNull(labelCenterMcpx,
            "labelCenterMcpx");
        requireFinite("labelCenterMcpx.x", labelCenterMcpx.x);
        requireFinite("labelCenterMcpx.y", labelCenterMcpx.y);
        requireFinite("labelCenterMcpx.z", labelCenterMcpx.z);
        requirePositive("labelWidthMcpx", labelWidthMcpx);
        requirePositive("labelHeightMcpx", labelHeightMcpx);
        if (labelWidthMcpx > worldWidthMcpx
            || labelHeightMcpx > worldHeightMcpx) {
            throw new IllegalArgumentException(
                "label plane must fit within the large button face");
        }
        modelFrame = Objects.requireNonNull(modelFrame, "modelFrame");
    }

    public WorldUiLargeButtonInstance instance(String buttonId,
                                               WorldUiLargeButtonColor color,
                                               Component label) {
        return new WorldUiLargeButtonInstance(buttonId, this, color, label);
    }

    <C extends WorldUiController> WorldUiButtonSet.Builder<C> install(
        WorldUiButtonSet.Builder<C> builder, String buttonId,
        ResourceLocation actionId, WorldUiButtonSet.ButtonHandler<C> handler) {
        Objects.requireNonNull(builder, "builder");
        return builder.button(buttonId, this.canvasWidth, this.canvasHeight,
            actionId, handler, this.animation,
            WorldUiButtonHighlightStyle.THIN.canvasThickness(
                this.canvasWidth, this.canvasHeight,
                this.worldWidthMcpx, this.worldHeightMcpx),
            this.modelFrame.highlightClearanceMcpx() / 16.0D);
    }

    public ResourceLocation model(WorldUiLargeButtonColor color) {
        return this.models.get(Objects.requireNonNull(color, "color"));
    }

    public List<ResourceLocation> modelLocations() {
        return java.util.Arrays.stream(WorldUiLargeButtonColor.values())
            .map(this::model).toList();
    }

    public double worldWidth() {
        return this.worldWidthMcpx / 16.0D;
    }

    public double worldHeight() {
        return this.worldHeightMcpx / 16.0D;
    }

    SurfaceAnchor place(BlockPos controllerPos, String buttonId,
                        Vec3 modelReferenceCenter, Vec3 right, Vec3 down,
                        Vec3 normal, Direction interactionFace) {
        return WorldUiButtonPlacement.large(controllerPos, buttonId, this,
            modelReferenceCenter, right, down, normal, interactionFace);
    }

    private static void requirePositive(String name, double value) {
        if (!Double.isFinite(value) || value <= 0.0D || value > 16.0D) {
            throw new IllegalArgumentException(name + " must be within 0..16");
        }
    }

    private static void requireFinite(String name, double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
    }
}
