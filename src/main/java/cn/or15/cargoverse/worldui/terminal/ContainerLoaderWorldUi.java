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

/** Instrument surfaces and packaged controls for the container loader. */
public final class ContainerLoaderWorldUi {
    public static final ResourceLocation DEFINITION_ID = ResourceLocation
        .fromNamespaceAndPath(CargoVerseMod.MOD_ID, "container_loader");
    public static final int TOP_WIDTH = 352;
    public static final int TOP_HEIGHT = 88;
    public static final int CONSOLE_WIDTH = 320;
    public static final int CONSOLE_HEIGHT = 88;
    /** The vertical-panel button body is recessed, leaving a 0.25 MCpx cap. */
    public static final double TOP_BUTTON_BASE_Z_MCPX = 16.24D;
    public static final double TOP_BUTTON_FACE_Z_MCPX = 15.24D;
    public static final ResourceLocation PREVIOUS_CARGO_ACTION = id(
        "container_loader/previous_cargo");
    public static final ResourceLocation NEXT_CARGO_ACTION = id(
        "container_loader/next_cargo");
    public static final ResourceLocation AMOUNT_ACTION = id(
        "container_loader/amount");
    public static final ResourceLocation PREVIOUS_CONTAINER_ACTION = id(
        "container_loader/previous_container");
    public static final ResourceLocation NEXT_CONTAINER_ACTION = id(
        "container_loader/next_container");
    public static final ResourceLocation LOAD_ACTION = id(
        "container_loader/load");
    public static final WorldUiButtonInstance PREVIOUS_CONTAINER_BUTTON =
        WorldUiButtonComponents.NORMAL.instance("previous_container",
            WorldUiButtonDirection.UP);
    public static final WorldUiButtonInstance NEXT_CONTAINER_BUTTON =
        WorldUiButtonComponents.NORMAL.instance("next_container",
            WorldUiButtonDirection.DOWN);
    public static final WorldUiButtonInstance PREVIOUS_CARGO_BUTTON =
        WorldUiButtonComponents.NORMAL.instance("previous_cargo",
            WorldUiButtonDirection.LEFT);
    public static final WorldUiButtonInstance NEXT_CARGO_BUTTON =
        WorldUiButtonComponents.NORMAL.instance("next_cargo",
            WorldUiButtonDirection.RIGHT);
    public static final List<WorldUiButtonInstance> PHYSICAL_BUTTONS = List.of(
        PREVIOUS_CONTAINER_BUTTON, NEXT_CONTAINER_BUTTON,
        PREVIOUS_CARGO_BUTTON, NEXT_CARGO_BUTTON);
    public static final WorldUiLargeButtonInstance LOAD_BUTTON =
        WorldUiButtonComponents.LARGE_BUTTON.instance("load",
            WorldUiLargeButtonColor.RED, Component.literal("LOAD"));
    public static final WorldUiSliderInstance AMOUNT_SLIDER =
        WorldUiSliderComponents.HORIZONTAL.instance("amount", 16.0D,
            1.0D, 100.0D, 1.0D);
    private static final WorldUiButtonSet<ContainerLoaderBlockEntity> BUTTONS =
        createButtons();
    private static final WorldUiSliderSet<ContainerLoaderBlockEntity> SLIDERS =
        createSliders();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>();
        surfaces.add(WorldUiSurfaceDefinition.overlay("top", TOP_WIDTH,
            TOP_HEIGHT));
        surfaces.add(WorldUiSurfaceDefinition.overlay("console", CONSOLE_WIDTH,
            CONSOLE_HEIGHT));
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
        PREVIOUS_CONTAINER_BUTTON.install(builder, PREVIOUS_CONTAINER_ACTION,
            (context, loader) -> result(loader.changeSelectedContainer(-1)));
        NEXT_CONTAINER_BUTTON.install(builder, NEXT_CONTAINER_ACTION,
            (context, loader) -> result(loader.changeSelectedContainer(1)));
        PREVIOUS_CARGO_BUTTON.install(builder, PREVIOUS_CARGO_ACTION,
            (context, loader) -> result(loader.changeSelectedCargo(-1)));
        NEXT_CARGO_BUTTON.install(builder, NEXT_CARGO_ACTION,
            (context, loader) -> result(loader.changeSelectedCargo(1)));
        LOAD_BUTTON.install(builder, LOAD_ACTION, (context, loader) ->
            result(loader.loadSelectedCargo(context.player())));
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
