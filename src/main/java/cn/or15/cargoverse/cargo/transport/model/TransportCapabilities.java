package cn.or15.cargoverse.cargo.transport.model;

import java.util.Set;

/** Seven final capabilities, not seven lists of immune affix IDs. */
public record TransportCapabilities(int containmentLevel, int sealingLevel, int cushioningLevel,
                                    int insulationLevel, int thermalControlLevel, int lightBlockingLevel,
                                    int pressureResistanceLevel) {
    public static final TransportCapabilities NONE = new TransportCapabilities(0, 0, 0, 0, 0, 0, 0);
    public TransportCapabilities {
        TransportProperties.level(containmentLevel, 0, 2); TransportProperties.level(sealingLevel, 0, 2);
        for (int v : new int[]{cushioningLevel, insulationLevel, thermalControlLevel, lightBlockingLevel, pressureResistanceLevel})
            TransportProperties.level(v, 0, 3);
    }
    public boolean holdsPressure() { return sealingLevel == 2 && pressureResistanceLevel > 0; }
    public void requireLiquidChamber() {
        if (sealingLevel < 1) throw new IllegalArgumentException("Liquid chamber must be at least liquid-tight");
    }
    public enum Mode { OFF, COOLING, HEATING, AUTOMATIC }
    public record Settings(Mode mode, double target) {
        public Settings { java.util.Objects.requireNonNull(mode); TransportProperties.finite(target); }
    }
    public record ThermalControl(Set<Mode> supportedModes, double targetMin, double targetMax, Settings defaults) {
        public ThermalControl {
            supportedModes = Set.copyOf(supportedModes);
            TransportProperties.finite(targetMin); TransportProperties.finite(targetMax);
            if (targetMin > targetMax || supportedModes.contains(Mode.OFF) || supportedModes.isEmpty())
                throw new IllegalArgumentException("Invalid thermal control support");
            if (supportedModes.contains(Mode.AUTOMATIC)
                && !(supportedModes.contains(Mode.COOLING) && supportedModes.contains(Mode.HEATING)))
                throw new IllegalArgumentException("Automatic needs both thermal directions");
            if (defaults == null || defaults.target() < targetMin || defaults.target() > targetMax
                || defaults.mode() != Mode.OFF && !supportedModes.contains(defaults.mode()))
                throw new IllegalArgumentException("Invalid default thermal settings");
        }
        public void validate(Settings settings) {
            if (settings.target() < targetMin || settings.target() > targetMax
                || settings.mode() != Mode.OFF && !supportedModes.contains(settings.mode()))
                throw new IllegalArgumentException("Settings exceed frozen thermal support");
        }
    }
}
