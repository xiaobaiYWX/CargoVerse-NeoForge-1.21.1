package cn.or15.cargoverse.cargo.transport.model;

/**
 * Responses of the abilities currently implemented, grouped by responsibility rather than a fixed
 * seven-dimensional state model. Future controls can be added without inventing more state grades.
 * All conversions use the load's frozen calibration. These responses are not separately persisted.
 */
public final class TransportAbilityResponse {
    private TransportAbilityResponse() {}

    public record DirectProtection(int containmentLevel, int sealingLevel) {}
    public record Thermal(double exchangeTauTicks, double activeSpeedPerSecond) {}
    public record Pressure(int sealingLevel, double maximumDifference) {
        public boolean holdsPressure() { return sealingLevel == 2 && maximumDifference > 0; }
    }

    public static DirectProtection direct(TransportCapabilities c) {
        return new DirectProtection(c.containmentLevel(), c.sealingLevel());
    }
    public static Thermal thermal(TransportCapabilities c, TransportCalibration k) {
        double shellTau=k.thermalTauTicks().getFirst()*k.exchange().containmentThermalMultipliers().get(c.containmentLevel());
        if (c.declarations() != null) {
            var device=c.declarations().get("thermal_control");
            return new Thermal(Math.max(shellTau,c.declarations().scalar("vacuum_insulation",0)*20),
                device==null?0:((TransportTypes.Control)device.parameters()).rate());
        }
        return new Thermal(Math.max(shellTau,k.thermalTauTicks().get(c.insulationLevel())),
            k.thermalSpeedPerSecond().get(c.thermalControlLevel()));
    }
    public static Pressure pressure(TransportCapabilities c, TransportCalibration k) {
        return new Pressure(c.sealingLevel(), c.declarations()==null?k.maxPressureDifference().get(c.pressureResistanceLevel())
            :c.declarations().scalar("pressure_resistance",0));
    }
    public static int internalLight(TransportCapabilities c, TransportCalibration k, int outsideLight) {
        return Math.max(0, outsideLight - (c.declarations()==null?k.lightReduction().get(c.lightBlockingLevel())
            :c.declarations().integer("light_blocking",0)));
    }
    /** Additive velocity tolerance; does not change tilt, measured velocity or event frequency. */
    public static double velocityToleranceBonus(TransportCapabilities c, TransportCalibration k) {
        return c.declarations()==null?k.velocityChangeBonus().get(c.cushioningLevel())
            :c.declarations().scalar("cushioning",0);
    }
    public static double impactTolerance(TransportSnapshot rules) {
        return rules.properties().impact().tolerance()+velocityToleranceBonus(rules.capabilities(),rules.calibration());
    }
    /** Visual carrier orientation is unchanged; this is the virtual internal support surface. */
    public static Double internalTilt(TransportSnapshot r,TransportCapabilities.Settings settings,Double physicalTilt) {
        if(physicalTilt==null) return null;
        return settings.mode()!=TransportCapabilities.Mode.OFF && r.properties().tilt()!=null
            && r.capabilities().declarations()!=null && r.capabilities().declarations().get("orientation_control")!=null?0.0:physicalTilt;
    }
}
