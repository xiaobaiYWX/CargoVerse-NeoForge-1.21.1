package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity;
import cn.or15.cargoverse.trade.TradePointProductionSlotService;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import cn.or15.cargoverse.worldui.button.WorldUiButtonSet;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Static canvases and server actions for the scene-sized production-line terminal. */
public final class ProductionLineTerminalWorldUi {
    public static final ResourceLocation DEFINITION_ID = id("production_line_terminal");
    public static final ResourceLocation PREVIEW_PREVIOUS_ACTION = id("production_line_terminal/preview_previous");
    public static final ResourceLocation PREVIEW_NEXT_ACTION = id("production_line_terminal/preview_next");
    public static final ResourceLocation SLOT_PREVIOUS_ACTION = id("production_line_terminal/slot_previous");
    public static final ResourceLocation SLOT_NEXT_ACTION = id("production_line_terminal/slot_next");
    public static final ResourceLocation SLOT_TOGGLE_ACTION = id("production_line_terminal/slot_toggle");
    public static final int MAIN_WIDTH = 256;
    public static final int MAIN_HEIGHT = 160;
    public static final int SLOTS_WIDTH = 80;
    /** Upper 15 MCpx of the 19 MCpx model face; its lower fifth is occluded. */
    public static final int SLOTS_HEIGHT = 120;
    public static final WorldUiButtonInstance PREVIEW_PREVIOUS_BUTTON =
        WorldUiButtonComponents.PRODUCTION_PREVIEW_PREVIOUS.instance("up");
    public static final WorldUiButtonInstance PREVIEW_NEXT_BUTTON =
        WorldUiButtonComponents.PRODUCTION_PREVIEW_NEXT.instance("down");
    public static final WorldUiButtonInstance SLOT_PREVIOUS_BUTTON =
        WorldUiButtonComponents.PRODUCTION_SLOT_PREVIOUS.instance("slot_up");
    public static final WorldUiButtonInstance SLOT_NEXT_BUTTON =
        WorldUiButtonComponents.PRODUCTION_SLOT_NEXT.instance("slot_down");
    public static final WorldUiButtonInstance SLOT_TOGGLE_BUTTON =
        WorldUiButtonComponents.PRODUCTION_CONFIRM.instance("confirm");
    public static final List<WorldUiButtonInstance> PHYSICAL_BUTTONS = List.of(
        PREVIEW_PREVIOUS_BUTTON, PREVIEW_NEXT_BUTTON,
        SLOT_PREVIOUS_BUTTON, SLOT_NEXT_BUTTON, SLOT_TOGGLE_BUTTON);
    private static final WorldUiButtonSet<ProductionLineTerminalBlockEntity>
        BUTTONS = createButtons();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>();
        surfaces.add(WorldUiSurfaceDefinition.display("main",
            MAIN_WIDTH, MAIN_HEIGHT));
        surfaces.add(WorldUiSurfaceDefinition.display("slots",
            SLOTS_WIDTH, SLOTS_HEIGHT));
        surfaces.addAll(BUTTONS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        registered = true;
    }

    private static WorldUiActionResult toggle(
        ProductionLineTerminalBlockEntity terminal) {
        TradePointProductionSlotService.Result result = terminal.toggleSelectedSlot();
        return result == TradePointProductionSlotService.Result.ADDED
            || result == TradePointProductionSlotService.Result.REMOVED
            ? WorldUiActionResult.success() : WorldUiActionResult.rejected();
    }

    private static WorldUiButtonSet<ProductionLineTerminalBlockEntity>
        createButtons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            ProductionLineTerminalBlockEntity.class);
        PREVIEW_PREVIOUS_BUTTON.install(builder, PREVIEW_PREVIOUS_ACTION,
            (context, terminal) -> result(terminal.selectPreviousLine()));
        PREVIEW_NEXT_BUTTON.install(builder, PREVIEW_NEXT_ACTION,
            (context, terminal) -> result(terminal.selectNextLine()));
        SLOT_PREVIOUS_BUTTON.install(builder, SLOT_PREVIOUS_ACTION,
            (context, terminal) -> {
                terminal.selectPreviousSlot();
                return WorldUiActionResult.success();
            });
        SLOT_NEXT_BUTTON.install(builder, SLOT_NEXT_ACTION,
            (context, terminal) -> {
                terminal.selectNextSlot();
                return WorldUiActionResult.success();
            });
        SLOT_TOGGLE_BUTTON.install(builder, SLOT_TOGGLE_ACTION,
            (context, terminal) -> toggle(terminal));
        return builder.build();
    }

    private static WorldUiActionResult result(boolean changed) {
        return changed ? WorldUiActionResult.success()
            : WorldUiActionResult.rejected();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    private ProductionLineTerminalWorldUi() {
    }
}
