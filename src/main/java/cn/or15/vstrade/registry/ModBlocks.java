package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.block.CargoDockingConnectorBlock;
import cn.or15.vstrade.block.CargoDockingPortBlock;
import cn.or15.vstrade.block.CargoSpawnerBlock;
import cn.or15.vstrade.block.CargoTemplateBlock;
import cn.or15.vstrade.block.ShipIdentifierBlock;
import cn.or15.vstrade.block.ShipVelocityBlock;
import cn.or15.vstrade.block.ShippingTerminalBlock;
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

    public static final DeferredHolder<Block, Block> SELL_TERMINAL =
        BLOCKS.register("sell_terminal", ShipIdentifierBlock::new);

    public static final DeferredHolder<Block, Block> SHIPPING_TERMINAL =
        BLOCKS.register("shipping_terminal", ShippingTerminalBlock::new);

    public static final DeferredHolder<Block, Block> SHIP_VELOCITY =
        BLOCKS.register("ship_velocity", ShipVelocityBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_DOCKING_PORT =
        BLOCKS.register("cargo_docking_port", CargoDockingPortBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_DOCKING_CONNECTOR =
        BLOCKS.register("cargo_docking_connector", CargoDockingConnectorBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_BLACK =
        BLOCKS.register("cargo_block_black", () -> new CargoTemplateBlock(MapColor.COLOR_BLACK));

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_WHITE =
        BLOCKS.register("cargo_block_white", () -> new CargoTemplateBlock(MapColor.SNOW));

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_RED =
        BLOCKS.register("cargo_block_red", () -> new CargoTemplateBlock(MapColor.COLOR_RED));

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_ORANGE =
        BLOCKS.register("cargo_block_orange", () -> new CargoTemplateBlock(MapColor.COLOR_ORANGE));

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_YELLOW =
        BLOCKS.register("cargo_block_yellow", () -> new CargoTemplateBlock(MapColor.COLOR_YELLOW));

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_LIME =
        BLOCKS.register("cargo_block_lime", () -> new CargoTemplateBlock(MapColor.COLOR_LIGHT_GREEN));

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_GREEN =
        BLOCKS.register("cargo_block_green", () -> new CargoTemplateBlock(MapColor.COLOR_GREEN));

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_BLUE =
        BLOCKS.register("cargo_block_blue", () -> new CargoTemplateBlock(MapColor.COLOR_BLUE));

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_LIGHT_BLUE =
        BLOCKS.register("cargo_block_light_blue", () -> new CargoTemplateBlock(MapColor.COLOR_LIGHT_BLUE));

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_1PK =
        BLOCKS.register("ballast_block_1pk", () -> new CargoTemplateBlock(MapColor.COLOR_BLACK));

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_2PK =
        BLOCKS.register("ballast_block_2pk", () -> new CargoTemplateBlock(MapColor.COLOR_BLACK));

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_3PK =
        BLOCKS.register("ballast_block_3pk", () -> new CargoTemplateBlock(MapColor.COLOR_BLACK));

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_4PK =
        BLOCKS.register("ballast_block_4pk", () -> new CargoTemplateBlock(MapColor.COLOR_BLACK));

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_5PK =
        BLOCKS.register("ballast_block_5pk", () -> new CargoTemplateBlock(MapColor.COLOR_BLACK));

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_6PK =
        BLOCKS.register("ballast_block_6pk", () -> new CargoTemplateBlock(MapColor.COLOR_BLACK));

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_7PK =
        BLOCKS.register("ballast_block_7pk", () -> new CargoTemplateBlock(MapColor.COLOR_BLACK));

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_8PK =
        BLOCKS.register("ballast_block_8pk", () -> new CargoTemplateBlock(MapColor.COLOR_BLACK));

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_9PK =
        BLOCKS.register("ballast_block_9pk", () -> new CargoTemplateBlock(MapColor.COLOR_BLACK));

    public static final DeferredHolder<Block, Block> BALLAST_BLOCK_10PK =
        BLOCKS.register("ballast_block_10pk", () -> new CargoTemplateBlock(MapColor.COLOR_BLACK));

    private ModBlocks() {
    }
}

