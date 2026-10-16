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

/** Geometry of dashboard.json's retained base element, using its top face, not its volume center. */
public final class VehicleInstrumentWorldUi {
    public static final ResourceLocation DEFINITION_ID =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "vehicle_instrument");
    private static final List<String> SURFACE_IDS = List.of("dial_0", "dial_1", "dial_2", "dial_3");
    public static final int CANVAS_SIZE = 128;
    public static final SurfaceRect BOUNDS = new SurfaceRect(0, 0, CANVAS_SIZE, CANVAS_SIZE);
    private static final Vec3 PIVOT = new Vec3(8, 16, 12);
    private static final double ANGLE = -22.5D;
    // Authored top-left X/Z and edge length in model pixels, in reading/install order.
    private static final double[][][] LAYOUTS = {
        {},
        {{13, 10.5D, 10}},
        {{15.25D, 9.5D, 7}, {7.75D, 9.5D, 7}},
        {{14.5D, 11.5D, 6}, {7.5D, 11.5D, 6}, {11, 5, 6}},
        {{14.5D, 11.5D, 6}, {7.5D, 11.5D, 6}, {14.5D, 5, 6}, {7.5D, 5, 6}}
    };
    private static final double SURFACE_OFFSET = 0.005D / 16.0D;
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(DEFINITION_ID,
            SURFACE_IDS.stream().map(id -> WorldUiSurfaceDefinition.overlay(id, CANVAS_SIZE, CANVAS_SIZE)).toList()));
        registered = true;
    }

    public static int slotIndex(String surfaceId) { return SURFACE_IDS.indexOf(surfaceId); }

    public static List<SurfaceAnchor> anchors(BlockPos pos, Direction facing, int count) {
        if (count < 0 || count >= LAYOUTS.length) throw new IllegalArgumentException("Invalid module count: " + count);
        var layout = LAYOUTS[count];
        return java.util.stream.IntStream.range(0, count)
            .mapToObj(i -> anchor(pos, facing, SURFACE_IDS.get(i), layout[i])).toList();
    }

    private static SurfaceAnchor anchor(BlockPos pos, Direction facing, String id, double[] face) {
        // The updated face is viewed from the north: top is local south, screen-right is west.
        Vec3 right = rotateVectorForFacing(new Vec3(-1, 0, 0), facing);
        Vec3 down = rotateVectorForFacing(rotateVectorAroundX(new Vec3(0, 0, -1), ANGLE), facing);
        Vec3 normal = rotateVectorForFacing(rotateVectorAroundX(new Vec3(0, 1, 0), ANGLE), facing);
        Vec3 topLeft = modelPointToWorld(pos, facing, rotateAroundX(new Vec3(face[0], 16.5D, face[1]), PIVOT, ANGLE))
            .add(normal.scale(SURFACE_OFFSET));
        return new SurfaceAnchor(pos, id, topLeft, right, down, normal,
            face[2] / 16.0D, face[2] / 16.0D, CANVAS_SIZE, CANVAS_SIZE, facing);
    }

    private VehicleInstrumentWorldUi() {}
}
