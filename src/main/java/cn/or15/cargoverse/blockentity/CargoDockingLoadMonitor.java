package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.config.CargoVerseConfig;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;

/** Reads completed Sable solver impulses and queues overloaded docking groups for teardown. */
final class CargoDockingLoadMonitor {
    private CargoDockingLoadMonitor() {
    }

    static void postPhysics(ServerLevel level, double timeStep) {
        if (level == null || !(timeStep > 0.0D)) return;
        for (CargoDockingConnectorGroupManager.LoadTarget target
            : CargoDockingConnectorGroupManager.loadTargets(level)) {
            Vector3d linearImpulse = new Vector3d();
            Vector3d angularImpulse = new Vector3d();
            try {
                if (!target.handle().isValid()) continue;
                target.handle().getJointImpulses(linearImpulse, angularImpulse);
            } catch (RuntimeException ignored) {
                continue;
            }
            CargoDockingCapacity.Load load = CargoDockingCapacity.evaluate(
                linearImpulse, angularImpulse, timeStep, target.validConnectorCount(),
                CargoVerseConfig.dockingLinearCapacityPerConnector(),
                CargoVerseConfig.dockingAngularCapacityPerConnector());
            CargoDockingPhysicsMonitor.sample(level, target, load);
            if (load.overloaded()
                && CargoDockingConnectorGroupManager.queueOverloadBreak(level, target.group())) {
                CargoVerseMod.LOGGER.warn(
                    "[CargoDocking] Overload broke group {}: connectors={}, linearLoad={}, angularLoad={}, ratio={}",
                    target.group(), target.validConnectorCount(), load.linearLoad(),
                    load.angularLoad(), load.ratio());
            }
        }
    }
}
