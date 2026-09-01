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
                                     WorldUiButtonAnimationSpec animation) {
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
                this.worldWidthMcpx, this.worldHeightMcpx));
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

    /** Creates the matching world-space hit plane without repeating dimensions. */
    SurfaceAnchor anchor(BlockPos controllerPos, String buttonId,
                         WorldUiButtonDirection direction,
                         Vec3 origin, Vec3 right, Vec3 down,
                         Vec3 normal, Direction interactionFace) {
        Objects.requireNonNull(direction, "direction");
        double orientedWidth = direction.swapsAxes()
            ? worldHeight() : worldWidth();
        double orientedHeight = direction.swapsAxes()
            ? worldWidth() : worldHeight();
        Vec3 center = origin.add(right.scale(worldWidth() * 0.5D))
            .add(down.scale(worldHeight() * 0.5D));
        Vec3 orientedOrigin = center
            .subtract(right.scale(orientedWidth * 0.5D))
            .subtract(down.scale(orientedHeight * 0.5D));
        return new SurfaceAnchor(controllerPos, buttonId, orientedOrigin,
            right, down, normal, orientedWidth, orientedHeight,
            direction.swapsAxes() ? this.canvasHeight : this.canvasWidth,
            direction.swapsAxes() ? this.canvasWidth : this.canvasHeight,
            interactionFace);
    }

    private static void requirePositive(String name, double value) {
        if (!Double.isFinite(value) || value <= 0.0D || value > 16.0D) {
            throw new IllegalArgumentException(name + " must be within 0..16");
        }
    }
}
