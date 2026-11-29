package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Display order and section ownership for the CargoVerse creative tab. */
public enum CreativeTabSections {
    SHIPPING("shipping", CreativeTabSections::shipping),
    NATURAL_TRADE("natural_trade", CreativeTabSections::naturalTrade),
    PLAYER_LOGISTICS("player_logistics", CreativeTabSections::playerLogistics),
    MATERIALS("materials", CreativeTabSections::materials),
    DECORATION("decoration", CreativeTabSections::decoration),
    ADMINISTRATION("administration", CreativeTabSections::administration);

    private static Map<Item, CreativeTabSections> sectionsByItem = Map.of();
    private final String id;
    private final Consumer<CreativeModeTab.Output> contents;

    CreativeTabSections(String id, Consumer<CreativeModeTab.Output> contents) {
        this.id = id;
        this.contents = contents;
    }

    public Component title() {
        return Component.translatable("itemGroup.cargoverse.section." + id);
    }

    public static CreativeTabSections sectionOf(ItemStack stack) {
        return sectionsByItem.get(stack.getItem());
    }

    static void addItems(CreativeModeTab.Output output) {
        Map<Item, CreativeTabSections> sections = new HashMap<>();
        for (var section : values()) {
            section.contents.accept((stack, visibility) -> {
                sections.put(stack.getItem(), section);
                output.accept(stack, visibility);
            });
        }
        sectionsByItem = Map.copyOf(sections);
    }

    private static void shipping(CreativeModeTab.Output output) {
        output.accept(ModItems.PLAYER_SHIPPING_PROFILE.get());
        output.accept(ModItems.CARGO_INFORMATION_PDA.get());
        output.accept(ModItems.VOID_SETTLEMENT_UNIT.get());
        ItemStack fullSettlementUnit = new ItemStack(ModItems.VOID_SETTLEMENT_UNIT.get());
        VoidSettlementUnitItem.setBalance(fullSettlementUnit, VoidSettlementUnitItem.MAX_BALANCE);
        output.accept(fullSettlementUnit);
        output.accept(ModItems.ASSEMBLY_CORE.get());
        output.accept(ModItems.CARGO_BUILDER.get());
        output.accept(ModItems.CARGO_BLUEPRINT.get());
        output.accept(ModItems.CARGO_DOCKING_CONNECTOR.get());
        output.accept(ModItems.CARGO_DOCKING_PORT.get());
        output.accept(ModItems.NAVIGATION_GUIDE.get());
        output.accept(ModItems.VEHICLE_INSTRUMENT_BASE.get());
        output.accept(ModItems.VEHICLE_COMPASS.get());
        output.accept(ModItems.VEHICLE_ATTITUDE_INDICATOR.get());
        output.accept(ModItems.VEHICLE_VERTICAL_SPEED_INDICATOR.get());
        output.accept(ModItems.VEHICLE_TRACK_DEVIATION_INDICATOR.get());
        output.accept(ModItems.VEHICLE_ALTIMETER.get());
        output.accept(ModItems.VEHICLE_SPEEDOMETER_MPS.get());
        output.accept(ModItems.VEHICLE_SPEEDOMETER_KPH.get());
        output.accept(ModItems.VEHICLE_SPEEDOMETER_KNOTS.get());
        output.accept(ModItems.VEHICLE_BAROMETER.get());
        output.accept(ModItems.MASS_TRIM_BLOCK.get());
        output.accept(ModItems.CARGO_RAIL.get());
        output.accept(ModItems.CARGO_RAIL_INTERFACE.get());
        output.accept(ModItems.CARGO_RAIL_STOP.get());
    }

    private static void naturalTrade(CreativeModeTab.Output output) {
        output.accept(ModItems.TRADE_POINT_INFORMATION_CABINET.get());
        output.accept(ModItems.LICENSE_REGISTRATION_TERMINAL_PLACEHOLDER.get());
        output.accept(ModItems.CONTAINER_LOADER.get());
        output.accept(ModItems.CARGO_UNLOADER.get());
        output.accept(ModItems.CONTAINER_LOADING_POINT.get());
        output.accept(ModItems.CONTAINER_UNLOADING_POINT.get());
        output.accept(ModItems.MATERIAL_SUPPLY_TERMINAL.get());
        output.accept(ModItems.CARGO_MANUFACTURING_PLATFORM.get());
        output.accept(ModItems.ITEM_VENDING_MACHINE.get());
        output.accept(ModItems.TRADE_POINT_PROSPERITY_PANEL.get());
        output.accept(ModItems.TRADE_POINT_COMMODITY_PANEL.get());
        output.accept(ModItems.WAREHOUSE_INPUT_INFORMATION_CABINET.get());
        output.accept(ModItems.WAREHOUSE_OUTPUT_INFORMATION_CABINET.get());
    }

