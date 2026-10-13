package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.client.screen.ShipSensorScreen;
import cn.or15.cargoverse.client.screen.PlayerShippingProfileScreen;
import cn.or15.cargoverse.client.screen.PlayerTradeInventoryScreen;
import cn.or15.cargoverse.client.gui.instrument.HolographicProjection;
import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.client.renderer.CargoDockingConnectorRenderer;
import cn.or15.cargoverse.client.renderer.HeavyDockingInterfaceRenderer;
import cn.or15.cargoverse.client.renderer.HeavyConnectionPointRenderer;
import cn.or15.cargoverse.client.renderer.NavigationMarkRenderer;
import cn.or15.cargoverse.client.renderer.InstrumentTestRenderer;
import cn.or15.cargoverse.client.renderer.ProductionLineTerminalRenderer;
import cn.or15.cargoverse.client.renderer.TradePointInformationCabinetRenderer;
import cn.or15.cargoverse.client.renderer.WarehouseInformationCabinetRenderer;
import cn.or15.cargoverse.client.renderer.ContainerLoaderRenderer;
import cn.or15.cargoverse.client.renderer.CargoUnloaderRenderer;
import cn.or15.cargoverse.client.renderer.CargoManufacturingPlatformRenderer;
import cn.or15.cargoverse.client.renderer.ItemVendingMachineRenderer;
import cn.or15.cargoverse.client.renderer.LicenseRegistrationTerminalRenderer;
import cn.or15.cargoverse.client.renderer.PlayerCargoTerminalRenderer;
import cn.or15.cargoverse.client.renderer.PlayerTradePointRenderer;
import cn.or15.cargoverse.client.renderer.PlayerTradePointAuxiliaryRenderer;
import cn.or15.cargoverse.client.renderer.PlayerTradeAreaMarkerRenderer;
import cn.or15.cargoverse.client.renderer.PortableTankItemClientExtensions;
import cn.or15.cargoverse.client.renderer.PortableTankRenderer;
import cn.or15.cargoverse.network.ClientPacketDispatcher;
import cn.or15.cargoverse.worldui.control.WorldUiControlComponents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import cn.or15.cargoverse.registry.ModParticles;
import cn.or15.cargoverse.registry.ModFluids;
import cn.or15.cargoverse.registry.ModItems;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.model.DynamicFluidContainerModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import cn.or15.cargoverse.client.trademap.TradeMapClient;
import cn.or15.cargoverse.client.trademap.TradeMapFillMaterialReloadListener;
import cn.or15.cargoverse.client.trademap.TradeMapClimateTextureReloadListener;
import cn.or15.cargoverse.client.trademap.TradeMapTableRenderer;
import cn.or15.cargoverse.trademap.TradeMapScreenDispatcher;
import cn.or15.cargoverse.player.PlayerShippingProfileScreenDispatcher;

