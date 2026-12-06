package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.WarehouseInformationCabinetBlockEntity;
import cn.or15.cargoverse.worldui.WorldUiDefinition;
import cn.or15.cargoverse.worldui.WorldUiDefinitionRegistry;
import cn.or15.cargoverse.worldui.WorldUiSurfaceDefinition;
import cn.or15.cargoverse.worldui.action.WorldUiActionResult;
import cn.or15.cargoverse.worldui.button.WorldUiButtonComponents;
import cn.or15.cargoverse.worldui.button.WorldUiButtonDirection;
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
    public static final ResourceLocation PAGE_PREVIOUS_ACTION = id(
        "warehouse_information_cabinet/page_previous");
    public static final ResourceLocation PAGE_NEXT_ACTION = id(
        "warehouse_information_cabinet/page_next");
    public static final WorldUiButtonInstance PAGE_PREVIOUS_BUTTON =
        WorldUiButtonComponents.NORMAL.instance("page_previous",
            WorldUiButtonDirection.LEFT);
    public static final WorldUiButtonInstance PAGE_NEXT_BUTTON =
        WorldUiButtonComponents.NORMAL.instance("page_next",
            WorldUiButtonDirection.RIGHT);
    public static final List<WorldUiButtonInstance> PHYSICAL_BUTTONS = List.of(
        PAGE_PREVIOUS_BUTTON, PAGE_NEXT_BUTTON);
    private static final WorldUiButtonSet<WarehouseInformationCabinetBlockEntity>
        BUTTONS = createButtons();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>();
        surfaces.add(instrument("mode", 10, 3));
        surfaces.add(instrument("page", 10, 3));
        for (int row = 0; row < 4; row++) {
            String prefix = "entry_" + row + "_";
            surfaces.add(instrument(prefix + "name", 10, 3));
            surfaces.add(instrument(prefix + "capacity", 14, 3));
            surfaces.add(instrument(prefix + "icon", 4, 4));
            surfaces.add(instrument(prefix + "price", 10, 2));
            surfaces.add(instrument(prefix + "trend", 8, 2));
        }
        surfaces.addAll(BUTTONS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        registered = true;
    }

    private static WorldUiSurfaceDefinition instrument(String id,
                                                        int widthMcpx,
                                                        int heightMcpx) {
        return WorldUiSurfaceDefinition.overlay(id, widthMcpx * 16,
            heightMcpx * 16);
    }

    private static WorldUiActionResult result(boolean changed) {
        return changed ? WorldUiActionResult.success()
            : WorldUiActionResult.rejected();
    }

    private static WorldUiButtonSet<WarehouseInformationCabinetBlockEntity>
        createButtons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            WarehouseInformationCabinetBlockEntity.class);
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
