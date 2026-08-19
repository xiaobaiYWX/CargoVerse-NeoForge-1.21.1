package cn.or15.cargoverse.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One authoritative local frame shared by placement, rendering and docking geometry. */
public final class HeavyDockingOrientation {
    private HeavyDockingOrientation() {
    }

    /** Builds the fixed-roll six-way model frame used by heavy and rail interfaces. */
    public static Placement placement(BlockPlaceContext context) {
        Direction modelFront = placementModelFront(context);
        Direction modelUp = modelUpForFront(modelFront);
        return new Placement(forwardForModelFront(modelFront, modelUp), modelUp);
    }

    public static Direction placementModelFront(BlockPlaceContext context) {
        return BlockPlacementFacing.sixWayFacingPlayer(context);
    }

    /** Matches the fixed roll used by a standard block model exported with north as front. */
    public static Direction modelUpForFront(Direction modelFront) {
        return switch (modelFront) {
            case UP -> Direction.SOUTH;
            case DOWN -> Direction.NORTH;
            default -> Direction.UP;
        };
    }

    /** Converts the exported model's local north/front into its structural local X axis. */
    static Direction forwardForModelFront(Direction modelFront, Direction up) {
        var front = modelFront.getNormal();
        var normal = up.getNormal();
        return Direction.getNearest(
            front.getY() * normal.getZ() - front.getZ() * normal.getY(),
            front.getZ() * normal.getX() - front.getX() * normal.getZ(),
            front.getX() * normal.getY() - front.getY() * normal.getX());
    }

    public static Direction rotateClockwise(Direction forward, Direction up) {
        up = resolvedUp(forward, up);
        var a = forward.getNormal();
        var b = up.getNormal();
        return Direction.getNearest(
            a.getY() * b.getZ() - a.getZ() * b.getY(),
            a.getZ() * b.getX() - a.getX() * b.getZ(),
            a.getX() * b.getY() - a.getY() * b.getX());
    }

    /**
     * Resolves block states written before mount_face existed into a valid local frame.
     * Horizontal legacy interfaces retain vanilla up; vertical ones use north as stable roll.
     */
    public static Direction resolvedUp(Direction forward, Direction storedUp) {
        if (forward.getAxis() != storedUp.getAxis()) return storedUp;
        return forward.getAxis().isVertical() ? Direction.NORTH : Direction.UP;
    }

    public static Quaternionf rotation(Direction forward, Direction up) {
        up = resolvedUp(forward, up);
        var forwardNormal = forward.getNormal();
        var upNormal = up.getNormal();
        Vector3f x = new Vector3f(forwardNormal.getX(), forwardNormal.getY(), forwardNormal.getZ());
        Vector3f y = new Vector3f(upNormal.getX(), upNormal.getY(), upNormal.getZ());
        Vector3f z = new Vector3f(x).cross(y);
        Matrix3f basis = new Matrix3f();
        basis.setColumn(0, x);
        basis.setColumn(1, y);
        basis.setColumn(2, z);
        return new Quaternionf().setFromNormalized(basis);
    }

    public record Placement(Direction forward, Direction up) {
    }
}
