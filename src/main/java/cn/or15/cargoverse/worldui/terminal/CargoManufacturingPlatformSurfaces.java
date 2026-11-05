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
    private static final Vec3 PANEL_PIVOT = new Vec3(-3.5, 0.5, 11);
    private static final double SLOPE_ANGLE = -22.5D;

    public static List<SurfaceAnchor> create(BlockPos controller, Direction facing) {
        List<SurfaceAnchor> out = new ArrayList<>();
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.PAGE, 1, 9, 27, 30));
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.NAME, 10, 31, 27, 30));
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.DESCRIPTION, 3, 29, 16, 26));
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.CAPACITY, 12, 29, 12, 15));
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.MASS, 12, 29, 8, 11));
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.DISPATCH, 3, 11, 8, 11));
        out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.CLASS, 3, 11, 12, 15));
        for (int i=0; i<5; i++) {
            double x=24-i*5;
            out.add(vertical(controller, facing, CargoManufacturingPlatformWorldUi.SPECIAL_DESIGNS.get(i), x, x+4, 3, 7));
        }
        out.add(panel(controller, facing, CargoManufacturingPlatformWorldUi.CURRENCY, new Vec3(-2,0.51,2), PANEL_PIVOT, 12,2));
        out.add(panel(controller, facing, CargoManufacturingPlatformWorldUi.FUSER, new Vec3(28,-4.70,16), new Vec3(8,-4,0), 24,14));
        out.add(button(controller, facing, CargoManufacturingPlatformWorldUi.PREVIOUS_RECIPE, new Vec3(-3.5,0,4)));
        out.add(button(controller, facing, CargoManufacturingPlatformWorldUi.NEXT_RECIPE, new Vec3(-3.5,0,7)));
        out.add(CargoManufacturingPlatformWorldUi.MAKE.place(controller,
            world(controller, facing, panelPoint(new Vec3(-11,0,5.5),PANEL_PIVOT)),
            rotateFacingVector(new Vec3(-1,0,0),facing),
            rotateFacingVector(rotateXVector(new Vec3(0,0,-1),SLOPE_ANGLE),facing),
            rotateFacingVector(rotateXVector(new Vec3(0,1,0),SLOPE_ANGLE),facing), facing));
        return List.copyOf(out);
    }

    private static Vec3 panelPoint(Vec3 point, Vec3 pivot) {
        return rotateX(point,pivot,SLOPE_ANGLE).add(0,MODEL_Y_OFFSET,0);
    }

    private static SurfaceAnchor panel(BlockPos controller, Direction facing,String id,Vec3 origin,Vec3 pivot,double width,double height) {
        return anchor(controller,facing,id,panelPoint(origin,pivot),new Vec3(-1,0,0),
            rotateXVector(new Vec3(0,0,-1),SLOPE_ANGLE),rotateXVector(new Vec3(0,1,0),SLOPE_ANGLE),width,height);
    }

    private static SurfaceAnchor button(BlockPos controller,Direction facing,WorldUiButtonInstance button,Vec3 base) {
        return button.place(controller,world(controller,facing,panelPoint(base,PANEL_PIVOT)),
            rotateFacingVector(new Vec3(-1,0,0),facing),
            rotateFacingVector(rotateXVector(new Vec3(0,0,-1),SLOPE_ANGLE),facing),
            rotateFacingVector(rotateXVector(new Vec3(0,1,0),SLOPE_ANGLE),facing),facing);
    }

    private static SurfaceAnchor vertical(BlockPos controller, Direction facing, String id,
                                          double minX, double maxX, double minY, double maxY) {
        return anchor(controller, facing, id, new Vec3(maxX, maxY + MODEL_Y_OFFSET, 15.49D),
            new Vec3(-1,0,0), new Vec3(0,-1,0), new Vec3(0,0,-1),
            maxX-minX, maxY-minY);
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
