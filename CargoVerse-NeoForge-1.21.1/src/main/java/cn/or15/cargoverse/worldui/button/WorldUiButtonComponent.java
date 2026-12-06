package cn.or15.cargoverse.worldui.button;

import cn.or15.cargoverse.worldui.WorldUiController;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/**
 * Reusable physical button package joining its model, hit surface, trusted
 * server action binding and self-resetting press animation.
 */
public record WorldUiButtonComponent(ResourceLocation model,
                                     int canvasWidth,
                                     int canvasHeight,
                                     double worldWidthMcpx,
                                     double worldHeightMcpx,
                                     Vec3 localPressDirection,
                                     Vec3 localRotationPivotMcpx,
                                     WorldUiButtonAnimationSpec animation,
                                     WorldUiButtonModelFrame modelFrame,
                                     ResourceLocation baseModel) {
    public WorldUiButtonComponent(ResourceLocation model, int canvasWidth, int canvasHeight,
            double worldWidthMcpx, double worldHeightMcpx, Vec3 localPressDirection,
            Vec3 localRotationPivotMcpx, WorldUiButtonAnimationSpec animation,
            WorldUiButtonModelFrame modelFrame) {
        this(model, canvasWidth, canvasHeight, worldWidthMcpx, worldHeightMcpx,
            localPressDirection, localRotationPivotMcpx, animation, modelFrame, null);
    }

    public WorldUiButtonComponent {
        Objects.requireNonNull(model, "model");
        if (canvasWidth <= 0 || canvasHeight <= 0) {
            throw new IllegalArgumentException("button canvas must be positive");
        }
        requirePositive("worldWidthMcpx", worldWidthMcpx);
        requirePositive("worldHeightMcpx", worldHeightMcpx);
        localPressDirection = Objects.requireNonNull(localPressDirection,
            "localPressDirection");
        if (localPressDirection.lengthSqr() <= 1.0E-12D) {
            throw new IllegalArgumentException("press direction must be non-zero");
        }
        localPressDirection = localPressDirection.normalize();
        localRotationPivotMcpx = Objects.requireNonNull(localRotationPivotMcpx,
            "localRotationPivotMcpx");
        if (!Double.isFinite(localRotationPivotMcpx.x)
            || !Double.isFinite(localRotationPivotMcpx.y)
            || !Double.isFinite(localRotationPivotMcpx.z)) {
            throw new IllegalArgumentException("rotation pivot must be finite");
        }
        animation = Objects.requireNonNull(animation, "animation");
        modelFrame = Objects.requireNonNull(modelFrame, "modelFrame");
    }

    /** Adds one instance without exposing component dimensions or timing. */
    <C extends WorldUiController> WorldUiButtonSet.Builder<C> install(
        WorldUiButtonSet.Builder<C> builder, String buttonId,
        WorldUiButtonDirection direction, ResourceLocation actionId,
        WorldUiButtonSet.ButtonHandler<C> handler) {
        Objects.requireNonNull(builder, "builder");
        Objects.requireNonNull(direction, "direction");
        return builder.button(buttonId,
            direction.swapsAxes() ? this.canvasHeight : this.canvasWidth,
            direction.swapsAxes() ? this.canvasWidth : this.canvasHeight,
            actionId, handler, this.animation,
            WorldUiButtonHighlightStyle.THIN.canvasThickness(
                this.canvasWidth, this.canvasHeight,
                this.worldWidthMcpx, this.worldHeightMcpx),
            this.modelFrame.highlightClearanceMcpx() / 16.0D);
    }

    /** Creates a named placement of this package for one terminal layout. */
    public WorldUiButtonInstance instance(String buttonId) {
        return instance(buttonId, WorldUiButtonDirection.UP);
    }

    /** Creates an arrow-oriented placement without duplicating model assets. */
    WorldUiButtonInstance instance(String buttonId,
                                   WorldUiButtonDirection direction) {
        return new WorldUiButtonInstance(buttonId, this, direction);
    }

    public double worldWidth() {
        return this.worldWidthMcpx / 16.0D;
    }

    public double worldHeight() {
        return this.worldHeightMcpx / 16.0D;
    }

    SurfaceAnchor place(BlockPos controllerPos, String buttonId,
                        WorldUiButtonDirection direction,
                        Vec3 modelReferenceCenter, Vec3 right, Vec3 down,
                        Vec3 normal, Direction interactionFace) {
        return WorldUiButtonPlacement.normal(controllerPos, buttonId, this,
            direction, modelReferenceCenter, right, down, normal,
            interactionFace);
    }

    private static void requirePositive(String name, double value) {
        if (!Double.isFinite(value) || value <= 0.0D || value > 16.0D) {
            throw new IllegalArgumentException(name + " must be within 0..16");
        }
    }
}
