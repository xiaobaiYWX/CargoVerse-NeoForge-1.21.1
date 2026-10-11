package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.modelPointToWorld;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.placeholderBaseCenter;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.rotateAroundX;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.rotateVectorAroundX;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.rotateVectorForFacing;

/** Maps authored beacon-console instrument bases and control placeholders. */
public final class PlayerTradeBeaconSurfaces {
    private static final Vec3 CONSOLE_PIVOT = new Vec3(16, -2, 11);
    private static final double CONSOLE_ANGLE = -22.5D;

    public static List<SurfaceAnchor> create(BlockPos controller,
                                             Direction facing) {
        List<SurfaceAnchor> result = new ArrayList<>();
        result.add(display(controller, facing, PlayerTradeBeaconWorldUi.NAME,
            5, 9, 27, 11, 352, 32));
        result.add(display(controller, facing, PlayerTradeBeaconWorldUi.STATUS,
            17, 6, 27, 8, 160, 32));
        result.add(largeButton(controller, facing,
            new Vec3(6.75D, -0.75D, 3.75D)));
        result.add(toggle(controller, facing,
            new Vec3(10.75D, -0.75D, 3.75D)));
        return List.copyOf(result);
    }

    private static SurfaceAnchor display(BlockPos controller,
        Direction facing, String id, double minX, double minZ, double maxX,
        double maxZ, int canvasWidth, int canvasHeight) {
        Vec3 origin = rotateAroundX(new Vec3(maxX, -0.44D, maxZ),
            CONSOLE_PIVOT, CONSOLE_ANGLE).add(0, 16, 0);
        return anchor(controller, facing, id, origin,
            new Vec3(-1, 0, 0),
            rotateVectorAroundX(new Vec3(0, 0, -1), CONSOLE_ANGLE),
            rotateVectorAroundX(new Vec3(0, 1, 0), CONSOLE_ANGLE),
            maxX - minX, maxZ - minZ, canvasWidth, canvasHeight);
    }

    private static SurfaceAnchor largeButton(BlockPos controller,
        Direction facing, Vec3 center) {
        Vec3 normal = rotateVectorAroundX(new Vec3(0, 1, 0), CONSOLE_ANGLE);
        Vec3 placed = placeholderBaseCenter(rotateAroundX(center,
            CONSOLE_PIVOT, CONSOLE_ANGLE).add(0, 16, 0), normal, 0.5D);
        return PlayerTradeBeaconWorldUi.SETTINGS.place(controller,
            modelPointToWorld(controller, facing, placed),
            rotateVectorForFacing(new Vec3(-1, 0, 0), facing),
            rotateVectorForFacing(rotateVectorAroundX(new Vec3(0, 0, -1),
                CONSOLE_ANGLE), facing),
            rotateVectorForFacing(normal, facing), facing);
    }

    private static SurfaceAnchor toggle(BlockPos controller,
        Direction facing, Vec3 center) {
        Vec3 normal = rotateVectorAroundX(new Vec3(0, 1, 0), CONSOLE_ANGLE);
        Vec3 placed = placeholderBaseCenter(rotateAroundX(center,
            CONSOLE_PIVOT, CONSOLE_ANGLE).add(0, 16, 0), normal, 0.5D);
        return PlayerTradeBeaconWorldUi.BROADCAST_TOGGLE.place(controller,
            modelPointToWorld(controller, facing, placed),
            rotateVectorForFacing(new Vec3(-1, 0, 0), facing),
            rotateVectorForFacing(rotateVectorAroundX(new Vec3(0, 0, -1),
                CONSOLE_ANGLE), facing),
            rotateVectorForFacing(normal, facing), facing);
    }

    private static SurfaceAnchor anchor(BlockPos controller, Direction facing,
        String id, Vec3 origin, Vec3 right, Vec3 down, Vec3 normal,
        double width, double height, int canvasWidth, int canvasHeight) {
        return new SurfaceAnchor(controller, id, modelPointToWorld(controller,
            facing, origin), rotateVectorForFacing(right, facing),
            rotateVectorForFacing(down, facing), rotateVectorForFacing(normal,
                facing), width / 16.0D, height / 16.0D, canvasWidth,
            canvasHeight, facing);
    }

    private PlayerTradeBeaconSurfaces() {}
}
