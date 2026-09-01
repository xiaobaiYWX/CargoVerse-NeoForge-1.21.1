package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.CargoDockingPortBlockEntity;
import cn.or15.cargoverse.blockentity.CargoHandlingTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.CargoMassPlaceholderBlockEntity;
import cn.or15.cargoverse.blockentity.CargoSpawnerBlockEntity;
import cn.or15.cargoverse.blockentity.ShipIdentifierBlockEntity;
import cn.or15.cargoverse.blockentity.ShipVelocityBlockEntity;
import cn.or15.cargoverse.blockentity.ShopTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.ShippingTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.FreightMagnetBlockEntity;
import cn.or15.cargoverse.blockentity.CargoRailBlockEntity;
import cn.or15.cargoverse.blockentity.RotaryDockingConnectorBlockEntity;
import cn.or15.cargoverse.blockentity.HeavyConnectionPointBlockEntity;
import cn.or15.cargoverse.blockentity.TradeMapTableBlockEntity;
import cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity;
import cn.or15.cargoverse.blockentity.InstrumentTestBlockEntity;
import cn.or15.cargoverse.blockentity.ProductionLineTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointInformationCabinetBlockEntity;
import cn.or15.cargoverse.blockentity.WarehouseInformationCabinetBlockEntity;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CargoVerseMod.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CargoSpawnerBlockEntity>> CARGO_ASSEMBLY_TERMINAL =
        BLOCK_ENTITY_TYPES.register(
            "cargo_assembly_terminal",
            () -> BlockEntityType.Builder.of(CargoSpawnerBlockEntity::new,
                ModBlocks.CARGO_ASSEMBLY_TERMINAL.get()).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TradeMapTableBlockEntity>> TRADE_MAP_TABLE =
        BLOCK_ENTITY_TYPES.register(
            "trade_map_table",
            () -> BlockEntityType.Builder.of(
                TradeMapTableBlockEntity::new,
                ModBlocks.TRADE_MAP_TABLE.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NavigationMarkBlockEntity>> NAVIGATION_MARK =
        BLOCK_ENTITY_TYPES.register(
            "navigation_mark",
            () -> BlockEntityType.Builder.of(
                NavigationMarkBlockEntity::new,
                ModBlocks.NAVIGATION_MARK.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InstrumentTestBlockEntity>> INSTRUMENT_TEST =
        BLOCK_ENTITY_TYPES.register(
            "instrument_test",
            () -> BlockEntityType.Builder.of(
                InstrumentTestBlockEntity::new,
                ModBlocks.INSTRUMENT_TEST_BLOCK.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProductionLineTerminalBlockEntity>> PRODUCTION_LINE_TERMINAL =
        BLOCK_ENTITY_TYPES.register(
            "production_line_terminal",
            () -> BlockEntityType.Builder.of(
                ProductionLineTerminalBlockEntity::new,
                ModBlocks.PRODUCTION_LINE_TERMINAL.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<TradePointInformationCabinetBlockEntity>>
        TRADE_POINT_INFORMATION_CABINET = BLOCK_ENTITY_TYPES.register(
            "trade_point_information_cabinet",
            () -> BlockEntityType.Builder.of(
                TradePointInformationCabinetBlockEntity::new,
                ModBlocks.TRADE_POINT_INFORMATION_CABINET.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<WarehouseInformationCabinetBlockEntity>>
        WAREHOUSE_INFORMATION_CABINET = BLOCK_ENTITY_TYPES.register(
            "warehouse_information_cabinet",
            () -> BlockEntityType.Builder.of(
                WarehouseInformationCabinetBlockEntity::new,
                ModBlocks.WAREHOUSE_INFORMATION_CABINET.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<ContainerLoaderBlockEntity>> CONTAINER_LOADER =
        BLOCK_ENTITY_TYPES.register(
            "container_loader",
            () -> BlockEntityType.Builder.of(
                ContainerLoaderBlockEntity::new,
                ModBlocks.CONTAINER_LOADER.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<CargoUnloaderBlockEntity>> CARGO_UNLOADER =
        BLOCK_ENTITY_TYPES.register(
            "cargo_unloader",
            () -> BlockEntityType.Builder.of(
                CargoUnloaderBlockEntity::new,
                ModBlocks.CARGO_UNLOADER.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TradePointTerminalBlockEntity>> TRADE_POINT_TERMINAL =
        BLOCK_ENTITY_TYPES.register(
            "trade_point_terminal",
            () -> BlockEntityType.Builder.of(TradePointTerminalBlockEntity::new, ModBlocks.TRADE_POINT_TERMINAL.get()).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShipIdentifierBlockEntity>> SELL_TERMINAL =
        BLOCK_ENTITY_TYPES.register(
            "sell_terminal",
            () -> BlockEntityType.Builder.of(ShipIdentifierBlockEntity::new, ModBlocks.SELL_TERMINAL.get()).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShippingTerminalBlockEntity>> SHIPPING_TERMINAL =
        BLOCK_ENTITY_TYPES.register(
            "shipping_terminal",
            () -> BlockEntityType.Builder.of(ShippingTerminalBlockEntity::new, ModBlocks.SHIPPING_TERMINAL.get()).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CargoHandlingTerminalBlockEntity>> CARGO_HANDLING_TERMINAL =
        BLOCK_ENTITY_TYPES.register(
            "cargo_handling_terminal",
            () -> BlockEntityType.Builder.of(CargoHandlingTerminalBlockEntity::new,
                ModBlocks.CARGO_HANDLING_TERMINAL.get()).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShopTerminalBlockEntity>> SHOP_TERMINAL =
        BLOCK_ENTITY_TYPES.register(
            "shop_terminal",
            () -> BlockEntityType.Builder.of(ShopTerminalBlockEntity::new, ModBlocks.SHOP_TERMINAL.get()).build(null)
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

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RotaryDockingConnectorBlockEntity>> HEAVY_DOCKING_INTERFACE =
        BLOCK_ENTITY_TYPES.register(
            "heavy_docking_interface",
            () -> BlockEntityType.Builder.of(
                RotaryDockingConnectorBlockEntity::new,
                ModBlocks.HEAVY_DOCKING_INTERFACE.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HeavyConnectionPointBlockEntity>> HEAVY_CONNECTION_POINT =
        BLOCK_ENTITY_TYPES.register(
            "heavy_connection_point",
            () -> BlockEntityType.Builder.of(
                HeavyConnectionPointBlockEntity::new,
                ModBlocks.HEAVY_CONNECTION_POINT.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CargoMassPlaceholderBlockEntity>> CARGO_MASS_PLACEHOLDER =
        BLOCK_ENTITY_TYPES.register(
            "cargo_mass_placeholder",
            () -> BlockEntityType.Builder.of(
                CargoMassPlaceholderBlockEntity::new,
                ModBlocks.CARGO_MASS_PLACEHOLDER.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FreightMagnetBlockEntity>> FREIGHT_MAGNET =
        BLOCK_ENTITY_TYPES.register(
            "freight_magnet",
            () -> BlockEntityType.Builder.of(
                FreightMagnetBlockEntity::new,
                ModBlocks.FREIGHT_ELECTROMAGNET.get(),
                ModBlocks.MAGNETIC_BOARD.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CargoRailBlockEntity>> CARGO_RAIL =
        BLOCK_ENTITY_TYPES.register(
            "cargo_rail",
            () -> BlockEntityType.Builder.of(
                CargoRailBlockEntity::new,
                ModBlocks.CARGO_RAIL.get(),
                ModBlocks.CARGO_RAIL_INTERFACE.get()
            ).build(null)
        );

    private ModBlockEntities() {
    }
}

