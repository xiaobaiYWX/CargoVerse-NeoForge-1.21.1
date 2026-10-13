package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Positions the player catalogue UI on its authored instrument bases. */
public final class PlayerWarehouseInformationCabinetSurfaces {
    private static final double[] ROW_TOP = {28.5D, 22.0D, 15.5D, 9.0D};
    private static final double[] DETAIL_TOP = {25.0D, 18.5D, 12.0D, 5.5D};

    public static List<SurfaceAnchor> create(BlockPos controller,
                                             Direction facing) {
        List<SurfaceAnchor> result = new ArrayList<>();
        result.add(surface(controller, facing, "mode", -3.0D, 28.5D,
            5.49D, 10.0D, 3.0D));
        result.add(surface(controller, facing, "page", -3.0D, 24.5D,
            5.49D, 10.0D, 3.0D));
        for (int row = 0; row < ROW_TOP.length; row++) {
            String prefix = "entry_" + row + "_";
            result.add(surface(controller, facing, prefix + "name", 11.0D,
                ROW_TOP[row], 7.49D, 10.0D, 3.0D));
            result.add(surface(controller, facing, prefix + "capacity", 26.0D,
                ROW_TOP[row], 7.49D, 14.0D, 3.0D));
            result.add(surface(controller, facing, prefix + "icon", 31.0D,
                ROW_TOP[row], 7.49D, 4.0D, 4.0D));
            result.add(surface(controller, facing, prefix + "price", 11.0D,
                DETAIL_TOP[row], 7.49D, 10.0D, 2.0D));
            result.add(surface(controller, facing, prefix + "trend", 20.0D,
                DETAIL_TOP[row], 7.49D, 8.0D, 2.0D));
        }
        result.add(button(controller, facing,
            PlayerWarehouseInformationCabinetWorldUi.PAGE_PREVIOUS,
            new Vec3(-12.0D, 19.0D, 5.4D)));
        result.add(button(controller, facing,
            PlayerWarehouseInformationCabinetWorldUi.PAGE_NEXT,
            new Vec3(-9.0D, 19.0D, 5.4D)));
        result.add(button(controller, facing,
            PlayerWarehouseInformationCabinetWorldUi.SHOW_BUY,
            new Vec3(-11.25D, 15.0D, 5.4D)));
        result.add(button(controller, facing,
            PlayerWarehouseInformationCabinetWorldUi.SHOW_SALE,
            new Vec3(-4.75D, 15.0D, 5.4D)));
        return List.copyOf(result);
    }

    private static SurfaceAnchor button(BlockPos controller, Direction facing,
        WorldUiButtonInstance button, Vec3 center) {
        return button.place(controller, world(controller, facing, center),
            vector(new Vec3(-1, 0, 0), facing),
            vector(new Vec3(0, -1, 0), facing),
            vector(new Vec3(0, 0, -1), facing), facing);
    }

    private static SurfaceAnchor button(BlockPos controller, Direction facing,
        WorldUiLargeButtonInstance button, Vec3 center) {
        return button.place(controller, world(controller, facing, center),
            vector(new Vec3(-1, 0, 0), facing),
            vector(new Vec3(0, -1, 0), facing),
            vector(new Vec3(0, 0, -1), facing), facing);
    }

    private static SurfaceAnchor surface(BlockPos controller, Direction facing,
        String id, double x, double y, double z, double width, double height) {
        return new SurfaceAnchor(controller, id,
            world(controller, facing, new Vec3(x, y, z)),
            vector(new Vec3(-1, 0, 0), facing),
            vector(new Vec3(0, -1, 0), facing),
            vector(new Vec3(0, 0, -1), facing), width / 16.0D,
            height / 16.0D, (int) Math.round(width * 16.0D),
            (int) Math.round(height * 16.0D), facing);
    }

    private static Vec3 world(BlockPos controller, Direction facing,
                              Vec3 modelPoint) {
        Vec3 point = modelPoint.scale(1.0D / 16.0D);
        Vec3 pivot = new Vec3(0.5D, 0.0D, 0.5D);
        return pivot.add(vector(point.subtract(pivot), facing))
            .add(Vec3.atLowerCornerOf(controller));
    }

    private static Vec3 vector(Vec3 value, Direction facing) {
        double angle = Math.toRadians(switch (facing) {
            case EAST -> 270.0D;
            case SOUTH -> 180.0D;
            case WEST -> 90.0D;
            default -> 0.0D;
        });
        double cosine = Math.cos(angle);
        double sine = Math.sin(angle);
        return new Vec3(value.x * cosine + value.z * sine, value.y,
            -value.x * sine + value.z * cosine);
    }

    private PlayerWarehouseInformationCabinetSurfaces() {}
}
