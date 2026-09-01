package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Exact anchors derived from the model's named instrument elements. */
public final class CargoUnloaderSurfaces {
    public static final Vec3 LOWER_PANEL_PIVOT =
        new Vec3(3.0D, 14.59541D, 9.74476D);
    public static final double LOWER_PANEL_ANGLE = -22.5D;
    /** Pivot of the physical sloped console shell underneath the controls. */
    public static final Vec3 CONTROL_PANEL_PIVOT =
        LOWER_PANEL_PIVOT;
    public static final double CONTROL_PANEL_SURFACE_Y = 14.78631D;
    /** Moves the front controls inward so their bases remain on the authored slope. */
    public static final double FRONT_CONTROL_Z_OFFSET = 1.39659D;
    /** Authored track-model origin before the console slope is applied. */
    public static final Vec3 SLIDER_MODEL_ORIGIN =
        new Vec3(3.0D, CONTROL_PANEL_SURFACE_Y,
            1.25D + FRONT_CONTROL_Z_OFFSET);
    public static final Vec3 UNLOAD_BUTTON_CENTER =
        new Vec3(5.0D, CONTROL_PANEL_SURFACE_Y,
            0.5D + FRONT_CONTROL_Z_OFFSET);
    /** Raises both container selectors along the authored sloped panel. */
    public static final double CONTAINER_SELECTOR_UP_OFFSET_MCPX = 2.5D;
    public static final Vec3 PREVIOUS_CONTAINER_BUTTON_CENTER =
        new Vec3(5.0D, CONTROL_PANEL_SURFACE_Y,
            8.5D + CONTAINER_SELECTOR_UP_OFFSET_MCPX);
    public static final Vec3 NEXT_CONTAINER_BUTTON_CENTER =
        new Vec3(5.0D, CONTROL_PANEL_SURFACE_Y,
            4.5D + CONTAINER_SELECTOR_UP_OFFSET_MCPX);

    public static List<SurfaceAnchor> create(BlockPos controller,
                                             Direction facing,
                                             double requestedUnits) {
        SurfaceAnchor icon = vertical(controller, facing, "cargo_icon",
            14.0D, 29.0D, 4.0D, 4.0D, 32, 32);
        SurfaceAnchor goodName = vertical(controller, facing, "good_name",
            9.0D, 29.0D, 23.0D, 3.0D, 184, 24);
        SurfaceAnchor totalPrice = vertical(controller, facing, "total_price",
            2.0D, 23.0D, 16.0D, 3.0D, 128, 24);
        SurfaceAnchor priceDelta = vertical(controller, facing, "price_delta",
            14.0D, 23.0D, 11.0D, 3.0D, 88, 24);

        SurfaceAnchor containerName = tilted(controller, facing,
            "container_name", new Vec3(15.0D, 15.21196D, 15.39659D),
            LOWER_PANEL_PIVOT, 28.0D, 3.0D,
            224, 24);
        SurfaceAnchor cargoName = tilted(controller, facing, "cargo_name",
            new Vec3(2.0D, 15.21196D, 11.39659D), LOWER_PANEL_PIVOT,
            15.0D, 3.0D, 120, 24);
        SurfaceAnchor capacity = tilted(controller, facing, "capacity",
            new Vec3(2.0D, 15.21196D, 7.39659D), LOWER_PANEL_PIVOT,
            15.0D, 3.0D, 120, 24);
        SurfaceAnchor integrity = tilted(controller, facing, "integrity",
            new Vec3(15.0D, 15.21196D, 11.39659D), LOWER_PANEL_PIVOT,
            7.0D, 11.0D, 56, 88);

        Vec3 down = rotateAroundXVector(new Vec3(0.0D, 0.0D, -1.0D),
            LOWER_PANEL_ANGLE);
        Vec3 normal = rotateAroundXVector(new Vec3(0.0D, 1.0D, 0.0D),
            LOWER_PANEL_ANGLE);
        Vec3 sliderModelOrigin = rotateAroundX(SLIDER_MODEL_ORIGIN,
            CONTROL_PANEL_PIVOT, LOWER_PANEL_ANGLE);
        SurfaceAnchor slider = CargoUnloaderWorldUi.AMOUNT_SLIDER.place(
            controller, world(controller, facing, sliderModelOrigin),
            vector(facing, new Vec3(-1.0D, 0.0D, 0.0D)),
            vector(facing, down), vector(facing, normal), facing,
            requestedUnits);
        Vec3 buttonCenter = rotateAroundX(UNLOAD_BUTTON_CENTER,
            CONTROL_PANEL_PIVOT,
            LOWER_PANEL_ANGLE);
        SurfaceAnchor unload = CargoUnloaderWorldUi.UNLOAD_BUTTON.place(
            controller, world(controller, facing, buttonCenter),
            vector(facing, new Vec3(-1.0D, 0.0D, 0.0D)),
            vector(facing, down), vector(facing, normal), facing);
        SurfaceAnchor previousContainer = controlButton(controller, facing,
            CargoUnloaderWorldUi.PREVIOUS_CONTAINER_BUTTON,
            PREVIOUS_CONTAINER_BUTTON_CENTER);
        SurfaceAnchor nextContainer = controlButton(controller, facing,
            CargoUnloaderWorldUi.NEXT_CONTAINER_BUTTON,
            NEXT_CONTAINER_BUTTON_CENTER);
        return List.of(icon, goodName, totalPrice, priceDelta, containerName,
            cargoName, capacity, integrity, slider, unload,
            previousContainer, nextContainer);
    }

