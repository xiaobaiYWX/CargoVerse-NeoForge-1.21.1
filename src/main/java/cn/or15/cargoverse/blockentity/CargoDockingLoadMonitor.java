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
        Vector3d linearImpulse = new Vector3d();
        Vector3d angularImpulse = new Vector3d();
        CargoDockingCapacity.Sample load = new CargoDockingCapacity.Sample();
        double linearCapacity = CargoVerseConfig.dockingLinearCapacityPerConnector();
        double angularCapacity = CargoVerseConfig.dockingAngularCapacityPerConnector();
        for (CargoDockingConnectorGroupManager.LoadTarget target
            : CargoDockingConnectorGroupManager.loadTargets(level)) {
            if (!target.ready(level.getGameTime())) continue;
            linearImpulse.zero();
            angularImpulse.zero();
            try {
                if (!target.handle().isValid()) {
                    target.resetOverloadSamples();
                    continue;
                }
                target.handle().getJointImpulses(linearImpulse, angularImpulse);
            } catch (RuntimeException ignored) {
                target.resetOverloadSamples();
                continue;
            }
            CargoDockingCapacity.evaluateInto(
                linearImpulse, angularImpulse, timeStep, target.validConnectorCount(),
                linearCapacity, angularCapacity, load);
            CargoDockingPhysicsMonitor.sample(level, target, load);
            if (target.recordLoadRatio(load.valid() ? load.ratio() : 0.0D)
                && CargoDockingConnectorGroupManager.queueOverloadBreak(level, target.group())) {
                CargoVerseMod.LOGGER.warn(
                    "[CargoDocking] Overload broke group {}: connectors={}, linearLoad={}, angularLoad={}, ratio={}",
                    target.group(), target.validConnectorCount(), load.linearLoad(),
                    load.angularLoad(), load.ratio());
            }
        }
    }
}
