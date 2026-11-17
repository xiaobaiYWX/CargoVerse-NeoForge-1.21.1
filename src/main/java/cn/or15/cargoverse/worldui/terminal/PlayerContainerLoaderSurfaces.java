package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Retains the player loader panel layout independently of the natural sales terminal. */
public final class PlayerContainerLoaderSurfaces {
    private static final Vec3 CONSOLE_PIVOT = new Vec3(23.0D, 12.0D, 4.0D);
    private static final double CONSOLE_ANGLE = -22.5D;

    public static List<SurfaceAnchor> create(BlockPos controller,
                                             Direction facing) {
        return create(controller, facing, 1.0D);
    }

    public static List<SurfaceAnchor> create(BlockPos controller,
                                             Direction facing,
                                             double requestedUnits) {
        SurfaceAnchor top = anchor(controller, facing, "top",
            new Vec3(30.0D, 30.0D, 15.49D),
            new Vec3(-1.0D, 0.0D, 0.0D),
            new Vec3(0.0D, -1.0D, 0.0D),
            new Vec3(0.0D, 0.0D, -1.0D),
            44.0D, 11.0D,
            PlayerCargoTerminalWorldUi.TOP_WIDTH,
            PlayerCargoTerminalWorldUi.TOP_HEIGHT);

        Vec3 consoleOrigin = rotateAroundX(
            new Vec3(28.0D, 12.751D, 16.0D),
            CONSOLE_PIVOT, CONSOLE_ANGLE);
        Vec3 consoleDown = rotateAroundXVector(
            new Vec3(0.0D, 0.0D, -1.0D), CONSOLE_ANGLE);
        Vec3 consoleNormal = rotateAroundXVector(
            new Vec3(0.0D, 1.0D, 0.0D), CONSOLE_ANGLE);
        SurfaceAnchor console = anchor(controller, facing, "console",
            consoleOrigin, new Vec3(-1.0D, 0.0D, 0.0D), consoleDown,
            consoleNormal, 40.0D, 11.0D,
            PlayerCargoTerminalWorldUi.CONSOLE_WIDTH,
            PlayerCargoTerminalWorldUi.CONSOLE_HEIGHT);
        SurfaceAnchor previous = consoleButton(controller, facing,
            PlayerCargoTerminalWorldUi.PREVIOUS_CARGO_BUTTON,
            new Vec3(27.0D, 12.751D, 3.0D));
        SurfaceAnchor next = consoleButton(controller, facing,
            PlayerCargoTerminalWorldUi.NEXT_CARGO_BUTTON,
            new Vec3(23.0D, 12.751D, 3.0D));
        Vec3 sliderModelOrigin = rotateAroundX(
            new Vec3(4.0D, 12.751D, 3.0D),
            CONSOLE_PIVOT, CONSOLE_ANGLE);
        SurfaceAnchor slider = PlayerCargoTerminalWorldUi.AMOUNT_SLIDER.place(
            controller,
            rotateFacing(sliderModelOrigin.scale(1.0D / 16.0D), facing)
                .add(Vec3.atLowerCornerOf(controller)),
            rotateFacingVector(new Vec3(-1.0D, 0.0D, 0.0D), facing),
            rotateFacingVector(rotateAroundXVector(
                new Vec3(0.0D, 0.0D, -1.0D), CONSOLE_ANGLE), facing),
            rotateFacingVector(consoleNormal, facing), facing,
            requestedUnits);
        SurfaceAnchor load = consoleLargeButton(controller, facing,
            new Vec3(10.0D, 12.751D, 2.5D));
        return List.of(top, console, previous, next, slider, load);
    }

    private static SurfaceAnchor consoleLargeButton(BlockPos controller,
                                                     Direction facing,
                                                     Vec3 rawCenter) {
        Vec3 center = rotateFacing(rotateAroundX(rawCenter,
            CONSOLE_PIVOT, CONSOLE_ANGLE).scale(1.0D / 16.0D), facing)
            .add(Vec3.atLowerCornerOf(controller));
        Vec3 right = rotateFacingVector(new Vec3(-1.0D, 0.0D, 0.0D), facing);
        Vec3 down = rotateFacingVector(rotateAroundXVector(
            new Vec3(0.0D, 0.0D, -1.0D), CONSOLE_ANGLE), facing);
        Vec3 normal = rotateFacingVector(rotateAroundXVector(
            new Vec3(0.0D, 1.0D, 0.0D), CONSOLE_ANGLE), facing);
        return PlayerCargoTerminalWorldUi.LOAD_BUTTON.place(controller, center,
            right, down, normal, facing);
    }

    private static SurfaceAnchor consoleButton(
        BlockPos controller, Direction facing, WorldUiButtonInstance button,
                                     Vec3 rawCenter) {
        Vec3 center = rotateFacing(rotateAroundX(rawCenter,
            CONSOLE_PIVOT, CONSOLE_ANGLE).scale(1.0D / 16.0D), facing)
            .add(Vec3.atLowerCornerOf(controller));
        Vec3 right = rotateFacingVector(new Vec3(1.0D, 0.0D, 0.0D), facing);
        Vec3 down = rotateFacingVector(rotateAroundXVector(
            new Vec3(0.0D, 0.0D, 1.0D), CONSOLE_ANGLE), facing);
        Vec3 normal = rotateFacingVector(rotateAroundXVector(
            new Vec3(0.0D, 1.0D, 0.0D), CONSOLE_ANGLE), facing);
        return button.place(controller, center, right, down, normal, facing);
    }

    private static SurfaceAnchor anchor(BlockPos controller, Direction facing,
                                        String id, Vec3 modelOrigin,
                                        Vec3 modelRight, Vec3 modelDown,
                                        Vec3 modelNormal,
                                        double widthMcpx, double heightMcpx,
                                        int canvasWidth, int canvasHeight) {
        Vec3 origin = rotateFacing(modelOrigin.scale(1.0D / 16.0D), facing)
            .add(Vec3.atLowerCornerOf(controller));
        Vec3 right = rotateFacingVector(modelRight, facing);
        Vec3 down = rotateFacingVector(modelDown, facing);
        Vec3 normal = rotateFacingVector(modelNormal, facing);
        return new SurfaceAnchor(controller, id, origin, right, down, normal,
            widthMcpx / 16.0D, heightMcpx / 16.0D,
            canvasWidth, canvasHeight, facing);
    }

    private static Vec3 rotateAroundX(Vec3 point, Vec3 pivot, double degrees) {
        return pivot.add(rotateAroundXVector(point.subtract(pivot), degrees));
    }

    private static Vec3 rotateAroundXVector(Vec3 vector, double degrees) {
        double angle = Math.toRadians(degrees);
        double cosine = Math.cos(angle);
        double sine = Math.sin(angle);
        return new Vec3(vector.x,
            vector.y * cosine - vector.z * sine,
            vector.y * sine + vector.z * cosine);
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

    private PlayerContainerLoaderSurfaces() {
    }
}
