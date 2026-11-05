package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.client.screen.PlayerShippingProfileScreen;
import cn.or15.cargoverse.client.screen.PlayerTradeInventoryScreen;
import cn.or15.cargoverse.client.gui.instrument.HolographicProjection;
import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.client.renderer.CargoDockingConnectorRenderer;
import cn.or15.cargoverse.client.renderer.HeavyDockingInterfaceRenderer;
import cn.or15.cargoverse.client.renderer.HeavyConnectionPointRenderer;
import cn.or15.cargoverse.client.renderer.InstrumentTestRenderer;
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
import cn.or15.cargoverse.client.renderer.PlayerTradeAreaMarkerModels;
import cn.or15.cargoverse.network.ClientPacketDispatcher;
import cn.or15.cargoverse.worldui.control.WorldUiControlComponents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import cn.or15.cargoverse.registry.ModParticles;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import cn.or15.cargoverse.client.trademap.TradeMapFillMaterialReloadListener;
import cn.or15.cargoverse.client.trademap.TradeMapClimateTextureReloadListener;
import cn.or15.cargoverse.player.PlayerShippingProfileScreenDispatcher;

@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class CargoVerseClient {
    @SubscribeEvent
    public static void registerGasTextures(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerFluidType(new net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions() {
            public net.minecraft.resources.ResourceLocation getStillTexture() { return net.minecraft.resources.ResourceLocation.parse("minecraft:block/lava_still"); }
            public net.minecraft.resources.ResourceLocation getFlowingTexture() { return net.minecraft.resources.ResourceLocation.parse("minecraft:block/lava_flow"); }
            public int getTintColor() { return 0xFFFFB46A; }
        },cn.or15.cargoverse.registry.ModFluids.MAGMA_GAS_TYPE.get());
    }

    @SubscribeEvent
    public static void onRegisterClientReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(cn.or15.cargoverse.client.handbook.HandbookClient.INSTANCE);
        event.registerReloadListener(TradeMapFillMaterialReloadListener.INSTANCE);
        event.registerReloadListener(TradeMapClimateTextureReloadListener.INSTANCE);
        event.registerReloadListener(cn.or15.cargoverse.client.gui.ItemCargoIcon.RELOAD_LISTENER);
        event.registerReloadListener(cn.or15.cargoverse.client.worldui.WorldUiCacheLifecycle.RELOAD_LISTENER);
        event.registerReloadListener(cn.or15.cargoverse.client.worldui.WorldUiTextureAtlas.create(
            net.minecraft.client.Minecraft.getInstance().getTextureManager()));
    }

    @SubscribeEvent
    public static void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        ModParticles.registerProviders(event);
    }

    public static final ModelResourceLocation HEAVY_DOCKING_CONNECTOR_ROD =
        ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
            CargoVerseMod.MOD_ID, "block/heavy_docking/connector_rod"));
    public static final ModelResourceLocation HEAVY_DOCKING_MAIN = ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "block/heavy_docking"));
    public static final ModelResourceLocation HEAVY_DOCKING_PART = ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "block/heavy_docking_interface_part"));
    public static final ModelResourceLocation HEAVY_CONNECTION_POINT = ModelResourceLocation.standalone(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "block/heavy_connection_point"));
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
    public static final ModelResourceLocation PLAYER_TRADE_BEACON_BODY =
        standaloneBlockModel("player_trade_beacon/body");
    public static final ModelResourceLocation PLAYER_TRADE_BEACON_ROTOR =
        standaloneBlockModel("player_trade_beacon/rotor");
    public static final ModelResourceLocation PLAYER_BIO_PACKER_BODY =
        standaloneBlockModel("player_bio_packer/body");
    public static final ModelResourceLocation
        PLAYER_WAREHOUSE_INFORMATION_CABINET_BODY = standaloneBlockModel(
            "player_warehouse_information_cabinet/body");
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
        event.register(standaloneBlockModel("navigation_guide/arrow"));
        event.register(HEAVY_DOCKING_CONNECTOR_ROD);
        event.register(HEAVY_DOCKING_MAIN);
        event.register(HEAVY_DOCKING_PART);
        event.register(HEAVY_CONNECTION_POINT);
        event.register(TRADE_POINT_INFORMATION_CABINET);
        event.register(WAREHOUSE_INFORMATION_CABINET);
        event.register(CONTAINER_LOADER);
        event.register(CARGO_UNLOADER);
        event.register(CARGO_MANUFACTURING_PLATFORM_BODY);
        event.register(ITEM_VENDING_MACHINE_BODY);
        event.register(PLAYER_TRADE_BEACON_BODY);
        event.register(PLAYER_TRADE_BEACON_ROTOR);
        event.register(PLAYER_BIO_PACKER_BODY);
        event.register(PLAYER_WAREHOUSE_INFORMATION_CABINET_BODY);
        for (var model : PlayerTradeAreaMarkerModels.modelLocations()) {
            event.register(ModelResourceLocation.standalone(model));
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
        event.register(cn.or15.cargoverse.registry.ModMenus.CARGO_BLUEPRINT_PRINTER.get(),cn.or15.cargoverse.client.screen.CargoBlueprintPrinterScreen::new);
        event.register(cn.or15.cargoverse.registry.ModMenus.CARGO_BUILDER.get(),cn.or15.cargoverse.client.screen.CargoBuilderScreen::new);
        ClientPacketDispatcher.bind(CargoVerseClientPacketHandler.INSTANCE);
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
        event.<cn.or15.cargoverse.menu.PlayerTradeInventoryMenu,
            net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<
                cn.or15.cargoverse.menu.PlayerTradeInventoryMenu>>register(
            ModMenus.PLAYER_TRADE_INVENTORY.get(),
            PlayerTradeInventoryScreen::new);
        event.<cn.or15.cargoverse.menu.PlayerTradeCoreMenu,
            net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<
                cn.or15.cargoverse.menu.PlayerTradeCoreMenu>>register(
            cn.or15.cargoverse.registry.ModMenus.PLAYER_TRADE_CORE.get(),
            cn.or15.cargoverse.client.screen.PlayerTradeCoreScreen::new);
        event.<cn.or15.cargoverse.menu.PlayerTradeBeaconMenu,
            net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<
                cn.or15.cargoverse.menu.PlayerTradeBeaconMenu>>register(
            ModMenus.PLAYER_TRADE_BEACON.get(),
            cn.or15.cargoverse.client.screen.PlayerTradeBeaconSettingsScreen::new);
    }

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        CargoBlockConnectedTextures.replaceBakedModels(event);
        WideDecalModels.replaceBakedModels(event);
        CargoDecalAnchorModels.replaceBakedModels(event);
    }

    @SubscribeEvent
    public static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        CargoBlockConnectedTextures.registerBlockColors(event);
        CargoPerforatedPlateColors.registerBlockColors(event);
        MassTrimBlockColors.registerBlockColors(event);
    }

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        CargoBlockConnectedTextures.registerItemColors(event);
        CargoPerforatedPlateColors.registerItemColors(event);
        MassTrimBlockColors.registerItemColors(event);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.CARGO_BUILDER.get(),cn.or15.cargoverse.client.renderer.CargoBuilderRenderer::new);
        WorldUiClientBootstrap.bootstrap();
        event.registerBlockEntityRenderer(ModBlockEntities.TRADE_MAP_TABLE.get(),
            cn.or15.cargoverse.client.renderer.TradeMapTableRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CARGO_DOCKING_PORT.get(), CargoDockingConnectorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HEAVY_DOCKING_INTERFACE.get(), HeavyDockingInterfaceRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.NAVIGATION_GUIDE.get(),
            cn.or15.cargoverse.client.renderer.NavigationGuideRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HEAVY_CONNECTION_POINT.get(), HeavyConnectionPointRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.INSTRUMENT_TEST.get(),
            InstrumentTestRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.VEHICLE_INSTRUMENT_TEST.get(),
            cn.or15.cargoverse.client.renderer.VehicleInstrumentTestRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.VEHICLE_INSTRUMENT.get(),
            cn.or15.cargoverse.client.renderer.VehicleInstrumentRenderer::new);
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
        event.registerBlockEntityRenderer(ModBlockEntities.PLAYER_BIO_PACKER.get(), cn.or15.cargoverse.client.renderer.PlayerBioPackerRenderer::new);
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
    }

    private CargoVerseClient() {
    }

    private static ModelResourceLocation standaloneBlockModel(String path) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(
            CargoVerseMod.MOD_ID, "block/" + path));
    }
}

