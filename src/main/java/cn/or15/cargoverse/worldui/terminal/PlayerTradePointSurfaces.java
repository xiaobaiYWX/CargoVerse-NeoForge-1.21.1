package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.worldui.SurfaceAnchor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.modelPointToWorld;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.rotateAroundX;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.rotateVectorAroundX;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.rotateVectorForFacing;

/** Exact display and control planes authored into the player trade-point core model. */
public final class PlayerTradePointSurfaces {
    private static final Vec3 MAIN_PIVOT = new Vec3(0.0D, 24.0D, 5.5D);
    private static final double MAIN_ANGLE = 22.5D;
    private static final Vec3 FINANCE_PIVOT = new Vec3(24.0D, 13.0D, -8.0D);
    private static final double FINANCE_ANGLE = -22.5D;
    private static final Vec3 BUTTON_PIVOT = new Vec3(0.0D, 16.0D, 0.0D);
    private static final double BUTTON_ANGLE = -22.5D;
    private static final Vec3 SETTLEMENT_ITEM_CENTER = new Vec3(24, 23, 12);

    /** ItemRenderer.NONE centers the item's native model around this socket anchor. */
    public static Vec3 settlementItemCenter() {
        return SETTLEMENT_ITEM_CENTER;
    }

    public static Vec3 settlementEjectionPosition(BlockPos controller, Direction facing) {
        return modelPointToWorld(controller, facing, SETTLEMENT_ITEM_CENTER.add(0, 1, 0));
    }

    public static List<SurfaceAnchor> create(BlockPos controller,
                                             Direction facing) {
        List<SurfaceAnchor> out = new ArrayList<>();
        out.add(main(controller, facing, PlayerTradePointWorldUi.STATUS,
            14.1D, 30.0D, 12.0D, 2.0D, 96, 16));
        for (int index = 0; index < PlayerTradePointWorldUi.READINESS.size(); index++) {
            out.add(main(controller, facing,
                PlayerTradePointWorldUi.READINESS.get(index).surfaceId(),
                -3.9D, 22.5D - index * 2.0D, 10.0D, 1.5D, 80, 12));
        }
        out.add(main(controller, facing, PlayerTradePointWorldUi.THROUGHPUT,
            14.1D, 25.0D, 14.0D, 2.0D, 112, 16));
        out.add(main(controller, facing, PlayerTradePointWorldUi.TOTAL_TRADE,
            14.1D, 22.0D, 14.0D, 2.0D, 112, 16));
        out.add(main(controller, facing, PlayerTradePointWorldUi.OWNER,
            14.1D, 19.0D, 14.0D, 2.0D, 112, 16));

        out.add(finance(controller, facing, PlayerTradePointWorldUi.BALANCE,
            30.9D, -4.5D, 13.9D, 2.0D, 112, 16));
        out.add(button(controller, facing, PlayerTradePointWorldUi.ENABLE,
            new Vec3(-11.5D, 16.01D, -1.5D)));
        out.add(button(controller, facing, PlayerTradePointWorldUi.PERMISSIONS,
            new Vec3(-4.5D, 16.01D, -1.5D)));
        out.add(button(controller, facing, PlayerTradePointWorldUi.PAUSE,
            new Vec3(10.5D, 16.01D, -1.5D)));
        // Authored lever placeholder: [21,16,-3]..[27,17,6], pivot [0,16,0].
        out.add(PlayerTradePointWorldUi.EJECT.place(controller,
            modelPointToWorld(controller, facing, rotateAroundX(new Vec3(24, 16.001, 1.5),
                BUTTON_PIVOT, BUTTON_ANGLE)),
            rotateVectorForFacing(new Vec3(-1, 0, 0), facing),
            rotateVectorForFacing(rotateVectorAroundX(new Vec3(0, 0, -1), FINANCE_ANGLE), facing),
            rotateVectorForFacing(rotateVectorAroundX(new Vec3(0, 1, 0), FINANCE_ANGLE), facing), facing));
        return List.copyOf(out);
    }

    private static SurfaceAnchor main(BlockPos controller, Direction facing,
                                      String id, double maxX, double maxY,
                                      double width, double height,
                                      int canvasWidth, int canvasHeight) {
        return anchor(controller, facing, id,
            rotateAroundX(new Vec3(maxX, maxY, 4.49D), MAIN_PIVOT, MAIN_ANGLE),
            new Vec3(-1, 0, 0), rotateVectorAroundX(
                new Vec3(0, -1, 0), MAIN_ANGLE),
            rotateVectorAroundX(new Vec3(0, 0, -1), MAIN_ANGLE), width, height,
            canvasWidth, canvasHeight);
    }

    private static SurfaceAnchor finance(BlockPos controller, Direction facing,
                                         String id, double maxX, double maxZ,
                                         double width, double height,
                                         int canvasWidth, int canvasHeight) {
        return anchor(controller, facing, id,
            rotateAroundX(new Vec3(maxX, 13.51D, maxZ), FINANCE_PIVOT,
                FINANCE_ANGLE), new Vec3(-1, 0, 0), rotateVectorAroundX(
                new Vec3(0, 0, -1), FINANCE_ANGLE), rotateVectorAroundX(
                new Vec3(0, 1, 0), FINANCE_ANGLE), width, height,
            canvasWidth, canvasHeight);
    }

    private static SurfaceAnchor button(BlockPos controller, Direction facing,
                                        cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance button,
                                        Vec3 center) {
        Vec3 placed = rotateAroundX(center, BUTTON_PIVOT, BUTTON_ANGLE);
        return button.place(controller, modelPointToWorld(controller, facing,
                placed), rotateVectorForFacing(new Vec3(-1, 0, 0), facing),
            rotateVectorForFacing(rotateVectorAroundX(new Vec3(0, 0, -1),
                BUTTON_ANGLE), facing), rotateVectorForFacing(
                rotateVectorAroundX(new Vec3(0, 1, 0), BUTTON_ANGLE), facing),
            facing);
    }

    private static SurfaceAnchor anchor(BlockPos controller, Direction facing,
                                        String id, Vec3 origin, Vec3 right,
                                        Vec3 down, Vec3 normal,
                                        double width, double height,
                                        int canvasWidth, int canvasHeight) {
        return new SurfaceAnchor(controller, id, modelPointToWorld(controller,
            facing, origin), rotateVectorForFacing(right, facing),
            rotateVectorForFacing(down, facing), rotateVectorForFacing(normal,
                facing), width / 16.0D, height / 16.0D, canvasWidth,
            canvasHeight, facing);
    }

    private PlayerTradePointSurfaces() {}
}
