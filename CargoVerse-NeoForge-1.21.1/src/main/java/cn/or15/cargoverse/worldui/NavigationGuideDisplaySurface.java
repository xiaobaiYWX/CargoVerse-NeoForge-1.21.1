package cn.or15.cargoverse.worldui;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.*;

/** Upper face of the retained Instrument_base: [2,13.5,16.5] to [14,13.5,18.5]. */
public final class NavigationGuideDisplaySurface {
    public static final int WIDTH = 192;
    public static final int HEIGHT = 32;
    private static final Vec3 PIVOT = new Vec3(8, 13, 16);
    private static final double TILT = 22.5D;

    public static SurfaceAnchor create(BlockPos pos, Direction facing) {
        return new SurfaceAnchor(pos, "navigation_destination",
            modelPointToWorld(pos, facing, rotateAroundX(new Vec3(2, 13.5, 16.5), PIVOT, TILT)),
            rotateVectorForFacing(new Vec3(1, 0, 0), facing),
            rotateVectorForFacing(rotateVectorAroundX(new Vec3(0, 0, 1), TILT), facing),
            rotateVectorForFacing(rotateVectorAroundX(new Vec3(0, 1, 0), TILT), facing),
            12.0D / 16.0D, 2.0D / 16.0D, WIDTH, HEIGHT, Direction.UP);
    }

    private NavigationGuideDisplaySurface() {}
}