    private static SurfaceAnchor controlButton(
        BlockPos controller, Direction facing,
        cn.or15.cargoverse.worldui.button.WorldUiButtonInstance button,
        Vec3 center) {
        Vec3 modelCenter = rotateAroundX(center, CONTROL_PANEL_PIVOT,
            LOWER_PANEL_ANGLE);
        Vec3 right = rotateAroundXVector(new Vec3(1.0D, 0.0D, 0.0D),
            LOWER_PANEL_ANGLE);
        Vec3 down = rotateAroundXVector(new Vec3(0.0D, 0.0D, 1.0D),
            LOWER_PANEL_ANGLE);
        Vec3 normal = rotateAroundXVector(new Vec3(0.0D, 1.0D, 0.0D),
            LOWER_PANEL_ANGLE);
        return button.place(controller, world(controller, facing, modelCenter),
            vector(facing, right), vector(facing, down),
            vector(facing, normal), facing);
    }

    private static SurfaceAnchor vertical(BlockPos controller,
                                          Direction facing, String id,
                                          double maxX, double maxY,
                                          double widthMcpx,
                                          double heightMcpx,
                                          int canvasWidth,
                                          int canvasHeight) {
        return anchor(controller, facing, id,
            new Vec3(maxX, maxY, 15.49D),
            new Vec3(-1.0D, 0.0D, 0.0D),
            new Vec3(0.0D, -1.0D, 0.0D),
            new Vec3(0.0D, 0.0D, -1.0D), widthMcpx, heightMcpx,
            canvasWidth, canvasHeight);
    }

    private static SurfaceAnchor tilted(BlockPos controller, Direction facing,
                                        String id, Vec3 unrotatedOrigin,
                                        Vec3 pivot, double widthMcpx,
                                        double heightMcpx, int canvasWidth,
                                        int canvasHeight) {
        return anchor(controller, facing, id,
            rotateAroundX(unrotatedOrigin, pivot, LOWER_PANEL_ANGLE),
            new Vec3(-1.0D, 0.0D, 0.0D),
            rotateAroundXVector(new Vec3(0.0D, 0.0D, -1.0D),
                LOWER_PANEL_ANGLE),
            rotateAroundXVector(new Vec3(0.0D, 1.0D, 0.0D),
                LOWER_PANEL_ANGLE), widthMcpx, heightMcpx,
            canvasWidth, canvasHeight);
    }

    private static SurfaceAnchor anchor(BlockPos controller, Direction facing,
                                        String id, Vec3 origin, Vec3 right,
                                        Vec3 down, Vec3 normal,
                                        double widthMcpx, double heightMcpx,
                                        int canvasWidth, int canvasHeight) {
        return new SurfaceAnchor(controller, id, world(controller, facing, origin),
            vector(facing, right), vector(facing, down), vector(facing, normal),
            widthMcpx / 16.0D, heightMcpx / 16.0D,
            canvasWidth, canvasHeight, facing);
    }

    private static Vec3 world(BlockPos controller, Direction facing, Vec3 raw) {
        return rotateFacing(raw.scale(1.0D / 16.0D), facing)
            .add(Vec3.atLowerCornerOf(controller));
    }
    private static Vec3 vector(Direction facing, Vec3 value) {
        return rotateFacingVector(value, facing);
    }
    public static Vec3 rotateAroundX(Vec3 point, Vec3 pivot, double degrees) {
        return pivot.add(rotateAroundXVector(point.subtract(pivot), degrees));
    }
    public static Vec3 rotateAroundXVector(Vec3 vector, double degrees) {
        double angle = Math.toRadians(degrees);
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Vec3(vector.x, vector.y * c - vector.z * s,
            vector.y * s + vector.z * c);
    }
    private static Vec3 rotateFacing(Vec3 point, Direction facing) {
        Vec3 pivot = new Vec3(0.5D, 0.0D, 0.5D);
        return pivot.add(rotateFacingVector(point.subtract(pivot), facing));
    }
    private static Vec3 rotateFacingVector(Vec3 vector, Direction facing) {
        double angle = Math.toRadians(switch (facing) {
            case EAST -> 270.0D; case SOUTH -> 180.0D;
            case WEST -> 90.0D; default -> 0.0D;
        });
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Vec3(vector.x * c + vector.z * s, vector.y,
            -vector.x * s + vector.z * c);
    }
    private CargoUnloaderSurfaces() {}
}
