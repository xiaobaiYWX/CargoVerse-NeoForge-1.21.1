package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;
import cn.or15.cargoverse.playertrade.PlayerWarehousePaging;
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

/** Maps the authored placeholder planes in the warehouse model to live UI. */
public final class PlayerWarehouseTerminalSurfaces {
    private static final Vec3 MAIN_PIVOT = new Vec3(24.1D, 16.0D, -1.0D);
    private static final double MAIN_ANGLE = 22.5D;
    private static final double CONSOLE_ANGLE = -22.5D;

    public static List<SurfaceAnchor> create(BlockPos controller,
                                             Direction facing) {
        List<SurfaceAnchor> result = new ArrayList<>();
        result.add(main(controller, facing,
            PlayerWarehouseTerminalWorldUi.HEADER, 15, 29, 26, 31, 176, 32));
        result.add(main(controller, facing,
            PlayerWarehouseTerminalWorldUi.PAGE, -3, 29, 4, 31, 112, 32));
        result.add(vertical(controller, facing,
            PlayerWarehouseTerminalWorldUi.ACQUISITION_STATUS,
            -15, 28, -7, 30, 128, 32));
        result.add(vertical(controller, facing,
            PlayerWarehouseTerminalWorldUi.SALE_STATUS,
            -15, 25, -7, 27, 128, 32));
        for (int row = 0;
             row < PlayerWarehousePaging.ROWS_PER_PAGE; row++) {
            double top = 28 - row * 4;
            result.add(main(controller, facing,
                PlayerWarehouseTerminalWorldUi.icon(row), 23, top - 3,
                26, top, 48, 48));
            result.add(main(controller, facing,
                PlayerWarehouseTerminalWorldUi.name(row), 8, top - 3,
                22, top - 1, 224, 32));
            result.add(main(controller, facing,
                PlayerWarehouseTerminalWorldUi.inventory(row), -3, top - 3,
                7, top - 1, 160, 32));
        }

        result.add(mainButton(controller, facing,
            PlayerWarehouseTerminalWorldUi.PAGE_UP,
            new Vec3(29.5D, 16.76537D, -2.84776D)));
        result.add(mainButton(controller, facing,
            PlayerWarehouseTerminalWorldUi.PAGE_DOWN,
            new Vec3(29.5D, 20.46088D, -1.31703D)));
        result.add(consoleButton(controller, facing,
            PlayerWarehouseTerminalWorldUi.SHOW_BUY,
            new Vec3(-8.5D, 15.60685D, 0.0782D)));
        result.add(consoleButton(controller, facing,
            PlayerWarehouseTerminalWorldUi.SHOW_SALE,
            new Vec3(-8.5D, 14.4588D, -2.69344D)));
        result.add(consoleButton(controller, facing,
            PlayerWarehouseTerminalWorldUi.SETTINGS,
            new Vec3(-12.75D, 14.80866D, -1.46194D)));
        return List.copyOf(result);
    }

    private static SurfaceAnchor main(BlockPos controller, Direction facing,
        String id, double minX, double minY, double maxX, double maxY,
        int canvasWidth, int canvasHeight) {
        // Keep the live surface slightly in front of the physical instrument base.
        // The base itself ends at z = -2.5 before the panel rotation.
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
            // Status-light bases start at z = 1.5; pull the live face outward so
            // the restored base cannot occlude or z-fight with the UI.
            new Vec3(maxX, maxY, 1.44D), new Vec3(-1, 0, 0),
            new Vec3(0, -1, 0), new Vec3(0, 0, -1), maxX - minX,
            maxY - minY, canvasWidth, canvasHeight);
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

    private static SurfaceAnchor consoleButton(BlockPos controller,
        Direction facing, WorldUiButtonInstance button, Vec3 center) {
        Vec3 down = rotateVectorAroundX(new Vec3(0, 0, -1), CONSOLE_ANGLE);
        Vec3 normal = rotateVectorAroundX(new Vec3(0, 1, 0), CONSOLE_ANGLE);
        Vec3 baseCenter = placeholderBaseCenter(center, normal, 1.0D);
        return button.place(controller, modelPointToWorld(controller, facing,
                baseCenter), rotateVectorForFacing(new Vec3(-1, 0, 0), facing),
            rotateVectorForFacing(down, facing),
            rotateVectorForFacing(normal, facing), facing);
    }

    private static SurfaceAnchor consoleButton(BlockPos controller,
        Direction facing, WorldUiLargeButtonInstance button, Vec3 center) {
        Vec3 down = rotateVectorAroundX(new Vec3(0, 0, -1), CONSOLE_ANGLE);
        Vec3 normal = rotateVectorAroundX(new Vec3(0, 1, 0), CONSOLE_ANGLE);
        Vec3 baseCenter = placeholderBaseCenter(center, normal, 1.0D);
        return button.place(controller, modelPointToWorld(controller, facing,
                baseCenter), rotateVectorForFacing(new Vec3(-1, 0, 0), facing),
            rotateVectorForFacing(down, facing),
            rotateVectorForFacing(normal, facing), facing);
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
