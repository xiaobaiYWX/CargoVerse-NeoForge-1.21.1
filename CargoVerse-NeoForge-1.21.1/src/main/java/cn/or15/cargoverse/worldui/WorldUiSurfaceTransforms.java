package cn.or15.cargoverse.worldui;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Shared model-space transforms for authored World UI planes and controls.
 * Model points use Minecraft model pixels; vectors remain unit vectors.
 */
public final class WorldUiSurfaceTransforms {
    private static final double MODEL_PIXEL_SCALE = 1.0D / 16.0D;
    private static final Vec3 BLOCK_PIVOT = new Vec3(0.5D, 0.0D, 0.5D);

    public static Vec3 rotateAroundX(Vec3 point, Vec3 pivot, double degrees) {
        return pivot.add(rotateVectorAroundX(point.subtract(pivot), degrees));
    }

    public static Vec3 rotateVectorAroundX(Vec3 vector, double degrees) {
        double angle = Math.toRadians(degrees);
        double cosine = Math.cos(angle);
        double sine = Math.sin(angle);
        return new Vec3(vector.x, vector.y * cosine - vector.z * sine,
            vector.y * sine + vector.z * cosine);
    }

    public static Vec3 modelPointToWorld(BlockPos controller,
                                         Direction facing,
                                         Vec3 modelPoint) {
        return rotatePointForFacing(modelPoint.scale(MODEL_PIXEL_SCALE), facing)
            .add(Vec3.atLowerCornerOf(controller));
    }

    /**
     * Converts the geometric center exported for a button placeholder into
     * the center of its mounting face. Packaged button models use their base
     * plane as the reference, while Blockbench placeholders are commonly
     * exported around their volume center.
     */
    public static Vec3 placeholderBaseCenter(Vec3 placeholderCenter,
                                             Vec3 outwardNormal,
                                             double thicknessMcpx) {
        if (!Double.isFinite(thicknessMcpx) || thicknessMcpx < 0.0D) {
            throw new IllegalArgumentException(
                "placeholder thickness must be finite and non-negative");
        }
        return placeholderCenter.subtract(outwardNormal.scale(
            thicknessMcpx * 0.5D));
    }

    public static Vec3 rotatePointForFacing(Vec3 point, Direction facing) {
        return BLOCK_PIVOT.add(rotateVectorForFacing(
            point.subtract(BLOCK_PIVOT), facing));
    }

    public static Vec3 rotateVectorForFacing(Vec3 vector, Direction facing) {
        double angle = Math.toRadians(switch (facing) {
            case EAST -> 270.0D;
            case SOUTH -> 180.0D;
            case WEST -> 90.0D;
            default -> 0.0D;
        });
        double cosine = Math.cos(angle);
        double sine = Math.sin(angle);
        return new Vec3(vector.x * cosine + vector.z * sine, vector.y,
            -vector.x * sine + vector.z * cosine);
    }

    private WorldUiSurfaceTransforms() {}
}
