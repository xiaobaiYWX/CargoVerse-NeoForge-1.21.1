package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.modelPointToWorld;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.placeholderBaseCenter;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.rotateAroundX;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.rotateVectorAroundX;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.rotateVectorForFacing;

/** Maps the authored management-console bases and control placeholders. */
public final class PlayerWarehouseTerminalSurfaces {
    private static final Vec3 MAIN_PIVOT = new Vec3(24.1D, 16.0D, -1.0D);
    private static final double MAIN_ANGLE = 22.5D;
    private static final double CONSOLE_ANGLE = -22.5D;

    public static List<SurfaceAnchor> create(BlockPos controller,
        Direction facing) {
        return create(controller, facing, 1.0D);
    }

    public static List<SurfaceAnchor> create(BlockPos controller,
        Direction facing, double requestedUnits) {
        List<SurfaceAnchor> result = new ArrayList<>();
        result.add(main(controller, facing,
            PlayerWarehouseTerminalWorldUi.CONTAINER_NAME,
            -2, 28, 25, 30, 432, 32));
        result.add(main(controller, facing,
            PlayerWarehouseTerminalWorldUi.CARGO_INTEGRITY,
            -2, 20, 2, 27, 70, 123));
        result.add(main(controller, facing,
            PlayerWarehouseTerminalWorldUi.CARGO_ICON,
            22, 24, 25, 27, 48, 48));
        result.add(main(controller, facing,
            PlayerWarehouseTerminalWorldUi.CARGO_NAME,
            8, 25, 21, 27, 208, 32));
        result.add(main(controller, facing, PlayerWarehouseTerminalWorldUi.PAGE,
            3, 25, 8, 27, 80, 32));
        result.add(main(controller, facing,
            PlayerWarehouseTerminalWorldUi.CONTAINER_QUANTITY,
            3, 22, 13, 24, 160, 32));
        result.add(main(controller, facing,
            PlayerWarehouseTerminalWorldUi.CHANGE,
            14, 22, 21, 24, 112, 32));
        result.add(main(controller, facing,
            PlayerWarehouseTerminalWorldUi.INVENTORY,
            11, 17, 25, 19, 224, 32));
        result.add(main(controller, facing,
            PlayerWarehouseTerminalWorldUi.TRANSFER_STATUS,
            -2, 17, 6, 19, 128, 32));
        result.add(main(controller, facing,
            PlayerWarehouseTerminalWorldUi.TRANSFER_AMOUNT,
            -2, 14, 6, 16, 128, 32));
        result.add(vertical(controller, facing,
            PlayerWarehouseTerminalWorldUi.LOAD_STATUS,
            -15, 23, -7, 25, 128, 32));
        result.add(vertical(controller, facing,
            PlayerWarehouseTerminalWorldUi.UNLOAD_STATUS,
            -15, 29, -7, 31, 128, 32));

        result.add(mainButton(controller, facing,
            PlayerWarehouseTerminalWorldUi.NEXT_CARGO,
            new Vec3(29.5D, 16.76537D, -2.84776D)));
        result.add(mainButton(controller, facing,
            PlayerWarehouseTerminalWorldUi.PREVIOUS_CARGO,
            new Vec3(29.5D, 20.46088D, -1.31703D)));
        result.add(consoleToggle(controller, facing,
            new Vec3(-13.95D, 14.80866D, -1.46194D)));
        result.add(consoleSettings(controller, facing,
            new Vec3(-9.0D, 14.80866D, -1.46194D)));
        result.add(verticalButton(controller, facing,
            PlayerWarehouseTerminalWorldUi.LOAD,
            new Vec3(-13.25D, 21.25D, 1.75D)));
        result.add(verticalButton(controller, facing,
            PlayerWarehouseTerminalWorldUi.UNLOAD,
            new Vec3(-13.25D, 27.25D, 1.75D)));
        result.add(slider(controller, facing, requestedUnits));
        return List.copyOf(result);
    }

    private static SurfaceAnchor main(BlockPos controller, Direction facing,
        String id, double minX, double minY, double maxX, double maxY,
        int canvasWidth, int canvasHeight) {
        Vec3 origin = rotateAroundX(new Vec3(maxX, maxY, -2.56D), MAIN_PIVOT,
            MAIN_ANGLE);
        return anchor(controller, facing, id, origin,
            new Vec3(-1, 0, 0), rotateVectorAroundX(
                new Vec3(0, -1, 0), MAIN_ANGLE), rotateVectorAroundX(
                new Vec3(0, 0, -1), MAIN_ANGLE),
            maxX - minX, maxY - minY, canvasWidth, canvasHeight);
    }

