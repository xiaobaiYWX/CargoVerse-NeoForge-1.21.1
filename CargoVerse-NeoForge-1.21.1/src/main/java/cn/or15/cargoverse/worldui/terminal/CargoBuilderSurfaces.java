package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Geometry of elements 1..6 in cargo_builder.json; model pixels are never rounded to blocks. */
public final class CargoBuilderSurfaces {
    private static final double ANGLE = -22.5;
    private static final Vec3 PANEL_PIVOT = new Vec3(0, 16, 0);
    private static final Vec3 RIGHT = new Vec3(-1, 0, 0);
    private static final Vec3 DOWN = tilt(new Vec3(0, 0, -1));
    private static final Vec3 NORMAL = tilt(new Vec3(0, 1, 0));

    public static List<SurfaceAnchor> create(BlockPos controller, Direction facing) {
        return List.of(
                panel(controller, facing, CargoBuilderWorldUi.NAME, 1, 15, 10, 12, 112, 16),
                panel(controller, facing, CargoBuilderWorldUi.PRINTING, 10, 15, 7, 8, 40, 8),
                panel(controller, facing, CargoBuilderWorldUi.MATERIALS, 10, 15, 5, 6, 40, 8),
                panel(controller, facing, CargoBuilderWorldUi.OBSTRUCTION, 10, 15, 3, 4, 40, 8),
                button(
                        controller,
                        facing,
                        CargoBuilderWorldUi.START,
                        new Vec3(3.5, 18.90975, 6.37149),
                        new Vec3(4.5, 18.90975, 6.37149)),
                button(
                        controller,
                        facing,
                        CargoBuilderWorldUi.OPEN,
                        new Vec3(3.5, 17.37902, 3.67597),
                        new Vec3(4.5, 17.37902, 2.67597)));
    }

    private static SurfaceAnchor panel(
            BlockPos controller,
            Direction facing,
            String id,
            double minX,
            double maxX,
            double minZ,
            double maxZ,
            int width,
            int height) {
        // Draw immediately above the retained 0.5px-thick instrument base.
        Vec3 origin =
                WorldUiSurfaceTransforms.rotateAroundX(
                        new Vec3(maxX, 16.51, maxZ), PANEL_PIVOT, ANGLE);
        return new SurfaceAnchor(
                controller,
                id,
                point(controller, facing, origin),
                vector(facing, RIGHT),
                vector(facing, DOWN),
                vector(facing, NORMAL),
                (maxX - minX) / 16,
                (maxZ - minZ) / 16,
                width,
                height,
                facing);
    }

    private static SurfaceAnchor button(
            BlockPos controller,
            Direction facing,
            WorldUiLargeButtonInstance button,
            Vec3 center,
            Vec3 pivot) {
        Vec3 rotated = WorldUiSurfaceTransforms.rotateAroundX(center, pivot, ANGLE);
        Vec3 base = WorldUiSurfaceTransforms.placeholderBaseCenter(rotated, NORMAL, 0.5);
        return button.place(
                controller,
                point(controller, facing, base),
                vector(facing, RIGHT),
                vector(facing, DOWN),
                vector(facing, NORMAL),
                facing);
    }

    private static Vec3 tilt(Vec3 vector) {
        return WorldUiSurfaceTransforms.rotateVectorAroundX(vector, ANGLE);
    }

    private static Vec3 point(BlockPos controller, Direction facing, Vec3 point) {
        return WorldUiSurfaceTransforms.modelPointToWorld(controller, facing, point);
    }

    private static Vec3 vector(Direction facing, Vec3 vector) {
        return WorldUiSurfaceTransforms.rotateVectorForFacing(vector, facing);
    }

    private CargoBuilderSurfaces() {}
}
