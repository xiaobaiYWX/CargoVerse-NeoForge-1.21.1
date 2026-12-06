package cn.or15.cargoverse.blockentity;

import org.joml.Vector3dc;

/** Substep-independent diagnostic loads and reference ratio; never decides connection validity. */
final class CargoDockingCapacity {
    private CargoDockingCapacity() {
    }

    static void evaluateInto(Vector3dc linearImpulse, Vector3dc angularImpulse,
                             double timeStep, int validConnectorCount,
                             double linearCapacityPerConnector,
                             double angularCapacityPerConnector, Sample output) {
        output.clear();
        if (linearImpulse == null || angularImpulse == null || !(timeStep > 0.0D)
            || validConnectorCount <= 0 || !(linearCapacityPerConnector > 0.0D)
            || !(angularCapacityPerConnector > 0.0D)) return;
        double linearLoad = linearImpulse.length() / timeStep;
        double angularLoad = angularImpulse.length() / timeStep;
        double linearLimit = validConnectorCount * linearCapacityPerConnector;
        double angularLimit = validConnectorCount * angularCapacityPerConnector;
        double ratio = Math.max(linearLoad / linearLimit, angularLoad / angularLimit);
        if (!Double.isFinite(linearLoad) || !Double.isFinite(angularLoad)
            || !Double.isFinite(ratio)) return;
        output.set(linearLoad, angularLoad, ratio);
    }

    static final class Sample {
        private double linearLoad;
        private double angularLoad;
        private double ratio;
        private boolean valid;

        void clear() {
            this.linearLoad = 0.0D;
            this.angularLoad = 0.0D;
            this.ratio = 0.0D;
            this.valid = false;
        }

        private void set(double linearLoad, double angularLoad, double ratio) {
            this.linearLoad = linearLoad;
            this.angularLoad = angularLoad;
            this.ratio = ratio;
            this.valid = true;
        }

        double linearLoad() { return this.linearLoad; }
        double angularLoad() { return this.angularLoad; }
        double ratio() { return this.ratio; }
        boolean valid() { return this.valid; }
    }

}
