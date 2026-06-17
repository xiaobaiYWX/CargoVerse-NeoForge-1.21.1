package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.block.CargoDockingPortBlock;
import cn.or15.vstrade.block.CargoSpawnerBlock;
import cn.or15.vstrade.block.CargoTemplateBlock;
import cn.or15.vstrade.block.ShipIdentifierBlock;
import cn.or15.vstrade.block.ShipVelocityBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
        DeferredRegister.create(Registries.BLOCK, VsKubeBridgeMod.MOD_ID);

    public static final DeferredHolder<Block, Block> CARGO_SPAWNER =
        BLOCKS.register("cargo_spawner", CargoSpawnerBlock::new);

    public static final DeferredHolder<Block, Block> SHIP_IDENTIFIER =
        BLOCKS.register("ship_identifier", ShipIdentifierBlock::new);

    public static final DeferredHolder<Block, Block> SHIP_VELOCITY =
        BLOCKS.register("ship_velocity", ShipVelocityBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_DOCKING_PORT =
        BLOCKS.register("cargo_docking_port", CargoDockingPortBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_BLACK =
        BLOCKS.register("cargo_block_black", () -> new CargoTemplateBlock(MapColor.COLOR_BLACK));

    private ModBlocks() {
    }
}
