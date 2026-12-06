package cn.or15.cargoverse.worldui.test;

import cn.or15.cargoverse.CargoVerseMod;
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
import cn.or15.cargoverse.worldui.button.WorldUiToggleInstance;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderComponents;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderInstance;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderSet;
import cn.or15.cargoverse.blockentity.InstrumentTestBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** World UI definition used by the single instrument preview block. */
public final class InstrumentTestWorldUi {
    public static final int CANVAS_WIDTH = 592;
    public static final int CANVAS_HEIGHT = 192;
    public static final double WORLD_WIDTH = 4.625D;
    public static final double WORLD_HEIGHT = 1.5D;
    public static final ResourceLocation DEFINITION_ID =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "instrument_test");
    public static final ResourceLocation NORMAL_BUTTON_ACTION =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "instrument_test/normal_button");
    public static final ResourceLocation TOGGLE_SWITCH_ACTION =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "instrument_test/toggle_switch");
    public static final ResourceLocation SLIDER_ACTION =
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "instrument_test/slider");
    public static final String NORMAL_BUTTON_ID = "normal_button";
    public static final WorldUiButtonInstance NORMAL_BUTTON =
        WorldUiButtonComponents.NORMAL.instance(NORMAL_BUTTON_ID,
            WorldUiButtonDirection.UP);
    public static final WorldUiButtonInstance PULL_LEVER =
        WorldUiButtonComponents.PULL_LEVER.instance("pull_lever");
    public static final WorldUiToggleInstance TOGGLE_SWITCH =
        WorldUiButtonComponents.TOGGLE_SWITCH.instance("toggle_switch");
    public static final WorldUiSliderInstance SLIDER =
        WorldUiSliderComponents.HORIZONTAL.instance("slider", 16.0D,
            0.0D, 100.0D, 1.0D);
    public static final List<LargeButtonPreview> LARGE_BUTTONS = List.of(
        largeButton("large_grey", WorldUiLargeButtonColor.GREY, "OFF", 0.0D),
        largeButton("large_green", WorldUiLargeButtonColor.GREEN, "GO", 4.0D),
        largeButton("large_yellow", WorldUiLargeButtonColor.YELLOW, "RUN", 8.0D),
        largeButton("large_red", WorldUiLargeButtonColor.RED, "STOP", 12.0D));
    private static final WorldUiButtonSet<InstrumentTestBlockEntity> BUTTONS =
        createButtons();
    private static final WorldUiSliderSet<InstrumentTestBlockEntity> SLIDERS =
        createSliders();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>();
        surfaces.add(WorldUiSurfaceDefinition.display(
            "main", CANVAS_WIDTH, CANVAS_HEIGHT));
        surfaces.addAll(BUTTONS.surfaces());
        surfaces.addAll(SLIDERS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        SLIDERS.register();
        registered = true;
    }

    private static WorldUiSliderSet<InstrumentTestBlockEntity> createSliders() {
        WorldUiSliderSet.Builder<InstrumentTestBlockEntity> builder =
            WorldUiSliderSet.builder(DEFINITION_ID,
                InstrumentTestBlockEntity.class);
        SLIDER.install(builder, SLIDER_ACTION,
            InstrumentTestBlockEntity::sliderValue,
            (player, controller, value) -> controller.setSliderValue(value));
        return builder.build();
    }

    private static WorldUiButtonSet<InstrumentTestBlockEntity> createButtons() {
        WorldUiButtonSet.Builder<InstrumentTestBlockEntity> builder =
            WorldUiButtonSet.builder(DEFINITION_ID,
                InstrumentTestBlockEntity.class);
        NORMAL_BUTTON.install(builder, NORMAL_BUTTON_ACTION,
            (context, controller) -> WorldUiActionResult.success());
        PULL_LEVER.install(builder, ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "instrument_test/pull_lever"), (context, controller) -> WorldUiActionResult.success());
        TOGGLE_SWITCH.install(builder, TOGGLE_SWITCH_ACTION,
            (context, controller) -> controller.toggleSwitch()
                ? WorldUiActionResult.success()
                : WorldUiActionResult.rejected());
        for (LargeButtonPreview preview : LARGE_BUTTONS) {
            preview.instance().install(builder, preview.actionId(),
                (context, controller) -> WorldUiActionResult.success());
        }
        return builder.build();
    }

    private static LargeButtonPreview largeButton(
        String id, WorldUiLargeButtonColor color, String label,
        double startXMcpx) {
        return new LargeButtonPreview(WorldUiButtonComponents.LARGE_BUTTON
            .instance(id, color, Component.literal(label)),
            ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
                "instrument_test/" + id), startXMcpx);
    }

    public record LargeButtonPreview(WorldUiLargeButtonInstance instance,
                                     ResourceLocation actionId,
                                     double startXMcpx) {
    }

    private InstrumentTestWorldUi() {
    }
}
