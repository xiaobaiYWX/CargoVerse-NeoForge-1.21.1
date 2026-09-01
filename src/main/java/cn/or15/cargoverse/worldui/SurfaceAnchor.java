package cn.or15.cargoverse.worldui;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.Objects;

/**
 * Places one logical canvas on a world-space plane. Origin is its top-left
 * corner; right and down form its pixel axes; normal points toward the player.
 */
public record SurfaceAnchor(BlockPos controllerPos, String surfaceId,
                            Vec3 origin, Vec3 right, Vec3 down, Vec3 normal,
                            double worldWidth, double worldHeight,
                            int canvasWidth, int canvasHeight,
                            Direction interactionFace) {
    private static final double AXIS_EPSILON = 1.0E-6D;

    public SurfaceAnchor {
        Objects.requireNonNull(controllerPos, "controllerPos");
        Objects.requireNonNull(surfaceId, "surfaceId");
        Objects.requireNonNull(origin, "origin");
        Objects.requireNonNull(right, "right");
        Objects.requireNonNull(down, "down");
        Objects.requireNonNull(normal, "normal");
        Objects.requireNonNull(interactionFace, "interactionFace");
        if (surfaceId.isBlank()) throw new IllegalArgumentException("surfaceId cannot be blank");
        requireFinitePositive("worldWidth", worldWidth);
        requireFinitePositive("worldHeight", worldHeight);
        if (canvasWidth <= 0 || canvasHeight <= 0
            || canvasWidth > WorldUiSurfaceDefinition.MAX_CANVAS_DIMENSION
            || canvasHeight > WorldUiSurfaceDefinition.MAX_CANVAS_DIMENSION) {
            throw new IllegalArgumentException("Invalid World UI anchor canvas dimensions");
        }
        requireFinite(origin, "origin");
        requireUnit(right, "right");
        requireUnit(down, "down");
        requireUnit(normal, "normal");
        requireOrthogonal(right, down, "right/down");
        requireOrthogonal(right, normal, "right/normal");
        requireOrthogonal(down, normal, "down/normal");
        // Canvas Y grows downward, so its outward-facing handedness is down x right.
        if (down.cross(right).dot(normal) < 1.0D - AXIS_EPSILON) {
            throw new IllegalArgumentException("World UI axes must use down x right = normal");
        }
        // interactionFace remains the coarse block face used by legacy, axis-aligned
        // panels. The actual canvas may be tilted; ray interaction uses the precise
        // normal above and therefore must not force the two directions to coincide.
    }

    public Vec3 point(double canvasX, double canvasY, double outward) {
        return this.origin
            .add(this.right.scale(canvasX / this.canvasWidth * this.worldWidth))
            .add(this.down.scale(canvasY / this.canvasHeight * this.worldHeight))
            .add(this.normal.scale(outward));
    }

    private static void requireFinitePositive(String name, double value) {
        if (!Double.isFinite(value) || value <= 0.0D) {
            throw new IllegalArgumentException(name + " must be finite and positive");
        }
    }

    private static void requireFinite(Vec3 vector, String name) {
        if (!Double.isFinite(vector.x) || !Double.isFinite(vector.y)
            || !Double.isFinite(vector.z)) {
            throw new IllegalArgumentException(name + " must be finite");
        }
    }

    private static void requireUnit(Vec3 vector, String name) {
        requireFinite(vector, name);
        if (Math.abs(vector.lengthSqr() - 1.0D) > AXIS_EPSILON) {
            throw new IllegalArgumentException(name + " must be a unit vector");
        }
    }

    private static void requireOrthogonal(Vec3 first, Vec3 second, String name) {
        if (Math.abs(first.dot(second)) > AXIS_EPSILON) {
            throw new IllegalArgumentException(name + " axes must be orthogonal");
        }
    }

}
