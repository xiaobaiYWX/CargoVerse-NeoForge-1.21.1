package cn.or15.vstrade.registry;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.blockentity.CargoDockingPortBlockEntity;
import cn.or15.vstrade.blockentity.CargoSpawnerBlockEntity;
import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import cn.or15.vstrade.blockentity.ShipVelocityBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, VsKubeBridgeMod.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CargoSpawnerBlockEntity>> CARGO_SPAWNER =
        BLOCK_ENTITY_TYPES.register(
            "cargo_spawner",
            () -> BlockEntityType.Builder.of(CargoSpawnerBlockEntity::new, ModBlocks.CARGO_SPAWNER.get()).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShipIdentifierBlockEntity>> SHIP_IDENTIFIER =
        BLOCK_ENTITY_TYPES.register(
            "ship_identifier",
            () -> BlockEntityType.Builder.of(ShipIdentifierBlockEntity::new, ModBlocks.SHIP_IDENTIFIER.get()).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShipVelocityBlockEntity>> SHIP_VELOCITY =
        BLOCK_ENTITY_TYPES.register(
            "ship_velocity",
            () -> BlockEntityType.Builder.of(ShipVelocityBlockEntity::new, ModBlocks.SHIP_VELOCITY.get()).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CargoDockingPortBlockEntity>> CARGO_DOCKING_PORT =
        BLOCK_ENTITY_TYPES.register(
            "cargo_docking_port",
            () -> BlockEntityType.Builder.of(
                CargoDockingPortBlockEntity::new,
                ModBlocks.CARGO_DOCKING_PORT.get(),
                ModBlocks.CARGO_DOCKING_CONNECTOR.get()
            ).build(null)
        );

    private ModBlockEntities() {
    }
}
