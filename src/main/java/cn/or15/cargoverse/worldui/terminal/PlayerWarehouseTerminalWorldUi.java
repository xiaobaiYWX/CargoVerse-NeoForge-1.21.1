package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerWarehousePaging;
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
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Surface instruments and physical controls for the player warehouse terminal. */
public final class PlayerWarehouseTerminalWorldUi {
    public static final ResourceLocation DEFINITION_ID = id(
        "player_warehouse_terminal");
    public static final String HEADER = "header";
    public static final String PAGE = "page";
    public static final String ACQUISITION_STATUS = "acquisition_status";
    public static final String SALE_STATUS = "sale_status";

    public static final WorldUiButtonInstance PAGE_UP =
        WorldUiButtonComponents.NORMAL.instance("page_up",
            WorldUiButtonDirection.UP);
    public static final WorldUiButtonInstance PAGE_DOWN =
        WorldUiButtonComponents.NORMAL.instance("page_down",
            WorldUiButtonDirection.DOWN);
    public static final WorldUiButtonInstance SHOW_BUY =
        WorldUiButtonComponents.NORMAL.instance("show_buy",
            WorldUiButtonDirection.DOWN);
    public static final WorldUiButtonInstance SHOW_SALE =
        WorldUiButtonComponents.NORMAL.instance("show_sale",
            WorldUiButtonDirection.UP);
    public static final WorldUiLargeButtonInstance SETTINGS =
        WorldUiButtonComponents.LARGE_BUTTON.instance("settings",
            WorldUiLargeButtonColor.YELLOW, Component.literal("SET"));
    public static final List<WorldUiButtonInstance> NORMAL_BUTTONS = List.of(
        PAGE_UP, PAGE_DOWN, SHOW_BUY, SHOW_SALE);
    public static final List<WorldUiLargeButtonInstance> LARGE_BUTTONS = List.of(
        SETTINGS);
    private static final WorldUiButtonSet<PlayerTradePointAuxiliaryBlockEntity>
        BUTTONS = createButtons();
    private static boolean registered;

    public static String icon(int row) { return "row_icon_" + row; }
    public static String name(int row) { return "row_name_" + row; }
    public static String inventory(int row) { return "row_inventory_" + row; }

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>();
        surfaces.add(WorldUiSurfaceDefinition.overlay(HEADER, 176, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay(PAGE, 112, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay(ACQUISITION_STATUS,
            128, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay(SALE_STATUS, 128, 32));
        for (int row = 0; row < PlayerWarehousePaging.ROWS_PER_PAGE; row++) {
            surfaces.add(WorldUiSurfaceDefinition.overlay(icon(row), 48, 48));
            surfaces.add(WorldUiSurfaceDefinition.overlay(name(row), 224, 32));
            surfaces.add(WorldUiSurfaceDefinition.overlay(inventory(row),
                160, 32));
        }
        surfaces.addAll(BUTTONS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        registered = true;
    }

    private static WorldUiButtonSet<PlayerTradePointAuxiliaryBlockEntity>
        createButtons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            PlayerTradePointAuxiliaryBlockEntity.class);
        PAGE_UP.install(builder, id("player_warehouse/page_up"),
            (context, terminal) -> result(terminal.changePage(-1)));
        PAGE_DOWN.install(builder, id("player_warehouse/page_down"),
            (context, terminal) -> result(terminal.changePage(1)));
        SHOW_BUY.install(builder, id("player_warehouse/show_buy"),
            (context, terminal) -> result(terminal.selectSaleMode(false)));
        SHOW_SALE.install(builder, id("player_warehouse/show_sale"),
            (context, terminal) -> result(terminal.selectSaleMode(true)));
        SETTINGS.install(builder, id("player_warehouse/settings"),
            (context, terminal) -> result(terminal.openSettings(
                context.player())));
        return builder.build();
    }

    private static WorldUiActionResult result(boolean changed) {
        return changed ? WorldUiActionResult.success()
            : WorldUiActionResult.rejected();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    private PlayerWarehouseTerminalWorldUi() {}
}
