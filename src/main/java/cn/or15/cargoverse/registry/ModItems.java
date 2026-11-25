package cn.or15.cargoverse.registry;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.item.PlayerShippingProfileItem;
import cn.or15.cargoverse.item.TerminalConnectionToolItem;
import cn.or15.cargoverse.item.VehicleInstrumentModuleItem;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentType;
import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
        DeferredRegister.create(Registries.ITEM, CargoVerseMod.MOD_ID);

    public static final DeferredHolder<Item,Item> CARGO_BLUEPRINT_PRINTER=registerBlockItem("cargo_blueprint_printer",ModBlocks.CARGO_BLUEPRINT_PRINTER);
    public static final DeferredHolder<Item,Item> CARGO_BUILDER=registerBlockItem("cargo_builder",ModBlocks.CARGO_BUILDER);
    public static final DeferredHolder<Item,Item> CARGO_BLUEPRINT=ITEMS.register("cargo_blueprint",()->new cn.or15.cargoverse.item.CargoBlueprintItem());

    public static final DeferredHolder<Item, Item> PLAYER_SHIPPING_PROFILE =
        ITEMS.register("player_shipping_profile",
            () -> new PlayerShippingProfileItem(new Item.Properties()
                .stacksTo(1)));

    public static final DeferredHolder<Item, Item> CARGO_INFORMATION_PDA =
        ITEMS.register("cargo_information_pda",
            () -> new cn.or15.cargoverse.item.CargoInformationPdaItem(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<Item, Item> TRANSPORT_TEST_CARGO =
        ITEMS.register("transport_test_cargo", () -> new Item(new Item.Properties()));

    public static final DeferredHolder<Item, BucketItem> INDUSTRIAL_SEALANT_BUCKET =
        ITEMS.register("industrial_sealant_bucket", () -> new BucketItem(ModFluids.INDUSTRIAL_SEALANT.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));

    public static final List<DeferredHolder<Item, Item>> INDUSTRY_MATERIALS = List.of(
        registerIndustryMaterial("industrial_components"),
        registerIndustryMaterial("standard_fasteners"),
        registerIndustryMaterial("processed_produce"),
        registerIndustryMaterial("textile_bundle"),
        registerIndustryMaterial("optical_lenses"),
        registerIndustryMaterial("calibrated_gyroscope"),
        registerIndustryMaterial("refined_desiccant"),
        registerIndustryMaterial("fine_ceramic_powder"),
        registerIndustryMaterial("warm_fermentation_culture"),
        registerIndustryMaterial("frozen_spawn_culture"),
        registerIndustryMaterial("crystallizing_reagent"),
        registerIndustryMaterial("heat_sensitive_wax"),
        registerIndustryMaterial("survey_film"),
        registerIndustryMaterial("seedling_tray"),
        registerIndustryMaterial("pressure_reference_sample"),
        registerIndustryMaterial("precision_imaging_module"),
        registerIndustryMaterial("high_purity_ceramic_powder"),
        registerIndustryMaterial("flight_control_assembly"),
        registerIndustryMaterial("frozen_calibration_reagent"),
        registerIndustryMaterial("containment_panels"),
        registerIndustryMaterial("sealing_joints"),
        registerIndustryMaterial("cushioning_module"),
        registerIndustryMaterial("thermal_control_unit"),
        registerIndustryMaterial("pressure_regulator"),
        registerIndustryMaterial("life_support_module")
    );

    public static final DeferredHolder<Item, Item> TERMINAL_CONNECTION_TOOL =
        ITEMS.register("player_trade_point_connector",
            () -> new TerminalConnectionToolItem(new Item.Properties()));

    public static final DeferredHolder<Item, Item> TRADE_POINT_PROSPERITY_PANEL =
        registerBlockItem("trade_point_prosperity_panel", ModBlocks.TRADE_POINT_PROSPERITY_PANEL);
    public static final DeferredHolder<Item, Item> TRADE_POINT_COMMODITY_PANEL =
        registerBlockItem("trade_point_commodity_panel", ModBlocks.TRADE_POINT_COMMODITY_PANEL);

    public static final DeferredHolder<Item, Item> MASS_TRIM_BLOCK =
        registerBlockItem("mass_trim_block", ModBlocks.MASS_TRIM_BLOCK);

    public static final DeferredHolder<Item, Item> NAVIGATION_GUIDE =
        registerBlockItem("navigation_guide", ModBlocks.NAVIGATION_GUIDE);

    public static final DeferredHolder<Item, Item> INSTRUMENT_TEST_BLOCK =
        registerBlockItem("instrument_test_block", ModBlocks.INSTRUMENT_TEST_BLOCK);

    public static final DeferredHolder<Item, Item> VEHICLE_INSTRUMENT_TEST_BLOCK =
        registerBlockItem("vehicle_instrument_test_block", ModBlocks.VEHICLE_INSTRUMENT_TEST_BLOCK);

    public static final DeferredHolder<Item, Item> VEHICLE_COMPASS =
        registerInstrumentModule(VehicleInstrumentType.COMPASS);
    public static final DeferredHolder<Item, Item> VEHICLE_INSTRUMENT_BASE =
        registerBlockItem("vehicle_instrument_base", ModBlocks.VEHICLE_INSTRUMENT_BASE);
    public static final DeferredHolder<Item, Item> VEHICLE_ATTITUDE_INDICATOR =
        registerInstrumentModule(VehicleInstrumentType.ATTITUDE);
    public static final DeferredHolder<Item, Item> VEHICLE_VERTICAL_SPEED_INDICATOR =
        registerInstrumentModule(VehicleInstrumentType.VERTICAL_SPEED);
    public static final DeferredHolder<Item, Item> VEHICLE_TRACK_DEVIATION_INDICATOR =
        registerInstrumentModule(VehicleInstrumentType.TRACK_DEVIATION);
    public static final DeferredHolder<Item, Item> VEHICLE_ALTIMETER =
        registerInstrumentModule(VehicleInstrumentType.ALTITUDE);
    public static final DeferredHolder<Item, Item> VEHICLE_SPEEDOMETER_MPS =
        registerInstrumentModule(VehicleInstrumentType.SPEED_MPS);
    public static final DeferredHolder<Item, Item> VEHICLE_SPEEDOMETER_KPH =
        registerInstrumentModule(VehicleInstrumentType.SPEED_KPH);
    public static final DeferredHolder<Item, Item> VEHICLE_SPEEDOMETER_KNOTS =
        registerInstrumentModule(VehicleInstrumentType.SPEED_KNOTS);
    public static final DeferredHolder<Item, Item> VEHICLE_LOAD_METER =
        registerBlockItem("vehicle_load_meter", ModBlocks.VEHICLE_LOAD_METER);
    public static final DeferredHolder<Item, Item> VEHICLE_BAROMETER =
        registerInstrumentModule(VehicleInstrumentType.AIR_PRESSURE);

    public static final DeferredHolder<Item, Item> TRADE_POINT_INFORMATION_CABINET =
        registerBlockItem("trade_point_information_cabinet",
            ModBlocks.TRADE_POINT_INFORMATION_CABINET);

    public static final DeferredHolder<Item, Item>
        WAREHOUSE_INPUT_INFORMATION_CABINET = registerBlockItem(
            "warehouse_input_information_cabinet",
            ModBlocks.WAREHOUSE_INPUT_INFORMATION_CABINET);

    public static final DeferredHolder<Item, Item>
        WAREHOUSE_OUTPUT_INFORMATION_CABINET = registerBlockItem(
            "warehouse_output_information_cabinet",
            ModBlocks.WAREHOUSE_OUTPUT_INFORMATION_CABINET);

    public static final DeferredHolder<Item, Item> CONTAINER_LOADER =
        registerBlockItem("container_loader", ModBlocks.CONTAINER_LOADER);

    public static final DeferredHolder<Item, Item> AUTOMATIC_CARGO_UNLOADER =
        registerBlockItem("automatic_cargo_unloader", ModBlocks.AUTOMATIC_CARGO_UNLOADER);
    public static final DeferredHolder<Item, Item> AUTOMATIC_CARGO_LOADER =
        registerBlockItem("automatic_cargo_loader", ModBlocks.AUTOMATIC_CARGO_LOADER);
    public static final DeferredHolder<Item, Item> CARGO_UNLOADER =
        registerBlockItem("cargo_unloader", ModBlocks.CARGO_UNLOADER);
    public static final DeferredHolder<Item, Item> MATERIAL_SUPPLY_TERMINAL =
        registerBlockItem("material_supply_terminal", ModBlocks.MATERIAL_SUPPLY_TERMINAL);

    public static final DeferredHolder<Item, Item> CARGO_MANUFACTURING_PLATFORM =
        registerBlockItem("cargo_manufacturing_platform",
            ModBlocks.CARGO_MANUFACTURING_PLATFORM);

    public static final DeferredHolder<Item, Item> CONTAINER_LOADING_POINT =
        registerBlockItem("container_loading_point",
            ModBlocks.CONTAINER_LOADING_POINT);

    public static final DeferredHolder<Item, Item> CONTAINER_UNLOADING_POINT =
        registerBlockItem("container_unloading_point",
            ModBlocks.CONTAINER_UNLOADING_POINT);


    public static final DeferredHolder<Item, Item> PLAYER_TRADE_POINT =
        registerBlockItem("player_trade_point", ModBlocks.PLAYER_TRADE_POINT);
    public static final DeferredHolder<Item, Item> PLAYER_TRADE_LOGISTICS_TUNNEL =
        registerBlockItem("player_trade_logistics_tunnel", ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL);
    public static final DeferredHolder<Item, Item> PLAYER_CONTAINER_LOADER =
        registerBlockItem("player_container_loader",
            ModBlocks.PLAYER_CONTAINER_LOADER);
    public static final DeferredHolder<Item, Item> PLAYER_CARGO_UNLOADER =
        registerBlockItem("player_cargo_unloader",
            ModBlocks.PLAYER_CARGO_UNLOADER);
    public static final DeferredHolder<Item, Item> PLAYER_TRADE_BEACON =
        registerBlockItem("player_trade_beacon",
            ModBlocks.PLAYER_TRADE_BEACON);
    public static final DeferredHolder<Item, Item>
        PLAYER_WAREHOUSE_INFORMATION_CABINET = registerBlockItem(
            "player_warehouse_information_cabinet",
            ModBlocks.PLAYER_WAREHOUSE_INFORMATION_CABINET);

    public static final DeferredHolder<Item, Item> TUNNEL_LINKER = registerBlockItem("tunnel_linker",ModBlocks.TUNNEL_LINKER);
    public static final DeferredHolder<Item, Item> LOGISTICS_TUNNEL_ENTRANCE =
        ITEMS.register("logistics_tunnel_entrance",()->new cn.or15.cargoverse.item.LogisticsTunnelEntranceItem(ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get()));

    public static final DeferredHolder<Item, Item> ENCLOSURE_CORE = registerBlockItem("enclosure_core", ModBlocks.ENCLOSURE_CORE);
    public static final DeferredHolder<Item, Item> ENCLOSURE_FENCE = registerBlockItem("enclosure_fence", ModBlocks.ENCLOSURE_FENCE);
    public static final DeferredHolder<Item, Item> ITEM_VENDING_MACHINE =
        registerBlockItem("item_vending_machine", ModBlocks.ITEM_VENDING_MACHINE);

    public static final DeferredHolder<Item, Item> FOUNDATION_EXTENSION_MARKER =
        registerBlockItem("foundation_extension_marker", ModBlocks.FOUNDATION_EXTENSION_MARKER);

    public static final DeferredHolder<Item, Item> FOUNDATION_FILL_MARKER =
        registerBlockItem("foundation_fill_marker", ModBlocks.FOUNDATION_FILL_MARKER);

    public static final DeferredHolder<Item, Item> VOID_SETTLEMENT_UNIT =
        ITEMS.register("void_settlement_unit", () ->
            new VoidSettlementUnitItem(new Item.Properties()));

    public static final DeferredHolder<Item, Item>
        LICENSE_REGISTRATION_TERMINAL_PLACEHOLDER = registerBlockItem(
            "license_registration_terminal_placeholder",
            ModBlocks.LICENSE_REGISTRATION_TERMINAL_PLACEHOLDER);

    public static final DeferredHolder<Item, Item> CARGO_DOCKING_PORT =
        registerBlockItem("cargo_docking_port", ModBlocks.CARGO_DOCKING_PORT);

    public static final DeferredHolder<Item, Item> CARGO_DOCKING_CONNECTOR =
        registerBlockItem("cargo_docking_connector", ModBlocks.CARGO_DOCKING_CONNECTOR);

    public static final DeferredHolder<Item, Item> FREIGHT_ELECTROMAGNET =
        registerBlockItem("freight_electromagnet", ModBlocks.FREIGHT_ELECTROMAGNET);

    public static final DeferredHolder<Item, Item> MAGNETIC_BOARD =
        registerBlockItem("magnetic_board", ModBlocks.MAGNETIC_BOARD);

    public static final DeferredHolder<Item, Item> CARGO_RAIL =
        registerBlockItem("cargo_rail", ModBlocks.CARGO_RAIL);

    public static final DeferredHolder<Item, Item> CARGO_RAIL_STOP =
        registerBlockItem("cargo_rail_stop", ModBlocks.CARGO_RAIL_STOP);

    public static final DeferredHolder<Item, Item> CARGO_RAIL_INTERFACE =
        registerBlockItem("cargo_rail_interface", ModBlocks.CARGO_RAIL_INTERFACE);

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

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_MAGENTA =
        registerBlockItem("cargo_block_magenta", ModBlocks.CARGO_BLOCK_MAGENTA);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_PINK =
        registerBlockItem("cargo_block_pink", ModBlocks.CARGO_BLOCK_PINK);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_GRAY =
        registerBlockItem("cargo_block_gray", ModBlocks.CARGO_BLOCK_GRAY);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_LIGHT_GRAY =
        registerBlockItem("cargo_block_light_gray", ModBlocks.CARGO_BLOCK_LIGHT_GRAY);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_CYAN =
        registerBlockItem("cargo_block_cyan", ModBlocks.CARGO_BLOCK_CYAN);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_PURPLE =
        registerBlockItem("cargo_block_purple", ModBlocks.CARGO_BLOCK_PURPLE);

    public static final DeferredHolder<Item, Item> CARGO_BLOCK_BROWN =
        registerBlockItem("cargo_block_brown", ModBlocks.CARGO_BLOCK_BROWN);

    public static final DeferredHolder<Item, Item> CARGO_MASS_PLACEHOLDER =
        registerBlockItem("cargo_mass_placeholder", ModBlocks.CARGO_MASS_PLACEHOLDER);

    public static final Map<DyeColor, DeferredHolder<Item, Item>> CARGO_PERFORATED_PLATES =
        registerColoredBlockItems("cargo_perforated_plate_", ModBlocks.CARGO_PERFORATED_PLATES);

    public static final Map<DyeColor, DeferredHolder<Item, Item>> CARGO_PERFORATED_SHELVES =
        registerColoredBlockItems("cargo_perforated_shelf_", ModBlocks.CARGO_PERFORATED_SHELVES);

    public static final Map<String, DeferredHolder<Item, Item>> DECALS = registerDecalItems();
    public static final DeferredHolder<Item, Item> CARGO_CLASS_DECAL_MARKER = registerBlockItem("cargo_type_decal_marker", ModBlocks.CARGO_CLASS_DECAL_MARKER);
    public static final DeferredHolder<Item, Item> AFFIX_DECAL_MARKER = registerBlockItem("affix_decal_marker", ModBlocks.AFFIX_DECAL_MARKER);

    private static DeferredHolder<Item, Item> registerInstrumentModule(VehicleInstrumentType type) {
        return ITEMS.register(type.id(), () -> new VehicleInstrumentModuleItem(type));
    }

    private static DeferredHolder<Item, Item> registerIndustryMaterial(String id) {
        return ITEMS.register(id, () -> new Item(new Item.Properties()));
    }

    private static DeferredHolder<Item, Item> registerBlockItem(String id, DeferredHolder<Block, Block> block) {
        return ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private static Map<String, DeferredHolder<Item, Item>> registerDecalItems() {
        Map<String, DeferredHolder<Item, Item>> decals = new LinkedHashMap<>();
        ModBlocks.DECALS.forEach((type, block) -> decals.put(type, registerBlockItem("decal_" + type, block)));
        return Map.copyOf(decals);
    }

    private static Map<DyeColor, DeferredHolder<Item, Item>> registerColoredBlockItems(
        String prefix, Map<DyeColor, DeferredHolder<Block, Block>> blocks) {
        Map<DyeColor, DeferredHolder<Item, Item>> items = new LinkedHashMap<>();
        blocks.forEach((color, block) -> items.put(color, registerBlockItem(prefix + color.getName(), block)));
        return Map.copyOf(items);
    }

    private ModItems() {
    }
}

