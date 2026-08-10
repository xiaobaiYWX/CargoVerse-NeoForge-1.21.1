package cn.or15.cargoverse.client;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.client.screen.CargoSpawnerScreen;
import cn.or15.cargoverse.client.screen.ShipIdentifierScreen;
import cn.or15.cargoverse.client.screen.ShipSensorScreen;
import cn.or15.cargoverse.client.screen.ShopTerminalScreen;
import cn.or15.cargoverse.client.screen.ShippingTerminalScreen;
import cn.or15.cargoverse.client.screen.TradePointTerminalScreen;
import cn.or15.cargoverse.registry.ModMenus;
import cn.or15.cargoverse.registry.ModBlockEntities;
import cn.or15.cargoverse.client.renderer.CargoDockingConnectorRenderer;
import cn.or15.cargoverse.network.ClientPacketDispatcher;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;

@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class CargoVerseClient {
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

    @SubscribeEvent
    public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(CARGO_RAIL_TRACK_LEFT);
        event.register(CARGO_RAIL_TRACK_RIGHT);
        event.register(CARGO_RAIL_TRACK_SUBSTRUCTURE);
        event.register(CARGO_RAIL_NODE_OFF);
        event.register(CARGO_RAIL_NODE_ON);
    }

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        ClientPacketDispatcher.bind(CargoVerseClientPacketHandler.INSTANCE);
        event.register(ModMenus.SHIP_SENSOR.get(), ShipSensorScreen::new);
        event.register(ModMenus.SELL_TERMINAL.get(), ShipIdentifierScreen::new);
        event.register(ModMenus.BUY_TERMINAL.get(), CargoSpawnerScreen::new);
        event.register(ModMenus.TRADE_POINT_TERMINAL.get(), TradePointTerminalScreen::new);
        event.register(ModMenus.SHIPPING_TERMINAL.get(), ShippingTerminalScreen::new);
        event.register(ModMenus.SHOP_TERMINAL.get(), ShopTerminalScreen::new);
    }

    @SubscribeEvent
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        CargoBlockConnectedTextures.replaceBakedModels(event);
        WideDecalModels.replaceBakedModels(event);
    }

    @SubscribeEvent
    public static void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        CargoBlockConnectedTextures.registerBlockColors(event);
    }

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        CargoBlockConnectedTextures.registerItemColors(event);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.CARGO_DOCKING_PORT.get(), CargoDockingConnectorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CARGO_RAIL.get(), CargoRailRenderer::new);
    }

    private CargoVerseClient() {
    }
}

