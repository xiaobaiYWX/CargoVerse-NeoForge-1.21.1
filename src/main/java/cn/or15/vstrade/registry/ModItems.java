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

    public static final DeferredHolder<Item, Item> BUY_TERMINAL =
        ITEMS.register("buy_terminal", () -> new BlockItem(ModBlocks.BUY_TERMINAL.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> SELL_TERMINAL =
        ITEMS.register("sell_terminal", () -> new BlockItem(ModBlocks.SELL_TERMINAL.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> SHIPPING_TERMINAL =
        ITEMS.register("shipping_terminal", () -> new BlockItem(ModBlocks.SHIPPING_TERMINAL.get(), new Item.Properties()));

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

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_1PK =
        ITEMS.register("ballast_block_1pk", () -> new BlockItem(ModBlocks.BALLAST_BLOCK_1PK.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_2PK =
        ITEMS.register("ballast_block_2pk", () -> new BlockItem(ModBlocks.BALLAST_BLOCK_2PK.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_3PK =
        ITEMS.register("ballast_block_3pk", () -> new BlockItem(ModBlocks.BALLAST_BLOCK_3PK.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_4PK =
        ITEMS.register("ballast_block_4pk", () -> new BlockItem(ModBlocks.BALLAST_BLOCK_4PK.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_5PK =
        ITEMS.register("ballast_block_5pk", () -> new BlockItem(ModBlocks.BALLAST_BLOCK_5PK.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_6PK =
        ITEMS.register("ballast_block_6pk", () -> new BlockItem(ModBlocks.BALLAST_BLOCK_6PK.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_7PK =
        ITEMS.register("ballast_block_7pk", () -> new BlockItem(ModBlocks.BALLAST_BLOCK_7PK.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_8PK =
        ITEMS.register("ballast_block_8pk", () -> new BlockItem(ModBlocks.BALLAST_BLOCK_8PK.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_9PK =
        ITEMS.register("ballast_block_9pk", () -> new BlockItem(ModBlocks.BALLAST_BLOCK_9PK.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_10PK =
        ITEMS.register("ballast_block_10pk", () -> new BlockItem(ModBlocks.BALLAST_BLOCK_10PK.get(), new Item.Properties()));

    public static final DeferredHolder<Item, Item> CARGO_INFO =
        ITEMS.register("cargo_info", () -> new CargoInfoItem(new Item.Properties().stacksTo(1)));

    private ModItems() {
    }
}

