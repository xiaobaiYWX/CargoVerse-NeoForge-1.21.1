package cn.or15.vstrade.client;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.client.screen.CargoSpawnerScreen;
import cn.or15.vstrade.client.screen.ShipIdentifierScreen;
import cn.or15.vstrade.client.screen.ShipSensorScreen;
import cn.or15.vstrade.client.screen.ShopTerminalScreen;
import cn.or15.vstrade.client.screen.ShippingTerminalScreen;
import cn.or15.vstrade.client.screen.TradePointTerminalScreen;
import cn.or15.vstrade.registry.ModMenus;
import cn.or15.vstrade.registry.ModBlockEntities;
import cn.or15.vstrade.client.renderer.CargoDockingConnectorRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(modid = VsKubeBridgeMod.MOD_ID, value = Dist.CLIENT)
public final class VsBridgeClient {
    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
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
    }

    private VsBridgeClient() {
    }
}

