package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.WarehouseInformationCabinetBlockEntity;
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

/** Inventory canvas fitted to the warehouse information cabinet model. */
public final class WarehouseInformationCabinetWorldUi {
    public static final ResourceLocation DEFINITION_ID = ResourceLocation
        .fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "warehouse_information_cabinet");
    public static final ResourceLocation SELECT_INPUT_ACTION = id(
        "warehouse_information_cabinet/select_input");
    public static final ResourceLocation SELECT_OUTPUT_ACTION = id(
        "warehouse_information_cabinet/select_output");
    public static final ResourceLocation PAGE_PREVIOUS_ACTION = id(
        "warehouse_information_cabinet/page_previous");
    public static final ResourceLocation PAGE_NEXT_ACTION = id(
        "warehouse_information_cabinet/page_next");
    public static final int INVENTORY_WIDTH = 256;
    public static final int INVENTORY_HEIGHT = 256;
    public static final int STATUS_WIDTH = 128;
    public static final int STATUS_HEIGHT = 256;
    public static final WorldUiButtonInstance SELECT_INPUT_BUTTON =
        WorldUiButtonComponents.WAREHOUSE_SELECT_INPUT.instance("select_input");
    public static final WorldUiButtonInstance SELECT_OUTPUT_BUTTON =
        WorldUiButtonComponents.WAREHOUSE_SELECT_OUTPUT.instance("select_output");
    public static final WorldUiButtonInstance PAGE_PREVIOUS_BUTTON =
        WorldUiButtonComponents.WAREHOUSE_PAGE_PREVIOUS.instance("page_previous");
    public static final WorldUiButtonInstance PAGE_NEXT_BUTTON =
        WorldUiButtonComponents.WAREHOUSE_PAGE_NEXT.instance("page_next");
    public static final List<WorldUiButtonInstance> PHYSICAL_BUTTONS = List.of(
        SELECT_INPUT_BUTTON, SELECT_OUTPUT_BUTTON,
        PAGE_PREVIOUS_BUTTON, PAGE_NEXT_BUTTON);
    private static final WorldUiButtonSet<WarehouseInformationCabinetBlockEntity>
        BUTTONS = createButtons();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>();
        surfaces.add(WorldUiSurfaceDefinition.display("inventory",
            INVENTORY_WIDTH, INVENTORY_HEIGHT));
        surfaces.add(WorldUiSurfaceDefinition.overlay("page_status",
            STATUS_WIDTH, STATUS_HEIGHT));
        surfaces.addAll(BUTTONS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        registered = true;
    }

    private static WorldUiActionResult result(boolean changed) {
        return changed ? WorldUiActionResult.success()
            : WorldUiActionResult.rejected();
    }

    private static WorldUiButtonSet<WarehouseInformationCabinetBlockEntity>
        createButtons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            WarehouseInformationCabinetBlockEntity.class);
        SELECT_INPUT_BUTTON.install(builder, SELECT_INPUT_ACTION,
            (context, cabinet) -> result(cabinet.selectInput()));
        SELECT_OUTPUT_BUTTON.install(builder, SELECT_OUTPUT_ACTION,
            (context, cabinet) -> result(cabinet.selectOutput()));
        PAGE_PREVIOUS_BUTTON.install(builder, PAGE_PREVIOUS_ACTION,
            (context, cabinet) -> result(cabinet.changeSelectedPage(-1)));
        PAGE_NEXT_BUTTON.install(builder, PAGE_NEXT_ACTION,
            (context, cabinet) -> result(cabinet.changeSelectedPage(1)));
        return builder.build();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    private WarehouseInformationCabinetWorldUi() {
    }
}