    private static void playerLogistics(CreativeModeTab.Output output) {
        output.accept(ModItems.PLAYER_TRADE_POINT.get());
        output.accept(ModItems.PLAYER_CONTAINER_LOADER.get());
        output.accept(ModItems.PLAYER_CARGO_UNLOADER.get());
        output.accept(ModItems.PLAYER_WAREHOUSE_INFORMATION_CABINET.get());
        output.accept(ModItems.PLAYER_TRADE_BEACON.get());
        output.accept(ModItems.PLAYER_TRADE_LOGISTICS_TUNNEL.get());
        output.accept(ModItems.LOGISTICS_TUNNEL_ENTRANCE.get());
        output.accept(ModItems.TUNNEL_LINKER.get());
        output.accept(ModItems.AUTOMATIC_CARGO_LOADER.get());
        output.accept(ModItems.AUTOMATIC_CARGO_UNLOADER.get());
        output.accept(ModItems.ENCLOSURE_CORE.get());
        output.accept(ModItems.ENCLOSURE_FENCE.get());
    }

    private static void materials(CreativeModeTab.Output output) {
        ModItems.INDUSTRY_MATERIALS.forEach(material -> output.accept(material.get()));
        output.accept(ModItems.INDUSTRIAL_SEALANT_BUCKET.get());
        ModFluids.PROCESS_LIQUIDS.forEach(liquid -> output.accept(liquid.bucket()));
    }

    private static void decoration(CreativeModeTab.Output output) {
        for (var block : List.of(
            ModItems.CARGO_BLOCK_WHITE, ModItems.CARGO_BLOCK_ORANGE, ModItems.CARGO_BLOCK_MAGENTA,
            ModItems.CARGO_BLOCK_LIGHT_BLUE, ModItems.CARGO_BLOCK_YELLOW, ModItems.CARGO_BLOCK_LIME,
            ModItems.CARGO_BLOCK_PINK, ModItems.CARGO_BLOCK_GRAY, ModItems.CARGO_BLOCK_LIGHT_GRAY,
            ModItems.CARGO_BLOCK_CYAN, ModItems.CARGO_BLOCK_PURPLE, ModItems.CARGO_BLOCK_BLUE,
            ModItems.CARGO_BLOCK_BROWN, ModItems.CARGO_BLOCK_GREEN, ModItems.CARGO_BLOCK_RED,
            ModItems.CARGO_BLOCK_BLACK)) {
            output.accept(block.get());
        }
        for (DyeColor color : DyeColor.values()) output.accept(ModItems.CARGO_PERFORATED_PLATES.get(color).get());
        for (DyeColor color : DyeColor.values()) output.accept(ModItems.CARGO_PERFORATED_SHELVES.get(color).get());
        ModBlocks.MANUFACTURER_DECAL_TYPES.forEach(type -> output.accept(ModItems.DECALS.get(type).get()));
        ModBlocks.MANUFACTURER_LETTER_DECAL_TYPES.forEach(type -> output.accept(ModItems.DECALS.get(type).get()));
        ModBlocks.DECAL_TYPES.forEach(type -> output.accept(ModItems.DECALS.get(type).get()));
        ModBlocks.WARNING_DECAL_TYPES.forEach(type -> output.accept(ModItems.DECALS.get(type).get()));
    }

    private static void administration(CreativeModeTab.Output output) {
        output.accept(ModItems.CARGO_BLUEPRINT_PRINTER.get());
        output.accept(ModItems.FOUNDATION_EXTENSION_MARKER.get());
        output.accept(ModItems.FOUNDATION_FILL_MARKER.get());
        output.accept(ModItems.CARGO_MASS_PLACEHOLDER.get());
        output.accept(ModItems.CARGO_CLASS_DECAL_MARKER.get());
        output.accept(ModItems.AFFIX_DECAL_MARKER.get());
    }
}
