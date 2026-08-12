package cn.or15.cargoverse.blockentity;

import org.joml.Vector3dc;

/** Substep-independent cargo docking load calculation. */
final class CargoDockingCapacity {
    private CargoDockingCapacity() {
    }

    static Load evaluate(Vector3dc linearImpulse, Vector3dc angularImpulse,
                         double timeStep, int validConnectorCount,
                         double linearCapacityPerConnector,
                         double angularCapacityPerConnector) {
        if (linearImpulse == null || angularImpulse == null || !(timeStep > 0.0D)
            || validConnectorCount <= 0 || !(linearCapacityPerConnector > 0.0D)
            || !(angularCapacityPerConnector > 0.0D)) return Load.INVALID;
        double linearLoad = linearImpulse.length() / timeStep;
        double angularLoad = angularImpulse.length() / timeStep;
        double linearLimit = validConnectorCount * linearCapacityPerConnector;
        double angularLimit = validConnectorCount * angularCapacityPerConnector;
        double ratio = Math.max(linearLoad / linearLimit, angularLoad / angularLimit);
        if (!Double.isFinite(linearLoad) || !Double.isFinite(angularLoad)
            || !Double.isFinite(ratio)) return Load.INVALID;
        return new Load(linearLoad, angularLoad, ratio, true);
    }

    record Load(double linearLoad, double angularLoad, double ratio, boolean valid) {
        private static final Load INVALID = new Load(0.0D, 0.0D, 0.0D, false);

        boolean overloaded() {
            return this.valid && this.ratio >= 1.0D;
        }
    }
}
