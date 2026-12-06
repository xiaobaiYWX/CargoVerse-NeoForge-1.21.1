package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Maps the three authored information-cabinet faces to logical UI canvases. */
public final class TradePointInformationCabinetSurfaces {
    public static List<SurfaceAnchor> create(BlockPos controller,
                                             Direction facing) {
        SurfaceAnchor countdown = face(controller, facing, "countdown",
            modelPoint(31.5D, 31.0D, 7.99D),
            15.0D / 16.0D, 25.0D / 16.0D,
            TradePointInformationCabinetWorldUi.COUNTDOWN_WIDTH,
            TradePointInformationCabinetWorldUi.COUNTDOWN_HEIGHT);
        SurfaceAnchor prosperity = face(controller, facing, "prosperity",
            modelPoint(15.0D, 32.0D, 11.98D),
            30.0D / 16.0D, 8.0D / 16.0D,
            TradePointInformationCabinetWorldUi.PROSPERITY_WIDTH,
            TradePointInformationCabinetWorldUi.PROSPERITY_HEIGHT);
        SurfaceAnchor metrics = face(controller, facing, "metrics",
            modelPoint(16.0D, 19.0D, 8.98D),
            32.0D / 16.0D, 14.0D / 16.0D,
            TradePointInformationCabinetWorldUi.METRICS_WIDTH,
            TradePointInformationCabinetWorldUi.METRICS_HEIGHT);
        return List.of(countdown, prosperity, metrics);
    }

    private static SurfaceAnchor face(BlockPos controller, Direction facing,
                                      String id, Vec3 rawOrigin,
                                      double width, double height,
                                      int canvasWidth, int canvasHeight) {
        Vec3 origin = rotateFacing(rawOrigin, facing)
            .add(Vec3.atLowerCornerOf(controller));
        Vec3 right = rotateFacingVector(new Vec3(-1.0D, 0.0D, 0.0D), facing);
        Vec3 down = rotateFacingVector(new Vec3(0.0D, -1.0D, 0.0D), facing);
        Vec3 normal = rotateFacingVector(new Vec3(0.0D, 0.0D, -1.0D), facing);
        return new SurfaceAnchor(controller, id, origin, right, down, normal,
            width, height, canvasWidth, canvasHeight, facing);
    }

    private static Vec3 modelPoint(double x, double y, double z) {
        return new Vec3(x / 16.0D, y / 16.0D, z / 16.0D);
    }

    private static Vec3 rotateFacing(Vec3 point, Direction facing) {
        Vec3 pivot = new Vec3(0.5D, 0.0D, 0.5D);
        return pivot.add(rotateFacingVector(point.subtract(pivot), facing));
    }

    private static Vec3 rotateFacingVector(Vec3 vector, Direction facing) {
        double angle = Math.toRadians(switch (facing) {
            case EAST -> 270.0D;
            case SOUTH -> 180.0D;
            case WEST -> 90.0D;
            default -> 0.0D;
        });
        double cosine = Math.cos(angle);
        double sine = Math.sin(angle);
        return new Vec3(vector.x * cosine + vector.z * sine,
            vector.y, -vector.x * sine + vector.z * cosine);
    }

    private TradePointInformationCabinetSurfaces() {
    }
}
