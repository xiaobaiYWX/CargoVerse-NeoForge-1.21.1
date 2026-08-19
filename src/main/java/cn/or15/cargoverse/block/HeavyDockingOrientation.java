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

    /** Both exported models use their vanilla north face as the visual front. */
    public static Direction placementFront(BlockPlaceContext context, Direction up) {
        return BlockPlacementFacing.inPlaneFacingPlayer(context, up);
    }

    /** World direction of the exported model's local +X (right/assembly extension). */
    public static Direction modelRight(Direction front, Direction up) {
        up = resolvedUp(front, up);
        var a = front.getNormal();
        var b = up.getNormal();
        return Direction.getNearest(
            a.getY() * b.getZ() - a.getZ() * b.getY(),
            a.getZ() * b.getX() - a.getX() * b.getZ(),
            a.getX() * b.getY() - a.getY() * b.getX());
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
        Vector3f front = new Vector3f(
            forwardNormal.getX(), forwardNormal.getY(), forwardNormal.getZ());
        Vector3f y = new Vector3f(upNormal.getX(), upNormal.getY(), upNormal.getZ());
        Vector3f x = new Vector3f(front).cross(y);
        Vector3f z = new Vector3f(front).negate();
        Matrix3f basis = new Matrix3f();
        basis.setColumn(0, x);
        basis.setColumn(1, y);
        basis.setColumn(2, z);
        return new Quaternionf().setFromNormalized(basis);
    }
}
