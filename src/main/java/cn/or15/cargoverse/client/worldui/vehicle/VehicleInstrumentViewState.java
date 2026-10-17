package cn.or15.cargoverse.client.worldui.vehicle;

import cn.or15.cargoverse.client.gui.instrument.Compass;
import cn.or15.cargoverse.client.worldui.WorldUiViewState;
import cn.or15.cargoverse.client.gui.instrument.Speedometer;
import java.util.List;

/** Display states belonging to the instrument housings; each carries only its own readings. */
public sealed interface VehicleInstrumentViewState extends WorldUiViewState {
    @Override
    default long revision() { return 0L; }

    /** Composition of slot readings, never another slot's reading. */
    record PanelReading(List<VehicleInstrumentViewState> slots) implements WorldUiViewState {
        public PanelReading { slots = List.copyOf(slots); }
        @Override public long revision() { return this.slots.size(); }
    }

    record CompassReading(Compass.Orientation orientation) implements VehicleInstrumentViewState {}
    record AttitudeReading(double rollDegrees, double pitchDegrees) implements VehicleInstrumentViewState {}
    record VerticalSpeedReading(double metersPerSecond, long animationKey) implements VehicleInstrumentViewState {}
    record TrackReading(double deviationDegrees) implements VehicleInstrumentViewState {}
    record SpeedReading(Speedometer.Unit unit, double value, long animationKey) implements VehicleInstrumentViewState {}
    record AltitudeReading(double meters, long animationKey) implements VehicleInstrumentViewState {}
    record PressureReading(double relativePressurePercent, long animationKey) implements VehicleInstrumentViewState {}
    record LoadReading(String vehicleName, double totalMass, double maximumLift, long animationKey)
        implements VehicleInstrumentViewState {}
}
