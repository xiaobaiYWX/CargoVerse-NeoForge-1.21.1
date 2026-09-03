package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Maps the V2 authored instrument bases and control guides to runtime anchors. */
public final class ItemVendingMachineSurfaces {
    private static final double MODEL_Y_OFFSET = 16.0D;
    private static final double SLOPE_ANGLE = -22.5D;
    private static final Vec3 SLOPE_PIVOT = new Vec3(11.0D, -6.5D, 18.7D);

    public static List<SurfaceAnchor> create(BlockPos controller,
                                             Direction facing,
                                             double quantity) {
        List<SurfaceAnchor> out = new ArrayList<>();
        double[] minimumY = {26, 21, 16, 11, 6};
        for (int index = 0; index < 5; index++) {
            double y = minimumY[index];
            out.add(vertical(controller, facing,
                ItemVendingMachineWorldUi.ITEM_ICONS.get(index),
                10, 14, y, y + 4));
            out.add(vertical(controller, facing,
                ItemVendingMachineWorldUi.ITEM_NAMES.get(index),
                -4, 9, y, y + 3));
            out.add(vertical(controller, facing,
                ItemVendingMachineWorldUi.STOCK_REMAINING.get(index),
                -12, -5, y, y + 3));
            out.add(vertical(controller, facing,
                ItemVendingMachineWorldUi.SELECTED_LIGHTS.get(index),
                -14, -13, y + 2, y + 3));
        }
        out.add(vertical(controller, facing, ItemVendingMachineWorldUi.PRICE,
            -3, 14, 2, 5));
        out.add(vertical(controller, facing, ItemVendingMachineWorldUi.PAGE,
            -14, -4, 2, 5));

        out.add(slopedNormalButton(controller, facing,
            ItemVendingMachineWorldUi.PREVIOUS, 11.5D, 17.0D));
        out.add(slopedNormalButton(controller, facing,
            ItemVendingMachineWorldUi.NEXT, 8.5D, 17.0D));
        out.add(slopedLargeButton(controller, facing, 3.0D, 17.0D));

        Vec3 sliderOrigin = slopeTop(12.5D, 14.0D);
       out.add(ItemVendingMachineWorldUi.QUANTITY.place(controller,
           world(controller, facing, sliderOrigin),
           vector(facing, new Vec3(-1, 0, 0)),
            vector(facing, rotateX(new Vec3(0, 0, -1), SLOPE_ANGLE)),
            vector(facing, rotateX(new Vec3(0, 1, 0), SLOPE_ANGLE)),
            facing, quantity));
        return List.copyOf(out);
    }

    private static SurfaceAnchor vertical(BlockPos controller, Direction facing,
                                          String id, double minX, double maxX,
                                          double minY, double maxY) {
        return anchor(controller, facing, id,
            new Vec3(maxX, maxY + MODEL_Y_OFFSET, 17.49D),
            new Vec3(-1, 0, 0), new Vec3(0, -1, 0),
            new Vec3(0, 0, -1), maxX - minX, maxY - minY);
    }

    private static SurfaceAnchor slopedNormalButton(BlockPos controller,
                                                     Direction facing,
                                                     WorldUiButtonInstance button,
                                                     double x, double z) {
        Vec3 center = slopeTop(x, z);
        return button.place(controller, world(controller, facing, center),
            vector(facing, rotateX(new Vec3(0, 0, -1), SLOPE_ANGLE)),
            vector(facing, new Vec3(1, 0, 0)),
            vector(facing, rotateX(new Vec3(0, 1, 0), SLOPE_ANGLE)), facing);
    }

    private static SurfaceAnchor slopedLargeButton(BlockPos controller,
                                                    Direction facing,
                                                    double x, double z) {
        Vec3 center = slopeTop(x, z);
        return ItemVendingMachineWorldUi.BUY.place(controller,
            world(controller, facing, center),
            vector(facing, new Vec3(-1, 0, 0)),
            vector(facing, rotateX(new Vec3(0, 0, -1), SLOPE_ANGLE)),
            vector(facing, rotateX(new Vec3(0, 1, 0), SLOPE_ANGLE)), facing);
    }

    private static Vec3 slopeTop(double x, double z) {
        return SLOPE_PIVOT.add(rotateX(
            new Vec3(x, 0.0D, z).subtract(SLOPE_PIVOT), SLOPE_ANGLE))
            .add(0, MODEL_Y_OFFSET, 0);
    }

    private static SurfaceAnchor anchor(BlockPos controller, Direction facing,
                                        String id, Vec3 rawOrigin,
                                        Vec3 rawRight, Vec3 rawDown,
                                        Vec3 rawNormal, double widthMcpx,
                                        double heightMcpx) {
        return new SurfaceAnchor(controller, id,
            world(controller, facing, rawOrigin), vector(facing, rawRight),
            vector(facing, rawDown), vector(facing, rawNormal),
            widthMcpx / 16.0D, heightMcpx / 16.0D,
            Math.max(1, (int)Math.round(widthMcpx * 8)),
            Math.max(1, (int)Math.round(heightMcpx * 8)), facing);
    }

    private static Vec3 world(BlockPos controller, Direction facing, Vec3 raw) {
        return rotateFacing(raw.scale(1.0D / 16.0D), facing)
            .add(Vec3.atLowerCornerOf(controller));
    }

    private static Vec3 vector(Direction facing, Vec3 raw) {
        return rotateFacingVector(raw, facing);
    }

    private static Vec3 rotateX(Vec3 vector, double degrees) {
        double angle = Math.toRadians(degrees);
        double cosine = Math.cos(angle), sine = Math.sin(angle);
        return new Vec3(vector.x,
            vector.y * cosine - vector.z * sine,
            vector.y * sine + vector.z * cosine);
    }

    private static Vec3 rotateFacing(Vec3 point, Direction facing) {
        Vec3 pivot = new Vec3(0.5D, 0, 0.5D);
        return pivot.add(rotateFacingVector(point.subtract(pivot), facing));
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

    private ItemVendingMachineSurfaces() {
    }
}
