package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.CargoRailTrolleyBlockEntity;
import cn.or15.cargoverse.blockentity.CargoDockingPortBlockEntity;
import cn.or15.cargoverse.blockentity.CargoMassPlaceholderBlockEntity;
import cn.or15.cargoverse.blockentity.FreightMagnetBlockEntity;
import cn.or15.cargoverse.blockentity.RotaryDockingConnectorBlockEntity;
import cn.or15.cargoverse.blockentity.HeavyConnectionPointBlockEntity;
import cn.or15.cargoverse.blockentity.TradeMapTableBlockEntity;
import cn.or15.cargoverse.blockentity.InstrumentTestBlockEntity;
import cn.or15.cargoverse.blockentity.VehicleInstrumentTestBlockEntity;
import cn.or15.cargoverse.blockentity.VehicleInstrumentBlockEntity;
import cn.or15.cargoverse.blockentity.TradePointInformationCabinetBlockEntity;
import cn.or15.cargoverse.blockentity.WarehouseInformationCabinetBlockEntity;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.blockentity.CargoManufacturingPlatformBlockEntity;
import cn.or15.cargoverse.blockentity.ItemVendingMachineBlockEntity;
import cn.or15.cargoverse.blockentity.CargoLocatorBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradeAreaMarkerBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CargoVerseMod.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<cn.or15.cargoverse.blockentity.CargoBuilderBlockEntity>> CARGO_BUILDER=BLOCK_ENTITY_TYPES.register("cargo_builder",()->BlockEntityType.Builder.of(cn.or15.cargoverse.blockentity.CargoBuilderBlockEntity::new,ModBlocks.CARGO_BUILDER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<cn.or15.cargoverse.blockentity.PlayerBioPackerBlockEntity>> PLAYER_BIO_PACKER = BLOCK_ENTITY_TYPES.register(
        "player_bio_packer", () -> BlockEntityType.Builder.of(cn.or15.cargoverse.blockentity.PlayerBioPackerBlockEntity::new, ModBlocks.PLAYER_BIO_PACKER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity>> NAVIGATION_GUIDE =
        BLOCK_ENTITY_TYPES.register("navigation_guide", () -> BlockEntityType.Builder.of(
            cn.or15.cargoverse.blockentity.NavigationGuideBlockEntity::new,
            ModBlocks.NAVIGATION_GUIDE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity>>
        LICENSE_REGISTRATION_TERMINAL = BLOCK_ENTITY_TYPES.register("license_registration_terminal",
            () -> BlockEntityType.Builder.of(
                cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity::new,
                ModBlocks.LICENSE_REGISTRATION_TERMINAL_PLACEHOLDER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TradeMapTableBlockEntity>> TRADE_MAP_TABLE =
        BLOCK_ENTITY_TYPES.register(
            "trade_map_table",
            () -> BlockEntityType.Builder.of(
                TradeMapTableBlockEntity::new,
                ModBlocks.TRADE_MAP_TABLE.get()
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

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VehicleInstrumentTestBlockEntity>> VEHICLE_INSTRUMENT_TEST =
        BLOCK_ENTITY_TYPES.register("vehicle_instrument_test", () -> BlockEntityType.Builder.of(
            VehicleInstrumentTestBlockEntity::new, ModBlocks.VEHICLE_INSTRUMENT_TEST_BLOCK.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VehicleInstrumentBlockEntity>> VEHICLE_INSTRUMENT =
        BLOCK_ENTITY_TYPES.register("vehicle_instrument", () -> BlockEntityType.Builder.of(VehicleInstrumentBlockEntity::new,
            ModBlocks.VEHICLE_COMPASS.get(), ModBlocks.VEHICLE_ATTITUDE_INDICATOR.get(),
            ModBlocks.VEHICLE_VERTICAL_SPEED_INDICATOR.get(), ModBlocks.VEHICLE_TRACK_DEVIATION_INDICATOR.get(),
            ModBlocks.VEHICLE_SPEEDOMETER.get(), ModBlocks.VEHICLE_LOAD_METER.get(),
            ModBlocks.VEHICLE_BAROMETER.get(), ModBlocks.VEHICLE_INSTRUMENT_BASE.get()).build(null));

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
                ModBlocks.WAREHOUSE_INPUT_INFORMATION_CABINET.get(),
                ModBlocks.WAREHOUSE_OUTPUT_INFORMATION_CABINET.get()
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

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<CargoManufacturingPlatformBlockEntity>>
        CARGO_MANUFACTURING_PLATFORM = BLOCK_ENTITY_TYPES.register(
            "cargo_manufacturing_platform",
            () -> BlockEntityType.Builder.of(
                CargoManufacturingPlatformBlockEntity::new,
                ModBlocks.CARGO_MANUFACTURING_PLATFORM.get()
            ).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<CargoLocatorBlockEntity>> CARGO_LOCATOR =
        BLOCK_ENTITY_TYPES.register(
            "cargo_locator",
            () -> BlockEntityType.Builder.of(CargoLocatorBlockEntity::new,
                ModBlocks.CONTAINER_LOADING_POINT.get(),
                ModBlocks.CONTAINER_UNLOADING_POINT.get(),
                ModBlocks.CONTAINER_SPAWN_POINT.get()).build(null)
        );

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<PlayerTradePointBlockEntity>> PLAYER_TRADE_POINT =
        BLOCK_ENTITY_TYPES.register("player_trade_point", () ->
            BlockEntityType.Builder.of(PlayerTradePointBlockEntity::new,
                ModBlocks.PLAYER_TRADE_POINT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<PlayerCargoTerminalBlockEntity>> PLAYER_CARGO_TERMINAL =
        BLOCK_ENTITY_TYPES.register("player_cargo_terminal", () ->
            BlockEntityType.Builder.of(PlayerCargoTerminalBlockEntity::new,
                ModBlocks.PLAYER_CONTAINER_LOADER.get(),
                ModBlocks.PLAYER_CARGO_UNLOADER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<PlayerTradeAreaMarkerBlockEntity>>
        PLAYER_TRADE_AREA_MARKER = BLOCK_ENTITY_TYPES.register(
            "player_trade_area_marker", () -> BlockEntityType.Builder.of(
                PlayerTradeAreaMarkerBlockEntity::new,
                ModBlocks.PLAYER_LOADING_AREA_MARKER.get(),
                ModBlocks.PLAYER_UNLOADING_AREA_MARKER.get(),
                ModBlocks.PLAYER_MANAGEMENT_AREA_MARKER.get(), ModBlocks.PLAYER_BIOLOGICAL_AREA_MARKER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity>>
        PLAYER_TRADE_VAULT_RECEIVER = BLOCK_ENTITY_TYPES.register("player_trade_vault_receiver",
            () -> BlockEntityType.Builder.of(cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity::new,
                ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<PlayerTradePointAuxiliaryBlockEntity>>
        PLAYER_TRADE_POINT_AUXILIARY = BLOCK_ENTITY_TYPES.register(
            "player_trade_point_auxiliary", () ->
                BlockEntityType.Builder.of(
                    PlayerTradePointAuxiliaryBlockEntity::new,
                    ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get(),
                    ModBlocks.PLAYER_TRADE_BEACON.get(),
                    ModBlocks.PLAYER_WAREHOUSE_INFORMATION_CABINET.get())
                    .build(null));

    public static final DeferredHolder<BlockEntityType<?>,
        BlockEntityType<ItemVendingMachineBlockEntity>> ITEM_VENDING_MACHINE =
        BLOCK_ENTITY_TYPES.register(
            "item_vending_machine",
            () -> BlockEntityType.Builder.of(
                ItemVendingMachineBlockEntity::new,
                ModBlocks.ITEM_VENDING_MACHINE.get()
            ).build(null)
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

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<cn.or15.cargoverse.blockentity.CargoDecalAnchorBlockEntity>> CARGO_DECAL_ANCHOR =
        BLOCK_ENTITY_TYPES.register("cargo_decal_anchor",()->BlockEntityType.Builder.of(
            cn.or15.cargoverse.blockentity.CargoDecalAnchorBlockEntity::new,
            ModBlocks.CARGO_ARTWORK_DISPLAY_ANCHOR.get(),ModBlocks.CARGO_CONDITION_DISPLAY_ANCHOR.get()).build(null));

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

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CargoRailTrolleyBlockEntity>> CARGO_RAIL_TROLLEY =
        BLOCK_ENTITY_TYPES.register("cargo_rail_trolley", () -> BlockEntityType.Builder.of(
            CargoRailTrolleyBlockEntity::new,
            ModBlocks.CARGO_RAIL_INTERFACE.get()).build(null));

    private ModBlockEntities() {
    }
}

