package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Exact canvases derived from the named Blockbench elements in the delivery model. */
public final class SpecialOrderDeliveryTerminalSurfaces {
    // Vanilla baked block models accept 22.5-degree increments. Keep the UI
    // anchors on the same normalized angle as the imported model.
    private static final double DISPLAY_ANGLE = Math.toRadians(22.5D);
    private static final double BUTTON_ANGLE = Math.toRadians(-22.5D);
    private static final Vec3 DISPLAY_PIVOT = modelPoint(0.0D, 24.0D, 5.5D);
    private static final Vec3 BUTTON_PIVOT = modelPoint(0.0D, 16.0D, 0.0D);

    public static List<SurfaceAnchor> create(BlockPos controller, Direction facing) {
        SurfaceAnchor display = tilted(controller, facing, "main",
            modelPoint(15.9D, 32.0D, 4.99D),
            new Vec3(-1, 0, 0), new Vec3(0, -1, 0), new Vec3(0, 0, -1),
            31.8D / 16.0D, 17.0D / 16.0D,
            SpecialOrderDeliveryTerminalWorldUi.DISPLAY_WIDTH,
            SpecialOrderDeliveryTerminalWorldUi.DISPLAY_HEIGHT,
            DISPLAY_PIVOT, DISPLAY_ANGLE);
        SurfaceAnchor previous = button(controller, facing,
            SpecialOrderDeliveryTerminalWorldUi.PREVIOUS,
            modelPoint(-11.0D, 15.0D, -1.5D));
        SurfaceAnchor next = button(controller, facing,
            SpecialOrderDeliveryTerminalWorldUi.NEXT,
            modelPoint(-7.0D, 15.0D, -1.5D));
        SurfaceAnchor deliver = largeButton(controller, facing,
            SpecialOrderDeliveryTerminalWorldUi.DELIVER,
            modelPoint(8.5D, 15.0D, -1.5D));
        return List.of(display, previous, next, deliver);
    }

    public static List<SurfaceAnchor> buttons(BlockPos controller, Direction facing) {
        List<SurfaceAnchor> all = create(controller, facing);
        return all.subList(1, all.size());
    }

    private static SurfaceAnchor button(BlockPos controller, Direction facing,
                                        WorldUiButtonInstance instance, Vec3 center) {
        Vec3 placed = rotateFacing(rotateAroundX(center, BUTTON_PIVOT, BUTTON_ANGLE), facing)
            .add(Vec3.atLowerCornerOf(controller));
        return instance.place(controller, placed,
            rotateFacingVector(rotateX(new Vec3(-1, 0, 0), BUTTON_ANGLE), facing),
            rotateFacingVector(rotateX(new Vec3(0, 0, -1), BUTTON_ANGLE), facing),
            rotateFacingVector(rotateX(new Vec3(0, 1, 0), BUTTON_ANGLE), facing), facing);
    }

    private static SurfaceAnchor largeButton(BlockPos controller, Direction facing,
                                              WorldUiLargeButtonInstance instance,
                                              Vec3 center) {
        Vec3 placed = rotateFacing(rotateAroundX(center, BUTTON_PIVOT, BUTTON_ANGLE), facing)
            .add(Vec3.atLowerCornerOf(controller));
        return instance.place(controller, placed,
            rotateFacingVector(rotateX(new Vec3(-1, 0, 0), BUTTON_ANGLE), facing),
            rotateFacingVector(rotateX(new Vec3(0, 0, -1), BUTTON_ANGLE), facing),
            rotateFacingVector(rotateX(new Vec3(0, 1, 0), BUTTON_ANGLE), facing), facing);
    }

    private static SurfaceAnchor tilted(BlockPos controller, Direction facing, String id,
                                         Vec3 origin, Vec3 right, Vec3 down, Vec3 normal,
                                         double width, double height, int canvasWidth,
                                         int canvasHeight, Vec3 pivot, double angle) {
        return new SurfaceAnchor(controller, id,
            rotateFacing(rotateAroundX(origin, pivot, angle), facing)
                .add(Vec3.atLowerCornerOf(controller)),
            rotateFacingVector(rotateX(right, angle), facing).normalize(),
            rotateFacingVector(rotateX(down, angle), facing).normalize(),
            rotateFacingVector(rotateX(normal, angle), facing).normalize(),
            width, height, canvasWidth, canvasHeight, facing);
    }

    private static Vec3 modelPoint(double x, double y, double z) {
        return new Vec3(x / 16.0D, y / 16.0D, z / 16.0D);
    }
    private static Vec3 rotateAroundX(Vec3 point, Vec3 pivot, double angle) {
        return pivot.add(rotateX(point.subtract(pivot), angle));
    }
    private static Vec3 rotateX(Vec3 vector, double angle) {
        double cosine = Math.cos(angle), sine = Math.sin(angle);
        return new Vec3(vector.x, vector.y * cosine - vector.z * sine,
            vector.y * sine + vector.z * cosine);
    }
    private static Vec3 rotateFacing(Vec3 vector, Direction facing) {
        Vec3 pivot = new Vec3(0.5D, 0.0D, 0.5D);
        Vec3 relative = vector.subtract(pivot);
        return pivot.add(rotateFacingVector(relative, facing));
    }
    private static Vec3 rotateFacingVector(Vec3 vector, Direction facing) {
        double angle = Math.toRadians(switch (facing) {
            case EAST -> 270.0D;
            case SOUTH -> 180.0D;
            case WEST -> 90.0D;
            default -> 0.0D;
        });
        double cosine = Math.cos(angle), sine = Math.sin(angle);
        return new Vec3(vector.x * cosine + vector.z * sine, vector.y,
            -vector.x * sine + vector.z * cosine);
    }

    private SpecialOrderDeliveryTerminalSurfaces() {
    }
}
