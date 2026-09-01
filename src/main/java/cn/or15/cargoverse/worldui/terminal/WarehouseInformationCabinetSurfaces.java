package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Maps the authored inventory screen, page labels and four physical buttons. */
public final class WarehouseInformationCabinetSurfaces {
    public static List<SurfaceAnchor> create(BlockPos controller,
                                             Direction facing) {
        Vec3 rawOrigin = new Vec3(32.0D / 16.0D, 32.0D / 16.0D, 7.99D / 16.0D);
        Vec3 origin = rotateFacing(rawOrigin, facing)
            .add(Vec3.atLowerCornerOf(controller));
        Vec3 right = rotateFacingVector(new Vec3(-1.0D, 0.0D, 0.0D), facing);
        Vec3 down = rotateFacingVector(new Vec3(0.0D, -1.0D, 0.0D), facing);
        Vec3 normal = rotateFacingVector(new Vec3(0.0D, 0.0D, -1.0D), facing);
        SurfaceAnchor inventory = new SurfaceAnchor(controller, "inventory", origin,
            right, down, normal, 2.0D, 2.0D,
            WarehouseInformationCabinetWorldUi.INVENTORY_WIDTH,
            WarehouseInformationCabinetWorldUi.INVENTORY_HEIGHT, facing);

        SurfaceAnchor pageStatus = surface(controller, facing, "page_status",
            new Vec3(0.0D, 32.0D, 5.99D), 16.0D, 32.0D,
            WarehouseInformationCabinetWorldUi.STATUS_WIDTH,
            WarehouseInformationCabinetWorldUi.STATUS_HEIGHT);
        SurfaceAnchor selectInput = button(controller, facing,
            WarehouseInformationCabinetWorldUi.SELECT_INPUT_BUTTON,
            new Vec3(-9.0D, 27.5D, 4.99D));
        SurfaceAnchor selectOutput = button(controller, facing,
            WarehouseInformationCabinetWorldUi.SELECT_OUTPUT_BUTTON,
            new Vec3(-4.0D, 27.5D, 4.99D));
        SurfaceAnchor pagePrevious = button(controller, facing,
            WarehouseInformationCabinetWorldUi.PAGE_PREVIOUS_BUTTON,
            new Vec3(-9.0D, 23.5D, 4.99D));
        SurfaceAnchor pageNext = button(controller, facing,
            WarehouseInformationCabinetWorldUi.PAGE_NEXT_BUTTON,
            new Vec3(-4.0D, 23.5D, 4.99D));
        return List.of(inventory, pageStatus, selectInput, selectOutput,
            pagePrevious, pageNext);
    }

    private static SurfaceAnchor button(BlockPos controller, Direction facing,
                                        WorldUiButtonInstance button,
                                        Vec3 modelOrigin) {
        Vec3 origin = rotateFacing(modelOrigin.scale(1.0D / 16.0D), facing)
            .add(Vec3.atLowerCornerOf(controller));
        Vec3 right = rotateFacingVector(new Vec3(-1.0D, 0.0D, 0.0D), facing);
        Vec3 down = rotateFacingVector(new Vec3(0.0D, -1.0D, 0.0D), facing);
        Vec3 normal = rotateFacingVector(new Vec3(0.0D, 0.0D, -1.0D), facing);
        return button.anchor(controller, origin, right, down, normal, facing);
    }

    private static SurfaceAnchor surface(BlockPos controller, Direction facing,
                                         String id, Vec3 modelOrigin,
                                         double widthMcpx, double heightMcpx,
                                         int canvasWidth, int canvasHeight) {
        Vec3 rawOrigin = modelOrigin.scale(1.0D / 16.0D);
        Vec3 origin = rotateFacing(rawOrigin, facing)
            .add(Vec3.atLowerCornerOf(controller));
        Vec3 right = rotateFacingVector(new Vec3(-1.0D, 0.0D, 0.0D), facing);
        Vec3 down = rotateFacingVector(new Vec3(0.0D, -1.0D, 0.0D), facing);
        Vec3 normal = rotateFacingVector(new Vec3(0.0D, 0.0D, -1.0D), facing);
        return new SurfaceAnchor(controller, id, origin, right, down, normal,
            widthMcpx / 16.0D, heightMcpx / 16.0D,
            canvasWidth, canvasHeight, facing);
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
