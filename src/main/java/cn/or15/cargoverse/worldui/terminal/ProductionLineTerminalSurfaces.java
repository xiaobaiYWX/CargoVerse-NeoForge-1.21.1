package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Converts the authored Blockbench planes into exact world-space canvases. */
public final class ProductionLineTerminalSurfaces {
    private static final double MAIN_ANGLE = Math.toRadians(22.5D);
    private static final double BUTTON_ANGLE = Math.toRadians(-22.5D);

    public static List<SurfaceAnchor> create(BlockPos controller, Direction facing) {
        Vec3 mainPivot = modelPoint(24.1D, 16.0D, -1.0D);
        SurfaceAnchor main = tilted(controller, facing, "main",
            modelPoint(27.0D, 32.0D, -2.01D),
            new Vec3(-1, 0, 0), new Vec3(0, -1, 0), new Vec3(0, 0, -1),
            30.9D / 16.0D, 20.0D / 16.0D,
            ProductionLineTerminalWorldUi.MAIN_WIDTH,
            ProductionLineTerminalWorldUi.MAIN_HEIGHT,
            mainPivot, MAIN_ANGLE);

        SurfaceAnchor slots = tilted(controller, facing, "slots",
            modelPoint(-6.0D, 32.0D, 1.99D),
            new Vec3(-1, 0, 0), new Vec3(0, -1, 0), new Vec3(0, 0, -1),
            10.0D / 16.0D, 15.0D / 16.0D,
            ProductionLineTerminalWorldUi.SLOTS_WIDTH,
            ProductionLineTerminalWorldUi.SLOTS_HEIGHT,
            Vec3.ZERO, 0.0D);

        java.util.ArrayList<SurfaceAnchor> result = new java.util.ArrayList<>();
        result.add(main);
        result.add(slots);
        result.addAll(createDecorativeButtons(controller, facing));
        return List.copyOf(result);
    }

    /** Model-authored physical button poses, also used as registered hit surfaces. */
    public static List<SurfaceAnchor> createDecorativeButtons(
        BlockPos controller, Direction facing) {
        Vec3 previewPivot = modelPoint(30.0D, 16.0D, -1.0D);
        SurfaceAnchor previewPrevious = tiltedButton(controller, facing,
            ProductionLineTerminalWorldUi.PREVIEW_PREVIOUS_BUTTON,
            modelPoint(29.5D, 20.0D, -3.5D),
            new Vec3(-1, 0, 0), new Vec3(0, -1, 0), new Vec3(0, 0, -1),
            previewPivot, MAIN_ANGLE);
        SurfaceAnchor previewNext = tiltedButton(controller, facing,
            ProductionLineTerminalWorldUi.PREVIEW_NEXT_BUTTON,
            modelPoint(29.5D, 16.0D, -3.5D),
            new Vec3(-1, 0, 0), new Vec3(0, -1, 0), new Vec3(0, 0, -1),
            previewPivot, MAIN_ANGLE);

        Vec3 slotPivot = modelPoint(-8.5D, 15.0D, -4.0D);
        SurfaceAnchor slotPrevious = tiltedButton(controller, facing,
            ProductionLineTerminalWorldUi.SLOT_PREVIOUS_BUTTON,
            modelPoint(-8.5D, 14.5D, 0.0D),
            new Vec3(-1, 0, 0), new Vec3(0, 0, -1), new Vec3(0, 1, 0),
            slotPivot, BUTTON_ANGLE);
        SurfaceAnchor slotNext = tiltedButton(controller, facing,
            ProductionLineTerminalWorldUi.SLOT_NEXT_BUTTON,
            modelPoint(-8.5D, 14.5D, -3.0D),
            new Vec3(-1, 0, 0), new Vec3(0, 0, -1), new Vec3(0, 1, 0),
            slotPivot, BUTTON_ANGLE);
        Vec3 confirmPivot = modelPoint(-11.0D, 15.0D, -1.0D);
        SurfaceAnchor slotToggle = tiltedButton(controller, facing,
            ProductionLineTerminalWorldUi.SLOT_TOGGLE_BUTTON,
            modelPoint(-13.0D, 15.5D, -1.5D),
            new Vec3(-1, 0, 0), new Vec3(0, 0, -1), new Vec3(0, 1, 0),
            confirmPivot, BUTTON_ANGLE);
        return List.of(previewPrevious, previewNext, slotPrevious,
            slotNext, slotToggle);
    }

    private static SurfaceAnchor tiltedButton(
        BlockPos controller, Direction facing, WorldUiButtonInstance button,
        Vec3 rawModelCenter, Vec3 rawRight, Vec3 rawDown, Vec3 rawNormal,
        Vec3 pivot, double xAngle) {
        Vec3 center = rotateFacing(rotateAroundX(rawModelCenter, pivot, xAngle),
            facing).add(Vec3.atLowerCornerOf(controller));
        Vec3 right = rotateFacingVector(rotateX(rawRight, xAngle), facing)
            .normalize();
        Vec3 down = rotateFacingVector(rotateX(rawDown, xAngle), facing)
            .normalize();
        Vec3 normal = rotateFacingVector(rotateX(rawNormal, xAngle), facing)
            .normalize();
        return button.place(controller, center, right, down, normal, facing);
    }

    private static SurfaceAnchor tilted(BlockPos controller, Direction facing,
                                         String id, Vec3 rawOrigin,
                                         Vec3 rawRight, Vec3 rawDown, Vec3 rawNormal,
                                         double width, double height,
                                         int canvasWidth, int canvasHeight,
                                         Vec3 pivot, double xAngle) {
        Vec3 origin = rotateFacing(rotateAroundX(rawOrigin, pivot, xAngle), facing)
            .add(Vec3.atLowerCornerOf(controller));
        Vec3 right = rotateFacingVector(rotateX(rawRight, xAngle), facing).normalize();
        Vec3 down = rotateFacingVector(rotateX(rawDown, xAngle), facing).normalize();
        Vec3 normal = rotateFacingVector(rotateX(rawNormal, xAngle), facing).normalize();
        return new SurfaceAnchor(controller, id, origin, right, down, normal,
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
        return new Vec3(vector.x,
            vector.y * cosine - vector.z * sine,
            vector.y * sine + vector.z * cosine);
    }

    /** Matches the controller renderer's Y rotation around its block center. */
    private static Vec3 rotateFacing(Vec3 vector, Direction facing) {
        double angle = Math.toRadians(switch (facing) {
            case EAST -> 270.0D;
            case SOUTH -> 180.0D;
            case WEST -> 90.0D;
            default -> 0.0D;
        });
        Vec3 pivot = new Vec3(0.5D, 0.0D, 0.5D);
        Vec3 relative = vector.subtract(pivot);
        double cosine = Math.cos(angle), sine = Math.sin(angle);
        return pivot.add(relative.x * cosine + relative.z * sine,
            relative.y, -relative.x * sine + relative.z * cosine);
    }

    private static Vec3 rotateFacingVector(Vec3 vector, Direction facing) {
        double angle = Math.toRadians(switch (facing) {
            case EAST -> 270.0D;
            case SOUTH -> 180.0D;
            case WEST -> 90.0D;
            default -> 0.0D;
        });
        double cosine = Math.cos(angle), sine = Math.sin(angle);
        return new Vec3(vector.x * cosine + vector.z * sine,
            vector.y, -vector.x * sine + vector.z * cosine);
    }

    private ProductionLineTerminalSurfaces() {
    }
}
