package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Anchors derived from the two named Blockbench placeholder elements. */
public final class LicenseRegistrationTerminalSurfaces {
    private static final Vec3 PIVOT = new Vec3(12.0D, 20.75D, 21.0D);
    private static final double ANGLE = 22.5D;

    public static List<SurfaceAnchor> create(BlockPos controller, Direction facing, boolean creativeOnly) {
        List<SurfaceAnchor> surfaces = new ArrayList<>();
        surfaces.add(anchor(controller, facing,
            LicenseRegistrationTerminalWorldUi.SPLIT_FLAP,
            27.75D, 16.49D, 3.0D, 176, 24));
        surfaces.add(anchor(controller, facing,
            LicenseRegistrationTerminalWorldUi.MICROFICHE,
            24.25D, 16.74D, 11.0D, 176, 88));
        surfaces.add(button(controller, facing,
            LicenseRegistrationTerminalWorldUi.PREVIOUS,
            new Vec3(10.5D, 13.5D, 13.75D)));
        surfaces.add(button(controller, facing,
            LicenseRegistrationTerminalWorldUi.NEXT,
            new Vec3(2.5D, 13.5D, 13.75D)));
        if (!creativeOnly) {
            surfaces.add(button(controller, facing,
                LicenseRegistrationTerminalWorldUi.RETURN,
                new Vec3(28.0D, 21.0D, 12.75D)));
        }
        surfaces.add(button(controller, facing,
            LicenseRegistrationTerminalWorldUi.CONFIRM,
            new Vec3(28.0D, 25.0D, 12.75D)));
        return List.copyOf(surfaces);
    }

    private static SurfaceAnchor button(BlockPos controller, Direction facing,
                                        WorldUiButtonInstance button,
                                        Vec3 center) {
        return button.place(controller, world(controller, facing, center),
            vector(facing, new Vec3(-1, 0, 0)),
            vector(facing, new Vec3(0, -1, 0)),
            vector(facing, new Vec3(0, 0, -1)), facing);
    }

    private static SurfaceAnchor button(BlockPos controller, Direction facing,
                                        WorldUiLargeButtonInstance button,
                                        Vec3 center) {
        return button.place(controller, world(controller, facing, center),
            vector(facing, new Vec3(-1, 0, 0)),
            vector(facing, new Vec3(0, -1, 0)),
            vector(facing, new Vec3(0, 0, -1)), facing);
    }

    private static SurfaceAnchor anchor(BlockPos controller, Direction facing,
                                        String id, double maxY, double z,
                                        double height, int canvasWidth,
                                        int canvasHeight) {
        Vec3 origin = rotateX(new Vec3(23.0D, maxY, z), PIVOT, ANGLE);
        return new SurfaceAnchor(controller, id, world(controller, facing, origin),
            vector(facing, new Vec3(-1.0D, 0.0D, 0.0D)),
            vector(facing, rotateXVector(new Vec3(0.0D, -1.0D, 0.0D), ANGLE)),
            vector(facing, rotateXVector(new Vec3(0.0D, 0.0D, -1.0D), ANGLE)),
            22.0D / 16.0D, height / 16.0D, canvasWidth, canvasHeight, facing);
    }

    private static Vec3 rotateX(Vec3 point, Vec3 pivot, double degrees) {
        return pivot.add(rotateXVector(point.subtract(pivot), degrees));
    }
    private static Vec3 rotateXVector(Vec3 value, double degrees) {
        double angle = Math.toRadians(degrees), c = Math.cos(angle), s = Math.sin(angle);
        return new Vec3(value.x, value.y * c - value.z * s,
            value.y * s + value.z * c);
    }
    private static Vec3 world(BlockPos controller, Direction facing, Vec3 raw) {
        return rotateFacing(raw.scale(1.0D / 16.0D), facing)
            .add(Vec3.atLowerCornerOf(controller));
    }
    private static Vec3 vector(Direction facing, Vec3 value) {
        return rotateFacingVector(value, facing);
    }
    private static Vec3 rotateFacing(Vec3 point, Direction facing) {
        Vec3 pivot = new Vec3(0.5D, 0.0D, 0.5D);
        return pivot.add(rotateFacingVector(point.subtract(pivot), facing));
    }
    private static Vec3 rotateFacingVector(Vec3 value, Direction facing) {
        double angle = Math.toRadians(switch (facing) {
            case EAST -> 270.0D; case SOUTH -> 180.0D; case WEST -> 90.0D; default -> 0.0D;
        });
        double c = Math.cos(angle), s = Math.sin(angle);
        return new Vec3(value.x * c + value.z * s, value.y,
            -value.x * s + value.z * c);
    }
    private LicenseRegistrationTerminalSurfaces() {}
}
