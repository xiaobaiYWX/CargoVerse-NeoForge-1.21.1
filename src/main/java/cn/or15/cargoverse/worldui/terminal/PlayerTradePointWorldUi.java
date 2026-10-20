package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.PlayerTradePointSurfaceController;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import cn.or15.cargoverse.worldui.button.WorldUiButtonSet;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonColor;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Instruments and owner controls of the player trade-point core terminal. */
public final class PlayerTradePointWorldUi {
    public static final ResourceLocation DEFINITION_ID = id("player_trade_point");
    public static final String STATUS = "trade_point_status";
    public static final List<ComponentInstrument> COMPONENTS = List.of(
        new ComponentInstrument("loader_status",
            PlayerTradePointComponentType.LOADER),
        new ComponentInstrument("unloader_status",
            PlayerTradePointComponentType.UNLOADER),
        new ComponentInstrument("loading_area_status",
            PlayerTradePointComponentType.LOADING_AREA),
        new ComponentInstrument("unloading_area_status",
            PlayerTradePointComponentType.UNLOADING_AREA),
        new ComponentInstrument("vault_receiver_status",
            PlayerTradePointComponentType.VAULT_RECEIVER),
        new ComponentInstrument("information_cabinet_status",
            PlayerTradePointComponentType.INFORMATION_CABINET));
    public static final String THROUGHPUT = "throughput";
    public static final String TOTAL_TRADE = "total_trade";
    public static final String OWNER = "owner";
    public static final String BALANCE = "balance";
    public static final String BALANCE_PERCENT = "balance_percent";
    public static final String NET_PROFIT = "net_profit";
    public static final WorldUiLargeButtonInstance ENABLE =
        WorldUiButtonComponents.LARGE_BUTTON.instance("enable",
            WorldUiLargeButtonColor.GREEN, Component.literal("PWR"));
    public static final WorldUiLargeButtonInstance PAUSE =
        WorldUiButtonComponents.LARGE_BUTTON.instance("pause",
            WorldUiLargeButtonColor.RED, Component.literal("STOP"));
    public static final WorldUiLargeButtonInstance PERMISSIONS =
        WorldUiButtonComponents.LARGE_BUTTON.instance("permissions",
            WorldUiLargeButtonColor.YELLOW, Component.literal("AUTH"));
    public static final List<WorldUiLargeButtonInstance> LARGE_BUTTONS = List.of(
        ENABLE, PERMISSIONS, PAUSE);
    private static final WorldUiButtonSet<PlayerTradePointSurfaceController>
        BUTTONS = buttons();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>();
        surfaces.add(WorldUiSurfaceDefinition.overlay(STATUS, 96, 16));
        COMPONENTS.forEach(component -> surfaces.add(
            WorldUiSurfaceDefinition.overlay(component.surfaceId(), 80, 12)));
        surfaces.add(WorldUiSurfaceDefinition.overlay(THROUGHPUT, 112, 16));
        surfaces.add(WorldUiSurfaceDefinition.overlay(TOTAL_TRADE, 112, 16));
        surfaces.add(WorldUiSurfaceDefinition.overlay(OWNER, 112, 16));
        surfaces.add(WorldUiSurfaceDefinition.overlay(BALANCE, 112, 16));
        surfaces.add(WorldUiSurfaceDefinition.overlay(BALANCE_PERCENT, 80, 16));
        surfaces.add(WorldUiSurfaceDefinition.overlay(NET_PROFIT, 80, 16));
        surfaces.addAll(BUTTONS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        registered = true;
    }

    private static WorldUiButtonSet<PlayerTradePointSurfaceController> buttons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            PlayerTradePointSurfaceController.class);
        ENABLE.install(builder, id("player_trade_point/enable"),
            (context, core) -> core.enableFromWorldUi(context.player())
                ? WorldUiActionResult.success() : WorldUiActionResult.rejected());
        PAUSE.install(builder, id("player_trade_point/pause"),
            (context, core) -> core.pauseFromWorldUi(context.player())
                ? WorldUiActionResult.success() : WorldUiActionResult.rejected());
        PERMISSIONS.install(builder, id("player_trade_point/permissions"),
            (context, core) -> core.openPermissionsFromWorldUi(context.player())
                ? WorldUiActionResult.success() : WorldUiActionResult.rejected());
        return builder.build();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    public record ComponentInstrument(String surfaceId,
                                      PlayerTradePointComponentType type) {}

    private PlayerTradePointWorldUi() {}
}
