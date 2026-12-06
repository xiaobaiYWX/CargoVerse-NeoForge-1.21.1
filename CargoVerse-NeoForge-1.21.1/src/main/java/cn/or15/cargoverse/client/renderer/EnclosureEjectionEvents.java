package cn.or15.cargoverse.client.renderer;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.playertrade.enclosure.EnclosureReleaseVisibility;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** Hide the staged native mobs during the door's opening movement. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID, value = Dist.CLIENT)
public final class EnclosureEjectionEvents {
    private EnclosureEjectionEvents() {}

    @SubscribeEvent
    public static void renderLiving(RenderLivingEvent.Pre<?, ?> event) {
        var entity = event.getEntity();
        if (EnclosureReleaseVisibility.hidden(entity.level(), entity.getId())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level != null) EnclosureReleaseVisibility.prune(level);
    }
}
