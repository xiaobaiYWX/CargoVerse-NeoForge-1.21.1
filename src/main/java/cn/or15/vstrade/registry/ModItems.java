package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.item.CargoInfoItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(Registries.ITEM, VsKubeBridgeMod.MOD_ID);

    public static final DeferredHolder<Item, Item> CARGO_SPAWNER =
        ITEMS.register("cargo_spawner", () -> new BlockItem(ModBlocks.CARGO_SPAWNER.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> SHIP_IDENTIFIER =
        ITEMS.register("ship_identifier", () -> new BlockItem(ModBlocks.SHIP_IDENTIFIER.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> SHIP_VELOCITY =
        ITEMS.register("ship_velocity", () -> new BlockItem(ModBlocks.SHIP_VELOCITY.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> CARGO_DOCKING_PORT =
        ITEMS.register("cargo_docking_port", () -> new BlockItem(ModBlocks.CARGO_DOCKING_PORT.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> CARGO_DOCKING_CONNECTOR =
        ITEMS.register("cargo_docking_connector", () -> new BlockItem(ModBlocks.CARGO_DOCKING_CONNECTOR.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_BLACK =
        ITEMS.register("cargo_block_black", () -> new BlockItem(ModBlocks.CARGO_BLOCK_BLACK.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_WHITE =
        ITEMS.register("cargo_block_white", () -> new BlockItem(ModBlocks.CARGO_BLOCK_WHITE.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_RED =
        ITEMS.register("cargo_block_red", () -> new BlockItem(ModBlocks.CARGO_BLOCK_RED.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_ORANGE =
        ITEMS.register("cargo_block_orange", () -> new BlockItem(ModBlocks.CARGO_BLOCK_ORANGE.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_YELLOW =
        ITEMS.register("cargo_block_yellow", () -> new BlockItem(ModBlocks.CARGO_BLOCK_YELLOW.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_LIME =
        ITEMS.register("cargo_block_lime", () -> new BlockItem(ModBlocks.CARGO_BLOCK_LIME.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_GREEN =
        ITEMS.register("cargo_block_green", () -> new BlockItem(ModBlocks.CARGO_BLOCK_GREEN.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_BLUE =
        ITEMS.register("cargo_block_blue", () -> new BlockItem(ModBlocks.CARGO_BLOCK_BLUE.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_LIGHT_BLUE =
        ITEMS.register("cargo_block_light_blue", () -> new BlockItem(ModBlocks.CARGO_BLOCK_LIGHT_BLUE.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> CARGO_INFO =
        ITEMS.register("cargo_info", () -> new CargoInfoItem(new Item.Properties().stacksTo(1)));

    private ModItems() {
    }
}
