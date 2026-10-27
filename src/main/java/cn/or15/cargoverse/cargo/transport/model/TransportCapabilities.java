package cn.or15.cargoverse.cargo.transport.model;

import java.util.Set;

/** Existing authored abilities, not the dimensions or a limit on the number of internal state groups. */
public record TransportCapabilities(int containmentLevel, int sealingLevel, int cushioningLevel,
                                    int insulationLevel, int thermalControlLevel, int lightBlockingLevel,
                                    int pressureResistanceLevel, TransportTypes.Abilities declarations) {
    public TransportCapabilities(int containmentLevel,int sealingLevel,int cushioningLevel,int insulationLevel,
                                 int thermalControlLevel,int lightBlockingLevel,int pressureResistanceLevel) {
        this(containmentLevel,sealingLevel,cushioningLevel,insulationLevel,thermalControlLevel,lightBlockingLevel,pressureResistanceLevel,null);
    }
    public static final TransportCapabilities NONE = new TransportCapabilities(0, 0, 0, 0, 0, 0, 0);
    public TransportCapabilities {
        TransportProperties.level(containmentLevel, 0, 2); TransportProperties.level(sealingLevel, 0, 2);
        for (int v : new int[]{cushioningLevel, insulationLevel, thermalControlLevel, lightBlockingLevel, pressureResistanceLevel})
            TransportProperties.level(v, 0, 3);
        if (declarations != null) {
            if (containmentLevel != declarations.integer("containment",0) || sealingLevel != declarations.integer("sealing",0)
                || cushioningLevel != 0 || insulationLevel != 0 || thermalControlLevel != 0 || lightBlockingLevel != 0 || pressureResistanceLevel != 0)
                throw new IllegalArgumentException("Registered abilities cannot overlap legacy grades");
        }
    }
    public boolean hasThermalControl() { return declarations == null ? thermalControlLevel > 0 : declarations.get("thermal_control") != null; }
    public boolean hasEnvironmentControl() { return hasThermalControl() || declarations!=null
        && (declarations.get("pressure_control")!=null || declarations.get("humidity_control")!=null || declarations.get("internal_lighting")!=null
            || declarations.get("orientation_control")!=null); }
    public boolean holdsPressure() { return sealingLevel == 2 && (declarations == null ? pressureResistanceLevel > 0 : declarations.scalar("pressure_resistance",0)>0); }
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
                || defaults.mode() != Mode.OFF && defaults.mode() != Mode.AUTOMATIC && !supportedModes.contains(defaults.mode()))
                throw new IllegalArgumentException("Invalid default thermal settings");
        }
        public void validate(Settings settings) {
            // Demand-following automatic is a strategy, including on one-direction devices.
            if(settings.mode()==Mode.OFF || settings.mode()==Mode.AUTOMATIC) return;
            if (settings.target() < targetMin || settings.target() > targetMax
                || settings.mode() != Mode.OFF && !supportedModes.contains(settings.mode()))
                throw new IllegalArgumentException("Settings exceed frozen thermal support");
        }
    }
}
