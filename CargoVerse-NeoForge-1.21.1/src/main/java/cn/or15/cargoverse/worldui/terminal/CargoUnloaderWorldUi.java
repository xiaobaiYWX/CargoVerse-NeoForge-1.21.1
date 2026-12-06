package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.worldui.*;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import cn.or15.cargoverse.worldui.button.*;
import cn.or15.cargoverse.worldui.slider.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import java.util.List;

/** Natural acquisition terminal: one loaded species/item/fluid and a confirmation lever. */
public final class CargoUnloaderWorldUi {
    public static final ResourceLocation DEFINITION_ID = id("cargo_unloader");
    public static final WorldUiSliderInstance AMOUNT_SLIDER =
        WorldUiSliderComponents.HORIZONTAL.instance("amount",16,1,256,1);
    public static final WorldUiButtonInstance START_BUTTON = WorldUiButtonComponents.PULL_LEVER.instance("start");
    public static final WorldUiLargeButtonInstance PREVIEW_BUTTON = WorldUiButtonComponents.LARGE_BUTTON.instance(
        "preview",WorldUiLargeButtonColor.YELLOW,Component.literal("SET"));
    public static final List<WorldUiButtonInstance> PHYSICAL_BUTTONS = List.of(START_BUTTON);
    public static final List<WorldUiLargeButtonInstance> LARGE_BUTTONS =
        List.of(PREVIEW_BUTTON, CargoTradeTerminalGeometry.SCAN_BUTTON);
    private static final WorldUiButtonSet<CargoUnloaderBlockEntity> BUTTONS = buttons();
    private static final WorldUiSliderSet<CargoUnloaderBlockEntity> SLIDERS = sliders();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if(registered)return;
        var surfaces=new ArrayList<WorldUiSurfaceDefinition>();
        surfaces.add(WorldUiSurfaceDefinition.overlay("goods_icon",32,32));
        surfaces.add(WorldUiSurfaceDefinition.overlay("goods_name",120,24));
        for(String name:List.of("price","mass","stock"))surfaces.add(WorldUiSurfaceDefinition.overlay(name,96,16));
        surfaces.add(WorldUiSurfaceDefinition.overlay("container_name",160,16));
        surfaces.addAll(BUTTONS.surfaces());surfaces.addAll(SLIDERS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(DEFINITION_ID,surfaces));
        BUTTONS.register();SLIDERS.register();registered=true;
    }
    private static WorldUiButtonSet<CargoUnloaderBlockEntity> buttons() {
        var builder=WorldUiButtonSet.builder(DEFINITION_ID,CargoUnloaderBlockEntity.class);
        CargoTradeTerminalGeometry.SCAN_BUTTON.install(builder, id("cargo_unloader/scan_cargo"),
            (context, terminal) -> result(terminal.scanContainer()));
        START_BUTTON.install(builder,id("cargo_unloader/start"),(context,terminal)->result(terminal.unloadSelectedCargo(context.player())));
        // Catalogue browsing is separate from the actual load and confirmation lever.
        PREVIEW_BUTTON.install(builder,id("cargo_unloader/preview"),(context,terminal)->result(terminal.openAcquisitionMenu(context.player())));
        return builder.build();
    }
    private static WorldUiSliderSet<CargoUnloaderBlockEntity> sliders() {
        var builder=WorldUiSliderSet.builder(DEFINITION_ID,CargoUnloaderBlockEntity.class);
        AMOUNT_SLIDER.install(builder,id("cargo_unloader/amount"),CargoUnloaderBlockEntity::requestedUnits,
            (player,terminal,value)->terminal.setRequestedUnits(value));return builder.build();
    }
    private static WorldUiActionResult result(boolean changed) {return changed?WorldUiActionResult.success():WorldUiActionResult.rejected();}
    private static ResourceLocation id(String path) {return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,path);}
    private CargoUnloaderWorldUi() {}
}
