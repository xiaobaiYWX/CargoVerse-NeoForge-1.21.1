package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.block.CargoConnectorBlock;
import cn.or15.vstrade.block.CargoSpawnerBlock;
import cn.or15.vstrade.block.ShipConnectorBlock;
import cn.or15.vstrade.block.ShipIdentifierBlock;
import cn.or15.vstrade.block.ShipVelocityBlock;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.ForgeRegistries;
import net.neoforged.neoforge.registries.RegistryObject;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
        DeferredRegister.create(ForgeRegistries.BLOCKS, VsKubeBridgeMod.MOD_ID);

    public static final RegistryObject<Block> CARGO_SPAWNER =
        BLOCKS.register("cargo_spawner", CargoSpawnerBlock::new);

    public static final RegistryObject<Block> SHIP_IDENTIFIER =
        BLOCKS.register("ship_identifier", ShipIdentifierBlock::new);

    public static final RegistryObject<Block> SHIP_VELOCITY =
        BLOCKS.register("ship_velocity", ShipVelocityBlock::new);

    public static final RegistryObject<Block> SHIP_CONNECTOR =
        BLOCKS.register("ship_connector", ShipConnectorBlock::new);

    public static final RegistryObject<Block> CARGO_CONNECTOR =
        BLOCKS.register("cargo_connector", CargoConnectorBlock::new);

    private ModBlocks() {
    }
}
