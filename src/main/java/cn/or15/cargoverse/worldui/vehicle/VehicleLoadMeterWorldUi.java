package cn.or15.cargoverse.worldui.vehicle;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.modelPointToWorld;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.rotateAroundX;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.rotateVectorAroundX;
import static cn.or15.cargoverse.worldui.WorldUiSurfaceTransforms.rotateVectorForFacing;

/** Three displays fitted to the retained name, mass and static-lift bases of dashboard.json. */
public final class VehicleLoadMeterWorldUi {
    public static final ResourceLocation DEFINITION_ID =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "vehicle_load_meter");
    public static final String MASS = "mass";
    public static final String NAME = "name";
    public static final String MAXIMUM_LIFT = "maximum_lift";
    public static final SurfaceRect BOUNDS = new SurfaceRect(0, 0, 352, 64);
    public static final SurfaceRect NAME_BOUNDS = new SurfaceRect(0, 0, 448, 64);
    private static final Vec3 PIVOT = new Vec3(8, 16, 12);
    private static final double ANGLE = -22.5D;
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(DEFINITION_ID, List.of(
            WorldUiSurfaceDefinition.overlay(NAME, 448, 64),
            WorldUiSurfaceDefinition.overlay(MASS, 352, 64),
            WorldUiSurfaceDefinition.overlay(MAXIMUM_LIFT, 352, 64))));
        registered = true;
    }

    public static List<SurfaceAnchor> anchors(BlockPos pos, Direction facing) {
        return List.of(anchor(pos, facing, NAME, 15, 11, 14, 448),
            anchor(pos, facing, MASS, 12, 5, 11, 352),
            anchor(pos, facing, MAXIMUM_LIFT, 12, 2, 11, 352));
    }

    private static SurfaceAnchor anchor(BlockPos pos, Direction facing, String id,
                                        double topX, double topZ, double width, int canvasWidth) {
        Vec3 right = rotateVectorForFacing(new Vec3(-1, 0, 0), facing);
        Vec3 down = rotateVectorForFacing(rotateVectorAroundX(new Vec3(0, 0, -1), ANGLE), facing);
        Vec3 normal = rotateVectorForFacing(rotateVectorAroundX(new Vec3(0, 1, 0), ANGLE), facing);
        Vec3 topLeft = modelPointToWorld(pos, facing, rotateAroundX(new Vec3(topX, 16.5D, topZ), PIVOT, ANGLE))
            .add(normal.scale(0.005D / 16.0D));
        return new SurfaceAnchor(pos, id, topLeft, right, down, normal,
            width / 16.0D, 2.0D / 16.0D, canvasWidth, 64, facing);
    }

    private VehicleLoadMeterWorldUi() {}
}
