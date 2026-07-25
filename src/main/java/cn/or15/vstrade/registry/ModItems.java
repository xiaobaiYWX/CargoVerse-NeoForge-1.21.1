package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.item.CargoInfoItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.LinkedHashMap;
import java.util.Map;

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

    public static final DeferredHolder<Item, Item> CARGO_MASS_PLACEHOLDER =
        registerBlockItem("cargo_mass_placeholder", ModBlocks.CARGO_MASS_PLACEHOLDER);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_MARKER =
        registerBlockItem("ballast_block_marker", ModBlocks.BALLAST_BLOCK_MARKER);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_5KPS =
        registerBlockItem("ballast_block_5kps", ModBlocks.BALLAST_BLOCK_5KPS);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_10KPS =
        registerBlockItem("ballast_block_10kps", ModBlocks.BALLAST_BLOCK_10KPS);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_15KPS =
        registerBlockItem("ballast_block_15kps", ModBlocks.BALLAST_BLOCK_15KPS);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_20KPS =
        registerBlockItem("ballast_block_20kps", ModBlocks.BALLAST_BLOCK_20KPS);

    public static final DeferredHolder<Item, Item> BALLAST_BLOCK_25KPS =
        registerBlockItem("ballast_block_25kps", ModBlocks.BALLAST_BLOCK_25KPS);

    public static final Map<String, DeferredHolder<Item, Item>> DECALS = registerDecalItems();
    public static final DeferredHolder<Item, Item> CARGO_TYPE_DECAL_MARKER = registerBlockItem("cargo_type_decal_marker", ModBlocks.CARGO_TYPE_DECAL_MARKER);
    public static final DeferredHolder<Item, Item> AFFIX_DECAL_MARKER = registerBlockItem("affix_decal_marker", ModBlocks.AFFIX_DECAL_MARKER);

    public static final DeferredHolder<Item, Item> CARGO_INFO =
        ITEMS.register("cargo_info", () -> new CargoInfoItem(new Item.Properties().stacksTo(1)));

    private static DeferredHolder<Item, Item> registerBlockItem(String id, DeferredHolder<Block, Block> block) {
        return ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private static Map<String, DeferredHolder<Item, Item>> registerDecalItems() {
        Map<String, DeferredHolder<Item, Item>> decals = new LinkedHashMap<>();
        ModBlocks.DECALS.forEach((type, block) -> decals.put(type, registerBlockItem("decal_" + type, block)));
        return Map.copyOf(decals);
    }

    private ModItems() {
    }
}

