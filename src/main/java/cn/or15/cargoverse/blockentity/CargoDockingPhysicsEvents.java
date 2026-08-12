package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.CargoVerseMod;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePostPhysicsTickEvent;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Bridges completed Sable substeps to docking overload monitoring and safe game-state cleanup. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID)
public final class CargoDockingPhysicsEvents {
    private CargoDockingPhysicsEvents() {
    }

    @SubscribeEvent
    public static void onPostPhysicsTick(ForgeSablePostPhysicsTickEvent event) {
        CargoDockingLoadMonitor.postPhysics(event.getPhysicsSystem().getLevel(), event.getTimeStep());
    }

    @SubscribeEvent
    public static void onServerTickPost(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            CargoDockingConnectorGroupManager.processOverloadBreaks(level);
            CargoDockingPhysicsMonitor.tick(level);
        }
    }
}
