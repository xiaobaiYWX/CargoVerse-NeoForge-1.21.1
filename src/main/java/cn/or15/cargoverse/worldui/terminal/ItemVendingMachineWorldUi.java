package cn.or15.cargoverse.worldui.terminal;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.ItemVendingMachineBlockEntity;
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
import cn.or15.cargoverse.worldui.slider.WorldUiSliderComponents;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderInstance;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderSet;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Instruments and packaged controls for the large item vending machine. */
public final class ItemVendingMachineWorldUi {
    public static final ResourceLocation DEFINITION_ID = id("item_vending_machine");
    public static final List<String> ITEM_ICONS = rowIds("item_icon_");
    public static final List<String> ITEM_NAMES = rowIds("item_name_");
    public static final List<String> STOCK_REMAINING = rowIds("stock_remaining_");
    public static final List<String> SELECTED_LIGHTS = rowIds("selected_");
    public static final String PRICE = "price_currency";
    public static final String PAGE = "page_number";

    public static final WorldUiButtonInstance PREVIOUS =
        WorldUiButtonComponents.NORMAL.instance("previous_offer",
            WorldUiButtonDirection.LEFT);
    public static final WorldUiButtonInstance NEXT =
        WorldUiButtonComponents.NORMAL.instance("next_offer",
            WorldUiButtonDirection.RIGHT);
    public static final List<WorldUiButtonInstance> NORMAL_BUTTONS =
        List.of(PREVIOUS, NEXT);
    public static final WorldUiLargeButtonInstance BUY =
        WorldUiButtonComponents.LARGE_BUTTON.instance("buy",
            WorldUiLargeButtonColor.GREEN, Component.literal("BUY"));
    public static final WorldUiSliderInstance QUANTITY =
        WorldUiSliderComponents.HORIZONTAL.instance("quantity", 12.0D,
            1.0D, 10.0D, 1.0D);

    private static final WorldUiButtonSet<ItemVendingMachineBlockEntity> BUTTONS =
        createButtons();
    private static final WorldUiSliderSet<ItemVendingMachineBlockEntity> SLIDERS =
        createSliders();
    private static boolean registered;

    public static synchronized void bootstrap() {
        if (registered) return;
        List<WorldUiSurfaceDefinition> surfaces = new ArrayList<>();
        for (int index = 0; index < 5; index++) {
            add(surfaces, ITEM_ICONS.get(index), 32, 32);
            add(surfaces, ITEM_NAMES.get(index), 104, 24);
            add(surfaces, STOCK_REMAINING.get(index), 56, 24);
            add(surfaces, SELECTED_LIGHTS.get(index), 8, 8);
        }
        add(surfaces, PRICE, 136, 24);
        add(surfaces, PAGE, 80, 24);
        surfaces.addAll(BUTTONS.surfaces());
        surfaces.addAll(SLIDERS.surfaces());
        WorldUiDefinitionRegistry.GLOBAL.register(new WorldUiDefinition(
            DEFINITION_ID, surfaces));
        BUTTONS.register();
        SLIDERS.register();
        registered = true;
    }

    private static WorldUiButtonSet<ItemVendingMachineBlockEntity> createButtons() {
        var builder = WorldUiButtonSet.builder(DEFINITION_ID,
            ItemVendingMachineBlockEntity.class);
        PREVIOUS.install(builder, id("item_vending_machine/previous_offer"),
            (context, machine) -> result(machine.changeOffer(-1)));
        NEXT.install(builder, id("item_vending_machine/next_offer"),
            (context, machine) -> result(machine.changeOffer(1)));
        BUY.install(builder, id("item_vending_machine/buy"),
            (context, machine) -> result(machine.purchaseSelected(
                context.player())));
        return builder.build();
    }

    private static WorldUiSliderSet<ItemVendingMachineBlockEntity> createSliders() {
        var builder = WorldUiSliderSet.builder(DEFINITION_ID,
            ItemVendingMachineBlockEntity.class);
        QUANTITY.install(builder, id("item_vending_machine/quantity"),
            machine -> machine.purchaseQuantity(),
            (player, machine, value) -> machine.setPurchaseQuantity(
                (int)Math.round(value)));
        return builder.build();
    }

    private static List<String> rowIds(String prefix) {
        return java.util.stream.IntStream.range(0, 5)
            .mapToObj(index -> prefix + index).toList();
    }

    private static void add(List<WorldUiSurfaceDefinition> surfaces, String id,
                            int width, int height) {
        surfaces.add(WorldUiSurfaceDefinition.overlay(id, width, height));
    }

    private static WorldUiActionResult result(boolean success) {
        return success ? WorldUiActionResult.success()
            : WorldUiActionResult.rejected();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, path);
    }

    private ItemVendingMachineWorldUi() {
    }
}