@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class CargoVerseClient {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            ItemBlockRenderTypes.setRenderLayer(ModFluids.VOID_MIXTURE.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(ModFluids.FLOWING_VOID_MIXTURE.get(), RenderType.translucent());
        });
    }

    @SubscribeEvent
    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new VoidMixtureClientExtensions(), ModFluids.VOID_MIXTURE_TYPE.get());
        event.registerItem(new PortableTankItemClientExtensions(),
            ModItems.PORTABLE_TANK.get());
    }

    @SubscribeEvent
    public static void onRegisterClientReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(TradeMapFillMaterialReloadListener.INSTANCE);
        event.registerReloadListener(TradeMapClimateTextureReloadListener.INSTANCE);
        event.registerReloadListener(cn.or15.cargoverse.client.gui.CargoGoodIcon.RELOAD_LISTENER);
    }

    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        ModParticles.registerProviders(event);
    }

    public static final ModelResourceLocation CARGO_RAIL_TRACK_LEFT = ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "block/cargo_rail_track/cargo_rail_track_left"));
    public static final ModelResourceLocation CARGO_RAIL_TRACK_RIGHT = ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "block/cargo_rail_track/cargo_rail_track_right"));
    public static final ModelResourceLocation CARGO_RAIL_TRACK_SUBSTRUCTURE = ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "block/cargo_rail_track/cargo_rail_track_substructure"));
    public static final ModelResourceLocation CARGO_RAIL_NODE_OFF = ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "block/cargo_rail_node/cargo_rail_off"));
    public static final ModelResourceLocation CARGO_RAIL_NODE_ON = ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "block/cargo_rail_node/cargo_rail_on"));
    public static final ModelResourceLocation CARGO_RAIL_INTERFACE = ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "block/cargo_rail_interface/cargo_rail_interface"));
    public static final ModelResourceLocation HEAVY_DOCKING_CONNECTOR_ROD =
        ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
            CargoVerseMod.MOD_ID, "block/heavy_docking/connector_rod"));
    public static final ModelResourceLocation HEAVY_DOCKING_MAIN = ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "block/heavy_docking"));
    public static final ModelResourceLocation HEAVY_DOCKING_PART = ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "block/heavy_docking_interface_part"));
    public static final ModelResourceLocation HEAVY_CONNECTION_POINT = ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "block/heavy_connection_point"));
    public static final ModelResourceLocation NAVIGATION_MARK_BASE = standaloneBlockModel("navigation_mark/base");
    public static final ModelResourceLocation NAVIGATION_MARK_ROTOR = standaloneBlockModel("navigation_mark/rotor");
    public static final ModelResourceLocation PRODUCTION_LINE_TERMINAL_BODY =
        standaloneBlockModel("production_line_terminal/body");
    public static final ModelResourceLocation TRADE_POINT_INFORMATION_CABINET =
        standaloneBlockModel("trade_point_information_cabinet/complete");
    public static final ModelResourceLocation WAREHOUSE_INFORMATION_CABINET =
        standaloneBlockModel("warehouse_information_cabinet/complete");
    public static final ModelResourceLocation CONTAINER_LOADER =
        standaloneBlockModel("container_loader/complete");
    public static final ModelResourceLocation CARGO_UNLOADER =
        standaloneBlockModel("cargo_unloader/complete");
    public static final ModelResourceLocation CARGO_MANUFACTURING_PLATFORM_BODY =
        standaloneBlockModel("cargo_manufacturing_platform/body");
    public static final ModelResourceLocation ITEM_VENDING_MACHINE_BODY =
        standaloneBlockModel("item_vending_machine/body");
    public static final ModelResourceLocation PLAYER_WAREHOUSE_TERMINAL_BODY =
        standaloneBlockModel("player_trade_inventory_terminal/body");
    public static final ModelResourceLocation PLAYER_TRADE_BEACON_BODY =
        standaloneBlockModel("player_trade_beacon/body");
    public static final ModelResourceLocation PLAYER_TRADE_BEACON_ROTOR =
        standaloneBlockModel("player_trade_beacon/rotor");
    public static final ModelResourceLocation
        PLAYER_WAREHOUSE_INFORMATION_CABINET_BODY = standaloneBlockModel(
            "player_warehouse_information_cabinet/body");
    private static final String[] PLAYER_TRADE_AREA_MARKER_TYPES = {
        "loading", "unloading"
    };
    private static final String[] PLAYER_TRADE_AREA_MARKER_PARTS = {
        "rotor_core", "arm_0", "arm_1", "arm_2", "arm_3"
    };
    public static final ModelResourceLocation WAREHOUSE_INFORMATION_CABINET_BODY =
        standaloneBlockModel("warehouse_information_cabinet/body");
    public static final ModelResourceLocation CARGO_DOCKING_CONNECTOR_LOCK = standaloneBlockModel(
        "cargo_docking_connector/connector_lock");
    public static final ModelResourceLocation[] CARGO_DOCKING_CONNECTOR_HANDLES = {
        standaloneBlockModel("cargo_docking_connector/handle_0"),
        standaloneBlockModel("cargo_docking_connector/handle_1"),
        standaloneBlockModel("cargo_docking_connector/handle_2"),
        standaloneBlockModel("cargo_docking_connector/handle_3")
    };
    public static final ModelResourceLocation[] CARGO_DOCKING_PORT_GRAPPLES = {
        standaloneBlockModel("cargo_docking_port/grapple_0"),
        standaloneBlockModel("cargo_docking_port/grapple_1"),
        standaloneBlockModel("cargo_docking_port/grapple_2"),
        standaloneBlockModel("cargo_docking_port/grapple_3")
    };

    @SubscribeEvent
    public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(CARGO_RAIL_TRACK_LEFT);
        event.register(CARGO_RAIL_TRACK_RIGHT);
        event.register(CARGO_RAIL_TRACK_SUBSTRUCTURE);
        event.register(CARGO_RAIL_NODE_OFF);
        event.register(CARGO_RAIL_NODE_ON);
        event.register(CARGO_RAIL_INTERFACE);
        event.register(HEAVY_DOCKING_CONNECTOR_ROD);
        event.register(HEAVY_DOCKING_MAIN);
        event.register(HEAVY_DOCKING_PART);
        event.register(HEAVY_CONNECTION_POINT);
        event.register(NAVIGATION_MARK_BASE);
        event.register(NAVIGATION_MARK_ROTOR);
        event.register(PRODUCTION_LINE_TERMINAL_BODY);
        event.register(TRADE_POINT_INFORMATION_CABINET);
        event.register(WAREHOUSE_INFORMATION_CABINET);
        event.register(CONTAINER_LOADER);
        event.register(CARGO_UNLOADER);
        event.register(CARGO_MANUFACTURING_PLATFORM_BODY);
        event.register(ITEM_VENDING_MACHINE_BODY);
        event.register(PLAYER_WAREHOUSE_TERMINAL_BODY);
        event.register(PLAYER_TRADE_BEACON_BODY);
        event.register(PLAYER_TRADE_BEACON_ROTOR);
        event.register(PLAYER_WAREHOUSE_INFORMATION_CABINET_BODY);
        for (String type : PLAYER_TRADE_AREA_MARKER_TYPES) {
            for (String part : PLAYER_TRADE_AREA_MARKER_PARTS) {
                event.register(standaloneBlockModel(
                    "player_trade_area_marker/" + type + "/" + part));
            }
        }
        for (var model : WorldUiControlComponents.modelLocations()) {
            event.register(ModelResourceLocation.standalone(model));
        }
        event.register(ModelResourceLocation.standalone(
            HolographicProjection.BASE_MODEL));
        event.register(WAREHOUSE_INFORMATION_CABINET_BODY);
        event.register(CARGO_DOCKING_CONNECTOR_LOCK);
        for (ModelResourceLocation handle : CARGO_DOCKING_CONNECTOR_HANDLES) {
            event.register(handle);
        }
        for (ModelResourceLocation grapple : CARGO_DOCKING_PORT_GRAPPLES) {
            event.register(grapple);
        }
    }

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        ClientPacketDispatcher.bind(CargoVerseClientPacketHandler.INSTANCE);
        TradeMapScreenDispatcher.bind(TradeMapClient::openScreen);
        PlayerShippingProfileScreenDispatcher.bind(profile ->
                net.minecraft.client.Minecraft.getInstance().setScreen(
                    new PlayerShippingProfileScreen(profile)),
            profile -> {
                net.minecraft.client.Minecraft minecraft =
                    net.minecraft.client.Minecraft.getInstance();
                if (minecraft.screen
                    instanceof PlayerShippingProfileScreen current) {
                    minecraft.setScreen(current.refreshed(profile));
                } else {
                    minecraft.setScreen(
                        new PlayerShippingProfileScreen(profile));
                }
            });
        event.register(ModMenus.SHIP_SENSOR.get(), ShipSensorScreen::new);
        event.register(ModMenus.PLAYER_TRADE_INVENTORY.get(),
            PlayerTradeInventoryScreen::new);
    }

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        CargoBlockConnectedTextures.replaceBakedModels(event);
        TradeMapTableConnectedTextures.replaceBakedModels(event);
        WideDecalModels.replaceBakedModels(event);
    }

    @SubscribeEvent
    public static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        CargoBlockConnectedTextures.registerBlockColors(event);
        CargoPerforatedPlateColors.registerBlockColors(event);
    }

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        CargoBlockConnectedTextures.registerItemColors(event);
        CargoPerforatedPlateColors.registerItemColors(event);
        event.register(new DynamicFluidContainerModel.Colors(),
            ModItems.VOID_MIXTURE_BUCKET.get());
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        WorldUiClientBootstrap.bootstrap();
        event.registerBlockEntityRenderer(ModBlockEntities.TRADE_MAP_TABLE.get(),
            TradeMapTableRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CARGO_DOCKING_PORT.get(), CargoDockingConnectorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CARGO_RAIL.get(), CargoRailRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HEAVY_DOCKING_INTERFACE.get(), HeavyDockingInterfaceRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HEAVY_CONNECTION_POINT.get(), HeavyConnectionPointRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.NAVIGATION_MARK.get(), NavigationMarkRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.INSTRUMENT_TEST.get(),
            InstrumentTestRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PRODUCTION_LINE_TERMINAL.get(),
            ProductionLineTerminalRenderer::new);
        event.registerBlockEntityRenderer(
            ModBlockEntities.TRADE_POINT_INFORMATION_CABINET.get(),
            TradePointInformationCabinetRenderer::new);
        event.registerBlockEntityRenderer(
            ModBlockEntities.WAREHOUSE_INFORMATION_CABINET.get(),
            WarehouseInformationCabinetRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CONTAINER_LOADER.get(),
            ContainerLoaderRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CARGO_UNLOADER.get(),
            CargoUnloaderRenderer::new);
        event.registerBlockEntityRenderer(
            ModBlockEntities.PLAYER_CARGO_TERMINAL.get(),
            PlayerCargoTerminalRenderer::new);
        event.registerBlockEntityRenderer(
            ModBlockEntities.PLAYER_TRADE_POINT.get(),
            PlayerTradePointRenderer::new);
        event.registerBlockEntityRenderer(
            ModBlockEntities.PLAYER_TRADE_POINT_AUXILIARY.get(),
            PlayerTradePointAuxiliaryRenderer::new);
        event.registerBlockEntityRenderer(
            ModBlockEntities.PLAYER_TRADE_AREA_MARKER.get(),
            PlayerTradeAreaMarkerRenderer::new);
        event.registerBlockEntityRenderer(
            ModBlockEntities.CARGO_MANUFACTURING_PLATFORM.get(),
            CargoManufacturingPlatformRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ITEM_VENDING_MACHINE.get(),
            ItemVendingMachineRenderer::new);
        event.registerBlockEntityRenderer(
            ModBlockEntities.LICENSE_REGISTRATION_TERMINAL.get(),
            LicenseRegistrationTerminalRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.PORTABLE_TANK.get(),
            PortableTankRenderer::new);
    }

    private CargoVerseClient() {
    }

    private static ModelResourceLocation standaloneBlockModel(String path) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
            CargoVerseMod.MOD_ID, "block/" + path));
    }
}

