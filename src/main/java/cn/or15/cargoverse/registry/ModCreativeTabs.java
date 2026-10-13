package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CargoVerseMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN =
        TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.cargoverse.main"))
            .icon(() -> new ItemStack(ModItems.CARGO_MANUFACTURING_PLATFORM.get()))
            .displayItems((parameters, output) -> {
                output.accept(ModItems.PLAYER_SHIPPING_PROFILE.get());
                output.accept(ModItems.PLAYER_TRADE_POINT_CONNECTOR.get());
                output.accept(ModItems.TRADE_MAP_TABLE.get());
                output.accept(ModItems.NAVIGATION_MARK.get());
                output.accept(ModItems.INSTRUMENT_TEST_BLOCK.get());
                output.accept(ModItems.PRODUCTION_LINE_TERMINAL.get());
                output.accept(ModItems.TRADE_POINT_INFORMATION_CABINET.get());
                output.accept(ModItems.WAREHOUSE_INPUT_INFORMATION_CABINET.get());
                output.accept(ModItems.WAREHOUSE_OUTPUT_INFORMATION_CABINET.get());
                output.accept(ModItems.CONTAINER_LOADER.get());
                output.accept(ModItems.CARGO_UNLOADER.get());
                output.accept(ModItems.CARGO_MANUFACTURING_PLATFORM.get());
                output.accept(ModItems.CONTAINER_LOADING_POINT.get());
                output.accept(ModItems.CONTAINER_UNLOADING_POINT.get());
                output.accept(ModItems.CONTAINER_SPAWN_POINT.get());
                output.accept(ModItems.PLAYER_TRADE_POINT.get());
                output.accept(ModItems.PLAYER_CONTAINER_LOADER.get());
                output.accept(ModItems.PLAYER_CARGO_UNLOADER.get());
                output.accept(ModItems.PLAYER_TRADE_INVENTORY_TERMINAL.get());
                output.accept(ModItems.PLAYER_WAREHOUSE_INFORMATION_CABINET.get());
                output.accept(ModItems.PLAYER_LOADING_AREA_MARKER.get());
                output.accept(ModItems.PLAYER_UNLOADING_AREA_MARKER.get());
                output.accept(ModItems.PLAYER_TRADE_BEACON.get());
                output.accept(ModItems.ITEM_VENDING_MACHINE.get());
                output.accept(ModItems.PORTABLE_TANK.get());
                output.accept(ModItems.FOUNDATION_EXTENSION_MARKER.get());
                output.accept(ModItems.FOUNDATION_FILL_MARKER.get());
                output.accept(ModItems.VOID_MIXTURE_BUCKET.get());
                output.accept(ModItems.VOID_SETTLEMENT_UNIT.get());
                ItemStack fullSettlementUnit = new ItemStack(
                    ModItems.VOID_SETTLEMENT_UNIT.get());
                VoidSettlementUnitItem.setBalance(fullSettlementUnit,
                    VoidSettlementUnitItem.MAX_BALANCE);
                output.accept(fullSettlementUnit);
                output.accept(ModItems.LICENSE_REGISTRATION_TERMINAL_PLACEHOLDER.get());
                output.accept(ModItems.CARGO_MACHINERY_TERMINAL.get());
                output.accept(ModItems.TRADE_POINT_TERMINAL.get());
                output.accept(ModItems.SELL_TERMINAL.get());
                output.accept(ModItems.SHIPPING_TERMINAL.get());
                output.accept(ModItems.SHIP_VELOCITY.get());
                output.accept(ModItems.CARGO_DOCKING_CONNECTOR.get());
                output.accept(ModItems.HEAVY_DOCKING_INTERFACE.get());
                output.accept(ModItems.HEAVY_CONNECTION_POINT.get());
                output.accept(ModItems.CARGO_DOCKING_PORT.get());
                output.accept(ModItems.FREIGHT_ELECTROMAGNET.get());
                output.accept(ModItems.MAGNETIC_BOARD.get());
                output.accept(ModItems.CARGO_RAIL_NODE.get());
                output.accept(ModItems.CARGO_RAIL.get());
                output.accept(ModItems.CARGO_RAIL_INTERFACE.get());
                output.accept(ModItems.CARGO_BLOCK_BLACK.get());
                output.accept(ModItems.CARGO_BLOCK_WHITE.get());
                output.accept(ModItems.CARGO_BLOCK_RED.get());
                output.accept(ModItems.CARGO_BLOCK_ORANGE.get());
                output.accept(ModItems.CARGO_BLOCK_YELLOW.get());
                output.accept(ModItems.CARGO_BLOCK_LIME.get());
                output.accept(ModItems.CARGO_BLOCK_GREEN.get());
                output.accept(ModItems.CARGO_BLOCK_BLUE.get());
                output.accept(ModItems.CARGO_BLOCK_LIGHT_BLUE.get());
                output.accept(ModItems.CARGO_BLOCK_MAGENTA.get());
                output.accept(ModItems.CARGO_BLOCK_PINK.get());
                output.accept(ModItems.CARGO_BLOCK_GRAY.get());
                output.accept(ModItems.CARGO_BLOCK_LIGHT_GRAY.get());
                output.accept(ModItems.CARGO_BLOCK_CYAN.get());
                output.accept(ModItems.CARGO_BLOCK_PURPLE.get());
                output.accept(ModItems.CARGO_BLOCK_BROWN.get());
                output.accept(ModItems.CARGO_MASS_PLACEHOLDER.get());
                for (DyeColor color : DyeColor.values()) {
                    output.accept(ModItems.CARGO_PERFORATED_PLATES.get(color).get());
                }
                for (DyeColor color : DyeColor.values()) {
                    output.accept(ModItems.CARGO_PERFORATED_SHELVES.get(color).get());
                }
                ModBlocks.DECAL_TYPES.forEach(type -> output.accept(ModItems.DECALS.get(type).get()));
                ModBlocks.MANUFACTURER_DECAL_TYPES.forEach(type -> output.accept(ModItems.DECALS.get(type).get()));
                ModBlocks.MANUFACTURER_LETTER_DECAL_TYPES.forEach(type -> output.accept(ModItems.DECALS.get(type).get()));
                ModBlocks.WARNING_DECAL_TYPES.forEach(type -> output.accept(ModItems.DECALS.get(type).get()));
                output.accept(ModItems.CARGO_CLASS_DECAL_MARKER.get());
                output.accept(ModItems.AFFIX_DECAL_MARKER.get());
            })
            .build());

    private ModCreativeTabs() {
    }
}