    private static SurfaceAnchor vertical(BlockPos controller,
        Direction facing, String id, double minX, double minY, double maxX,
        double maxY, int canvasWidth, int canvasHeight) {
        return anchor(controller, facing, id,
            new Vec3(maxX, maxY, 1.44D), new Vec3(-1, 0, 0),
            new Vec3(0, -1, 0), new Vec3(0, 0, -1),
            maxX - minX, maxY - minY, canvasWidth, canvasHeight);
    }

    private static SurfaceAnchor mainButton(BlockPos controller,
        Direction facing, WorldUiButtonInstance button, Vec3 center) {
        Vec3 down = rotateVectorAroundX(new Vec3(0, -1, 0), MAIN_ANGLE);
        Vec3 normal = rotateVectorAroundX(new Vec3(0, 0, -1), MAIN_ANGLE);
        Vec3 baseCenter = placeholderBaseCenter(center, normal, 1.0D);
        return button.place(controller, modelPointToWorld(controller, facing,
                baseCenter), rotateVectorForFacing(new Vec3(-1, 0, 0), facing),
            rotateVectorForFacing(down, facing),
            rotateVectorForFacing(normal, facing), facing);
    }

    private static SurfaceAnchor consoleToggle(BlockPos controller,
        Direction facing, Vec3 center) {
        Vec3 down = rotateVectorAroundX(new Vec3(0, 0, -1), CONSOLE_ANGLE);
        Vec3 normal = rotateVectorAroundX(new Vec3(0, 1, 0), CONSOLE_ANGLE);
        Vec3 baseCenter = placeholderBaseCenter(center, normal, 1.0D);
        return PlayerWarehouseTerminalWorldUi.MODE_TOGGLE.place(controller,
            modelPointToWorld(controller, facing, baseCenter),
            rotateVectorForFacing(new Vec3(-1, 0, 0), facing),
            rotateVectorForFacing(down, facing),
            rotateVectorForFacing(normal, facing), facing);
    }

    private static SurfaceAnchor consoleSettings(BlockPos controller,
        Direction facing, Vec3 center) {
        Vec3 down = rotateVectorAroundX(new Vec3(0, 0, -1), CONSOLE_ANGLE);
        Vec3 normal = rotateVectorAroundX(new Vec3(0, 1, 0), CONSOLE_ANGLE);
        Vec3 baseCenter = placeholderBaseCenter(center, normal, 1.0D);
        return PlayerWarehouseTerminalWorldUi.SETTINGS.place(controller,
            modelPointToWorld(controller, facing, baseCenter),
            rotateVectorForFacing(new Vec3(-1, 0, 0), facing),
            rotateVectorForFacing(down, facing),
            rotateVectorForFacing(normal, facing), facing);
    }

    private static SurfaceAnchor verticalButton(BlockPos controller,
        Direction facing,
        cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance button,
        Vec3 center) {
        Vec3 normal = new Vec3(0, 0, -1);
        Vec3 baseCenter = placeholderBaseCenter(center, normal, 0.5D);
        return button.place(controller,
            modelPointToWorld(controller, facing, baseCenter),
            rotateVectorForFacing(new Vec3(-1, 0, 0), facing),
            rotateVectorForFacing(new Vec3(0, -1, 0), facing),
            rotateVectorForFacing(normal, facing), facing);
    }

    private static SurfaceAnchor slider(BlockPos controller, Direction facing,
        double value) {
        Vec3 down = rotateVectorAroundX(new Vec3(0, -1, 0), MAIN_ANGLE);
        Vec3 normal = rotateVectorAroundX(new Vec3(0, 0, -1), MAIN_ANGLE);
        Vec3 origin = rotateAroundX(new Vec3(25, 15, -2.56D), MAIN_PIVOT,
            MAIN_ANGLE);
        return PlayerWarehouseTerminalWorldUi.AMOUNT_SLIDER.place(controller,
            modelPointToWorld(controller, facing, origin),
            rotateVectorForFacing(new Vec3(-1, 0, 0), facing),
            rotateVectorForFacing(down, facing),
            rotateVectorForFacing(normal, facing), facing, value);
    }

    private static SurfaceAnchor anchor(BlockPos controller, Direction facing,
        String id, Vec3 origin, Vec3 right, Vec3 down, Vec3 normal,
        double width, double height, int canvasWidth, int canvasHeight) {
        return new SurfaceAnchor(controller, id, modelPointToWorld(controller,
            facing, origin), rotateVectorForFacing(right, facing),
            rotateVectorForFacing(down, facing), rotateVectorForFacing(normal,
                facing), width / 16.0D, height / 16.0D, canvasWidth,
            canvasHeight, facing);
    }

    private PlayerWarehouseTerminalSurfaces() {}
}
