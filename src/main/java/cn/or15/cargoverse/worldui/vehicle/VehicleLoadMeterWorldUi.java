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

/** Two displays on the retained three-base model; the lowest base is reserved. */
public final class VehicleLoadMeterWorldUi {
    public static final ResourceLocation DEFINITION_ID =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "vehicle_load_meter");
    public static final String MASS = "mass";
    public static final String MAXIMUM_LIFT = "maximum_lift";
    public static final SurfaceRect BOUNDS = new SurfaceRect(0, 0, 384, 64);
    private static final Vec3 PIVOT = new Vec3(8, 16, 12);
    private static final double ANGLE = -22.5D;
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(DEFINITION_ID, List.of(
            WorldUiSurfaceDefinition.overlay(MASS, 384, 64),
            WorldUiSurfaceDefinition.overlay(MAXIMUM_LIFT, 384, 64))));
        registered = true;
    }

    public static List<SurfaceAnchor> anchors(BlockPos pos, Direction facing) {
        return List.of(anchor(pos, facing, MASS, 10), anchor(pos, facing, MAXIMUM_LIFT, 7));
    }

    private static SurfaceAnchor anchor(BlockPos pos, Direction facing, String id, double topZ) {
        Vec3 right = rotateVectorForFacing(new Vec3(-1, 0, 0), facing);
        Vec3 down = rotateVectorForFacing(rotateVectorAroundX(new Vec3(0, 0, -1), ANGLE), facing);
        Vec3 normal = rotateVectorForFacing(rotateVectorAroundX(new Vec3(0, 1, 0), ANGLE), facing);
        Vec3 topLeft = modelPointToWorld(pos, facing, rotateAroundX(new Vec3(14, 16.5D, topZ), PIVOT, ANGLE))
            .add(normal.scale(0.005D / 16.0D));
        return new SurfaceAnchor(pos, id, topLeft, right, down, normal,
            12.0D / 16.0D, 2.0D / 16.0D, 384, 64, facing);
    }

    private VehicleLoadMeterWorldUi() {}
}
