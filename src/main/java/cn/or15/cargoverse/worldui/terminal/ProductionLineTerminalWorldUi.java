package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import cn.or15.cargoverse.worldui.button.WorldUiButtonInstance;
import cn.or15.cargoverse.worldui.button.WorldUiButtonSet;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/** Special-order acceptance board installed in the former production terminal. */
public final class ProductionLineTerminalWorldUi {
    public static final ResourceLocation DEFINITION_ID = id("production_line_terminal");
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
    private static final WorldUiButtonSet<ProductionLineTerminalBlockEntity> BUTTONS =
        createButtons();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        java.util.ArrayList<WorldUiSurfaceDefinition> surfaces = new java.util.ArrayList<>();
        surfaces.add(WorldUiSurfaceDefinition.display("main", MAIN_WIDTH, MAIN_HEIGHT));
        surfaces.add(WorldUiSurfaceDefinition.display("slots", SLOTS_WIDTH, SLOTS_HEIGHT));
        surfaces.addAll(BUTTONS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        registered = true;
    }

    private static WorldUiButtonSet<ProductionLineTerminalBlockEntity> createButtons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            ProductionLineTerminalBlockEntity.class);
        PREVIEW_PREVIOUS_BUTTON.install(builder, id("special_order/previous_preview"),
            (context, terminal) -> result(terminal.changeSelection(-1)));
        PREVIEW_NEXT_BUTTON.install(builder, id("special_order/next_preview"),
            (context, terminal) -> result(terminal.changeSelection(1)));
        SLOT_PREVIOUS_BUTTON.install(builder, id("special_order/previous_order"),
            (context, terminal) -> result(terminal.changeSelection(-1)));
        SLOT_NEXT_BUTTON.install(builder, id("special_order/next_order"),
            (context, terminal) -> result(terminal.changeSelection(1)));
        SLOT_TOGGLE_BUTTON.install(builder, id("special_order/accept"),
            (context, terminal) -> result(terminal.acceptSelected(context.player())));
        return builder.build();
    }

    private static WorldUiActionResult result(boolean success) {
        return success ? WorldUiActionResult.success() : WorldUiActionResult.rejected();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    private ProductionLineTerminalWorldUi() {
    }
}
