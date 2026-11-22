package cn.or15.cargoverse.cargo.transport.model;

/**
 * Responses of implemented abilities, grouped by responsibility rather than one protection score.
 * All conversions use the load's frozen calibration. These responses are not separately persisted.
 */
public final class TransportAbilityResponse {
    private TransportAbilityResponse() {}

    public record DirectProtection(int containmentLevel, int sealingLevel) {}
    public static DirectProtection direct(TransportCapabilities c) {
        return new DirectProtection(c.containmentLevel(), c.sealingLevel());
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
