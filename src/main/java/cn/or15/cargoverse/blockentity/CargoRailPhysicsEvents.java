package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.CargoVerseMod;
import dev.ryanhcode.sable.neoforge.event.ForgeSablePrePhysicsTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** Keeps persisted rail attachments ahead of Sable's first simulation step. */
@EventBusSubscriber(modid = CargoVerseMod.MOD_ID)
public final class CargoRailPhysicsEvents {
    private CargoRailPhysicsEvents() {
    }

    @SubscribeEvent
    public static void onPrePhysicsTick(ForgeSablePrePhysicsTickEvent event) {
        CargoRailManager.prePhysicsTick(event.getPhysicsSystem().getLevel(), event.getTimeStep());
    }
}
