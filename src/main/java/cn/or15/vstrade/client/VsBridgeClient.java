package cn.or15.vstrade.client;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.client.screen.CargoSpawnerScreen;
import cn.or15.vstrade.client.screen.ShipIdentifierScreen;
import cn.or15.vstrade.client.screen.ShipSensorScreen;
import cn.or15.vstrade.registry.ModMenus;
import net.minecraft.client.gui.screens.MenuScreens;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = VsKubeBridgeMod.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class VsBridgeClient {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ModMenus.SHIP_SENSOR.get(), ShipSensorScreen::new);
            MenuScreens.register(ModMenus.SHIP_IDENTIFIER_MENU.get(), ShipIdentifierScreen::new);
            MenuScreens.register(ModMenus.CARGO_SPAWNER.get(), CargoSpawnerScreen::new);
        });
    }

    private VsBridgeClient() {
    }
}
