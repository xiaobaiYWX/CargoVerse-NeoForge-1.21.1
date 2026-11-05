package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.block.CargoDockingPortBlock;
import cn.or15.cargoverse.block.CargoTemplateBlock;
import cn.or15.cargoverse.block.CargoMassPlaceholderBlock;
import cn.or15.cargoverse.block.MassTrimBlock;
import cn.or15.cargoverse.block.CargoPerforatedShelfBlock;
import cn.or15.cargoverse.block.StaticDecalBlock;
import cn.or15.cargoverse.block.WideStaticDecalBlock;
import cn.or15.cargoverse.block.CargoClassDecalMarkerBlock;
import cn.or15.cargoverse.block.AffixDecalMarkerBlock;
import cn.or15.cargoverse.block.FreightElectromagnetBlock;
import cn.or15.cargoverse.block.MagneticBoardBlock;
import cn.or15.cargoverse.block.CargoRailBlock;
import cn.or15.cargoverse.block.CargoRailStopBlock;
import cn.or15.cargoverse.block.CargoRailInterfaceBlock;
import cn.or15.cargoverse.block.RotaryDockingConnectorBlock;
import cn.or15.cargoverse.block.HeavyConnectionPointBlock;
import cn.or15.cargoverse.block.HeavyDockingInterfacePartBlock;
import cn.or15.cargoverse.block.TradeMapTableBlock;
import cn.or15.cargoverse.block.InstrumentTestBlock;
import cn.or15.cargoverse.block.VehicleInstrumentTestBlock;
import cn.or15.cargoverse.block.VehicleInstrumentBlock;
import cn.or15.cargoverse.block.VehicleInstrumentBaseBlock;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentType;
import cn.or15.cargoverse.block.TradePointInformationCabinetBlock;
import cn.or15.cargoverse.block.WarehouseInformationCabinetBlock;
import cn.or15.cargoverse.block.ContainerLoaderBlock;
import cn.or15.cargoverse.block.CargoUnloaderBlock;
import cn.or15.cargoverse.block.CargoManufacturingPlatformBlock;
import cn.or15.cargoverse.block.ItemVendingMachineBlock;
import cn.or15.cargoverse.block.LicenseRegistrationTerminalPlaceholderBlock;
import cn.or15.cargoverse.block.CargoLocatorBlock;
import cn.or15.cargoverse.block.FoundationExtensionBlock;
import cn.or15.cargoverse.block.FoundationFillBlock;
import cn.or15.cargoverse.block.PlayerTradePointBlock;
import cn.or15.cargoverse.block.PlayerCargoTerminalBlock;
import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.block.PlayerWarehouseInformationCabinetBlock;
import cn.or15.cargoverse.block.PlayerTradeAreaMarkerBlock;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.playertrade.PlayerTradeAreaType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS =
        DeferredRegister.create(Registries.BLOCK, CargoVerseMod.MOD_ID);

    public static final DeferredHolder<Block,Block> CARGO_BLUEPRINT_PRINTER=BLOCKS.register("cargo_blueprint_printer",cn.or15.cargoverse.block.CargoBlueprintPrinterBlock::new);
    public static final DeferredHolder<Block,Block> CARGO_BUILDER=BLOCKS.register("cargo_builder",cn.or15.cargoverse.block.CargoBuilderBlock::new);

    public static final DeferredHolder<Block, Block> NAVIGATION_GUIDE =
        BLOCKS.register("navigation_guide", cn.or15.cargoverse.block.NavigationGuideBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_DOCKING_PORT =
        BLOCKS.register("cargo_docking_port", CargoDockingPortBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_DOCKING_CONNECTOR =
        BLOCKS.register("cargo_docking_connector", CargoDockingConnectorBlock::new);

    public static final DeferredHolder<Block, Block> HEAVY_DOCKING_INTERFACE =
        BLOCKS.register("heavy_docking_interface", RotaryDockingConnectorBlock::new);

    public static final DeferredHolder<Block, Block> HEAVY_DOCKING_INTERFACE_PART =
        BLOCKS.register("heavy_docking_interface_part", HeavyDockingInterfacePartBlock::new);

    public static final DeferredHolder<Block, Block> HEAVY_CONNECTION_POINT =
        BLOCKS.register("heavy_connection_point", HeavyConnectionPointBlock::new);

    public static final DeferredHolder<Block, Block> FREIGHT_ELECTROMAGNET =
        BLOCKS.register("freight_electromagnet", FreightElectromagnetBlock::new);

    public static final DeferredHolder<Block, Block> MAGNETIC_BOARD =
        BLOCKS.register("magnetic_board", MagneticBoardBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_RAIL =
        BLOCKS.register("cargo_rail", CargoRailBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_RAIL_STOP =
        BLOCKS.register("cargo_rail_stop", CargoRailStopBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_RAIL_INTERFACE =
        BLOCKS.register("cargo_rail_interface", CargoRailInterfaceBlock::new);

    public static final DeferredHolder<Block, Block> TRADE_MAP_TABLE =
        BLOCKS.register("trade_map_table", TradeMapTableBlock::new);

    public static final DeferredHolder<Block, Block> MASS_TRIM_BLOCK =
        BLOCKS.register("mass_trim_block", MassTrimBlock::new);

    public static final DeferredHolder<Block, Block> INSTRUMENT_TEST_BLOCK =
        BLOCKS.register("instrument_test_block", InstrumentTestBlock::new);

    public static final DeferredHolder<Block, Block> VEHICLE_INSTRUMENT_TEST_BLOCK =
        BLOCKS.register("vehicle_instrument_test_block", VehicleInstrumentTestBlock::new);

    // Old single-dial IDs remain loadable solely for conversion into the modular base.
    public static final DeferredHolder<Block, Block> VEHICLE_COMPASS =
        BLOCKS.register(VehicleInstrumentType.COMPASS.id(), () -> new VehicleInstrumentBlock(VehicleInstrumentType.COMPASS));
    public static final DeferredHolder<Block, Block> VEHICLE_INSTRUMENT_BASE =
        BLOCKS.register("vehicle_instrument_base", VehicleInstrumentBaseBlock::new);
    public static final DeferredHolder<Block, Block> VEHICLE_ATTITUDE_INDICATOR =
        BLOCKS.register(VehicleInstrumentType.ATTITUDE.id(), () -> new VehicleInstrumentBlock(VehicleInstrumentType.ATTITUDE));
    public static final DeferredHolder<Block, Block> VEHICLE_VERTICAL_SPEED_INDICATOR =
        BLOCKS.register(VehicleInstrumentType.VERTICAL_SPEED.id(), () -> new VehicleInstrumentBlock(VehicleInstrumentType.VERTICAL_SPEED));
    public static final DeferredHolder<Block, Block> VEHICLE_TRACK_DEVIATION_INDICATOR =
        BLOCKS.register(VehicleInstrumentType.TRACK_DEVIATION.id(), () -> new VehicleInstrumentBlock(VehicleInstrumentType.TRACK_DEVIATION));
    public static final DeferredHolder<Block, Block> VEHICLE_SPEEDOMETER =
        BLOCKS.register(VehicleInstrumentType.ALTITUDE.id(), () -> new VehicleInstrumentBlock(VehicleInstrumentType.ALTITUDE));
    public static final DeferredHolder<Block, Block> VEHICLE_LOAD_METER =
        BLOCKS.register(VehicleInstrumentType.LOAD.id(), () -> new VehicleInstrumentBlock(VehicleInstrumentType.LOAD));
    public static final DeferredHolder<Block, Block> VEHICLE_BAROMETER =
        BLOCKS.register(VehicleInstrumentType.AIR_PRESSURE.id(), () -> new VehicleInstrumentBlock(VehicleInstrumentType.AIR_PRESSURE));

    public static final DeferredHolder<Block, Block> TRADE_POINT_INFORMATION_CABINET =
        BLOCKS.register("trade_point_information_cabinet",
            TradePointInformationCabinetBlock::new);

    public static final DeferredHolder<Block, Block>
        WAREHOUSE_INPUT_INFORMATION_CABINET = BLOCKS.register(
            "warehouse_input_information_cabinet", () ->
                new WarehouseInformationCabinetBlock(
                    WarehouseInformationCabinetBlock.InventorySide.INPUT));

    public static final DeferredHolder<Block, Block>
        WAREHOUSE_OUTPUT_INFORMATION_CABINET = BLOCKS.register(
            "warehouse_output_information_cabinet", () ->
                new WarehouseInformationCabinetBlock(
                    WarehouseInformationCabinetBlock.InventorySide.OUTPUT));

    public static final DeferredHolder<Block, Block> CONTAINER_LOADER =
        BLOCKS.register("container_loader", ContainerLoaderBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_UNLOADER =
        BLOCKS.register("cargo_unloader", CargoUnloaderBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_MANUFACTURING_PLATFORM =
        BLOCKS.register("cargo_manufacturing_platform",
            CargoManufacturingPlatformBlock::new);

    public static final DeferredHolder<Block, Block> CONTAINER_LOADING_POINT =
        BLOCKS.register("container_loading_point",
            () -> new CargoLocatorBlock(CargoLocatorType.LOADING));

    public static final DeferredHolder<Block, Block> CONTAINER_UNLOADING_POINT =
        BLOCKS.register("container_unloading_point",
            () -> new CargoLocatorBlock(CargoLocatorType.UNLOADING));

    public static final DeferredHolder<Block, Block> CONTAINER_SPAWN_POINT =
        BLOCKS.register("container_spawn_point",
            () -> new CargoLocatorBlock(CargoLocatorType.SPAWN));

    public static final DeferredHolder<Block, Block> PLAYER_TRADE_POINT =
        BLOCKS.register("player_trade_point", PlayerTradePointBlock::new);
    public static final DeferredHolder<Block, Block> PLAYER_TRADE_LOGISTICS_TUNNEL = BLOCKS.register(
        "player_trade_logistics_tunnel", cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock::new);

    public static final DeferredHolder<Block, Block> PLAYER_CONTAINER_LOADER =
        BLOCKS.register("player_container_loader", () ->
            new PlayerCargoTerminalBlock(PlayerCargoTerminalType.LOADER));

    public static final DeferredHolder<Block, Block> PLAYER_CARGO_UNLOADER =
        BLOCKS.register("player_cargo_unloader", () ->
            new PlayerCargoTerminalBlock(PlayerCargoTerminalType.UNLOADER));

    public static final DeferredHolder<Block, Block> PLAYER_TRADE_INVENTORY_TERMINAL =
        BLOCKS.register("player_trade_inventory_terminal", cn.or15.cargoverse.block.PlayerWarehouseTerminalBlock::new);

    public static final DeferredHolder<Block, Block> PLAYER_TRADE_BEACON =
        BLOCKS.register("player_trade_beacon", PlayerTradeBeaconBlock::new);

    public static final DeferredHolder<Block, Block>
        PLAYER_WAREHOUSE_INFORMATION_CABINET = BLOCKS.register(
            "player_warehouse_information_cabinet",
            PlayerWarehouseInformationCabinetBlock::new);

    public static final DeferredHolder<Block, Block>
        PLAYER_LOADING_AREA_MARKER = BLOCKS.register(
            "player_loading_area_marker", () ->
                new PlayerTradeAreaMarkerBlock(PlayerTradeAreaType.LOADING));

    public static final DeferredHolder<Block, Block> PLAYER_TRADE_VAULT_RECEIVER = BLOCKS.register(
        "player_trade_vault_receiver", cn.or15.cargoverse.block.PlayerTradeVaultReceiverBlock::new);

    public static final DeferredHolder<Block, Block>
        PLAYER_UNLOADING_AREA_MARKER = BLOCKS.register(
            "player_unloading_area_marker", () ->
                new PlayerTradeAreaMarkerBlock(PlayerTradeAreaType.UNLOADING));

    public static final DeferredHolder<Block, Block> PLAYER_BIO_PACKER = BLOCKS.register(
        "player_bio_packer", cn.or15.cargoverse.block.PlayerBioPackerBlock::new);
    public static final DeferredHolder<Block, Block> PLAYER_BIOLOGICAL_AREA_MARKER = BLOCKS.register(
        "player_biological_area_marker", () -> new PlayerTradeAreaMarkerBlock(PlayerTradeAreaType.BIOLOGICAL));
    public static final DeferredHolder<Block, Block> PLAYER_MANAGEMENT_AREA_MARKER = BLOCKS.register(
        "player_management_area_marker", () -> new PlayerTradeAreaMarkerBlock(PlayerTradeAreaType.MANAGEMENT));

    public static final DeferredHolder<Block, Block> ITEM_VENDING_MACHINE =
        BLOCKS.register("item_vending_machine", ItemVendingMachineBlock::new);

    public static final DeferredHolder<Block, Block> FOUNDATION_EXTENSION_MARKER =
        BLOCKS.register("foundation_extension_marker", FoundationExtensionBlock::new);

    public static final DeferredHolder<Block, Block> FOUNDATION_FILL_MARKER =
        BLOCKS.register("foundation_fill_marker", FoundationFillBlock::new);

    public static final DeferredHolder<Block, Block>
        LICENSE_REGISTRATION_TERMINAL_PLACEHOLDER = BLOCKS.register(
            "license_registration_terminal_placeholder",
            LicenseRegistrationTerminalPlaceholderBlock::new);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_BLACK =
        registerCargoBlock("cargo_block_black", MapColor.COLOR_BLACK);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_WHITE =
        registerCargoBlock("cargo_block_white", MapColor.SNOW);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_RED =
        registerCargoBlock("cargo_block_red", MapColor.COLOR_RED);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_ORANGE =
        registerCargoBlock("cargo_block_orange", MapColor.COLOR_ORANGE);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_YELLOW =
        registerCargoBlock("cargo_block_yellow", MapColor.COLOR_YELLOW);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_LIME =
        registerCargoBlock("cargo_block_lime", MapColor.COLOR_LIGHT_GREEN);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_GREEN =
        registerCargoBlock("cargo_block_green", MapColor.COLOR_GREEN);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_BLUE =
        registerCargoBlock("cargo_block_blue", MapColor.COLOR_BLUE);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_LIGHT_BLUE =
        registerCargoBlock("cargo_block_light_blue", MapColor.COLOR_LIGHT_BLUE);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_MAGENTA =
        registerCargoBlock("cargo_block_magenta", MapColor.COLOR_MAGENTA);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_PINK =
        registerCargoBlock("cargo_block_pink", MapColor.COLOR_PINK);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_GRAY =
        registerCargoBlock("cargo_block_gray", MapColor.COLOR_GRAY);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_LIGHT_GRAY =
        registerCargoBlock("cargo_block_light_gray", MapColor.COLOR_LIGHT_GRAY);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_CYAN =
        registerCargoBlock("cargo_block_cyan", MapColor.COLOR_CYAN);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_PURPLE =
        registerCargoBlock("cargo_block_purple", MapColor.COLOR_PURPLE);

    public static final DeferredHolder<Block, Block> CARGO_BLOCK_BROWN =
        registerCargoBlock("cargo_block_brown", MapColor.COLOR_BROWN);

    public static final DeferredHolder<Block, Block> CARGO_MASS_PLACEHOLDER =
        BLOCKS.register("cargo_mass_placeholder", CargoMassPlaceholderBlock::new);

    public static final Map<DyeColor, DeferredHolder<Block, Block>> CARGO_PERFORATED_PLATES =
        registerCargoPerforatedPlates(false);

    public static final Map<DyeColor, DeferredHolder<Block, Block>> CARGO_PERFORATED_SHELVES =
        registerCargoPerforatedPlates(true);

    public static final List<String> DECAL_TYPES = java.util.Arrays.stream(
        cn.or15.cargoverse.trade.CargoClass.values()).map(cn.or15.cargoverse.trade.CargoClass::decalId).distinct().toList();
    public static final List<String> MANUFACTURER_DECAL_TYPES = List.of(
        "manufacturer_aether_union", "manufacturer_skyport", "manufacturer_deepcore", "manufacturer_verdant",
        "manufacturer_helios", "manufacturer_horizon", "manufacturer_bastion", "manufacturer_remnant"
    );
    public static final List<String> MANUFACTURER_LETTER_DECAL_TYPES = List.of(
        "letter_aether_union", "letter_skyport", "letter_deepcore", "letter_verdant",
        "letter_helios", "letter_horizon", "letter_bastion", "letter_remnant"
    );
    public static final List<String> WARNING_DECAL_TYPES =
        cn.or15.cargoverse.cargo.transport.model.TransportTypes.CONDITIONS.stream()
            .map(type -> "warning_" + type.name()).toList();
    public static final Map<String, DeferredHolder<Block, Block>> DECALS = registerDecals();
    public static final DeferredHolder<Block, Block> CARGO_CLASS_DECAL_MARKER = BLOCKS.register("cargo_type_decal_marker", CargoClassDecalMarkerBlock::new);
    public static final DeferredHolder<Block, Block> AFFIX_DECAL_MARKER = BLOCKS.register("affix_decal_marker", AffixDecalMarkerBlock::new);
    public static final DeferredHolder<Block, Block> CARGO_ARTWORK_DISPLAY_ANCHOR = BLOCKS.register("cargo_artwork_display_anchor", cn.or15.cargoverse.block.CargoDecalAnchorBlock::new);
    public static final DeferredHolder<Block, Block> CARGO_CONDITION_DISPLAY_ANCHOR = BLOCKS.register("cargo_condition_display_anchor", cn.or15.cargoverse.block.CargoConditionDisplayAnchorBlock::new);

    private static DeferredHolder<Block, Block> registerCargoBlock(String id, MapColor mapColor) {
        return BLOCKS.register(id, () -> new CargoTemplateBlock(mapColor, SoundType.COPPER));
    }

    private static Map<DyeColor, DeferredHolder<Block, Block>> registerCargoPerforatedPlates(boolean horizontal) {
        Map<DyeColor, DeferredHolder<Block, Block>> blocks = new LinkedHashMap<>();
        for (DyeColor color : DyeColor.values()) {
            String id = (horizontal ? "cargo_perforated_shelf_" : "cargo_perforated_plate_") + color.getName();
            blocks.put(color, BLOCKS.register(id, () -> horizontal
                ? new CargoPerforatedShelfBlock(cargoPerforatedPlateProperties(color))
                : new IronBarsBlock(cargoPerforatedPlateProperties(color))));
        }
        return Map.copyOf(blocks);
    }

    private static BlockBehaviour.Properties cargoPerforatedPlateProperties(DyeColor color) {
        return BlockBehaviour.Properties.of()
            .mapColor(color.getMapColor())
            .strength(-1.0F, 3600000.0F)
            .sound(SoundType.COPPER_GRATE)
            .noOcclusion()
            .noLootTable()
            .pushReaction(PushReaction.BLOCK);
    }

    private static Map<String, DeferredHolder<Block, Block>> registerDecals() {
        Map<String, DeferredHolder<Block, Block>> decals = new LinkedHashMap<>();
        for (String type : DECAL_TYPES) decals.put(type, BLOCKS.register("decal_" + type, StaticDecalBlock::new));
        for (String type : MANUFACTURER_DECAL_TYPES) decals.put(type, BLOCKS.register("decal_" + type, StaticDecalBlock::new));
        for (String type : MANUFACTURER_LETTER_DECAL_TYPES) decals.put(type, BLOCKS.register("decal_" + type, WideStaticDecalBlock::new));
        for (String type : WARNING_DECAL_TYPES) decals.put(type, BLOCKS.register("decal_" + type, StaticDecalBlock::new));
        return Map.copyOf(decals);
    }

    private ModBlocks() {
    }
}

