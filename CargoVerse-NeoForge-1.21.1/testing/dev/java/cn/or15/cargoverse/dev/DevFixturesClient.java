package cn.or15.cargoverse.dev;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.client.renderer.InstrumentTestRenderer;
import cn.or15.cargoverse.client.renderer.VehicleInstrumentTestRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class DevFixturesClient {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(DevFixtures.INSTRUMENT_TEST.get(), InstrumentTestRenderer::new);
        event.registerBlockEntityRenderer(DevFixtures.VEHICLE_INSTRUMENT_TEST.get(), VehicleInstrumentTestRenderer::new);
    }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            InstrumentTestRenderer.registerWorldUiRenderer();
            VehicleInstrumentTestRenderer.registerWorldUiRenderer();
        });
    }

    private DevFixturesClient() {}
}
