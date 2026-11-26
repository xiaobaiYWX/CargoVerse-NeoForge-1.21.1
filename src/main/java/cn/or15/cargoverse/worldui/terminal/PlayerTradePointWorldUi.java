package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.PlayerTradePointSurfaceController;
import cn.or15.cargoverse.playertrade.PlayerTradePointReadiness;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import cn.or15.cargoverse.worldui.button.WorldUiButtonSet;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Instruments and owner controls of the player trade-point core terminal. */
public final class PlayerTradePointWorldUi {
    public static final ResourceLocation DEFINITION_ID = id("player_trade_point");
    public static final String STATUS = "trade_point_status";
    public static final List<ReadinessInstrument> READINESS = List.of(
        new ReadinessInstrument("unloader_status", PlayerTradePointReadiness.UNLOADER),
        new ReadinessInstrument("loader_status", PlayerTradePointReadiness.LOADER),
        new ReadinessInstrument("beacon_status", PlayerTradePointReadiness.BEACON));
    public static final String THROUGHPUT = "throughput";
    public static final String TOTAL_TRADE = "total_trade";
    public static final String OWNER = "owner";
    public static final String BALANCE = "balance";
    public static final WorldUiButtonInstance EJECT =
        WorldUiButtonComponents.PULL_LEVER.instance("eject_settlement");
    private static final WorldUiButtonSet<PlayerTradePointSurfaceController>
        BUTTONS = buttons();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>();
        surfaces.add(WorldUiSurfaceDefinition.overlay(STATUS, 96, 16));
        READINESS.forEach(component -> surfaces.add(
            WorldUiSurfaceDefinition.overlay(component.surfaceId(), 80, 12)));
        surfaces.add(WorldUiSurfaceDefinition.overlay(THROUGHPUT, 112, 16));
        surfaces.add(WorldUiSurfaceDefinition.overlay(TOTAL_TRADE, 112, 16));
        surfaces.add(WorldUiSurfaceDefinition.overlay(OWNER, 112, 16));
        surfaces.add(WorldUiSurfaceDefinition.overlay(BALANCE, 112, 16));
        surfaces.addAll(BUTTONS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        registered = true;
    }

    private static WorldUiButtonSet<PlayerTradePointSurfaceController> buttons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            PlayerTradePointSurfaceController.class);
        EJECT.install(builder, id("player_trade_point/eject_settlement"),
            (context, core) -> core.ejectSettlementFromWorldUi(context.player())
                ? WorldUiActionResult.success() : WorldUiActionResult.rejected());
        return builder.build();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    public record ReadinessInstrument(String surfaceId,
                                      PlayerTradePointReadiness type) {}

    private PlayerTradePointWorldUi() {}
}
