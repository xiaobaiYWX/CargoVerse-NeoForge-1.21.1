package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import cn.or15.cargoverse.worldui.button.WorldUiButtonSet;
import cn.or15.cargoverse.worldui.button.WorldUiButtonDirection;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonColor;
import cn.or15.cargoverse.worldui.button.WorldUiLargeButtonInstance;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderComponents;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderInstance;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderSet;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Named instrument surfaces and packaged controls for the cargo unloader. */
public final class CargoUnloaderWorldUi {
    public static final ResourceLocation DEFINITION_ID = id("cargo_unloader");
    public static final WorldUiSliderInstance AMOUNT_SLIDER =
        WorldUiSliderComponents.HORIZONTAL.instance("amount", 16.0D,
            1.0D, 100.0D, 1.0D);
    public static final WorldUiLargeButtonInstance UNLOAD_BUTTON =
        WorldUiButtonComponents.LARGE_BUTTON.instance("unload",
            WorldUiLargeButtonColor.GREEN, Component.literal("UNLOAD"));
    public static final WorldUiButtonInstance PREVIOUS_CONTAINER_BUTTON =
        WorldUiButtonComponents.NORMAL.instance("previous_container",
            WorldUiButtonDirection.UP);
    public static final WorldUiButtonInstance NEXT_CONTAINER_BUTTON =
        WorldUiButtonComponents.NORMAL.instance("next_container",
            WorldUiButtonDirection.DOWN);
    public static final List<WorldUiButtonInstance> PHYSICAL_BUTTONS = List.of(
        PREVIOUS_CONTAINER_BUTTON, NEXT_CONTAINER_BUTTON);
    private static final ResourceLocation AMOUNT_ACTION = id("cargo_unloader/amount");
    private static final ResourceLocation UNLOAD_ACTION = id("cargo_unloader/unload");
    private static final ResourceLocation PREVIOUS_CONTAINER_ACTION =
        id("cargo_unloader/previous_container");
    private static final ResourceLocation NEXT_CONTAINER_ACTION =
        id("cargo_unloader/next_container");
    private static final WorldUiButtonSet<CargoUnloaderBlockEntity> BUTTONS = buttons();
    private static final WorldUiSliderSet<CargoUnloaderBlockEntity> SLIDERS = sliders();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        var surfaces = new ArrayList<WorldUiSurfaceDefinition>();
        surfaces.add(WorldUiSurfaceDefinition.overlay("cargo_icon", 32, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay("good_name", 184, 24));
        surfaces.add(WorldUiSurfaceDefinition.overlay("total_price", 128, 24));
        surfaces.add(WorldUiSurfaceDefinition.overlay("price_delta", 88, 24));
        surfaces.add(WorldUiSurfaceDefinition.overlay("container_name", 224, 24));
        surfaces.add(WorldUiSurfaceDefinition.overlay("cargo_name", 120, 24));
        surfaces.add(WorldUiSurfaceDefinition.overlay("capacity", 120, 24));
        surfaces.add(WorldUiSurfaceDefinition.overlay("integrity", 56, 88));
        surfaces.addAll(BUTTONS.surfaces());
        surfaces.addAll(SLIDERS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        SLIDERS.register();
        registered = true;
    }

    private static WorldUiButtonSet<CargoUnloaderBlockEntity> buttons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            CargoUnloaderBlockEntity.class);
        PREVIOUS_CONTAINER_BUTTON.install(builder, PREVIOUS_CONTAINER_ACTION,
            (context, unloader) -> result(unloader.changeSelectedContainer(-1)));
        NEXT_CONTAINER_BUTTON.install(builder, NEXT_CONTAINER_ACTION,
            (context, unloader) -> result(unloader.changeSelectedContainer(1)));
        UNLOAD_BUTTON.install(builder, UNLOAD_ACTION, (context, unloader) ->
            result(unloader.unloadSelectedCargo(context.player())));
        return builder.build();
    }

    private static WorldUiSliderSet<CargoUnloaderBlockEntity> sliders() {
        var builder = WorldUiSliderSet.builder(DEFINITION_ID,
            CargoUnloaderBlockEntity.class);
        AMOUNT_SLIDER.install(builder, AMOUNT_ACTION,
            CargoUnloaderBlockEntity::requestedUnits,
            (player, unloader, value) -> unloader.setRequestedUnits(value));
        return builder.build();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }
    private static WorldUiActionResult result(boolean changed) {
        return changed ? WorldUiActionResult.success()
            : WorldUiActionResult.rejected();
    }
    private CargoUnloaderWorldUi() {}
}
