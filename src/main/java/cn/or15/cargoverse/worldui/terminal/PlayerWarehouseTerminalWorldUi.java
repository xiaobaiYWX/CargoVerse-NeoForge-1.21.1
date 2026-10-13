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
import cn.or15.cargoverse.worldui.button.WorldUiToggleInstance;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderComponents;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderInstance;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderSet;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Management-authorized warehouse loading and unloading console. */
public final class PlayerWarehouseTerminalWorldUi {
    public static final ResourceLocation DEFINITION_ID = id(
        "player_warehouse_terminal");
    public static final String CONTAINER_NAME = "container_name";
    public static final String CARGO_NAME = "cargo_name";
    public static final String CARGO_INTEGRITY = "cargo_integrity";
    public static final String CARGO_ICON = "cargo_icon";
    public static final String PAGE = "page";
    public static final String CONTAINER_QUANTITY = "container_quantity";
    public static final String CHANGE = "change";
    public static final String INVENTORY = "inventory";
    public static final String TRANSFER_STATUS = "transfer_status";
    public static final String TRANSFER_AMOUNT = "transfer_amount";
    public static final String LOAD_STATUS = "load_status";
    public static final String UNLOAD_STATUS = "unload_status";

    public static final WorldUiButtonInstance PREVIOUS_CARGO =
        WorldUiButtonComponents.NORMAL.instance("previous_cargo",
            WorldUiButtonDirection.DOWN);
    public static final WorldUiButtonInstance NEXT_CARGO =
        WorldUiButtonComponents.NORMAL.instance("next_cargo",
            WorldUiButtonDirection.UP);
    public static final WorldUiToggleInstance MODE_TOGGLE =
        WorldUiButtonComponents.TOGGLE_SWITCH.instance("mode");
    public static final WorldUiLargeButtonInstance SETTINGS =
        WorldUiButtonComponents.LARGE_BUTTON.instance("settings",
            WorldUiLargeButtonColor.YELLOW, Component.literal("SET"));
    public static final WorldUiLargeButtonInstance LOAD =
        WorldUiButtonComponents.LARGE_BUTTON.instance("load",
            WorldUiLargeButtonColor.RED, Component.literal("LOAD"));
    public static final WorldUiLargeButtonInstance UNLOAD =
        WorldUiButtonComponents.LARGE_BUTTON.instance("unload",
            WorldUiLargeButtonColor.GREEN, Component.literal("UNLOAD"));
    public static final WorldUiSliderInstance AMOUNT_SLIDER =
        WorldUiSliderComponents.HORIZONTAL.instance("amount", 14.0D,
            1.0D, 100.0D, 1.0D);
    public static final List<WorldUiButtonInstance> NORMAL_BUTTONS = List.of(
        PREVIOUS_CARGO, NEXT_CARGO);
    public static final List<WorldUiToggleInstance> TOGGLE_BUTTONS = List.of(
        MODE_TOGGLE);
    public static final List<WorldUiLargeButtonInstance> LARGE_BUTTONS = List.of(
        SETTINGS, LOAD, UNLOAD);
    private static final WorldUiButtonSet<PlayerTradePointAuxiliaryBlockEntity>
        BUTTONS = createButtons();
    private static final WorldUiSliderSet<PlayerTradePointAuxiliaryBlockEntity>
        SLIDERS = createSliders();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>();
        surfaces.add(WorldUiSurfaceDefinition.overlay(CONTAINER_NAME, 432, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay(CARGO_NAME, 208, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay(CARGO_INTEGRITY, 70, 123));
        surfaces.add(WorldUiSurfaceDefinition.overlay(CARGO_ICON, 48, 48));
        surfaces.add(WorldUiSurfaceDefinition.overlay(PAGE, 80, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay(CONTAINER_QUANTITY,
            160, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay(CHANGE, 112, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay(INVENTORY, 224, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay(TRANSFER_STATUS,
            128, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay(TRANSFER_AMOUNT,
            128, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay(LOAD_STATUS, 128, 32));
        surfaces.add(WorldUiSurfaceDefinition.overlay(UNLOAD_STATUS, 128, 32));
        surfaces.addAll(BUTTONS.surfaces());
        surfaces.addAll(SLIDERS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        SLIDERS.register();
        registered = true;
    }

    private static WorldUiButtonSet<PlayerTradePointAuxiliaryBlockEntity>
        createButtons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            PlayerTradePointAuxiliaryBlockEntity.class);
        PREVIOUS_CARGO.install(builder, id("player_warehouse/previous_cargo"),
            (context, terminal) -> result(terminal.changeWarehouseCargo(
                context.player(), -1)));
        NEXT_CARGO.install(builder, id("player_warehouse/next_cargo"),
            (context, terminal) -> result(terminal.changeWarehouseCargo(
                context.player(), 1)));
        MODE_TOGGLE.install(builder, id("player_warehouse/mode"),
            (context, terminal) -> result(terminal.toggleWarehouseMode(
                context.player())));
        SETTINGS.install(builder, id("player_warehouse/settings"),
            (context, terminal) -> result(terminal.openSettings(
                context.player())));
        LOAD.install(builder, id("player_warehouse/load"),
            (context, terminal) -> result(terminal.executeWarehouseTransfer(
                context.player(), false)));
        UNLOAD.install(builder, id("player_warehouse/unload"),
            (context, terminal) -> result(terminal.executeWarehouseTransfer(
                context.player(), true)));
        return builder.build();
    }

    private static WorldUiSliderSet<PlayerTradePointAuxiliaryBlockEntity>
        createSliders() {
        var builder = WorldUiSliderSet.builder(DEFINITION_ID,
            PlayerTradePointAuxiliaryBlockEntity.class);
        AMOUNT_SLIDER.install(builder, id("player_warehouse/amount"),
            PlayerTradePointAuxiliaryBlockEntity::warehouseRequestedUnits,
            (player, terminal, value) ->
                terminal.setWarehouseRequestedUnits(player, value));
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
