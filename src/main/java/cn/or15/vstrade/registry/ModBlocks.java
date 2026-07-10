package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.block.CargoDockingConnectorBlock;
import cn.or15.vstrade.block.CargoDockingPortBlock;
import cn.or15.vstrade.block.CargoSpawnerBlock;
import cn.or15.vstrade.block.CargoTemplateBlock;
import cn.or15.vstrade.block.ShipIdentifierBlock;
import cn.or15.vstrade.block.ShipVelocityBlock;
import cn.or15.vstrade.block.ShopTerminalBlock;
import cn.or15.vstrade.block.ShippingTerminalBlock;
import cn.or15.vstrade.block.TradePointTerminalBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
        DeferredRegister.create(Registries.BLOCK, VsKubeBridgeMod.MOD_ID);

    public static final DeferredHolder<Block, Block> BUY_TERMINAL =
        BLOCKS.register("buy_terminal", CargoSpawnerBlock::new);

    public static final DeferredHolder<Block, Block> TRADE_POINT_TERMINAL =
        BLOCKS.register("trade_point_terminal", TradePointTerminalBlock::new);

    public static final DeferredHolder<Block, Block> SELL_TERMINAL =
        BLOCKS.register("sell_terminal", ShipIdentifierBlock::new);

    public static final DeferredHolder<Block, Block> SHIPPING_TERMINAL =
        BLOCKS.register("shipping_terminal", ShippingTerminalBlock::new);

    public static final DeferredHolder<Block, Block> SHOP_TERMINAL =
        BLOCKS.register("shop_terminal", ShopTerminalBlock::new);

    public static final DeferredHolder<Block, Block> SHIP_VELOCITY =
        BLOCKS.register("ship_velocity", ShipVelocityBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_DOCKING_PORT =
        BLOCKS.register("cargo_docking_port", CargoDockingPortBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_DOCKING_CONNECTOR =
        BLOCKS.register("cargo_docking_connector", CargoDockingConnectorBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_BLACK =
        registerTemplate("cargo_block_black", MapColor.COLOR_BLACK);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_WHITE =
        registerTemplate("cargo_block_white", MapColor.SNOW);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_RED =
        registerTemplate("cargo_block_red", MapColor.COLOR_RED);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_ORANGE =
        registerTemplate("cargo_block_orange", MapColor.COLOR_ORANGE);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_YELLOW =
        registerTemplate("cargo_block_yellow", MapColor.COLOR_YELLOW);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_LIME =
        registerTemplate("cargo_block_lime", MapColor.COLOR_LIGHT_GREEN);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_GREEN =
        registerTemplate("cargo_block_green", MapColor.COLOR_GREEN);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_BLUE =
        registerTemplate("cargo_block_blue", MapColor.COLOR_BLUE);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_LIGHT_BLUE =
        registerTemplate("cargo_block_light_blue", MapColor.COLOR_LIGHT_BLUE);

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_1PK =
        registerTemplate("ballast_block_1pk", MapColor.COLOR_BLACK);

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_2PK =
        registerTemplate("ballast_block_2pk", MapColor.COLOR_BLACK);

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_3PK =
        registerTemplate("ballast_block_3pk", MapColor.COLOR_BLACK);

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_4PK =
        registerTemplate("ballast_block_4pk", MapColor.COLOR_BLACK);

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_5PK =
        registerTemplate("ballast_block_5pk", MapColor.COLOR_BLACK);

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_6PK =
        registerTemplate("ballast_block_6pk", MapColor.COLOR_BLACK);

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_7PK =
        registerTemplate("ballast_block_7pk", MapColor.COLOR_BLACK);

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_8PK =
        registerTemplate("ballast_block_8pk", MapColor.COLOR_BLACK);

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_9PK =
        registerTemplate("ballast_block_9pk", MapColor.COLOR_BLACK);

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_10PK =
        registerTemplate("ballast_block_10pk", MapColor.COLOR_BLACK);

    private static DeferredHolder<Block, Block> registerTemplate(String id, MapColor mapColor) {
        return BLOCKS.register(id, () -> new CargoTemplateBlock(mapColor));
    }

    private ModBlocks() {
    }
}

