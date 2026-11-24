package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import cn.or15.cargoverse.worldui.button.WorldUiButtonDirection;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import cn.or15.cargoverse.worldui.button.WorldUiButtonSet;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonColor;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderComponents;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderInstance;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.ArrayList;

/** Current natural cargo sales instruments and packaged controls. */
public final class ContainerLoaderWorldUi {
    public static final ResourceLocation DEFINITION_ID = ResourceLocation
        .fromNamespaceAndPath(CargoVerseMod.MOD_ID, "container_loader");
    public static final ResourceLocation PREVIOUS_CARGO_ACTION = id(
        "container_loader/previous_cargo");
    public static final ResourceLocation NEXT_CARGO_ACTION = id(
        "container_loader/next_cargo");
    public static final ResourceLocation AMOUNT_ACTION = id(
        "container_loader/amount");
    public static final WorldUiButtonInstance PREVIOUS_CARGO_BUTTON =
        WorldUiButtonComponents.NORMAL.instance("previous_cargo",
            WorldUiButtonDirection.LEFT);
    public static final WorldUiButtonInstance NEXT_CARGO_BUTTON =
        WorldUiButtonComponents.NORMAL.instance("next_cargo",
            WorldUiButtonDirection.RIGHT);
    public static final WorldUiButtonInstance START_BUTTON =
        WorldUiButtonComponents.PULL_LEVER.instance("start");
    public static final List<WorldUiButtonInstance> PHYSICAL_BUTTONS = List.of(
        PREVIOUS_CARGO_BUTTON, NEXT_CARGO_BUTTON, START_BUTTON);
    public static final WorldUiLargeButtonInstance SELECT_BUTTON = WorldUiButtonComponents.LARGE_BUTTON.instance("select",WorldUiLargeButtonColor.YELLOW,Component.literal("SET"));
    public static final List<WorldUiLargeButtonInstance> LARGE_BUTTONS =
        List.of(SELECT_BUTTON, CargoTradeTerminalGeometry.SCAN_BUTTON);
    public static final WorldUiSliderInstance AMOUNT_SLIDER =
        WorldUiSliderComponents.HORIZONTAL.instance("amount", 16.0D,
            1.0D, 256.0D, 1.0D);
    private static final WorldUiButtonSet<ContainerLoaderBlockEntity> BUTTONS =
        createButtons();
    private static final WorldUiSliderSet<ContainerLoaderBlockEntity> SLIDERS =
        createSliders();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>();
        surfaces.add(WorldUiSurfaceDefinition.overlay("goods_icon",32,32));
        surfaces.add(WorldUiSurfaceDefinition.overlay("goods_name",120,24));
        for (String id : List.of("price","mass","stock"))
            surfaces.add(WorldUiSurfaceDefinition.overlay(id,96,16));
        surfaces.add(WorldUiSurfaceDefinition.overlay("container_name",160,16));
        surfaces.addAll(BUTTONS.surfaces());
        surfaces.addAll(SLIDERS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        SLIDERS.register();
        registered = true;
    }

    private static WorldUiButtonSet<ContainerLoaderBlockEntity> createButtons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            ContainerLoaderBlockEntity.class);
        PREVIOUS_CARGO_BUTTON.install(builder, PREVIOUS_CARGO_ACTION,
            (context, loader) -> result(loader.changeSelectedCargo(-1)));
        NEXT_CARGO_BUTTON.install(builder, NEXT_CARGO_ACTION,
            (context, loader) -> result(loader.changeSelectedCargo(1)));
        SELECT_BUTTON.install(builder,id("container_loader/select"),(context,loader)->result(loader.openSalesMenu(context.player())));
        CargoTradeTerminalGeometry.SCAN_BUTTON.install(builder, id("container_loader/scan_cargo"),
            (context, loader) -> result(loader.scanContainer()));
        START_BUTTON.install(builder,id("container_loader/start"),
            (context,loader)->result(loader.loadSelectedCargo(context.player())));
        return builder.build();
    }

    private static WorldUiSliderSet<ContainerLoaderBlockEntity> createSliders() {
        var builder = WorldUiSliderSet.builder(DEFINITION_ID,
            ContainerLoaderBlockEntity.class);
        AMOUNT_SLIDER.install(builder, AMOUNT_ACTION,
            ContainerLoaderBlockEntity::requestedUnits,
            (player, loader, value) -> loader.setRequestedUnits(value));
        return builder.build();
    }

    private static WorldUiActionResult result(boolean changed) {
        return changed ? WorldUiActionResult.success()
            : WorldUiActionResult.rejected();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    private ContainerLoaderWorldUi() {
    }
}
