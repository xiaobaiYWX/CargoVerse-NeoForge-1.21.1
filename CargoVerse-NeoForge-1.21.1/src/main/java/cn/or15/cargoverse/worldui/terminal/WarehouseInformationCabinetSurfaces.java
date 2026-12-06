package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Maps every authored instrument recess and paging button to its own surface. */
public final class WarehouseInformationCabinetSurfaces {
    private static final double[] ROW_TOP = {28.5D, 22.0D, 15.5D, 9.0D};
    private static final double[] ROW_DETAIL_TOP = {25.0D, 18.5D, 12.0D, 5.5D};

    public static List<SurfaceAnchor> create(BlockPos controller,
                                             Direction facing) {
        List<SurfaceAnchor> surfaces = new ArrayList<>();
        surfaces.add(surface(controller, facing, "mode",
            -3.0D, 28.5D, 5.49D, 10.0D, 3.0D));
        surfaces.add(surface(controller, facing, "page",
            -3.0D, 24.5D, 5.49D, 10.0D, 3.0D));
        for (int row = 0; row < ROW_TOP.length; row++) {
            String prefix = "entry_" + row + "_";
            surfaces.add(surface(controller, facing, prefix + "name",
                11.0D, ROW_TOP[row], 7.49D, 10.0D, 3.0D));
            surfaces.add(surface(controller, facing, prefix + "capacity",
                26.0D, ROW_TOP[row], 7.49D, 14.0D, 3.0D));
            surfaces.add(surface(controller, facing, prefix + "icon",
                31.0D, ROW_TOP[row], 7.49D, 4.0D, 4.0D));
            surfaces.add(surface(controller, facing, prefix + "price",
                11.0D, ROW_DETAIL_TOP[row], 7.49D, 10.0D, 2.0D));
            surfaces.add(surface(controller, facing, prefix + "trend",
                20.0D, ROW_DETAIL_TOP[row], 7.49D, 8.0D, 2.0D));
        }
        surfaces.add(button(controller, facing,
            WarehouseInformationCabinetWorldUi.PAGE_PREVIOUS_BUTTON,
            new Vec3(-12.0D, 19.0D, 5.4D)));
        surfaces.add(button(controller, facing,
            WarehouseInformationCabinetWorldUi.PAGE_NEXT_BUTTON,
            new Vec3(-9.0D, 19.0D, 5.4D)));
        return List.copyOf(surfaces);
    }

    private static SurfaceAnchor button(BlockPos controller, Direction facing,
                                        WorldUiButtonInstance button,
                                        Vec3 modelCenter) {
        Vec3 center = rotateFacing(modelCenter.scale(1.0D / 16.0D), facing)
            .add(Vec3.atLowerCornerOf(controller));
        return button.place(controller, center,
            rotateFacingVector(new Vec3(-1.0D, 0.0D, 0.0D), facing),
            rotateFacingVector(new Vec3(0.0D, -1.0D, 0.0D), facing),
            rotateFacingVector(new Vec3(0.0D, 0.0D, -1.0D), facing),
            facing);
    }

    private static SurfaceAnchor surface(BlockPos controller, Direction facing,
                                         String id, double originX,
                                         double originY, double originZ,
                                         double widthMcpx,
                                         double heightMcpx) {
        Vec3 rawOrigin = new Vec3(originX, originY, originZ).scale(1.0D / 16.0D);
        Vec3 origin = rotateFacing(rawOrigin, facing)
            .add(Vec3.atLowerCornerOf(controller));
        return new SurfaceAnchor(controller, id, origin,
            rotateFacingVector(new Vec3(-1.0D, 0.0D, 0.0D), facing),
            rotateFacingVector(new Vec3(0.0D, -1.0D, 0.0D), facing),
            rotateFacingVector(new Vec3(0.0D, 0.0D, -1.0D), facing),
            widthMcpx / 16.0D, heightMcpx / 16.0D,
            canvas(widthMcpx), canvas(heightMcpx), facing);
    }

    private static int canvas(double mcpx) {
        return (int) Math.round(mcpx * 16.0D);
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

    private WarehouseInformationCabinetSurfaces() {
    }
}
