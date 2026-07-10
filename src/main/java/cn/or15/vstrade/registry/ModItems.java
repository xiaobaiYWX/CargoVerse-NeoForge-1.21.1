package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.item.CargoInfoItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(Registries.ITEM, VsKubeBridgeMod.MOD_ID);

    public static final DeferredHolder<Item, Item> BUY_TERMINAL =
        registerBlockItem("buy_terminal", ModBlocks.BUY_TERMINAL);

    public static final DeferredHolder<Item, Item> TRADE_POINT_TERMINAL =
        registerBlockItem("trade_point_terminal", ModBlocks.TRADE_POINT_TERMINAL);

    public static final DeferredHolder<Item, Item> SELL_TERMINAL =
        registerBlockItem("sell_terminal", ModBlocks.SELL_TERMINAL);

    public static final DeferredHolder<Item, Item> SHIPPING_TERMINAL =
        registerBlockItem("shipping_terminal", ModBlocks.SHIPPING_TERMINAL);

    public static final DeferredHolder<Item, Item> SHOP_TERMINAL =
        registerBlockItem("shop_terminal", ModBlocks.SHOP_TERMINAL);

    public static final DeferredHolder<Item, Item> SHIP_VELOCITY =
        registerBlockItem("ship_velocity", ModBlocks.SHIP_VELOCITY);

    public static final DeferredHolder<Item, Item> CARGO_DOCKING_PORT =
        registerBlockItem("cargo_docking_port", ModBlocks.CARGO_DOCKING_PORT);

    public static final DeferredHolder<Item, Item> CARGO_DOCKING_CONNECTOR =
        registerBlockItem("cargo_docking_connector", ModBlocks.CARGO_DOCKING_CONNECTOR);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_BLACK =
        registerBlockItem("cargo_block_black", ModBlocks.CARGO_BLOCK_BLACK);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_WHITE =
        registerBlockItem("cargo_block_white", ModBlocks.CARGO_BLOCK_WHITE);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_RED =
        registerBlockItem("cargo_block_red", ModBlocks.CARGO_BLOCK_RED);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_ORANGE =
        registerBlockItem("cargo_block_orange", ModBlocks.CARGO_BLOCK_ORANGE);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_YELLOW =
        registerBlockItem("cargo_block_yellow", ModBlocks.CARGO_BLOCK_YELLOW);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_LIME =
        registerBlockItem("cargo_block_lime", ModBlocks.CARGO_BLOCK_LIME);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_GREEN =
        registerBlockItem("cargo_block_green", ModBlocks.CARGO_BLOCK_GREEN);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_BLUE =
        registerBlockItem("cargo_block_blue", ModBlocks.CARGO_BLOCK_BLUE);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_LIGHT_BLUE =
        registerBlockItem("cargo_block_light_blue", ModBlocks.CARGO_BLOCK_LIGHT_BLUE);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_1PK =
        registerBlockItem("ballast_block_1pk", ModBlocks.BALLAST_BLOCK_1PK);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_2PK =
        registerBlockItem("ballast_block_2pk", ModBlocks.BALLAST_BLOCK_2PK);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_3PK =
        registerBlockItem("ballast_block_3pk", ModBlocks.BALLAST_BLOCK_3PK);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_4PK =
        registerBlockItem("ballast_block_4pk", ModBlocks.BALLAST_BLOCK_4PK);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_5PK =
        registerBlockItem("ballast_block_5pk", ModBlocks.BALLAST_BLOCK_5PK);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_6PK =
        registerBlockItem("ballast_block_6pk", ModBlocks.BALLAST_BLOCK_6PK);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_7PK =
        registerBlockItem("ballast_block_7pk", ModBlocks.BALLAST_BLOCK_7PK);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_8PK =
        registerBlockItem("ballast_block_8pk", ModBlocks.BALLAST_BLOCK_8PK);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_9PK =
        registerBlockItem("ballast_block_9pk", ModBlocks.BALLAST_BLOCK_9PK);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_10PK =
        registerBlockItem("ballast_block_10pk", ModBlocks.BALLAST_BLOCK_10PK);

    public static final DeferredHolder<Item, Item> CARGO_INFO =
        ITEMS.register("cargo_info", () -> new CargoInfoItem(new Item.Properties().stacksTo(1)));

    private static DeferredHolder<Item, Item> registerBlockItem(String id, DeferredHolder<Block, Block> block) {
        return ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private ModItems() {
    }
}

