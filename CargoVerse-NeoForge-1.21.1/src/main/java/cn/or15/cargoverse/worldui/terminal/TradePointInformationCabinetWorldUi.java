package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Display-only canvases fitted to the trade-point information cabinet model. */
public final class TradePointInformationCabinetWorldUi {
    public static final ResourceLocation DEFINITION_ID = ResourceLocation
        .fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "trade_point_information_cabinet");
    public static final int COUNTDOWN_WIDTH = 128;
    public static final int COUNTDOWN_HEIGHT = 216;
    public static final int PROSPERITY_WIDTH = 256;
    public static final int PROSPERITY_HEIGHT = 64;
    public static final int METRICS_WIDTH = 256;
    public static final int METRICS_HEIGHT = 112;
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, List.of(
                WorldUiSurfaceDefinition.display("countdown",
                    COUNTDOWN_WIDTH, COUNTDOWN_HEIGHT),
                WorldUiSurfaceDefinition.overlay("prosperity",
                    PROSPERITY_WIDTH, PROSPERITY_HEIGHT),
                WorldUiSurfaceDefinition.overlay("metrics",
                    METRICS_WIDTH, METRICS_HEIGHT)
            )));
        registered = true;
    }

    private TradePointInformationCabinetWorldUi() {
    }
}
