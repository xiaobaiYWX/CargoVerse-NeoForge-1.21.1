package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.blockentity.CargoConnectorBlockEntity;
import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.blockentity.ShipConnectorBlockEntity;
import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import cn.or15.vstrade.blockentity.ShipVelocityBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.ForgeRegistries;
import net.neoforged.neoforge.registries.RegistryObject;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
        DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, VsKubeBridgeMod.MOD_ID);

    public static final RegistryObject<BlockEntityType<CargoSpawnerBlockEntity>> CARGO_SPAWNER =
        BLOCK_ENTITY_TYPES.register(
            "cargo_spawner",
            () -> BlockEntityType.Builder.of(CargoSpawnerBlockEntity::new, ModBlocks.CARGO_SPAWNER.get()).build(null)
        );

    public static final RegistryObject<BlockEntityType<ShipIdentifierBlockEntity>> SHIP_IDENTIFIER =
        BLOCK_ENTITY_TYPES.register(
            "ship_identifier",
            () -> BlockEntityType.Builder.of(ShipIdentifierBlockEntity::new, ModBlocks.SHIP_IDENTIFIER.get()).build(null)
        );

    public static final RegistryObject<BlockEntityType<ShipVelocityBlockEntity>> SHIP_VELOCITY =
        BLOCK_ENTITY_TYPES.register(
            "ship_velocity",
            () -> BlockEntityType.Builder.of(ShipVelocityBlockEntity::new, ModBlocks.SHIP_VELOCITY.get()).build(null)
        );

    public static final RegistryObject<BlockEntityType<ShipConnectorBlockEntity>> SHIP_CONNECTOR =
        BLOCK_ENTITY_TYPES.register(
            "ship_connector",
            () -> BlockEntityType.Builder.of(ShipConnectorBlockEntity::new, ModBlocks.SHIP_CONNECTOR.get()).build(null)
        );

    public static final RegistryObject<BlockEntityType<CargoConnectorBlockEntity>> CARGO_CONNECTOR =
        BLOCK_ENTITY_TYPES.register(
            "cargo_connector",
            () -> BlockEntityType.Builder.of(CargoConnectorBlockEntity::new, ModBlocks.CARGO_CONNECTOR.get()).build(null)
        );

    private ModBlockEntities() {
    }
}
