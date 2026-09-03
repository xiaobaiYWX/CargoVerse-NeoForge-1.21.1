package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Converts the named Blockbench placeholders into display and control anchors. */
public final class CargoManufacturingPlatformSurfaces {
    private static final double MODEL_Y_OFFSET = 16.0D;
    /** Authored button coordinates are model-reference bases, never visual top centers. */
    static final double STOCK_BUTTON_BASE_Y = -4.0D;
    static final double RECIPE_BUTTON_BASE_Y = 0.0D;
    private static final Vec3 SLOPE_PIVOT = new Vec3(17.5D, 16.5D, -0.75D);
    private static final double SLOPE_ANGLE = -22.5D;

    public static List<SurfaceAnchor> create(BlockPos controller, Direction facing) {
        List<SurfaceAnchor> out = new ArrayList<>();
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.PAGE, -14, -4, 27, 30));
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.NAME, -3, 30, 27, 30));
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.CLASS, 14, 30, 14, 26));
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.DESCRIPTION, -14, 13, 14, 26));
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.CAPACITY, 6, 19, 4, 7));
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.DURABILITY, -14, -1, 6, 9));
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.MASS, -14, -1, 10, 13));
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.DISPATCH, 23, 30, 4, 7));
        double[][] special = {{26,30},{21,25},{16,20},{11,15},{6,10}};
        for (int i = 0; i < special.length; i++) {
            out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.SPECIAL_DESIGNS.get(i), special[i][0], special[i][1], 8, 12));
        }
        out.add(horizontal(controller, facing, CargoManufacturingPlatformWorldUi.STOCK_PAGE, 2, 11, -4, -3.5, -3, 0));
        out.add(horizontal(controller, facing, CargoManufacturingPlatformWorldUi.CURRENCY, 12, 30, -4, -3.5, -3, 0));
        double[] z = {-6, -1, 4};
        for (int i = 0; i < 3; i++) {
            out.add(sloped(controller, facing, CargoManufacturingPlatformWorldUi.STOCK_NAMES.get(i), 8, 25, z[i], z[i] + 3));
            out.add(sloped(controller, facing, CargoManufacturingPlatformWorldUi.STOCK_ICONS.get(i), 26, 30, z[i], z[i] + 4));
            out.add(sloped(controller, facing, CargoManufacturingPlatformWorldUi.STOCK_LIGHTS.get(i), 3, 7, z[i], z[i] + 1));
        }
        out.add(button(controller, facing, CargoManufacturingPlatformWorldUi.PREVIOUS_STOCK,
            new Vec3(9, STOCK_BUTTON_BASE_Y, -5.5), true));
        out.add(button(controller, facing, CargoManufacturingPlatformWorldUi.NEXT_STOCK,
            new Vec3(4, STOCK_BUTTON_BASE_Y, -5.5), true));
        out.add(button(controller, facing, CargoManufacturingPlatformWorldUi.PREVIOUS_RECIPE,
            new Vec3(-3.5, RECIPE_BUTTON_BASE_Y, -5), false));
        out.add(button(controller, facing, CargoManufacturingPlatformWorldUi.NEXT_RECIPE,
            new Vec3(-3.5, RECIPE_BUTTON_BASE_Y, -1), false));
        out.add(largeButton(controller, facing,
            new Vec3(-11.5, RECIPE_BUTTON_BASE_Y, -4)));
        return List.copyOf(out);
    }

    private static SurfaceAnchor vertical(BlockPos controller, Direction facing, String id,
                                          double minX, double maxX, double minY, double maxY) {
        return anchor(controller, facing, id, new Vec3(maxX, maxY + MODEL_Y_OFFSET, 15.49D),
            new Vec3(-1,0,0), new Vec3(0,-1,0), new Vec3(0,0,-1),
            maxX-minX, maxY-minY);
    }

    private static SurfaceAnchor horizontal(BlockPos controller, Direction facing, String id,
                                            double minX, double maxX, double minY, double maxY,
                                            double minZ, double maxZ) {
        return anchor(controller, facing, id, new Vec3(maxX, maxY + MODEL_Y_OFFSET + 0.01D, maxZ),
            new Vec3(-1,0,0), new Vec3(0,0,-1), new Vec3(0,1,0),
            maxX-minX, maxZ-minZ);
    }

    private static SurfaceAnchor sloped(BlockPos controller, Direction facing, String id,
                                        double minX, double maxX, double minZ, double maxZ) {
        Vec3 origin = rotateX(new Vec3(maxX, -2.24D + MODEL_Y_OFFSET, maxZ),
            SLOPE_PIVOT.add(0, MODEL_Y_OFFSET, 0), SLOPE_ANGLE);
        return anchor(controller, facing, id, origin,
            new Vec3(-1,0,0), rotateXVector(new Vec3(0,0,-1), SLOPE_ANGLE),
            rotateXVector(new Vec3(0,1,0), SLOPE_ANGLE), maxX-minX, maxZ-minZ);
    }

    private static SurfaceAnchor button(BlockPos controller, Direction facing,
                                        WorldUiButtonInstance button,
                                        Vec3 rawBaseCenterMcpx,
                                        boolean widthAlongZ) {
        Vec3 center = world(controller, facing,
            rawBaseCenterMcpx.add(0, MODEL_Y_OFFSET, 0));
        Vec3 right = rotateFacingVector(widthAlongZ ? new Vec3(0,0,-1) : new Vec3(-1,0,0), facing);
        Vec3 down = rotateFacingVector(widthAlongZ ? new Vec3(1,0,0) : new Vec3(0,0,-1), facing);
        return button.place(controller, center, right, down, new Vec3(0,1,0), facing);
    }

    private static SurfaceAnchor largeButton(BlockPos controller, Direction facing,
                                             Vec3 rawBaseCenterMcpx) {
        return CargoManufacturingPlatformWorldUi.MAKE.place(controller,
            world(controller, facing,
                rawBaseCenterMcpx.add(0, MODEL_Y_OFFSET, 0)),
            rotateFacingVector(new Vec3(-1,0,0), facing),
            rotateFacingVector(new Vec3(0,0,-1), facing), new Vec3(0,1,0), facing);
    }

    private static SurfaceAnchor anchor(BlockPos controller, Direction facing, String id,
                                        Vec3 rawOrigin, Vec3 rawRight, Vec3 rawDown,
                                        Vec3 rawNormal, double widthMcpx, double heightMcpx) {
        return new SurfaceAnchor(controller, id, world(controller, facing, rawOrigin),
            rotateFacingVector(rawRight, facing), rotateFacingVector(rawDown, facing),
            rotateFacingVector(rawNormal, facing), widthMcpx/16.0D, heightMcpx/16.0D,
            Math.max(1, (int)Math.round(widthMcpx*8)),
            Math.max(1, (int)Math.round(heightMcpx*8)), facing);
    }

    private static Vec3 world(BlockPos controller, Direction facing, Vec3 raw) {
        return rotateFacing(raw.scale(1.0D/16.0D), facing).add(Vec3.atLowerCornerOf(controller));
    }

    private static Vec3 rotateX(Vec3 point, Vec3 pivot, double degrees) {
        return pivot.add(rotateXVector(point.subtract(pivot), degrees));
    }
    private static Vec3 rotateXVector(Vec3 v, double degrees) {
        double a=Math.toRadians(degrees), c=Math.cos(a), s=Math.sin(a);
        return new Vec3(v.x, v.y*c-v.z*s, v.y*s+v.z*c);
    }
    private static Vec3 rotateFacing(Vec3 point, Direction facing) {
        Vec3 pivot=new Vec3(0.5D,0,0.5D);
        return pivot.add(rotateFacingVector(point.subtract(pivot), facing));
    }
    private static Vec3 rotateFacingVector(Vec3 v, Direction facing) {
        double a=Math.toRadians(switch(facing){case EAST->270D;case SOUTH->180D;case WEST->90D;default->0D;});
        double c=Math.cos(a),s=Math.sin(a);
        return new Vec3(v.x*c+v.z*s,v.y,-v.x*s+v.z*c);
    }
    private CargoManufacturingPlatformSurfaces() {}
}
