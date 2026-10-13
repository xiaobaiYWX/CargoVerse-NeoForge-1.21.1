package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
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

/** Combined purchase and sale catalogue for a player trade point. */
public final class PlayerWarehouseInformationCabinetWorldUi {
    public static final ResourceLocation DEFINITION_ID = id(
        "player_warehouse_information_cabinet");
    public static final WorldUiButtonInstance PAGE_PREVIOUS =
        WorldUiButtonComponents.NORMAL.instance("page_previous",
            WorldUiButtonDirection.LEFT);
    public static final WorldUiButtonInstance PAGE_NEXT =
        WorldUiButtonComponents.NORMAL.instance("page_next",
            WorldUiButtonDirection.RIGHT);
    public static final WorldUiLargeButtonInstance SHOW_BUY =
        WorldUiButtonComponents.LARGE_BUTTON.instance("show_buy",
            WorldUiLargeButtonColor.GREEN, Component.literal("BUY"));
    public static final WorldUiLargeButtonInstance SHOW_SALE =
        WorldUiButtonComponents.LARGE_BUTTON.instance("show_sale",
            WorldUiLargeButtonColor.GREEN, Component.literal("SALE"));
    public static final List<WorldUiButtonInstance> NORMAL_BUTTONS = List.of(
        PAGE_PREVIOUS, PAGE_NEXT);
    public static final List<WorldUiLargeButtonInstance> LARGE_BUTTONS = List.of(
        SHOW_BUY, SHOW_SALE);
    private static final WorldUiButtonSet<PlayerTradePointAuxiliaryBlockEntity>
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

    private static WorldUiButtonSet<PlayerTradePointAuxiliaryBlockEntity>
    createButtons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            PlayerTradePointAuxiliaryBlockEntity.class);
        PAGE_PREVIOUS.install(builder, id("player_warehouse_information/page_previous"),
            (context, cabinet) -> result(cabinet.changePage(-1)));
        PAGE_NEXT.install(builder, id("player_warehouse_information/page_next"),
            (context, cabinet) -> result(cabinet.changePage(1)));
        SHOW_BUY.install(builder, id("player_warehouse_information/show_buy"),
            (context, cabinet) -> result(cabinet.selectSaleMode(false)));
        SHOW_SALE.install(builder, id("player_warehouse_information/show_sale"),
            (context, cabinet) -> result(cabinet.selectSaleMode(true)));
        return builder.build();
    }

    private static WorldUiSurfaceDefinition instrument(String id,
        int widthMcpx, int heightMcpx) {
        return WorldUiSurfaceDefinition.overlay(id, widthMcpx * 16,
            heightMcpx * 16);
    }

    private static WorldUiActionResult result(boolean changed) {
        return changed ? WorldUiActionResult.success()
            : WorldUiActionResult.rejected();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    private PlayerWarehouseInformationCabinetWorldUi() {}
}
