package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import cn.or15.cargoverse.worldui.button.WorldUiButtonSet;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderSet;
import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import cn.or15.cargoverse.worldui.button.WorldUiButtonDirection;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonColor;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;
import cn.or15.cargoverse.worldui.button.WorldUiToggleInstance;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderComponents;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderInstance;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** Surface controls shared by the two player-operated cargo terminals. */
public final class PlayerCargoTerminalWorldUi {
    public static final ResourceLocation LOADER_DEFINITION_ID =
        id("player_container_loader");
    public static final ResourceLocation UNLOADER_DEFINITION_ID =
        id("player_cargo_unloader");
    public static final WorldUiButtonInstance PREVIOUS_CARGO_BUTTON =
        WorldUiButtonComponents.NORMAL.instance("previous_cargo", WorldUiButtonDirection.LEFT);
    public static final WorldUiButtonInstance NEXT_CARGO_BUTTON =
        WorldUiButtonComponents.NORMAL.instance("next_cargo", WorldUiButtonDirection.RIGHT);
    public static final WorldUiButtonInstance START_BUTTON = WorldUiButtonComponents.PULL_LEVER.instance("start");
    public static final List<WorldUiButtonInstance> LOADER_PHYSICAL_BUTTONS =
        List.of(PREVIOUS_CARGO_BUTTON, NEXT_CARGO_BUTTON, START_BUTTON);
    public static final WorldUiLargeButtonInstance SELECT_BUTTON =
        WorldUiButtonComponents.LARGE_BUTTON.instance("select", WorldUiLargeButtonColor.YELLOW, Component.literal("SET"));
    public static final WorldUiToggleInstance AREA_VISIBILITY_TOGGLE =
        WorldUiButtonComponents.TOGGLE_SWITCH.instance("area_visibility");
    public static final WorldUiSliderInstance AMOUNT_SLIDER =
        WorldUiSliderComponents.HORIZONTAL.instance("amount", 16.0D, 1.0D, 256.0D, 1.0D);
    public static final WorldUiButtonInstance UNLOAD_START_BUTTON = WorldUiButtonComponents.PULL_LEVER.instance("start");
    public static final WorldUiLargeButtonInstance ACQUISITION_PREVIEW_BUTTON =
        WorldUiButtonComponents.LARGE_BUTTON.instance("preview",WorldUiLargeButtonColor.YELLOW,Component.literal("SET"));
    public static final WorldUiSliderInstance UNLOAD_AMOUNT_SLIDER =
        WorldUiSliderComponents.HORIZONTAL.instance("amount",16,1,256,1);
    public static final List<WorldUiButtonInstance> UNLOADER_PHYSICAL_BUTTONS = List.of(UNLOAD_START_BUTTON);
    public static final List<WorldUiLargeButtonInstance> LOADER_LARGE_BUTTONS =
        List.of(SELECT_BUTTON, CargoTradeTerminalGeometry.SCAN_BUTTON);
    public static final List<WorldUiLargeButtonInstance> UNLOADER_LARGE_BUTTONS =
        List.of(ACQUISITION_PREVIEW_BUTTON, CargoTradeTerminalGeometry.SCAN_BUTTON);
    private static final WorldUiButtonSet<PlayerCargoTerminalBlockEntity>
        LOADER_BUTTONS = loaderButtons();
    private static final WorldUiSliderSet<PlayerCargoTerminalBlockEntity>
        LOADER_SLIDERS = loaderSliders();
    private static final WorldUiButtonSet<PlayerCargoTerminalBlockEntity>
        UNLOADER_BUTTONS = unloaderButtons();
    private static final WorldUiSliderSet<PlayerCargoTerminalBlockEntity>
        UNLOADER_SLIDERS = unloaderSliders();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> loader = new ArrayList<>();
        loader.add(WorldUiSurfaceDefinition.overlay("goods_icon", 32, 32));
        loader.add(WorldUiSurfaceDefinition.overlay("goods_name", 120, 24));
        for (String field : List.of("price", "mass", "stock"))
            loader.add(WorldUiSurfaceDefinition.overlay(field, 96, 16));
        loader.add(WorldUiSurfaceDefinition.overlay("container_name", 160, 16));
        loader.addAll(LOADER_BUTTONS.surfaces());
        loader.addAll(LOADER_SLIDERS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            LOADER_DEFINITION_ID, loader));

        List<WorldUiSurfaceDefinition> unloader = new ArrayList<>();
        unloader.add(WorldUiSurfaceDefinition.overlay("goods_icon",32,32));
        unloader.add(WorldUiSurfaceDefinition.overlay("goods_name",120,24));
        for (String field : List.of("price","mass","stock"))
            unloader.add(WorldUiSurfaceDefinition.overlay(field,96,16));
        unloader.add(WorldUiSurfaceDefinition.overlay("container_name",160,16));
        unloader.addAll(UNLOADER_BUTTONS.surfaces());
        unloader.addAll(UNLOADER_SLIDERS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            UNLOADER_DEFINITION_ID, unloader));

        LOADER_BUTTONS.register();
        LOADER_SLIDERS.register();
        UNLOADER_BUTTONS.register();
        UNLOADER_SLIDERS.register();
        registered = true;
    }

    private static WorldUiButtonSet<PlayerCargoTerminalBlockEntity>
    loaderButtons() {
        var builder = WorldUiButtonSet.builder(LOADER_DEFINITION_ID,
            PlayerCargoTerminalBlockEntity.class);
        PREVIOUS_CARGO_BUTTON.install(builder,
            id("player_container_loader/previous_cargo"),
            (context, terminal) -> result(terminal.changeSelectedCargo(-1)));
        NEXT_CARGO_BUTTON.install(builder,
            id("player_container_loader/next_cargo"),
            (context, terminal) -> result(terminal.changeSelectedCargo(1)));
        SELECT_BUTTON.install(builder, id("player_container_loader/select"),
            (context, terminal) -> result(terminal.openSalesMenu(context.player())));
        AREA_VISIBILITY_TOGGLE.install(builder, id("player_container_loader/area_visibility"),
            (context, terminal) -> result(terminal.toggleAreaVisibility()));
        CargoTradeTerminalGeometry.SCAN_BUTTON.install(builder, id("player_container_loader/scan_cargo"),
            (context, terminal) -> result(terminal.scanContainer()));
        START_BUTTON.install(builder,
            id("player_container_loader/start"),
            (context, terminal) -> result(terminal.executeTransaction(
                context.player())));
        return builder.build();
    }

    private static WorldUiSliderSet<PlayerCargoTerminalBlockEntity>
    loaderSliders() {
        var builder = WorldUiSliderSet.builder(LOADER_DEFINITION_ID,
            PlayerCargoTerminalBlockEntity.class);
        AMOUNT_SLIDER.install(builder,
            id("player_container_loader/amount"),
            PlayerCargoTerminalBlockEntity::requestedUnits,
            (player, terminal, value) -> terminal.setRequestedUnits(value));
        return builder.build();
    }

    private static WorldUiButtonSet<PlayerCargoTerminalBlockEntity>
    unloaderButtons() {
        var builder = WorldUiButtonSet.builder(UNLOADER_DEFINITION_ID,
            PlayerCargoTerminalBlockEntity.class);
        ACQUISITION_PREVIEW_BUTTON.install(builder,id("player_cargo_unloader/preview"),
            (context,terminal) -> result(terminal.openAcquisitionMenu(context.player())));
        AREA_VISIBILITY_TOGGLE.install(builder, id("player_cargo_unloader/area_visibility"),
            (context, terminal) -> result(terminal.toggleAreaVisibility()));
        CargoTradeTerminalGeometry.SCAN_BUTTON.install(builder, id("player_cargo_unloader/scan_cargo"),
            (context, terminal) -> result(terminal.scanContainer()));
        UNLOAD_START_BUTTON.install(builder,
            id("player_cargo_unloader/start"),
            (context, terminal) -> result(terminal.executeTransaction(
                context.player())));
        return builder.build();
    }

    private static WorldUiSliderSet<PlayerCargoTerminalBlockEntity>
    unloaderSliders() {
        var builder = WorldUiSliderSet.builder(UNLOADER_DEFINITION_ID,
            PlayerCargoTerminalBlockEntity.class);
        UNLOAD_AMOUNT_SLIDER.install(builder,
            id("player_cargo_unloader/amount"),
            PlayerCargoTerminalBlockEntity::requestedUnits,
            (player, terminal, value) -> terminal.setRequestedUnits(value));
        return builder.build();
    }

    public static ResourceLocation definitionId(PlayerCargoTerminalType type) {
        return type == PlayerCargoTerminalType.LOADER
            ? LOADER_DEFINITION_ID : UNLOADER_DEFINITION_ID;
    }

    private static WorldUiActionResult result(boolean changed) {
        return changed ? WorldUiActionResult.success()
            : WorldUiActionResult.rejected();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    private PlayerCargoTerminalWorldUi() {}
}
