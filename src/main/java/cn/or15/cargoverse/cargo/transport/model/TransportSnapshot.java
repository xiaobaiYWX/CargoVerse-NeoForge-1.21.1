package cn.or15.cargoverse.cargo.transport.model;

/** Frozen cargo conditions, container capabilities and conversions; native identity/mass/decal stay in content. */
public record TransportSnapshot(int semanticsVersion, TransportProperties properties, TransportCapabilities capabilities,
                                TransportCapabilities.ThermalControl thermalControl, TransportCalibration calibration) {
    public static final int SEMANTICS_VERSION = 1;
    public TransportSnapshot {
        if (semanticsVersion != SEMANTICS_VERSION) throw new IllegalArgumentException("Unsupported transport semantics " + semanticsVersion);
        java.util.Objects.requireNonNull(properties); java.util.Objects.requireNonNull(capabilities); java.util.Objects.requireNonNull(calibration);
        if (capabilities.hasThermalControl() != (thermalControl != null))
            throw new IllegalArgumentException("Thermal support must match the capability");
        if (capabilities.declarations()!=null && !java.util.Objects.equals(thermalControl,capabilities.declarations().compile().thermalControl()))
            throw new IllegalArgumentException("Thermal support must come from the registered ability, not another configuration");
    }
    public boolean needsPressure() { return properties.pressure() != null || capabilities.holdsPressure(); }
    public TransportCapabilities.Settings defaultSettings() {
        return new TransportCapabilities.Settings(capabilities.hasEnvironmentControl()?TransportCapabilities.Mode.AUTOMATIC:TransportCapabilities.Mode.OFF,0);
    }
    /** Manufacturing defaults are not a running setting or an immutable operating constraint. */
    public boolean compatibleWith(TransportSnapshot other) {
        if (other == null || semanticsVersion != other.semanticsVersion || !properties.equals(other.properties)
            || !capabilities.equals(other.capabilities) || !calibration.equals(other.calibration)) return false;
        if (thermalControl == null || other.thermalControl == null) return thermalControl == other.thermalControl;
        return thermalControl.supportedModes().equals(other.thermalControl.supportedModes())
            && thermalControl.targetMin() == other.thermalControl.targetMin() && thermalControl.targetMax() == other.thermalControl.targetMax();
    }
    public void validate(TransportCapabilities.Settings settings) {
        if (thermalControl != null) thermalControl.validate(settings);
        else if (settings.mode() != TransportCapabilities.Mode.OFF
            && !(settings.mode()==TransportCapabilities.Mode.AUTOMATIC && capabilities.hasEnvironmentControl()))
            throw new IllegalArgumentException("No active environment control");
    }
}
