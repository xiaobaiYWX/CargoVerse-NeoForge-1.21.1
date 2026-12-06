package cn.or15.cargoverse.worldui.test;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.worldui.SurfaceRect;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** Display-only fixture for live vehicle instruments. */
public final class VehicleInstrumentTestWorldUi {
    public static final String MAIN_SURFACE_ID = "main";
    private static final int INSTRUMENT_WIDTH = 128;
    private static final int INSTRUMENT_HEIGHT = 122;
    private static final int GAP = 8;
    public static final int CANVAS_WIDTH = 4 * INSTRUMENT_WIDTH + 5 * GAP;
    public static final int CANVAS_HEIGHT = INSTRUMENT_HEIGHT + 2 * GAP;
    public static final double WORLD_WIDTH = CANVAS_WIDTH / 128.0D;
    public static final double WORLD_HEIGHT = CANVAS_HEIGHT / 128.0D;
    public static final SurfaceRect COMPASS_BOUNDS = instrumentBounds(0);
    public static final SurfaceRect ATTITUDE_BOUNDS = instrumentBounds(1);
    public static final SurfaceRect VERTICAL_SPEED_BOUNDS = instrumentBounds(2);
    public static final SurfaceRect TRACK_DEVIATION_BOUNDS = instrumentBounds(3);
    public static final ResourceLocation DEFINITION_ID =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "vehicle_instrument_test");
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(DEFINITION_ID,
            List.of(WorldUiSurfaceDefinition.display(MAIN_SURFACE_ID, CANVAS_WIDTH, CANVAS_HEIGHT))));
        registered = true;
    }

    private VehicleInstrumentTestWorldUi() {}

    private static SurfaceRect instrumentBounds(int index) {
        return new SurfaceRect(GAP + index * (INSTRUMENT_WIDTH + GAP), GAP, INSTRUMENT_WIDTH, INSTRUMENT_HEIGHT);
    }
}
