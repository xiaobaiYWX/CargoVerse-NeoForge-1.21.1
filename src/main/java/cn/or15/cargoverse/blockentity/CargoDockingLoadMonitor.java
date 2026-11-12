package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.config.CargoVerseConfig;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3d;

/** Optional command diagnostics. Joint loads never remove ordinary docking constraints. */
final class CargoDockingLoadMonitor {
    private CargoDockingLoadMonitor() {}

    static void postPhysics(ServerLevel level, double timeStep) {
        if (level == null || !(timeStep > 0.0D) || !CargoDockingPhysicsMonitor.active(level)) return;
        Vector3d linearImpulse = new Vector3d();
        Vector3d angularImpulse = new Vector3d();
        CargoDockingCapacity.Sample load = new CargoDockingCapacity.Sample();
        double linearCapacity = CargoVerseConfig.dockingLinearCapacityPerConnector();
        double angularCapacity = CargoVerseConfig.dockingAngularCapacityPerConnector();
        for (CargoDockingConnectorGroupManager.LoadTarget target
            : CargoDockingConnectorGroupManager.loadTargets(level)) {
            if (target.handle() == null) continue;
            linearImpulse.zero();
            angularImpulse.zero();
            try {
                if (!target.handle().isValid()) continue;
                target.handle().getJointImpulses(linearImpulse, angularImpulse);
            } catch (RuntimeException ignored) {
                continue;
            }
            CargoDockingCapacity.evaluateInto(linearImpulse, angularImpulse, timeStep,
                target.validConnectorCount(), linearCapacity, angularCapacity, load);
            CargoDockingPhysicsMonitor.sample(level, target, load);
        }
    }
}
